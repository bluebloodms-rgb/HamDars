package com.hamdars.app.webremote

import com.google.gson.Gson
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class RouterTest {

    private val gson = Gson()

    private fun router(
        token: String? = "tok123",
        handler: WebHandler = WebHandler { method, segments, query, body ->
            mapOf("method" to method, "segments" to segments, "query" to query, "body" to body)
        },
        onAuthSuccess: () -> Unit = {},
        onAuthDenied: (Int) -> Unit = {},
    ) = Router(
        auth = TokenValidator { token },
        onAuthSuccess = onAuthSuccess,
        onAuthDenied = onAuthDenied,
        handler = handler,
        static = object : StaticFiles {
            override fun indexHtml(): ByteArray? = "<html>hi</html>".toByteArray()
            override fun font(name: String): ByteArray? =
                if (name == "Vazirmatn-Regular.woff2") byteArrayOf(1, 2, 3) else null
        },
        gson = gson,
    )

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

    @Test fun `server off means no token means 401`() = runTest {
        val r = router(token = null).route("GET", "/api/status", mapOf("authorization" to "Bearer tok123"), "")
        assertEquals(401, r.status)
    }

    @Test fun `authed call reaches handler with parsed parts`() = runTest {
        val r = router().route(
            "PATCH", "/api/tasks/7/?done=true",
            mapOf("authorization" to "Bearer tok123"),
            """{"done":true}""",
        )
        val body = okOf(r)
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
        val r = router().route("POST", "/api/tasks", mapOf("authorization" to "Bearer tok123"), "{oops")
        assertEquals(400, r.status)
    }

    @Test fun `unknown api path is 404`() = runTest {
        val r = router(
            handler = WebHandler { _, _, _, _ -> throw WebException(404, "چنین نشانی‌ای وجود ندارد") },
        ).route("GET", "/api/nope", mapOf("authorization" to "Bearer tok123"), "")
        assertEquals(404, r.status)
    }

    @Test fun `handler crash is 500 envelope`() = runTest {
        val r = router(
            handler = WebHandler { _, _, _, _ -> throw IllegalStateException("boom") },
        ).route("GET", "/api/status", mapOf("authorization" to "Bearer tok123"), "")
        assertEquals(500, r.status)
        assertEquals(false, gson.fromJson(r.bytes.toString(Charsets.UTF_8), Map::class.java)["ok"])
    }

    @Test fun `unsupported method is 405`() = runTest {
        val r = router().route("PUT", "/api/status", mapOf("authorization" to "Bearer tok123"), "")
        assertEquals(405, r.status)
    }

    @Test fun `file download bypasses envelope`() = runTest {
        val r = router(
            handler = WebHandler { _, _, _, _ -> FileDownload("b.json", "{}".toByteArray()) },
        ).route("GET", "/api/backup", mapOf("authorization" to "Bearer tok123"), "")
        assertEquals(200, r.status)
        assertEquals("b.json", r.fileName)
        assertEquals("{}", r.bytes.toString(Charsets.UTF_8))
    }

    @Test fun `authed call fires success callback only`() = runTest {
        var success = 0
        var denied: Int? = null
        val r = router(
            onAuthSuccess = { success++ },
            onAuthDenied = { denied = it },
        ).route("GET", "/api/status", mapOf("authorization" to "Bearer tok123"), "")
        assertEquals(200, r.status)
        assertEquals(1, success)
        assertEquals(null, denied)
    }

    @Test fun `denied call fires 401 callback only`() = runTest {
        var success = 0
        var denied: Int? = null
        val r = router(
            onAuthSuccess = { success++ },
            onAuthDenied = { denied = it },
        ).route("GET", "/api/status", mapOf("authorization" to "Bearer nope"), "")
        assertEquals(401, r.status)
        assertEquals(0, success)
        assertEquals(401, denied)
    }

    @Test fun `public static routes touch neither callback`() = runTest {
        var success = 0
        var denied: Int? = null
        val r = router(
            token = null,
            onAuthSuccess = { success++ },
            onAuthDenied = { denied = it },
        )
        assertEquals(200, r.route("GET", "/", emptyMap(), "").status)
        assertEquals(200, r.route("GET", "/fonts/Vazirmatn-Regular.woff2", emptyMap(), "").status)
        assertEquals(0, success)
        assertEquals(null, denied)
    }
}
