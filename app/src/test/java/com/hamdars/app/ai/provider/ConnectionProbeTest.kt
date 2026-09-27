package com.hamdars.app.ai.provider

import com.hamdars.app.ai.proxy.ProxySettings
import com.hamdars.app.ai.proxy.ProxyStore
import com.hamdars.app.ai.proxy.ProxyType
import com.hamdars.app.ai.settings.ApiKeyStore
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * «آزمون اتصال» — proof that the probe tests the **draft** and takes the **full
 * real path**.
 *
 * The properties that matter, and why each is asserted rather than assumed:
 *
 *  1. the probe sends `max_tokens = 5` — the owner's number, and a test that
 *     quietly sent 512 would cost real money and hide the bound;
 *  2. it goes through the **unsaved** draft proxy. A probe wired to the saved
 *     store cannot answer "is what I just typed any good", which is the only
 *     question this screen is asked — proven by giving the *store* a dead proxy
 *     and the *draft* a working one, and asserting the call still succeeds;
 *  3. a dead draft proxy reports [AiError.Proxy], not a generic network error,
 *     because the two need different advice;
 *  4. failures carry an [AiError] so the Persian string comes from the existing
 *     `errorFa` table rather than a second copy of it.
 */
class ConnectionProbeTest {

    private class FakeStore(private val value: ProxySettings = ProxySettings()) : ProxyStore {
        override fun get(): ProxySettings = value
        override fun set(v: ProxySettings) = Unit
    }

    private val keyStore = object : ApiKeyStore {
        var value: String? = "test-key"
        override fun get(): String? = value
        override fun set(v: String?) { value = v }
    }

    /** A real listener that records the request line, the auth header and the body. */
    private class FakeEndpoint(private val status: String = "200 OK") {
        val bodies = mutableListOf<String>()
        val authHeaders = mutableListOf<String?>()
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
                        var auth: String? = null
                        try {
                            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                            var contentLength = 0
                            var line: String? = reader.readLine()
                            while (line != null && line.isNotEmpty()) {
                                if (line.startsWith("Authorization:", ignoreCase = true)) {
                                    auth = line.substringAfter(":").trim()
                                }
                                if (line.startsWith("Content-Length:", ignoreCase = true)) {
                                    contentLength = line.substringAfter(":").trim().toInt()
                                }
                                line = reader.readLine()
                            }
                            authHeaders += auth
                            val buf = CharArray(contentLength)
                            if (contentLength > 0) reader.read(buf, 0, contentLength)
                            bodies += String(buf)
                            val body = """{"choices":[{"message":{"content":"ok"}}]}"""
                            val out: OutputStream = socket.getOutputStream()
                            out.write(
                                ("HTTP/1.1 $status\r\nContent-Type: application/json\r\n" +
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

    /** A real HTTP proxy: answers the absolute-URI request line a proxy receives. */
    private class FakeProxy(private val requireAuth: Boolean = false) {
        val seen = mutableListOf<String>()
        private val server = ServerSocket(0)
        val port: Int get() = server.localPort

        fun start() {
            Thread {
                while (true) {
                    val socket = try {
                        server.accept()
                    } catch (e: Exception) {
                        return@Thread
                    }
                    Thread {
                        try {
                            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                            val first = reader.readLine().orEmpty()
                            seen += first
                            var line: String? = reader.readLine()
                            while (line != null && line.isNotEmpty()) line = reader.readLine()
                            val body = """{"choices":[{"message":{"content":"ok"}}]}"""
                            val out = socket.getOutputStream()
                            out.write(
                                ("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\n" +
                                    "Content-Length: ${body.toByteArray().size}\r\n" +
                                    "Connection: close\r\n\r\n$body").toByteArray(),
                            )
                            out.flush()
                        } catch (e: Exception) {
                            // expected
                        } finally {
                            runCatching { socket.close() }
                        }
                    }.start()
                }
            }.apply { isDaemon = true }.start()
        }

        fun stop() = runCatching { server.close() }
    }

    private fun probe(store: ProxyStore = FakeStore(), keys: ApiKeyStore = keyStore) =
        ConnectionProbe(store, keys)

    @Test fun `a good endpoint with no proxy succeeds and sends max_tokens 5`() = runTest {
        val endpoint = FakeEndpoint().apply { start() }
        try {
            val err = probe().probe(
                baseUrl = "http://127.0.0.1:${endpoint.port}/v1",
                model = "test-model",
                draftProxy = ProxySettings(),
            )
            assertNull("expected success, got $err", err)
            assertEquals(1, endpoint.hits())
            val body = endpoint.bodies.single()
            assertTrue("body must cap the response: $body", body.contains("\"max_tokens\":5"))
            // Auth is part of the real path: a proxy that cannot authenticate is
            // not proven by an unauthenticated request.
            assertEquals("Bearer test-key", endpoint.authHeaders.single())
        } finally {
            endpoint.stop()
        }
    }

    @Test fun `the DRAFT proxy is used, not the saved one`() = runTest {
        // The store holds a dead proxy and the draft a working one. A probe wired
        // to the store fails; wired to the draft it succeeds. This is the whole
        // reason the probe exists.
        val proxy = FakeProxy().apply { start() }
        val endpoint = FakeEndpoint().apply { start() }
        try {
            val err = probe(store = FakeStore(ProxySettings(ProxyType.HTTP, "127.0.0.1", 9)))
                .probe(
                    baseUrl = "http://127.0.0.1:${endpoint.port}/v1",
                    model = "test-model",
                    draftProxy = ProxySettings(ProxyType.HTTP, "127.0.0.1", proxy.port),
                )
            assertNull("expected the DRAFT proxy to be used, got $err", err)
            assertEquals("the draft proxy must be on the path", 1, proxy.seen.size)
            assertEquals(0, endpoint.hits())
        } finally {
            proxy.stop()
            endpoint.stop()
        }
    }

    @Test fun `a dead draft proxy reports Proxy, not Network`() = runTest {
        // The two need different advice: the endpoint may be perfect and the user
        // is looking at the wrong box.
        val err = probe().probe(
            baseUrl = "http://127.0.0.1:1/v1",
            model = "test-model",
            draftProxy = ProxySettings(ProxyType.HTTP, "127.0.0.1", 9),
        )
        assertNotNull(err)
        assertEquals(AiError.Proxy, err)
    }

    @Test fun `an INVALID draft proxy says Proxy instead of silently going direct`() = runTest {
        // CappedHttp resolves invalid settings to a direct connection, which is
        // right for the chat path — but here it would prove the ENDPOINT while the
        // user believes it proved the PROXY. So this case is refused up front.
        val endpoint = FakeEndpoint().apply { start() }
        try {
            val err = probe().probe(
                baseUrl = "http://127.0.0.1:${endpoint.port}/v1",
                model = "test-model",
                draftProxy = ProxySettings(ProxyType.HTTP, "127.0.0.1", 0),
            )
            assertEquals(AiError.Proxy, err)
            assertEquals("nothing may be sent when the draft is unusable", 0, endpoint.hits())
        } finally {
            endpoint.stop()
        }
    }

    @Test fun `a 401 carries Auth so the message is the existing Persian one`() = runTest {
        val endpoint = FakeEndpoint("401 Unauthorized").apply { start() }
        try {
            val err = probe().probe(
                baseUrl = "http://127.0.0.1:${endpoint.port}/v1",
                model = "test-model",
                draftProxy = ProxySettings(),
            )
            assertEquals(AiError.Auth, err)
        } finally {
            endpoint.stop()
        }
    }

    @Test fun `a 429 and a 5xx map to their own errors, not a generic one`() = runTest {
        val rateLimited = FakeEndpoint("429 Too Many Requests").apply { start() }
        try {
            assertEquals(
                AiError.RateLimited,
                probe().probe("http://127.0.0.1:${rateLimited.port}/v1", "m", ProxySettings()),
            )
        } finally {
            rateLimited.stop()
        }
        val serverError = FakeEndpoint("503 Service Unavailable").apply { start() }
        try {
            assertEquals(
                AiError.Server,
                probe().probe("http://127.0.0.1:${serverError.port}/v1", "m", ProxySettings()),
            )
        } finally {
            serverError.stop()
        }
    }

    @Test fun `a bad endpoint or a missing key fails before opening a socket`() = runTest {
        val endpoint = FakeEndpoint().apply { start() }
        try {
            assertEquals(
                AiError.BadEndpoint,
                probe().probe("not-a-url", "m", ProxySettings()),
            )
            assertEquals(
                AiError.NotConfigured,
                probe().probe("http://127.0.0.1:${endpoint.port}/v1", "  ", ProxySettings()),
            )
            assertEquals("nothing may be sent for a rejected probe", 0, endpoint.hits())

            keyStore.value = null
            assertEquals(
                AiError.Auth,
                probe().probe("http://127.0.0.1:${endpoint.port}/v1", "m", ProxySettings()),
            )
        } finally {
            keyStore.value = "test-key"
            endpoint.stop()
        }
    }

    @Test fun `a 200 with an empty body is MalformedResponse, not success`() = runTest {
        // A proxy that answers 200 and hands back nothing has not proven anything.
        val server = ServerSocket(0)
        Thread {
            while (true) {
                val socket = try {
                    server.accept()
                } catch (e: Exception) {
                    return@Thread
                }
                Thread {
                    try {
                        val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
                        var line: String? = reader.readLine()
                        while (line != null && line.isNotEmpty()) line = reader.readLine()
                        socket.getOutputStream().apply {
                            write(
                                "HTTP/1.1 200 OK\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                                    .toByteArray(),
                            )
                            flush()
                        }
                    } catch (e: Exception) {
                        // expected
                    } finally {
                        runCatching { socket.close() }
                    }
                }.start()
            }
        }.apply { isDaemon = true }.start()
        try {
            assertEquals(
                AiError.MalformedResponse,
                probe().probe("http://127.0.0.1:${server.localPort}/v1", "m", ProxySettings()),
            )
        } finally {
            runCatching { server.close() }
        }
    }

    @Test fun `every probe failure has a Persian string in the existing table`() {
        // The probe returns an AiError, never a string, precisely so `errorFa`
        // stays the only place these are worded. If a new AiError ever appears
        // without Persian text, this is where it shows up.
        val all = listOf(
            AiError.NotConfigured, AiError.ModelNotLoaded, AiError.Oom, AiError.Timeout,
            AiError.Network, AiError.Proxy, AiError.BadEndpoint, AiError.Redirected,
            AiError.Auth, AiError.RateLimited, AiError.Server, AiError.MalformedResponse,
            AiError.BlockedByPolicy, AiError.Cancelled,
        )
        // Latin is allowed only where it is an HTTP code the user can act on;
        // `خطای سرور (۵xx)` is Persian, and a naive "no Latin" check fails on the
        // x — which is why the allowlist exists rather than a blanket assertion.
        val allowed = Regex("[0-9xX/ ]{1,8}")
        for (e in all) {
            val fa = com.hamdars.app.ui.screens.ai.errorFa(e)
            assertTrue("no Persian text for $e", fa.any { it.code > 0x0600 })
            val stripped = fa.replace(allowed, "").replace("✅", "")
            assertTrue(
                "text for $e has untranslated English: $fa",
                stripped.none { it.code in 0x41..0x7A },
            )
        }
    }
}
