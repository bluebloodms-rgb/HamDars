package com.hamdars.app.webremote

import com.google.gson.Gson
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RouterTest {

    private val gson = Gson()

    private fun router(
        passphrase: String = "test-pass",
        handler: WebHandler = WebHandler { method, segments, query, body ->
            mapOf("method" to method, "segments" to segments, "query" to query, "body" to body)
        },
    ): Router {
        val salt = PassphraseAuth.newSalt()
        val norm = PassphraseAuth.normalize(passphrase)
        val auth = WebAuthSession(
            saltHex = PassphraseAuth.toHex(salt),
            hashHex = PassphraseAuth.toHex(PassphraseAuth.hash(salt, norm)),
            nowMs = { 1_000_000L },
        )
        return Router(
            auth = auth,
            handler = handler,
            static = object : StaticFiles {
                override fun indexHtml(): ByteArray? = "<html>hi</html>".toByteArray()
                override fun font(name: String): ByteArray? =
                    if (name == "Vazirmatn-Regular.woff2") byteArrayOf(1, 2, 3) else null
            },
            gson = gson,
        )
    }

    /** Log in through the real endpoint and return the session Bearer. */
    private suspend fun token(r: Router, passphrase: String = "test-pass"): String {
        val resp = r.route("POST", "/api/login", emptyMap(), """{"passphrase":"$passphrase"}""")
        assertEquals(200, resp.status)
        @Suppress("UNCHECKED_CAST")
        val data = gson.fromJson(resp.bytes.toString(Charsets.UTF_8), Map::class.java)["data"] as Map<*, *>
        return data["token"] as String
    }

    private fun bearer(tok: String) = mapOf("authorization" to "Bearer $tok")

    private fun okOf(resp: HttpResponse): Map<*, *> {
        assertEquals(200, resp.status)
        @Suppress("UNCHECKED_CAST")
        return gson.fromJson(resp.bytes.toString(Charsets.UTF_8), Map::class.java) as Map<*, *>
    }

    @Test fun `static index is public`() = runTest {
        val r = router().route("GET", "/", emptyMap(), "")
        assertEquals(200, r.status)
        assertTrue(r.contentType.startsWith("text/html"))
    }

    @Test fun `font served, traversal rejected`() = runTest {
        val ok = router().route("GET", "/fonts/Vazirmatn-Regular.woff2", emptyMap(), "")
        assertEquals(200, ok.status)
        assertEquals("font/woff2", ok.contentType)
        assertEquals(400, router().route("GET", "/fonts/../secret", emptyMap(), "").status)
        assertEquals(404, router().route("GET", "/fonts/nope.woff2", emptyMap(), "").status)
    }

    @Test fun `api requires bearer token`() = runTest {
        val r = router()
        val noAuth = r.route("GET", "/api/status", emptyMap(), "")
        assertEquals(401, noAuth.status)
        assertEquals(false, gson.fromJson(noAuth.bytes.toString(Charsets.UTF_8), Map::class.java)["ok"])
        val wrong = r.route("GET", "/api/status", mapOf("authorization" to "Bearer nope"), "")
        assertEquals(401, wrong.status)
    }

    @Test fun `unknown session means 401`() = runTest {
        val r = router()
        val resp = r.route("GET", "/api/status", mapOf("authorization" to "Bearer deadbeef"), "")
        assertEquals(401, resp.status)
    }

    @Test fun `login issues a usable session token`() = runTest {
        val r = router()
        val tok = token(r)
        val resp = r.route("GET", "/api/status", bearer(tok), "")
        assertEquals(200, resp.status)
    }

    @Test fun `authed call reaches handler with parsed parts`() = runTest {
        val r = router()
        val tok = token(r)
        val resp = r.route(
            "PATCH", "/api/tasks/7/?done=true",
            bearer(tok),
            """{"done":true}""",
        )
        val body = okOf(resp)
        assertEquals(true, body["ok"])
        @Suppress("UNCHECKED_CAST")
        val data = body["data"] as Map<*, *>
        assertEquals("PATCH", data["method"])
        @Suppress("UNCHECKED_CAST")
        assertEquals(listOf("tasks", "7"), data["segments"])
        @Suppress("UNCHECKED_CAST")
        assertEquals(mapOf("done" to "true"), data["query"])
    }

    @Test fun `malformed json body is 400`() = runTest {
        val r = router()
        val resp = r.route("POST", "/api/tasks", bearer(token(r)), "{oops")
        assertEquals(400, resp.status)
    }

    @Test fun `unknown api path is 404`() = runTest {
        val r = router(
            handler = WebHandler { _, _, _, _ -> throw WebException(404, "چنین نشانی‌ای وجود ندارد") },
        )
        val resp = r.route("GET", "/api/nope", bearer(token(r)), "")
        assertEquals(404, resp.status)
    }

    @Test fun `handler crash is 500 envelope`() = runTest {
        val r = router(
            handler = WebHandler { _, _, _, _ -> throw IllegalStateException("boom") },
        )
        val resp = r.route("GET", "/api/status", bearer(token(r)), "")
        assertEquals(500, resp.status)
        assertEquals(false, gson.fromJson(resp.bytes.toString(Charsets.UTF_8), Map::class.java)["ok"])
    }

    @Test fun `unsupported method is 405`() = runTest {
        val r = router()
        val resp = r.route("PUT", "/api/status", bearer(token(r)), "")
        assertEquals(405, resp.status)
    }

    @Test fun `file download bypasses envelope`() = runTest {
        val r = router(
            handler = WebHandler { _, _, _, _ -> FileDownload("b.json", "{}".toByteArray()) },
        )
        val resp = r.route("GET", "/api/backup", bearer(token(r)), "")
        assertEquals(200, resp.status)
        assertEquals("b.json", resp.fileName)
        assertEquals("{}", resp.bytes.toString(Charsets.UTF_8))
    }
}
