package com.hamdars.app.webremote

import com.google.gson.Gson
import com.google.gson.reflect.TypeToken

/**
 * Local web-remote HTTP router (port 51216). Pure Kotlin — no Android
 * dependencies, so the auth + dispatch table is unit-testable on the JVM.
 *
 * Envelope: success -> {"ok":true,"data":...}, failure ->
 * {"ok":false,"error":"<Persian message>"} with the matching status code.
 */
class WebException(val status: Int, faMessage: String) : Exception(faMessage)

/** Static files backing `GET /` and `GET /fonts/{name}` (assets on device, fake in tests). */
interface StaticFiles {
    fun indexHtml(): ByteArray?
    fun font(name: String): ByteArray?
}

/** Endpoint implementations; throwing [WebException] renders the error envelope. */
fun interface WebHandler {
    suspend fun handle(
        method: String,
        segments: List<String>,
        query: Map<String, String>,
        body: Map<String, Any?>,
    ): Any?
}

/** Login outcome. Only [Ok] counts as successful authentication (idle reset). */
sealed interface LoginResult {
    data class Ok(val token: String) : LoginResult
    data class Rejected(val status: Int, val fa: String, val retryAfterSec: Long? = null) : LoginResult
}

/** Passphrase-login handler (Part B). Null = no login endpoint (closed). */
fun interface LoginHandler {
    suspend fun login(body: Map<String, Any?>): LoginResult
}

data class HttpResponse(
    val status: Int,
    val contentType: String,
    val bytes: ByteArray,
    val fileName: String? = null,
)

class Router(
    private val auth: AuthValidator,
    private val onAuthSuccess: () -> Unit = {},
    private val onAuthDenied: (Int) -> Unit = {},
    private val handler: WebHandler,
    private val static: StaticFiles,
    private val login: LoginHandler? = null,
    private val gson: Gson = Gson(),
) {
    companion object {
        const val REALM = "hamdars-webremote"
        private val FONT_NAME = Regex("[A-Za-z0-9][A-Za-z0-9._-]*")
    }

    suspend fun route(
        rawMethod: String,
        rawPath: String,
        headers: Map<String, String>,
        bodyText: String,
    ): HttpResponse {
        val method = rawMethod.uppercase()
        val path = rawPath.substringBefore('?').trim().let {
            if (it.length > 1) it.trimEnd('/') else it
        }
        val query = parseQuery(rawPath.substringAfter('?', ""))

        // ---- Static UI (public: carries no data, token gate lives on /api/*).
        if (method == "GET" && (path == "/" || path == "/index.html")) {
            val bytes = static.indexHtml() ?: return err(500, "رابط وب پیدا نشد")
            return HttpResponse(200, "text/html; charset=utf-8", bytes)
        }
        if (method == "GET" && path.startsWith("/fonts/")) {
            val name = path.removePrefix("/fonts/")
            if (!FONT_NAME.matches(name) || ".." in name) return err(400, "نام فایل نامعتبر است")
            val bytes = static.font(name) ?: return err(404, "قلم پیدا نشد")
            return HttpResponse(200, "font/woff2", bytes)
        }

        if (!path.startsWith("/api/")) return err(404, "چنین نشانی‌ای وجود ندارد")

        // ---- Public login (Part B): the only /api route outside the gate.
        if (path == "/api/login") {
            if (method != "POST") return err(405, "این روش پشتیبانی نمی‌شود")
            val loginHandler = login ?: return err(404, "چنین نشانی‌ای وجود ندارد")
            val loginBody = parseBody(bodyText)
                ?: return err(400, "بدنه‌ی درخواست نامعتبر است")
            return try {
                when (val r = loginHandler.login(loginBody)) {
                    is LoginResult.Ok -> {
                        onAuthSuccess()
                        ok(mapOf("token" to r.token))
                    }
                    is LoginResult.Rejected -> {
                        onAuthDenied(r.status)
                        if (r.retryAfterSec != null) errWithRetry(r.status, r.fa, r.retryAfterSec)
                        else err(r.status, r.fa)
                    }
                }
            } catch (e: Exception) {
                err(500, "خطای داخلی")
            }
        }

        // ---- Bearer gate (timing-safe; see AuthValidator).
        if (!auth.verify(headers["authorization"])) {
            onAuthDenied(401)
            return err(401, "کلید دسترسی درست نیست")
        }
        onAuthSuccess()

        if (method != "GET" && method != "POST" && method != "PATCH" && method != "DELETE") {
            return err(405, "این روش پشتیبانی نمی‌شود")
        }
        val body: Map<String, Any?> =
            parseBody(bodyText) ?: return err(400, "بدنه‌ی درخواست نامعتبر است")
        return try {
            val segments = path.removePrefix("/api/").split("/").filter { it.isNotEmpty() }
            val data = handler.handle(method, segments, query, body)
            if (data is FileDownload) {
                HttpResponse(200, "application/json; charset=utf-8", data.bytes, fileName = data.name)
            } else {
                ok(data)
            }
        } catch (e: WebException) {
            err(e.status, e.message ?: "خطا")
        } catch (e: Exception) {
            err(500, "خطای داخلی")
        }
    }

    private fun ok(data: Any?): HttpResponse =
        HttpResponse(
            200, "application/json; charset=utf-8",
            gson.toJson(mapOf("ok" to true, "data" to data)).toByteArray(),
        )

    private fun err(status: Int, fa: String): HttpResponse =
        HttpResponse(
            status, "application/json; charset=utf-8",
            gson.toJson(mapOf("ok" to false, "error" to fa)).toByteArray(),
        )

    private fun errWithRetry(status: Int, fa: String, retryAfterSec: Long): HttpResponse =
        HttpResponse(
            status, "application/json; charset=utf-8",
            gson.toJson(
                mapOf("ok" to false, "error" to fa, "retryAfterSec" to retryAfterSec),
            ).toByteArray(),
        )

    /** Null = malformed JSON body. Blank bodies decode to `{}`. */
    private fun parseBody(bodyText: String): Map<String, Any?>? {
        if (bodyText.isBlank()) return emptyMap()
        return try {
            gson.fromJson<Map<String, Any?>>(
                bodyText,
                object : TypeToken<Map<String, Any?>>() {}.type,
            ) ?: emptyMap()
        } catch (e: Exception) {
            null
        }
    }

    private fun parseQuery(q: String): Map<String, String> {
        if (q.isBlank()) return emptyMap()
        return q.split("&").mapNotNull {
            val i = it.indexOf('=')
            if (i < 0) null else decode(it.substring(0, i)) to decode(it.substring(i + 1))
        }.toMap()
    }

    private fun decode(s: String): String = try {
        java.net.URLDecoder.decode(s, "UTF-8")
    } catch (e: Exception) {
        s
    }
}
