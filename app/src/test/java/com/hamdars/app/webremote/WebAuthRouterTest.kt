package com.hamdars.app.webremote

import com.google.gson.Gson
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * SPEC B/C: login, 5-strike 60s lockout, 429 semantics, Bearer-401s never
 * striking, fail-closed store, and auto-stop signal classification.
 */
class WebAuthRouterTest {

    private val gson = Gson()
    private var now = 1_000_000L

    private fun session(passphrase: String = "test-pass"): WebAuthSession {
        val salt = PassphraseAuth.newSalt()
        val norm = PassphraseAuth.normalize(passphrase)
        return WebAuthSession(
            saltHex = PassphraseAuth.toHex(salt),
            hashHex = PassphraseAuth.toHex(PassphraseAuth.hash(salt, norm)),
            nowMs = { now },
        )
    }

    private fun router(auth: WebAuthSession): Router = Router(
        auth = auth,
        handler = WebHandler { _, _, _, _ -> mapOf("ok" to true) },
        static = object : StaticFiles {
            override fun indexHtml(): ByteArray? = "<html/>".toByteArray()
            override fun font(name: String): ByteArray? = null
        },
        gson = gson,
    )

    private suspend fun login(r: Router, passphrase: String): HttpResponse =
        r.route("POST", "/api/login", emptyMap(), """{"passphrase":"$passphrase"}""")

    private fun bearer(token: String) = mapOf("authorization" to "Bearer $token")

    private fun tokenOf(resp: HttpResponse): String {
        assertEquals(200, resp.status)
        @Suppress("UNCHECKED_CAST")
        val data = gson.fromJson(resp.bytes.toString(Charsets.UTF_8), Map::class.java)["data"] as Map<*, *>
        return data["token"] as String
    }

    @Test fun `login success issues token, fail is 401`() = runTest {
        val r = router(session())
        val ok = login(r, "test-pass")
        assertEquals(200, ok.status)
        val bad = login(r, "wrong-pass")
        assertEquals(401, bad.status)
        assertEquals("گذرواژه درست نیست", gson.fromJson(bad.bytes.toString(Charsets.UTF_8), Map::class.java)["error"])
    }

    @Test fun `five login fails lock out for 60s with Retry-After`() = runTest {
        val auth = session()
        val r = router(auth)
        repeat(4) { assertEquals(401, login(r, "nope").status) }
        val fifth = login(r, "nope")
        assertEquals(429, fifth.status)
        assertEquals("60", fifth.headers["Retry-After"])
        // Even the correct passphrase gets 429 during lockout…
        assertEquals(429, login(r, "test-pass").status)
        assertEquals(0, auth.activeSessions)
    }

    @Test fun `lockout attempts neither extend nor reset, expiry clears`() = runTest {
        val auth = session()
        val r = router(auth)
        repeat(5) { login(r, "nope") }
        assertTrue(auth.isLocked())
        val until = auth.lockedUntilMs
        now += 10_000
        login(r, "nope") // during lockout: no extension…
        assertEquals(until, auth.lockedUntilMs)
        now = until + 1 // …past expiry: success works and resets the counter
        val ok = login(r, "test-pass")
        assertEquals(200, ok.status)
        assertEquals(0, auth.fails)
        assertFalse(auth.isLocked())
    }

    @Test fun `success resets the strike counter`() = runTest {
        val auth = session()
        val r = router(auth)
        repeat(3) { login(r, "nope") }
        login(r, "test-pass")
        repeat(4) { assertEquals(401, login(r, "nope").status) } // needs 4 more, not 2
        assertFalse(auth.isLocked())
    }

    @Test fun `bad bearer 401s never strike the lockout`() = runTest {
        val auth = session()
        val r = router(auth)
        repeat(10) { r.route("GET", "/api/status", bearer("dead"), "") }
        assertEquals(10, auth.unauth401)
        assertEquals(0, auth.fails)
        assertFalse(auth.isLocked())
        assertEquals(200, login(r, "test-pass").status) // correct login still works
    }

    @Test fun `only successful auth resets the activity clock`() = runTest {
        val auth = session()
        val r = router(auth)
        val t0 = auth.lastActivityMs
        now += 5_000
        r.route("GET", "/", emptyMap(), "") // static: no signal
        r.route("GET", "/api/status", emptyMap(), "") // anon 401: no signal
        r.route("GET", "/api/status", bearer("dead"), "") // bad bearer: no signal
        login(r, "nope") // failed login: no signal
        assertEquals(t0, auth.lastActivityMs)
        val tok = tokenOf(login(r, "test-pass")) // successful login: signal
        assertEquals(now, auth.lastActivityMs)
        now += 5_000
        r.route("GET", "/api/status", bearer(tok), "") // authed request: signal
        assertEquals(now, auth.lastActivityMs)
    }

    @Test fun `counters are tracked separately`() = runTest {
        val auth = session()
        val r = router(auth)
        r.route("GET", "/api/status", emptyMap(), "")
        repeat(5) { login(r, "nope") } // 5th is the 429
        login(r, "test-pass") // 429 during lockout
        assertEquals(1, auth.unauth401)
        assertEquals(2, auth.limited429)
    }

    @Test fun `persian passphrase logs in`() = runTest {
        val r = router(session("خانه‌ی من ۱۲۳"))
        assertEquals(200, login(r, "خانه‌ی من ۱۲۳").status)
        assertEquals(401, login(r, "خانه‌ی من ۱۲۴").status)
    }
}
