package com.hamdars.app.ai.model

import com.hamdars.app.ai.http.CappedHttp
import com.hamdars.app.ai.provider.AiError
import com.hamdars.app.ai.provider.AiOutcome
import com.hamdars.app.ai.provider.RemoteAiProvider
import com.hamdars.app.ai.proxy.ProxyStore
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * One model the endpoint offers.
 *
 * [id] is the only guaranteed field: plain OpenAI `/v1/models` returns just
 * `id`, `object` and `created`. Proxies and self-hosted gateways often add
 * `name`, `description` or a nested `owned_by`, so those are picked up when
 * present and left null otherwise. Nothing is invented — a missing field shows as
 * absent, not as a guess.
 */
data class ModelInfo(
    val id: String,
    val name: String? = null,
    val description: String? = null,
    val ownedBy: String? = null,
) {
    /** What to show: the friendly name when there is one, else the id. */
    val display: String get() = name?.takeIf { it.isNotBlank() } ?: id
}

/** Why a model list could not be fetched, mapped to the UI. */
sealed class ModelFetchResult {
    data class Ok(val models: List<ModelInfo>) : ModelFetchResult()
    data class Failed(val error: AiError) : ModelFetchResult()
}

/**
 * Fetches the available models from an OpenAI-compatible `GET {baseUrl}/models`.
 *
 * Zero new dependencies: `CappedHttp` on the same `HttpURLConnection` the chat
 * path already uses, and Gson, which the app already depends on. The brief
 * proposed OkHttp plus kotlinx-serialization; neither is in the Gradle cache, so
 * both would have broken the `--offline` build, and neither was needed.
 *
 * Redirects are disabled here too, so the API key cannot be forwarded to a host
 * the user did not type — the same reason `RemoteAiProvider` refuses a 3xx rather
 * than following it.
 */
@Singleton
class ModelFetcher @Inject constructor(
    private val http: CappedHttp,
    private val proxyStore: ProxyStore,
) {

    companion object {
        /** The brief's "< 5s" budget, with headroom for a slow gateway. */
        const val TIMEOUT_MS = 15_000

        /**
         * How many rows the picker renders before the user types a search.
         * A gateway that advertises 400 models is not a list anyone chooses from,
         * and rendering all of it would stall the sheet's first frame.
         *
         * This is a RENDER cap only — the fetcher returns every model, and search
         * covers the whole set, so a capped list never hides anything.
         */
        const val MAX_MODELS = 60
    }

    /**
     * `Dispatchers.IO` is **not optional** here.
     *
     * Found on the live gateway on 2026-09-29: the caller's only caller is
     * `AiSettingsViewModel.loadModels`, which runs in `viewModelScope` — the main
     * dispatcher. Without this hop the socket opened on the main thread, Android
     * threw `NetworkOnMainThreadException` instantly, `CappedHttp.failure` folded it
     * into `AiError.Network`, and the screen said «خطای شبکه» for a request that
     * never left the phone. «دریافت فهرست مدل‌ها» therefore could not have worked
     * on any real network, and the message sent the user to debug their Wi-Fi.
     *
     * A JVM unit test cannot reproduce this — `NetworkOnMainThreadException` is an
     * Android-runtime check — which is exactly why it survived a green suite. The
     * guard that does exist is the thread assertion in `ModelFetcherTest`.
     */
    suspend fun fetch(baseUrl: String, apiKey: String): ModelFetchResult =
        withContext(Dispatchers.IO) {
            if (RemoteAiProvider.validateEndpoint(baseUrl) != null) {
                return@withContext ModelFetchResult.Failed(AiError.BadEndpoint)
            }
            if (apiKey.isBlank()) return@withContext ModelFetchResult.Failed(AiError.Auth)

            when (val out = http.get(modelsUrl(baseUrl), apiKey, TIMEOUT_MS)) {
                is AiOutcome.Failure -> ModelFetchResult.Failed(out.error)
                is AiOutcome.Success -> parse(out.text)
            }
        }

    /**
     * `{baseUrl}/models`, from the endpoint the user actually configured.
     *
     * Deliberately does NOT reuse `RemoteAiProvider.normalizeUrl`, which appends
     * `chat/completions` when it is absent — reusing it produced
     * `/v1/chat/completions/models`, which is what the brief's own
     * `baseUrl + "/models"` would have done to anyone who pasted the full chat
     * URL. The two endpoints have different path rules, so this normalises on its
     * own: trim, drop a trailing slash, and drop a trailing `chat/completions`
     * the user may have pasted, then append `models`.
     */
    internal fun modelsUrl(baseUrl: String): String {
        var t = baseUrl.trim().trimEnd('/')
        if (t.endsWith("/chat/completions")) {
            t = t.removeSuffix("/chat/completions")
        }
        return if (t.endsWith("/models")) t else "$t/models"
    }

    /**
     * Lenient on purpose. A gateway that answers 200 with an unexpected shape is
     * more likely than one that answers correctly, and the user needs a usable
     * message rather than an exception. A `data` array of objects with an `id`
     * is the only hard requirement.
     */
    internal fun parse(body: String): ModelFetchResult {
        val root = runCatching { JsonParser.parseString(body).asJsonObject }.getOrNull()
            ?: return ModelFetchResult.Failed(AiError.MalformedResponse)
        val data = root.get("data")
        if (data == null || !data.isJsonArray) {
            return ModelFetchResult.Failed(AiError.MalformedResponse)
        }
        val models = data.asJsonArray.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val id = o.stringOrNull("id") ?: o.stringOrNull("name") ?: return@mapNotNull null
            if (id.isBlank()) return@mapNotNull null
            ModelInfo(
                id = id.trim(),
                name = o.stringOrNull("name"),
                description = o.stringOrNull("description"),
                ownedBy = o.stringOrNull("owned_by"),
            )
        }
        if (models.isEmpty()) return ModelFetchResult.Failed(AiError.MalformedResponse)
        // Sorted so the list is stable between fetches, and de-duplicated by id:
        // some gateways list the same model twice for different regions.
        //
        // NO cap here. The cap used to be applied at this point, and because the
        // list is sorted alphabetically it silently hid everything from `j` onward.
        // Against the owner's live gateway on 2026-09-29 that swallowed 23 of 83
        // models — including **every** `-free` model, so the cheapest options were
        // exactly the unreachable ones, and the model the owner wanted
        // (`gpt-5.5`) was not in the list at all. A user who cannot see a model
        // concludes it does not exist, and types it by hand instead.
        //
        // The cap still exists, but it now limits the sheet's *initial render*
        // (see ModelPickerSheet) where it does real work: 400 rows would stall
        // the first frame. Search is not capped, so nothing is unreachable.
        val unique = models.distinctBy { it.id }.sortedBy { it.display.lowercase() }
        return ModelFetchResult.Ok(unique)
    }

    private fun JsonObject.stringOrNull(key: String): String? {
        val el = get(key) ?: return null
        if (el.isJsonNull || !el.isJsonPrimitive) return null
        return runCatching { el.asString }.getOrNull()?.takeIf { it.isNotBlank() }
    }
}
