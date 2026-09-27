package com.hamdars.app.ai.provider

import com.google.gson.Gson
import com.hamdars.app.ai.http.CappedHttp
import com.hamdars.app.ai.proxy.ProxySettings
import com.hamdars.app.ai.settings.ApiKeyStore
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * The «آزمون اتصال» probe behind the settings screen — **the full real path**.
 *
 * The previous test-connection called `AiRouter.complete`, which dispatches on the
 * *saved* mode and reads the *saved* proxy. That made it useless for the one job
 * the settings screen needs: proving a connection the user is **currently typing
 * works, before they save it**. It also meant a test in LOCAL mode silently
 * reported on-device model state while the screen talked about a remote endpoint.
 *
 * So this probe is explicit about every input:
 *
 *  - the **draft** [ProxySettings] (unsaved, exactly as typed);
 *  - the **draft** base URL and model;
 *  - the **stored API key**, because a proxy that cannot authenticate is not
 *    proven by an unauthenticated request;
 *  - `max_tokens = 5` — a token-bounded request, so the probe costs a rounding
 *    error and cannot be mistaken for real usage.
 *
 * It returns an [AiError] rather than a Persian string so the **existing**
 * `errorFa` table stays the single place a user-visible AI error is worded. The
 * Persian text for a failure is therefore by construction the same string the
 * chat path would show, and adding an error here cannot drift from that table.
 *
 * `null` means the whole path worked: the proxy accepted the connection, the key
 * was accepted, and the endpoint returned a 200 with a parsable body.
 */
@Singleton
class ConnectionProbe @Inject constructor(
    private val proxyStore: com.hamdars.app.ai.proxy.ProxyStore,
    private val keyStore: ApiKeyStore,
) {
    private val http = CappedHttp(proxyStore)
    private val gson = Gson()

    suspend fun probe(
        baseUrl: String,
        model: String,
        draftProxy: ProxySettings?,
    ): AiError? = withContext(Dispatchers.IO) {
        // Reject before opening a socket, for the same reason the provider does:
        // a bad address should say so, not time out.
        val endpointProblem = RemoteAiProvider.validateEndpoint(baseUrl)
        if (endpointProblem != null) return@withContext AiError.BadEndpoint
        if (model.isBlank()) return@withContext AiError.NotConfigured
        val key = keyStore.get() ?: return@withContext AiError.Auth
        // A draft proxy that is itself invalid falls back to a direct connection
        // (CappedHttp's rule) — but then the probe would prove the *endpoint*
        // while the user believes it proved the *proxy*, so say so instead.
        //
        // `type == NONE` is NOT that case: picking «بدون پروکسی» is a deliberate
        // request for a direct connection, and testing it directly is the point.
        // Only a proxy the user *tried* to configure and got wrong is an error.
        if (draftProxy != null &&
            draftProxy.type != com.hamdars.app.ai.proxy.ProxyType.NONE &&
            com.hamdars.app.ai.proxy.ProxyConfig.toProxy(draftProxy) == null
        ) {
            return@withContext AiError.Proxy
        }

        val body = gson.toJson(
            ChatRequest(
                model = model.trim(),
                messages = listOf(ChatMessage("user", PROMPT)),
                maxTokens = MAX_TOKENS,
                temperature = 0.0,
            ),
        ).toByteArray(Charsets.UTF_8)

        var conn: HttpURLConnection? = null
        try {
            conn = http.open(
                url = RemoteAiProvider.normalizeUrl(baseUrl),
                key = key,
                readTimeoutMs = READ_TIMEOUT_MS,
                body = body,
                proxyOverride = draftProxy,
            )
            conn.outputStream.use { it.write(body) }
            when (val code = conn.responseCode) {
                200 -> {
                    val text = http.readCapped(conn)
                    if (text.isNullOrBlank()) AiError.MalformedResponse else null
                }
                else -> RemoteAiProvider.mapStatus(code).failureOrNull()
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: java.net.ConnectException) {
            if (com.hamdars.app.ai.proxy.ProxyConfig.toProxy(draftProxy ?: proxyStore.get()) != null) {
                AiError.Proxy
            } else {
                AiError.Network
            }
        } catch (e: SocketTimeoutException) {
            AiError.Timeout
        } catch (e: Exception) {
            AiError.Network
        } finally {
            runCatching { conn?.disconnect() }
        }
    }

    companion object {
        /**
         * Five tokens, per the owner's instruction. Small enough to be free and
         * bounded, large enough that a gateway which rejects `max_tokens` outright
         * is caught here rather than at the first real conversation.
         */
        const val MAX_TOKENS = 5
        const val READ_TIMEOUT_MS = 20_000
        const val PROMPT = "ok"
    }
}

/** The [AiError] inside a failure, or null if this outcome was a success. */
internal fun AiOutcome.failureOrNull(): AiError? = when (this) {
    is AiOutcome.Failure -> error
    is AiOutcome.Success -> null
}
