package com.hamdars.app.ai.http

import com.hamdars.app.ai.provider.AiError
import com.hamdars.app.ai.provider.AiOutcome
import com.hamdars.app.ai.provider.RemoteAiProvider
import com.hamdars.app.ai.proxy.ProxyConfig
import com.hamdars.app.ai.proxy.ProxyStore
import java.io.ByteArrayOutputStream
import java.net.HttpURLConnection
import java.net.SocketTimeoutException
import java.net.URL

/**
 * The HTTP plumbing shared by the chat-completions POST and the models GET.
 *
 * Extracted rather than duplicated so both paths share the parts that are easy
 * to get wrong and hard to notice:
 *
 *  - the 1 MB response cap, so a hostile or broken endpoint cannot make the app
 *    allocate without bound;
 *  - `instanceFollowRedirects = false`, so an `Authorization` header can never be
 *    forwarded to a third host;
 *  - the proxy from [ProxyStore], including the "invalid settings mean connect
 *    directly" rule;
 *  - one status→error map, so a 401 says the same thing whichever call it came
 *    from.
 *
 * Redirects being off is why a moved endpoint is an *actionable* error
 * ([AiError.Redirected]) rather than something that silently works: the user has
 * to enter the final address.
 */
class CappedHttp(
    private val proxyStore: ProxyStore,
) {
    companion object {
        /** Matches the chat-completions cap; a model list is far smaller. */
        const val MAX_BODY_BYTES = RemoteAiProvider.MAX_BODY_BYTES
        const val CONNECT_TIMEOUT_MS = 15_000
    }

    /**
     * A GET with a bearer token. Returns the body, or an [AiOutcome.Failure]
     * already mapped to a Persian-ready error.
     */
    fun get(
        url: String,
        key: String,
        readTimeoutMs: Int,
        proxyOverride: com.hamdars.app.ai.proxy.ProxySettings? = null,
    ): AiOutcome {
        val conn = try {
            open(url, key, readTimeoutMs, proxyOverride = proxyOverride)
        } catch (e: Exception) {
            return failure(e, proxyOverride)
        }
        return try {
            val code = conn.responseCode
            if (code != HttpURLConnection.HTTP_OK) return RemoteAiProvider.mapStatus(code)
            val body = readCapped(conn)
                ?: return AiOutcome.Failure(AiError.MalformedResponse)
            AiOutcome.Success(body, 0)
        } catch (e: Exception) {
            failure(e, proxyOverride)
        } finally {
            runCatching { conn.disconnect() }
        }
    }

    /**
     * Opens a connection. [body] null means GET; non-null means POST with a
     * fixed-length streaming body.
     *
     * [proxyOverride] exists for exactly one caller: the settings screen's
     * «آزمون اتصال», which must test a proxy the user is *typing* and has not
     * saved yet. Null means "use the stored settings" (the default for every
     * other caller, so no existing behaviour changes). An *invalid* override
     * still resolves to a direct connection, matching the store-backed rule —
     * the same "a typo must not take the AI down" policy.
     */
    fun open(
        url: String,
        key: String,
        readTimeoutMs: Int,
        body: ByteArray? = null,
        proxyOverride: com.hamdars.app.ai.proxy.ProxySettings? = null,
    ): HttpURLConnection {
        val target = URL(url)
        val settings = proxyOverride ?: proxyStore.get()
        val proxy = ProxyConfig.toProxy(settings)
        val conn = if (proxy == null) {
            target.openConnection() as HttpURLConnection
        } else {
            target.openConnection(proxy) as HttpURLConnection
        }
        conn.requestMethod = if (body == null) "GET" else "POST"
        conn.connectTimeout = CONNECT_TIMEOUT_MS
        conn.readTimeout = readTimeoutMs
        conn.instanceFollowRedirects = false
        if (key.isNotBlank()) conn.setRequestProperty("Authorization", "Bearer $key")
        if (body != null) {
            conn.doOutput = true
            conn.setFixedLengthStreamingMode(body.size)
            conn.setRequestProperty("Content-Type", "application/json")
        }
        return conn
    }

    /** Reads at most [MAX_BODY_BYTES]; null when the body is missing or over the cap. */
    fun readCapped(conn: HttpURLConnection): String? {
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

    private fun failure(
        e: Exception,
        proxyOverride: com.hamdars.app.ai.proxy.ProxySettings? = null,
    ): AiOutcome = when (e) {
        is SocketTimeoutException -> AiOutcome.Failure(AiError.Timeout)
        // Split from [AiError.Network] for the same reason as in ConnectionProbe:
        // a bad certificate and a dead router are different problems, and one
        // message for both costs an hour of debugging the wrong one.
        is javax.net.ssl.SSLException -> AiOutcome.Failure(AiError.Tls)
        is java.net.UnknownHostException -> AiOutcome.Failure(AiError.BadEndpoint)
        is java.net.ConnectException ->
            if (ProxyConfig.toProxy(proxyOverride ?: proxyStore.get()) != null) {
                AiOutcome.Failure(AiError.Proxy)
            } else {
                AiOutcome.Failure(AiError.Network)
            }
        // Anything else is still "some other fault", but it is no longer silently
        // dressed as a network problem. `NetworkOnMainThreadException` reached this
        // line in production and became «خطای شبکه».
        else -> AiOutcome.Failure(AiError.Network)
    }
}
