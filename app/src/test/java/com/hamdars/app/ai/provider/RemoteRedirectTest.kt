package com.hamdars.app.ai.provider

import com.hamdars.app.ai.settings.ApiKeyStore


import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Item 6 — 3xx handling.
 *
 * Policy under test: redirects are NOT followed (the Authorization header must
 * never be forwarded to another host), so a 3xx has to become its own
 * actionable error instead of a generic "network" failure.
 *
 * The mock is a hand-rolled `ServerSocket` answering a real HTTP/1.1 301 with a
 * `Location` header, because `com.sun.net.httpserver` is not on the Android
 * unit-test classpath. Per-path hit counters make a followed redirect
 * detectable: if the client ever followed it, `/final` would be hit.
 */
class RemoteRedirectTest {

    private lateinit var server: ServerSocket
    private var port: Int = 0
    private val hits = HashMap<String, AtomicInteger>()

    @Before
    fun start() {
        server = ServerSocket(0, 0, java.net.InetAddress.getByName("127.0.0.1"))
        port = server.localPort
        Thread({
            while (!server.isClosed) {
                try {
                    server.accept().use { handle(it) }
                } catch (e: Exception) {
                    if (server.isClosed) break
                }
            }
        }, "redirect-mock").apply { isDaemon = true }.start()
    }

    private fun handle(socket: Socket) {
        val input = socket.getInputStream()
        // Read headers off the RAW stream: a BufferedReader would over-read into
        // the request body, and the mock would then stall waiting for bytes it
        // already holds. The body itself is intentionally left unread — it is a
        // few hundred bytes and fits in the socket buffer, and the client only
        // needs the response.
        val head = StringBuilder()
        while (!head.endsWith("\r\n\r\n")) {
            val b = input.read()
            if (b < 0) return
            head.append(b.toChar())
        }
        val requestLine = head.toString().substringBefore("\r\n")
        // The provider appends /chat/completions, so route on the prefix.
        val path = requestLine.split(" ").getOrNull(1)?.substringBefore("?") ?: "/"
        val route = when {
            path.startsWith("/moved") -> "/moved"
            path.startsWith("/gone") -> "/gone"
            else -> "/final"
        }
        hits.getOrPut(route) { AtomicInteger() }.incrementAndGet()
        val out = socket.getOutputStream()
        when (route) {
            "/moved" -> {
                out.write(
                    ("HTTP/1.1 301 Moved Permanently\r\n" +
                        "Location: http://127.0.0.1:$port/final\r\n" +
                        "Content-Length: 0\r\n" +
                        "Connection: close\r\n\r\n").toByteArray(Charsets.UTF_8),
                )
            }
            "/gone" -> {
                out.write(
                    "HTTP/1.1 404 Not Found\r\nContent-Length: 0\r\nConnection: close\r\n\r\n"
                        .toByteArray(Charsets.UTF_8),
                )
            }
            else -> {
                val body = """{"choices":[{"message":{"content":"پاسخ"}}]}"""
                out.write(
                    ("HTTP/1.1 200 OK\r\nContent-Type: application/json\r\n" +
                        "Content-Length: ${body.toByteArray().size}\r\n" +
                        "Connection: close\r\n\r\n$body").toByteArray(Charsets.UTF_8),
                )
            }
        }
        out.flush()
    }

    @After
    fun stop() {
        runCatching { server.close() }
    }

    /** These tests are about status mapping and redirect policy, so: no proxy. */
    private val noProxy = object : com.hamdars.app.ai.proxy.ProxyStore {
        override fun get() = com.hamdars.app.ai.proxy.ProxySettings()
        override fun set(value: com.hamdars.app.ai.proxy.ProxySettings) = Unit
    }

    private fun provider(base: String) = RemoteAiProvider(
        configProvider = {
            RemoteEndpoint(baseUrl = base, model = "test-model", timeoutSeconds = 5)
        },
        keyStore = object : ApiKeyStore {
            override fun get(): String? = "test-key"
            override fun set(value: String?) = Unit
        },
        proxyStore = noProxy,
    )

    private fun request() = AiRequest(
        capability = AiCapability.NL_TASK_PARSE,
        systemPrompt = "s",
        userPrompt = "u",
    )

    // ---- the status table, without a socket ----

    @Test fun `every 3xx maps to Redirected, never to Network`() {
        for (code in listOf(300, 301, 302, 303, 307, 308, 399)) {
            val outcome = RemoteAiProvider.mapStatus(code)
            assertTrue("code $code should be a failure", outcome is AiOutcome.Failure)
            assertEquals("code $code", AiError.Redirected, (outcome as AiOutcome.Failure).error)
        }
    }

    @Test fun `surrounding statuses keep their own mapping`() {
        fun err(code: Int) = (RemoteAiProvider.mapStatus(code) as AiOutcome.Failure).error
        assertEquals(AiError.Auth, err(401))
        assertEquals(AiError.Auth, err(403))
        assertEquals(AiError.BadEndpoint, err(404))
        assertEquals(AiError.RateLimited, err(429))
        assertEquals(AiError.Server, err(500))
        assertEquals(AiError.Server, err(503))
        assertEquals(AiError.Network, err(400))
    }

    // ---- end-to-end against the loopback mock ----

    @Test fun `mock 301 fails with Redirected and is never followed`() = runTest {
        val outcome = provider("http://127.0.0.1:$port/moved").complete(request())
        assertTrue(outcome is AiOutcome.Failure)
        assertEquals(AiError.Redirected, (outcome as AiOutcome.Failure).error)
        assertEquals(1, hits["/moved"]?.get() ?: 0)
        // The redirect target must stay untouched — following it would forward
        // the Authorization header to a path the user never configured.
        assertEquals(0, hits["/final"]?.get() ?: 0)
    }

    @Test fun `404 still reports BadEndpoint end-to-end`() = runTest {
        val outcome = provider("http://127.0.0.1:$port/gone").complete(request())
        assertEquals(AiError.BadEndpoint, (outcome as AiOutcome.Failure).error)
    }

    @Test fun `an unmoved endpoint still succeeds end-to-end`() = runTest {
        val outcome = provider("http://127.0.0.1:$port/final").complete(request())
        assertTrue(outcome is AiOutcome.Success)
        assertEquals("پاسخ", (outcome as AiOutcome.Success).text)
    }
}
