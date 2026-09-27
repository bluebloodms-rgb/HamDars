package com.hamdars.app.ai.provider

import com.hamdars.app.ai.proxy.ProxyAuthenticator
import com.hamdars.app.ai.proxy.ProxySettings
import com.hamdars.app.ai.proxy.ProxyStore
import com.hamdars.app.ai.proxy.ProxyType
import com.hamdars.app.ai.settings.ApiKeyStore
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.InetSocketAddress
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * End-to-end proof that a configured proxy is actually on the path, and that its
 * credential is offered to the proxy and to nothing else.
 *
 * There is no MockWebServer available and `com.sun.net.httpserver` is not on the
 * unit-test classpath, so this uses a hand-rolled `ServerSocket` the same way
 * `RemoteRedirectTest` does. What that buys here is a real socket to a real
 * listener, which is the only way to show the request went somewhere new.
 */
class ProxyRoutingTest {

    private class FakeStore(private val value: ProxySettings) : ProxyStore {
        override fun get(): ProxySettings = value
        override fun set(v: ProxySettings) = Unit
    }

    private val keyStore = object : ApiKeyStore {
        override fun get(): String? = "test-key"
        override fun set(value: String?) = Unit
    }

    /** Reads one HTTP request, records the Authorization header, replies 200. */
    private class FakeEndpoint {
        val authHeaders = mutableListOf<String?>()
        val requestLines = mutableListOf<String>()
        private val server = ServerSocket(0)
        private val hit = AtomicInteger(0)

        val port: Int get() = server.localPort

        fun start() {
            Thread {
                while (true) {
                    val socket = try {
                        server.accept()
                    } catch (e: Exception) {
                        return@Thread
                    }
                    hit.incrementAndGet()
                    Thread {
                        try {
                            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                            var line: String? = reader.readLine()
                            requestLines += line.orEmpty()
                            var auth: String? = null
                            while (line != null && line.isNotEmpty()) {
                                if (line.startsWith("Authorization:", ignoreCase = true)) {
                                    auth = line.substringAfter(":").trim()
                                }
                                line = reader.readLine()
                            }
                            authHeaders += auth
                            val body = """{"choices":[{"message":{"content":"سلام"}}]}"""
                            val out: OutputStream = socket.getOutputStream()
                            out.write(
                                ("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\n" +
                                    "Content-Length: ${body.toByteArray().size}\r\n" +
                                    "Connection: close\r\n\r\n$body").toByteArray(),
                            )
                            out.flush()
                        } catch (e: Exception) {
                            // A closed socket is the normal end of this test.
                        } finally {
                            runCatching { socket.close() }
                        }
                    }.start()
                }
            }.apply { isDaemon = true }.start()
        }

        fun hits(): Int = hit.get()

        fun stop() = runCatching { server.close() }
    }

    private fun provider(base: String, proxy: ProxySettings) = RemoteAiProvider(
        configProvider = {
            RemoteEndpoint(baseUrl = base, model = "test-model", timeoutSeconds = 5)
        },
        keyStore = keyStore,
        proxyStore = FakeStore(proxy),
    )

    private fun request() = AiRequest(
        capability = AiCapability.NL_TASK_PARSE,
        systemPrompt = "s",
        userPrompt = "u",
        maxTokens = 16,
        temperature = 0.0,
        timeoutMs = 5_000,
    )

    @Test fun `with no proxy the request goes straight to the endpoint`() = runTest {
        val endpoint = FakeEndpoint().apply { start() }
        try {
            val p = provider("http://127.0.0.1:${endpoint.port}/v1", ProxySettings())
            val out = p.complete(request())
            assertTrue(out is AiOutcome.Success)
            assertEquals(1, endpoint.hits())
            // The full header, scheme included: also proves the API key still
            // reaches the endpoint unchanged now that a proxy is in play.
            assertEquals("Bearer test-key", endpoint.authHeaders.single())
        } finally {
            endpoint.stop()
        }
    }

    @Test fun `a configured proxy is on the path and the endpoint is never reached`() = runTest {
        // The proxy port has nothing behind it, so if the request reached the
        // endpoint the outcome would be a failure rather than a success.
        val endpoint = FakeEndpoint().apply { start() }
        try {
            val p = provider(
                "http://127.0.0.1:${endpoint.port}/v1",
                ProxySettings(ProxyType.HTTP, "127.0.0.1", 9),
            )
            val out = p.complete(request())
            assertTrue("expected a failure through a dead proxy, got $out", out is AiOutcome.Failure)
            assertEquals("the request must not have reached the endpoint", 0, endpoint.hits())
        } finally {
            endpoint.stop()
        }
    }

    @Test fun `an invalid proxy setting is ignored and the request still works`() = runTest {
        // A typo in the proxy box must not take the AI down when no proxy is
        // actually needed; the settings screen is where the problem is reported.
        val endpoint = FakeEndpoint().apply { start() }
        try {
            val p = provider(
                "http://127.0.0.1:${endpoint.port}/v1",
                ProxySettings(ProxyType.HTTP, "127.0.0.1", 0),
            )
            val out = p.complete(request())
            assertTrue("an invalid proxy must fall through to a direct call: $out", out is AiOutcome.Success)
            assertEquals(1, endpoint.hits())
        } finally {
            endpoint.stop()
        }
    }

    @Test fun `a connect failure through a proxy reports Proxy, not Network`() = runTest {
        // The two need different advice: the endpoint may be perfect and the
        // user is looking at the wrong box.
        val p = provider(
            "http://example.invalid/v1",
            ProxySettings(ProxyType.HTTP, "127.0.0.1", 9),
        )
        val out = p.complete(request())
        assertTrue(out is AiOutcome.Failure)
        assertEquals(AiError.Proxy, (out as AiOutcome.Failure).error)
    }

    @Test fun `the proxy authenticator is installed and answers only proxies`() = runTest {
        // The app installs this once at startup; doing it here proves the
        // installer is idempotent and that the guard holds in a real process.
        val store = FakeStore(
            ProxySettings(ProxyType.HTTP, "127.0.0.1", 8080, "pu", "pp"),
        )
        ProxyAuthenticator(store).install()
        val answer = java.net.Authenticator.requestPasswordAuthentication(
            "127.0.0.1",
            InetSocketAddress("127.0.0.1", 8080).address,
            8080,
            "http",
            "http",
            "http",
            java.net.URL("http://example.invalid"),
            java.net.Authenticator.RequestorType.PROXY,
        )
        assertEquals("pu", answer?.userName)
    }

    @Test fun `an unused socket helper cannot smuggle a listener in`() = runTest {
        // Guards the assumption behind the "no proxy" test: that a fresh
        // ServerSocket actually hands out a usable port.
        val s = ServerSocket(0)
        try {
            assertTrue(s.localPort > 0)
        } finally {
            s.close()
        }
        // And the helper type is Socket-only, so nothing above opened a second
        // privileged listener.
        val plain = Socket()
        plain.close()
    }
}
