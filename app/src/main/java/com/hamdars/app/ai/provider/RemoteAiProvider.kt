package com.hamdars.app.ai.provider

import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.annotations.SerializedName
import com.hamdars.app.ai.proxy.ProxyConfig
import com.hamdars.app.ai.proxy.ProxyStore
import com.hamdars.app.ai.settings.ApiKeyStore
import java.io.ByteArrayOutputStream
import java.net.SocketTimeoutException
import java.util.concurrent.atomic.AtomicReference
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.min
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext

/**
 * Remote provider (AI execution doc §5): OpenAI Chat-Completions compatible.
 * Platform HttpURLConnection + Gson, kept deliberately at ZERO new dependencies.
 * All blocking I/O runs on Dispatchers.IO; cancellation disconnects the socket
 * so a cancelled refine/test never lingers; redirects are disabled so the
 * Authorization header is never forwarded to a third host.
 */
@Singleton
class RemoteAiProvider @Inject constructor(
    private val configProvider: RemoteConfigProvider,
    private val keyStore: ApiKeyStore,
    private val proxyStore: ProxyStore,
) : AiProvider {

    override val mode: AiMode = AiMode.REMOTE

    override suspend fun isReady(): Boolean {
        val c = configProvider()
        return validateEndpoint(c.baseUrl) == null && c.model.isNotBlank() && keyStore.get() != null
    }

    override suspend fun complete(request: AiRequest): AiOutcome {
        val started = nowMs()
        val cfg = configProvider()
        if (validateEndpoint(cfg.baseUrl) != null || cfg.model.isBlank()) {
            return AiOutcome.Failure(AiError.Network)
        }
        val key = keyStore.get() ?: return AiOutcome.Failure(AiError.Auth)
        val body = GSON.toJson(
            ChatRequest(
                model = cfg.model,
                messages = listOf(
                    ChatMessage("system", request.systemPrompt),
                    ChatMessage("user", request.userPrompt),
                ),
                maxTokens = request.maxTokens,
                temperature = request.temperature,
            ),
        ).toByteArray(Charsets.UTF_8)
        val connRef = AtomicReference<java.net.HttpURLConnection?>()
        return try {
            withContext(Dispatchers.IO) {
                val conn = openConnection(cfg, key, body.size)
                connRef.set(conn)
                // Cancelling the caller's scope disconnects the socket, which
                // unblocks a stuck connect/write/read without waiting for timeouts.
                coroutineContext.job.invokeOnCompletion { conn.disconnect() }
                try {
                    conn.outputStream.use { it.write(body) }
                    when (val code = conn.responseCode) {
                        200 -> {
                            val text = readCapped(conn)
                                ?: return@withContext AiOutcome.Failure(AiError.MalformedResponse)
                            parseSuccess(text, started)
                        }
                        else -> mapStatus(code)
                    }
                } finally {
                    conn.disconnect()
                }
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: java.net.ConnectException) {
            // A connect failure through a proxy is far more often the proxy than
            // the endpoint, and the two need different advice — so they are
            // different errors rather than one "network" bucket.
            if (proxy() != null) {
                AiOutcome.Failure(AiError.Proxy)
            } else {
                AiOutcome.Failure(AiError.Network)
            }
        } catch (e: SocketTimeoutException) {
            AiOutcome.Failure(AiError.Timeout)
        } catch (e: Exception) {
            AiOutcome.Failure(AiError.Network)
        }
    }

    private fun parseSuccess(body: String, started: Long): AiOutcome {
        val text = try {
            if (body.isBlank()) return AiOutcome.Failure(AiError.MalformedResponse)
            val root = JsonParser.parseString(body).asJsonObject
            val content = root.getAsJsonArray("choices")?.firstOrNull()
                ?.asJsonObject?.getAsJsonObject("message")?.get("content")?.asString
            content?.takeIf { it.isNotBlank() }
        } catch (e: Exception) {
            null
        } ?: return AiOutcome.Failure(AiError.MalformedResponse)
        return AiOutcome.Success(text, nowMs() - started)
    }

    private fun openConnection(
        cfg: RemoteEndpoint,
        key: String,
        bodyBytes: Int,
    ): java.net.HttpURLConnection {
        val url = java.net.URL(normalizeUrl(cfg.baseUrl))
        val settings = proxyStore.get()
        val proxy = ProxyConfig.toProxy(settings)
        val conn = if (proxy == null) {
            url.openConnection() as java.net.HttpURLConnection
        } else {
            // Proxy type support comes from the JDK, not from a dependency:
            // java.net.Proxy covers HTTP and SOCKS5 on both branches of
            // openConnection. Redirects stay disabled below either way, so the
            // Authorization header can never be forwarded to a third host.
            url.openConnection(proxy) as java.net.HttpURLConnection
        }
        conn.requestMethod = "POST"
        conn.connectTimeout = 15_000
        conn.readTimeout = min(cfg.timeoutSeconds.coerceAtLeast(1), 300) * 1000
        conn.instanceFollowRedirects = false
        conn.doOutput = true
        conn.setFixedLengthStreamingMode(bodyBytes)
        conn.setRequestProperty("Authorization", "Bearer $key")
        conn.setRequestProperty("Content-Type", "application/json")
        return conn
    }

    /**
     * The configured proxy, or null to connect directly.
     *
     * Invalid settings resolve to null rather than throwing: a typo in the proxy
     * box must not stop the AI from working when no proxy is actually needed,
     * and the settings screen is where the problem is reported.
     */
    private fun proxy(): java.net.Proxy? = ProxyConfig.toProxy(proxyStore.get())

    /**
     * HTTP-proxy credentials are answered by [ProxyAuthenticator], installed once
     * for the process at startup. It is NOT installed per call: Android's
     * `java.net.Authenticator` has no `getDefault`, so there is nothing to
     * restore, and swapping global state around a blocking socket call would race
     * with any concurrent request anyway.
     */

    /** Reads at most MAX_BODY_BYTES; null when the body is missing or over the cap. */
    private fun readCapped(conn: java.net.HttpURLConnection): String? {
        val stream = try {
            conn.inputStream
        } catch (e: Exception) {
            return null
        } ?: return null
        return try {
            stream.use {
                val out = ByteArrayOutputStream()
                val buf = ByteArray(8192)
                var total = 0
                while (true) {
                    val n = it.read(buf)
                    if (n < 0) break
                    total += n
                    if (total > MAX_BODY_BYTES) return null
                    out.write(buf, 0, n)
                }
                out.toByteArray().toString(Charsets.UTF_8)
            }
        } catch (e: SocketTimeoutException) {
            throw e
        } catch (e: Exception) {
            null
        }
    }

    companion object {
        const val MAX_BODY_BYTES = 1024 * 1024


        private val GSON = Gson()

        /**
         * HTTP status → outcome, for every non-200 response. Pure so the whole
         * table is unit-testable without a socket.
         *
         * 3xx is its own case on purpose (item 6): redirects are never
         * followed, so a moved endpoint must not be reported as a generic
         * network error the user cannot act on.
         */
        fun mapStatus(code: Int): AiOutcome = when (code) {
            401, 403 -> AiOutcome.Failure(AiError.Auth)
            404 -> AiOutcome.Failure(AiError.BadEndpoint)
            429 -> AiOutcome.Failure(AiError.RateLimited)
            in 300..399 -> AiOutcome.Failure(AiError.Redirected)
            in 500..599 -> AiOutcome.Failure(AiError.Server)
            in 400..499 -> AiOutcome.Failure(AiError.Network)
            else -> AiOutcome.Failure(AiError.Network)
        }

        /** Accepts both base URL and full /chat/completions path (AI doc §5.1). */
        fun normalizeUrl(baseUrl: String): String {
            val t = baseUrl.trim().trimEnd('/')
            return if (t.endsWith("/chat/completions")) t else "$t/chat/completions"
        }

        /** Null when the endpoint is usable; otherwise the reason it is rejected. */
        fun validateEndpoint(raw: String): EndpointProblem? {
            val t = raw.trim()
            if (t.isEmpty()) return EndpointProblem.EMPTY
            val uri = try {
                java.net.URI(t)
            } catch (e: Exception) {
                return EndpointProblem.BAD_HOST
            }
            val scheme = uri.scheme?.lowercase()
            if (scheme != "http" && scheme != "https") return EndpointProblem.BAD_SCHEME
            if (uri.host.isNullOrEmpty()) return EndpointProblem.BAD_HOST
            if (uri.userInfo != null || uri.query != null || uri.fragment != null) {
                return EndpointProblem.EXTRA_PARTS
            }
            return null
        }

        /** True for http:// URLs, which send the key unencrypted (spec §5.4 warning). */
        fun isInsecureHttp(raw: String): Boolean =
            raw.trim().lowercase().startsWith("http://")
    }
}

/** Why a remote endpoint string was rejected (Persian text lives in the ViewModel). */
enum class EndpointProblem { EMPTY, BAD_SCHEME, BAD_HOST, EXTRA_PARTS }

/** Resolved endpoint config (read fresh per call so settings changes apply immediately). */
fun interface RemoteConfigProvider {
    suspend operator fun invoke(): RemoteEndpoint
}

data class RemoteEndpoint(
    val baseUrl: String,
    val model: String,
    val timeoutSeconds: Int,
)

// ---- Gson DTOs (AI doc §5.1) ----

@Suppress("unused")
data class ChatRequest(
    val model: String,
    val messages: List<ChatMessage>,
    @SerializedName("max_tokens") val maxTokens: Int? = null,
    val temperature: Double? = null,
)

@Suppress("unused")
data class ChatMessage(val role: String, val content: String)

/** Monotonic elapsed clock (JVM-compatible; satisfies the B1 no-wall-clock policy). */
private fun nowMs(): Long = System.nanoTime() / 1_000_000
