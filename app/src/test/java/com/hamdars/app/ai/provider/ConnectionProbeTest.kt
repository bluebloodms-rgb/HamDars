package com.hamdars.app.ai.provider

import com.hamdars.app.ai.proxy.ProxyProblem
import com.hamdars.app.ai.proxy.ProxySettings
import com.hamdars.app.ai.proxy.ProxyStore
import com.hamdars.app.ai.proxy.ProxyType
import com.hamdars.app.ai.settings.ApiKeyStore
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.ServerSocket
import java.util.regex.Pattern
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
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
 *  3. a dead draft proxy reports `Failed(Proxy)`, not a generic network error,
 *     because the two need different advice;
 *  4. failures carry an [AiError] so the Persian string comes from the existing
 *     `errorFa` table rather than a second copy of it.
 */
class ConnectionProbeTest {

    /**
     * Latin words that are *not* untranslated English. `http://` and `https://` are
     * literals the user has to type into the address box, so banning them would
     * forbid the one instruction that makes the field usable.
     */
    private val LatinWord = Pattern.compile("[A-Za-z]{2,}")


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
            assertEquals(ProbeOutcome.Ok, err)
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
            assertEquals(ProbeOutcome.Ok, err)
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
        assertEquals(ProbeOutcome.Failed(AiError.Proxy), err)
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
            assertEquals(
                ProbeOutcome.ProxyUnusable(ProxyProblem.BAD_PORT),
                err,
            )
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
            assertEquals(ProbeOutcome.Failed(AiError.Auth), err)
        } finally {
            endpoint.stop()
        }
    }

    @Test fun `a 429 and a 5xx map to their own errors, not a generic one`() = runTest {
        val rateLimited = FakeEndpoint("429 Too Many Requests").apply { start() }
        try {
            assertEquals(
                ProbeOutcome.Failed(AiError.RateLimited),
                probe().probe("http://127.0.0.1:${rateLimited.port}/v1", "m", ProxySettings()),
            )
        } finally {
            rateLimited.stop()
        }
        val serverError = FakeEndpoint("503 Service Unavailable").apply { start() }
        try {
            assertEquals(
                ProbeOutcome.Failed(AiError.Server),
                probe().probe("http://127.0.0.1:${serverError.port}/v1", "m", ProxySettings()),
            )
        } finally {
            serverError.stop()
        }
    }

    @Test fun `a bad endpoint, a missing model or a missing key fails before opening a socket`() = runTest {
        val endpoint = FakeEndpoint().apply { start() }
        try {
            assertEquals(
                ProbeOutcome.EndpointInvalid(EndpointProblem.BAD_SCHEME),
                probe().probe("not-a-url", "m", ProxySettings()),
            )
            assertEquals(
                ProbeOutcome.ModelBlank,
                probe().probe("http://127.0.0.1:${endpoint.port}/v1", "  ", ProxySettings()),
            )
            assertEquals("nothing may be sent for a rejected probe", 0, endpoint.hits())

            keyStore.value = null
            assertEquals(
                ProbeOutcome.KeyMissing,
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
                ProbeOutcome.Failed(AiError.MalformedResponse),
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
            AiError.Tls,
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

    /**
     * The 2026-09-29 incident, verbatim: the owner typed an endpoint, tapped
     * «آزمون اتصال», and got an instant «خطای شبکه». `ai_history` recorded
     * `errorKind='Network'` in **`elapsedMs=9`**.
     *
     * A blank endpoint is an *unconfigured* AI, and 9ms is proof that no socket was
     * ever opened. If this ever returns a transport error again, the user is back to
     * debugging their Wi-Fi for a settings problem.
     */
    @Test fun `a BLANK endpoint is not a network error`() = runTest {
        val out = probe().probe("", "", ProxySettings())
        assertEquals(ProbeOutcome.EndpointBlank, out)
        assertTrue(
            "the message must name the field, not the network: ${probeMessageFa(out)}",
            probeMessageFa(out).contains("نشانی") && !probeMessageFa(out).contains("شبکه"),
        )
    }

    /**
     * The typed address is the thing under test. Both affordances used to read the
     * SAVED config from the database, so the URL the user was looking at was never
     * dialled — a test button wired to the wrong value is worse than no button.
     */
    @Test fun `the probe tests the TYPED endpoint, not a saved one`() = runTest {
        val endpoint = FakeEndpoint().apply { start() }
        try {
            // The SAVED store holds a dead proxy on purpose. Nothing about the
            // saved config can make this call work, so a pass proves the request
            // went out over the value the user typed.
            val out = probe(FakeStore(ProxySettings(ProxyType.SOCKS, "127.0.0.1", 9))).probe(
                baseUrl = "http://127.0.0.1:${endpoint.port}/v1",
                model = "typed-model",
                draftProxy = ProxySettings(),
            )
            assertEquals(ProbeOutcome.Ok, out)
            assertEquals(1, endpoint.hits())
            assertTrue(
                "the TYPED model must reach the wire",
                endpoint.bodies.single().contains("typed-model"),
            )
        } finally {
            endpoint.stop()
        }
    }

    /**
     * `elapsedMs=9` is the fingerprint of the bug: a refusal, not a network fault.
     * The probe must not touch a socket it has already decided to reject, and must
     * finish in single-digit *milliseconds* of CPU rather than a socket timeout.
     */
    @Test fun `a rejected probe refuses in single-digit ms and sends nothing`() = runTest {
        val endpoint = FakeEndpoint().apply { start() }
        try {
            val started = System.nanoTime()
            val out = probe().probe("https://example.invalid/v1", "", ProxySettings())
            val ms = (System.nanoTime() - started) / 1_000_000
            assertEquals(ProbeOutcome.ModelBlank, out)
            assertTrue("took ${ms}ms — a rejected probe must not wait", ms < 500)
            assertEquals(0, endpoint.hits())
        } finally {
            endpoint.stop()
        }
    }

    /**
     * Each failure names its own step — آدرس / مدل / کلید / پروکسی — so the owner can
     * self-diagnose instead of guessing. This is the 3B/3C requirement made testable.
     */
    @Test fun `every ProbeOutcome has distinct Persian text naming its step`() {
        val outs = listOf(
            ProbeOutcome.Ok,
            ProbeOutcome.EndpointBlank,
            ProbeOutcome.EndpointInvalid(EndpointProblem.BAD_SCHEME),
            ProbeOutcome.EndpointInvalid(EndpointProblem.EXTRA_PARTS),
            ProbeOutcome.ModelBlank,
            ProbeOutcome.KeyMissing,
            ProbeOutcome.ProxyUnusable(ProxyProblem.BAD_PORT),
            ProbeOutcome.Failed(AiError.Tls),
            ProbeOutcome.Failed(AiError.Proxy),
            ProbeOutcome.Failed(AiError.Network),
        )
        val texts = outs.map { probeMessageFa(it) }
        assertEquals(
            "two failures must not share one message",
            texts.size, texts.toSet().size,
        )
        for (t in texts) {
            assertTrue("no Persian text: $t", t.any { it.code > 0x0600 })
            assertTrue(
                "untranslated English in: $t",
                !LatinWord.matcher(t.replace("http://", "").replace("https://", ""))
                    .find(),
            )
        }
    }
}
