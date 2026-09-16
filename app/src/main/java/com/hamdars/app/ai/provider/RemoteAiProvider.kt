package com.hamdars.app.ai.provider

import com.google.gson.Gson
import com.google.gson.JsonParser
import com.google.gson.annotations.SerializedName
import com.hamdars.app.ai.settings.ApiKeyStore
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.min

/**
 * Remote provider (AI execution doc §5): OpenAI Chat-Completions compatible.
 * Implemented with platform HttpURLConnection + Gson — ZERO new dependencies,
 * because the environment has no network access to fetch okhttp/kotlinx-serialization.
 */
@Singleton
class RemoteAiProvider @Inject constructor(
    private val configProvider: RemoteConfigProvider,
    private val keyStore: ApiKeyStore,
) : AiProvider {

    override val mode: AiMode = AiMode.REMOTE

    override suspend fun isReady(): Boolean {
        val c = configProvider()
        return c.baseUrl.startsWith("http") && c.model.isNotBlank() && keyStore.get() != null
    }

    override suspend fun complete(request: AiRequest): AiOutcome {
        val started = SystemClockMonotonic.now()
        val cfg = configProvider()
        val key = keyStore.get() ?: return AiOutcome.Failure(AiError.Auth)
        val http = try {
            openConnection(cfg, request, key)
        } catch (e: Exception) {
            return AiOutcome.Failure(AiError.Network)
        }
        try {
            val code = http.responseCode
            val body = try {
                (http.inputStream ?: http.errorStream)?.bufferedReader()?.use { it.readText() } ?: ""
            } catch (e: Exception) {
                ""
            }
            return when (code) {
                200 -> parseSuccess(body, started)
                401, 403 -> AiOutcome.Failure(AiError.Auth)
                429 -> AiOutcome.Failure(AiError.RateLimited)
                in 500..599 -> AiOutcome.Failure(AiError.Server)
                else -> AiOutcome.Failure(AiError.Network)
            }
        } finally {
            http.disconnect()
        }
    }

    private fun parseSuccess(body: String, started: Long): AiOutcome {
        val text = try {
            val root = JsonParser.parseString(body).asJsonObject
            root.getAsJsonArray("choices")?.firstOrNull()
                ?.asJsonObject?.getAsJsonObject("message")?.get("content")?.asString
        } catch (e: Exception) {
            null
        } ?: return AiOutcome.Failure(AiError.MalformedResponse)
        return AiOutcome.Success(text, SystemClockMonotonic.now() - started)
    }

    private fun openConnection(cfg: RemoteEndpoint, request: AiRequest, key: String): java.net.HttpURLConnection {
        val url = normalizeUrl(cfg.baseUrl)
        val conn = (java.net.URL(url).openConnection() as java.net.HttpURLConnection)
        conn.requestMethod = "POST"
        conn.connectTimeout = 15_000
        conn.readTimeout = min(cfg.timeoutSeconds, 300) * 1000
        conn.doOutput = true
        conn.setRequestProperty("Authorization", "Bearer $key")
        conn.setRequestProperty("Content-Type", "application/json")
        conn.outputStream.use { out ->
            out.write(GSON.toJson(ChatRequest(model = cfg.model, messages = listOf(
                ChatMessage("system", request.systemPrompt),
                ChatMessage("user", request.userPrompt),
            ), maxTokens = request.maxTokens, temperature = request.temperature)).toByteArray())
        }
        return conn
    }

    companion object {
        /** Accepts both base URL and full /chat/completions path (AI doc §5.1). */
        fun normalizeUrl(baseUrl: String): String = when {
            baseUrl.trimEnd('/').endsWith("/chat/completions") -> baseUrl.trimEnd('/')
            else -> baseUrl.trimEnd('/') + "/chat/completions"
        }

        private val GSON = Gson()
    }
}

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

/** Monotonic clock for elapsed measurement (matches the B1 fix policy). */
private object SystemClockMonotonic {
    fun now(): Long = android.os.SystemClock.elapsedRealtime()
}
