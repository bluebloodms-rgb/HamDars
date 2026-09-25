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

data class HttpResponse(
    val status: Int,
    val contentType: String,
    val bytes: ByteArray,
    val fileName: String? = null,
    val headers: Map<String, String> = emptyMap(),
)

class Router(
    private val auth: WebAuthSession,
    private val handler: WebHandler,
    private val static: StaticFiles,
    private val gson: Gson = Gson(),
) {
    companion object {
        const val REALM = "hamdars-webremote"
        private val FONT_NAME = Regex("[A-Za-z0-9][A-Za-z0-9._-]*")
        const val LOCK_FA = "تلاش‌های ناموفق زیاد بود؛ یک دقیقه صبر کن"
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

        // ---- Public login (lockout-gated inside the session; nothing else here).
        if (path == "/api/login") {
            if (method != "POST") return err(405, "این روش پشتیبانی نمی‌شود")
            val passphrase = try {
                val obj = if (bodyText.isBlank()) null
                else gson.fromJson(bodyText, Map::class.java) as? Map<*, *>
                obj?.get("passphrase") as? String ?: ""
            } catch (e: Exception) {
                ""
            }
            return when (val res = auth.login(passphrase)) {
                is WebAuthSession.LoginResult.Success -> ok(mapOf("token" to res.token))
                is WebAuthSession.LoginResult.Failed -> err(401, "گذرواژه درست نیست")
                is WebAuthSession.LoginResult.Locked ->
                    err(429, LOCK_FA, mapOf("Retry-After" to res.retryAfterSec.toString()))
            }
        }

        // ---- Session gate (SPEC B: Bearer 401s never strike the lockout).
        val given = headers["authorization"]?.removePrefix("Bearer ")?.trim().orEmpty()
        if (!auth.checkBearer(given)) {
            return if (auth.isLocked()) {
                err(429, LOCK_FA, mapOf("Retry-After" to auth.retryAfterSec().toString()))
            } else {
                err(401, "کلید دسترسی درست نیست")
            }
        }
        auth.noteAuthedRequest()

        if (method != "GET" && method != "POST" && method != "PATCH" && method != "DELETE") {
            return err(405, "این روش پشتیبانی نمی‌شود")
        }
        val body: Map<String, Any?> = if (bodyText.isBlank()) {
            emptyMap()
        } else {
            try {
                gson.fromJson<Map<String, Any?>>(
                    bodyText,
                    object : TypeToken<Map<String, Any?>>() {}.type,
                ) ?: emptyMap()
            } catch (e: Exception) {
                return err(400, "بدنه‌ی درخواست نامعتبر است")
            }
        }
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

    private fun err(status: Int, fa: String, headers: Map<String, String> = emptyMap()): HttpResponse =
        HttpResponse(
            status, "application/json; charset=utf-8",
            gson.toJson(mapOf("ok" to false, "error" to fa)).toByteArray(),
            headers = headers,
        )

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
