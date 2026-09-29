package com.hamdars.app.ai.model

import com.hamdars.app.ai.http.CappedHttp
import com.hamdars.app.ai.provider.AiError
import com.hamdars.app.ai.proxy.ProxySettings
import com.hamdars.app.ai.proxy.ProxyStore
import com.hamdars.app.ai.proxy.ProxyType
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.OutputStream
import java.net.ServerSocket
import java.util.concurrent.atomic.AtomicInteger
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * `/v1/models` fetching: the URL, the parsing, and a real round trip.
 *
 * The parsing is lenient because a gateway that answers 200 with an unexpected
 * shape is more likely than one that answers correctly, and the user needs a
 * message they can act on rather than a stack trace. Every leniency below is
 * therefore paired with an assertion about what the user is shown.
 */
class ModelFetcherTest {

    private val noProxy = object : ProxyStore {
        override fun get() = ProxySettings()
        override fun set(value: ProxySettings) = Unit
    }

    private fun fetcher(store: ProxyStore = noProxy) = ModelFetcher(CappedHttp(store), store)

    // ---- the URL -----------------------------------------------------------

    @Test fun `the models path is appended like the chat path`() {
        assertEquals(
            "https://api.openai.com/v1/models",
            fetcher().modelsUrl("https://api.openai.com/v1"),
        )
        // Trailing slash, and a base that already ends in /v1: both normalise.
        assertEquals(
            "http://localhost:20128/v1/models",
            fetcher().modelsUrl("http://localhost:20128/v1/"),
        )
        // Already a models URL: not doubled.
        assertEquals(
            "http://localhost:20128/v1/models",
            fetcher().modelsUrl("http://localhost:20128/v1/models"),
        )
    }

    @Test fun `a base with the chat path already on it is not doubled`() {
        // The brief's snippet did `baseUrl + "/models"`, which on a user who
        // pasted the full chat URL produced `/chat/completions/models`.
        val url = fetcher().modelsUrl("https://api.example.com/v1/chat/completions")
        assertTrue(url, url.endsWith("/models"))
        assertTrue(url, !url.contains("completions/models"))
    }

    // ---- guards before any network call ------------------------------------

    @Test fun `a bad endpoint is refused without a request`() = runTest {
        val r = fetcher().fetch("not-a-url", "key")
        assertTrue(r is ModelFetchResult.Failed)
        assertEquals(AiError.BadEndpoint, (r as ModelFetchResult.Failed).error)
    }

    @Test fun `an empty key is refused as Auth without a request`() = runTest {
        val r = fetcher().fetch("https://api.openai.com/v1", "")
        assertTrue(r is ModelFetchResult.Failed)
        assertEquals(AiError.Auth, (r as ModelFetchResult.Failed).error)
    }

    // ---- parsing -----------------------------------------------------------

    private fun ok(body: String) = fetcher().parse(body)

    @Test fun `the plain OpenAI shape parses`() {
        val r = ok("""{"object":"list","data":[{"id":"gpt-4o"},{"id":"gpt-4o-mini"}]}""")
        assertTrue(r is ModelFetchResult.Ok)
        val models = (r as ModelFetchResult.Ok).models
        assertEquals(listOf("gpt-4o", "gpt-4o-mini"), models.map { it.id })
        // Plain /v1/models has no name or description; nothing is invented.
        assertNull(models.first().name)
        assertNull(models.first().description)
    }

    @Test fun `extra fields from a gateway are picked up when present`() {
        val r = ok(
            """{"data":[{"id":"qwen2.5:14b","name":"Qwen 2.5","description":"در محل",
               "owned_by":"local"}]}""",
        )
        val m = (r as ModelFetchResult.Ok).models.single()
        assertEquals("qwen2.5:14b", m.id)
        assertEquals("Qwen 2.5", m.name)
        assertEquals("در محل", m.description)
        assertEquals("local", m.ownedBy)
        assertEquals("Qwen 2.5", m.display)
    }

    @Test fun `the list is sorted and de-duplicated`() {
        // Some gateways list the same model twice for different regions; a
        // picker with duplicates reads as a bug.
        val r = ok("""{"data":[{"id":"zeta"},{"id":"alpha"},{"id":"alpha"}]}""")
        assertEquals(listOf("alpha", "zeta"), (r as ModelFetchResult.Ok).models.map { it.id })
    }

    @Test fun `a model with only a name still lists`() {
        val r = ok("""{"data":[{"name":"legacy-model"}]}""")
        assertEquals("legacy-model", (r as ModelFetchResult.Ok).models.single().id)
    }

    @Test fun `blank ids and non-objects are skipped, not fatal`() {
        val r = ok("""{"data":[{"id":"  "},"not-an-object",{"id":"good"}]}""")
        assertEquals(listOf("good"), (r as ModelFetchResult.Ok).models.map { it.id })
    }

    @Test fun `the list is NOT capped here - every model reaches the picker`() {
        // This used to be `assertEquals(MAX_MODELS, size)` - it *required* the
        // truncation. That was the bug: capping an alphabetically sorted list
        // hides everything from `j` onward, which on the owner's gateway
        // swallowed every `-free` model and the model they actually wanted. The
        // cap now lives in ModelPickerSheet, where it limits rendered rows only.
        val many = (1..500).joinToString(",") { """{"id":"model-$it"}""" }
        val r = ok("""{"data":[$many]}""")
        assertEquals(500, (r as ModelFetchResult.Ok).models.size)
    }

    @Test fun `every unusable body is MalformedResponse, never an exception`() {
        for (body in listOf(
            "",
            "not json at all",
            "[]",
            "{}",
            """{"data":{}}""",
            """{"data":[]}""",
            """{"data":null}""",
            """{"object":"list"}""",
        )) {
            val r = ok(body)
            assertTrue("«${body.take(24)}» -> $r", r is ModelFetchResult.Failed)
            assertEquals(body, AiError.MalformedResponse, (r as ModelFetchResult.Failed).error)
        }
    }

    @Test fun `a long-id model survives parsing intact`() {
        // Real ids are long and colon-punctuated; trimming or mangling one would
        // make the user copy something that does not work.
        val id = "qwen2.5-coder:32b-instruct-q4_k_m"
        val r = ok("""{"data":[{"id":"$id"}]}""")
        assertEquals(id, (r as ModelFetchResult.Ok).models.single().id)
    }

    // ---- a real round trip -------------------------------------------------

    /** Minimal HTTP server: records the request, replies with a fixed body+status. */
    private class FakeServer(private val status: Int, private val body: String) {
        private val server = ServerSocket(0)
        val hits = AtomicInteger(0)
        val authHeaders = mutableListOf<String?>()
        val requestLines = mutableListOf<String>()
        val port: Int get() = server.localPort

        fun start() {
            Thread {
                while (true) {
                    val socket = try {
                        server.accept()
                    } catch (e: Exception) {
                        return@Thread
                    }
                    hits.incrementAndGet()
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
                            val out: OutputStream = socket.getOutputStream()
                            out.write(
                                ("HTTP/1.1 $status X\r\nContent-Type: application/json\r\n" +
                                    "Content-Length: ${body.toByteArray().size}\r\n" +
                                    "Connection: close\r\n\r\n$body").toByteArray(),
                            )
                            out.flush()
                        } catch (e: Exception) {
                            // Socket closed: the normal end of a unit test.
                        } finally {
                            runCatching { socket.close() }
                        }
                    }.start()
                }
            }.apply { isDaemon = true }.start()
        }

        fun stop() = runCatching { server.close() }
    }

    @Test fun `a real GET carries the bearer key and reaches the models path`() = runTest {
        val server = FakeServer(200, """{"data":[{"id":"a"},{"id":"b"}]}""").apply { start() }
        try {
            val r = fetcher().fetch("http://127.0.0.1:${server.port}/v1", "secret-key")
            assertTrue(r is ModelFetchResult.Ok)
            assertEquals(listOf("a", "b"), (r as ModelFetchResult.Ok).models.map { it.id })
            assertEquals(1, server.hits.get())
            assertEquals("Bearer secret-key", server.authHeaders.single())
            assertTrue(
                "request line was ${server.requestLines.single()}",
                server.requestLines.single().startsWith("GET "),
            )
            assertTrue(
                "path was ${server.requestLines.single()}",
                server.requestLines.single().contains("/v1/models"),
            )
        } finally {
            server.stop()
        }
    }

    @Test fun `status codes map through the same table as the chat path`() = runTest {
        val cases = mapOf(
            401 to AiError.Auth,
            403 to AiError.Auth,
            404 to AiError.BadEndpoint,
            429 to AiError.RateLimited,
            500 to AiError.Server,
        )
        for ((status, expected) in cases) {
            val server = FakeServer(status, "{}").apply { start() }
            try {
                val r = fetcher().fetch("http://127.0.0.1:${server.port}/v1", "k")
                assertTrue("$status -> $r", r is ModelFetchResult.Failed)
                assertEquals("$status", expected, (r as ModelFetchResult.Failed).error)
            } finally {
                server.stop()
            }
        }
    }

    @Test fun `a 3xx is refused, not followed, so the key cannot be forwarded`() = runTest {
        val server = FakeServer(302, "").apply { start() }
        try {
            val r = fetcher().fetch("http://127.0.0.1:${server.port}/v1", "secret-key")
            assertTrue(r is ModelFetchResult.Failed)
            assertEquals(AiError.Redirected, (r as ModelFetchResult.Failed).error)
            // The key was offered to the host the user typed and to no other.
            assertEquals(1, server.hits.get())
        } finally {
            server.stop()
        }
    }

    @Test fun `a dead endpoint is a Network failure, not a crash`() = runTest {
        val r = fetcher().fetch("http://127.0.0.1:9/v1", "k")
        assertTrue(r is ModelFetchResult.Failed)
        assertTrue((r as ModelFetchResult.Failed).error is AiError.Network)
    }

    @Test fun `a connect failure through a configured proxy reports Proxy`() = runTest {
        val store = object : ProxyStore {
            override fun get() = ProxySettings(ProxyType.HTTP, "127.0.0.1", 9)
            override fun set(value: ProxySettings) = Unit
        }
        val r = fetcher(store).fetch("http://example.invalid/v1", "k")
        assertTrue(r is ModelFetchResult.Failed)
        assertEquals(AiError.Proxy, (r as ModelFetchResult.Failed).error)
    }

    @Test fun `an oversized body is refused rather than allocated`() = runTest {
        // A gateway that streams without end must not be able to grow the heap.
        val huge = "x".repeat(CappedHttp.MAX_BODY_BYTES + 4096)
        val server = FakeServer(200, """{"data":[{"id":"a","description":"$huge"}]}""").apply { start() }
        try {
            val r = fetcher().fetch("http://127.0.0.1:${server.port}/v1", "k")
            assertTrue("expected the cap to bite: $r", r is ModelFetchResult.Failed)
            assertEquals(AiError.MalformedResponse, (r as ModelFetchResult.Failed).error)
        } finally {
            server.stop()
        }
    }
}
