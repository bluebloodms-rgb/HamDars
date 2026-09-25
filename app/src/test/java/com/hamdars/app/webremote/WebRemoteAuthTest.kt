package com.hamdars.app.webremote

import com.google.gson.Gson
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebRemoteAuthTest {

    private val gson = Gson()

    // ---- PassphraseRules: length counts code points after normalization ----

    @Test fun `four-char Persian passphrase is valid`() {
        assertNull(PassphraseRules.validate(PassphraseRules.normalize("کتاب")))
    }

    @Test fun `three chars rejected, thirty-three rejected`() {
        assertTrue(PassphraseRules.validate("abc") != null)
        assertTrue(PassphraseRules.validate("a".repeat(33)) != null)
        assertNull(PassphraseRules.validate("a".repeat(32)))
    }

    @Test fun `emoji counts as one code point, never bytes`() {
        val s = "a\uD83D\uDE00bc" // a + 😀 + b + c
        assertEquals(5, s.length) // UTF-16 units (would miscount)
        assertEquals(4, PassphraseRules.codePoints(s))
        assertNull(PassphraseRules.validate(s))
    }

    @Test fun `blank and whitespace-only rejected`() {
        assertTrue(PassphraseRules.validate("") != null)
        assertTrue(PassphraseRules.validate("   ") != null)
        assertEquals("", PassphraseRules.normalize("   "))
    }

    @Test fun `normalize trims symmetrically, preserves inside`() {
        assertEquals("کتاب", PassphraseRules.normalize("  کتاب  "))
        assertEquals("a b", PassphraseRules.normalize("a b"))
        // ZWNJ inside is preserved literally (and is not a control char).
        assertEquals("می‌خواهم", PassphraseRules.normalize("  می‌خواهم  "))
        assertNull(PassphraseRules.validate(PassphraseRules.normalize("  می‌خواهم  ")))
    }

    @Test fun `NUL and controls rejected, ZWNJ allowed`() {
        assertTrue(PassphraseRules.validate("ab\u0000cd") != null)
        assertTrue(PassphraseRules.validate("ab\u0007cd") != null)
        assertNull(PassphraseRules.validate("a‌bcd"))
    }

    // ---- PassphraseHash: random salt, timing-safe verify ----

    @Test fun `hash round-trips, wrong passphrase and salt fail`() {
        val salt = PassphraseHash.newSalt()
        val hash = PassphraseHash.hash(salt, "کتاب")
        assertTrue(PassphraseHash.matches(salt, "کتاب", hash))
        assertFalse(PassphraseHash.matches(salt, "کتاب‌ها", hash))
        assertFalse(PassphraseHash.matches(PassphraseHash.newSalt(), "کتاب", hash))
    }

    // ---- LoginRateLimiter: 5 fails -> 60s, no extension, expiry/success reset ----

    @Test fun `five consecutive failures lock for sixty seconds`() {
        var now = 0L
        val limiter = LoginRateLimiter { now }
        repeat(4) {
            assertTrue(limiter.tryBegin())
            limiter.onFailure()
            assertTrue(limiter.tryBegin())
        }
        assertTrue(limiter.tryBegin())
        limiter.onFailure()
        assertFalse(limiter.tryBegin())
        assertEquals(60L, limiter.lockedRemainingSec())
    }

    @Test fun `attempts during lockout do not extend it`() {
        var now = 0L
        val limiter = LoginRateLimiter { now }
        repeat(5) { limiter.tryBegin(); limiter.onFailure() }
        assertFalse(limiter.tryBegin())
        now = 30_000L
        assertFalse(limiter.tryBegin()) // a probe mid-lockout…
        assertEquals(30L, limiter.lockedRemainingSec()) // …does not extend
        now = 60_000L
        assertTrue(limiter.tryBegin()) // expiry resets the counter…
        limiter.onFailure()
        assertTrue(limiter.tryBegin()) // …so a single fail does not relock
    }

    @Test fun `success resets the failure counter`() {
        var now = 0L
        val limiter = LoginRateLimiter { now }
        repeat(4) { limiter.tryBegin(); limiter.onFailure() }
        limiter.onSuccess()
        repeat(4) { assertTrue(limiter.tryBegin()); limiter.onFailure() }
        assertTrue(limiter.tryBegin())
    }

    // ---- Sessions: memory-only issue / verify / invalidate ----

    @Test fun `issued session verifies, unknown does not, invalidate kills all`() {
        var n = 0
        val sessions = SessionManager { "sess-${++n}" }
        val v = SessionValidator(sessions)
        val t1 = sessions.issue()
        val t2 = sessions.issue()
        assertTrue(v.verify("Bearer $t1"))
        assertTrue(v.verify("Bearer $t2"))
        assertFalse(v.verify("Bearer nope"))
        assertFalse(v.verify(null))
        sessions.invalidateAll() // models restart / stop / passphrase change
        assertFalse(v.verify("Bearer $t1"))
        assertFalse(v.verify("Bearer $t2"))
    }

    // ---- LoginService: success / failure / lockout ----

    private fun service(
        verify: (String) -> PassphraseCheck = {
            if (it == "correct horse") PassphraseCheck.Match else PassphraseCheck.Mismatch
        },
        now: () -> Long = { 0L },
    ): Triple<LoginService, SessionManager, LoginRateLimiter> {
        var n = 0
        val sessions = SessionManager { "sess-${++n}" }
        val limiter = LoginRateLimiter(now)
        return Triple(LoginService(verify, sessions, limiter), sessions, limiter)
    }

    @Test fun `successful login issues a verifiable session`() {
        val (svc, sessions, _) = service()
        val r = svc.handle(mapOf("passphrase" to "correct horse"))
        assertTrue(r is LoginResult.Ok)
        val token = (r as LoginResult.Ok).token
        assertTrue(SessionValidator(sessions).verify("Bearer $token"))
    }

    @Test fun `failed login is a plain 401`() {
        val (svc, _, _) = service()
        val r = svc.handle(mapOf("passphrase" to "wrong"))
        assertTrue(r is LoginResult.Rejected)
        assertEquals(401, (r as LoginResult.Rejected).status)
        assertNull(r.retryAfterSec)
    }

    @Test fun `non-string or missing passphrase is a 401, not a crash`() {
        val (svc, _, _) = service()
        assertEquals(401, (svc.handle(mapOf("passphrase" to 42)) as LoginResult.Rejected).status)
        assertEquals(401, (svc.handle(emptyMap()) as LoginResult.Rejected).status)
    }

    @Test fun `five failures lock the sixth out with retry-after`() {
        var now = 0L
        val (svc, _, _) = service(now = { now })
        repeat(5) { assertEquals(401, (svc.handle(mapOf("passphrase" to "x")) as LoginResult.Rejected).status) }
        val locked = svc.handle(mapOf("passphrase" to "correct horse")) as LoginResult.Rejected
        assertEquals(429, locked.status)
        assertEquals(60L, locked.retryAfterSec)
        now = 60_000L
        assertTrue(svc.handle(mapOf("passphrase" to "correct horse")) is LoginResult.Ok)
    }

    // ---- Router: public login route + session gate ----

    private fun loginRouter(
        verify: (String) -> PassphraseCheck = {
            if (it == "کتاب") PassphraseCheck.Match else PassphraseCheck.Mismatch
        },
        limiter: LoginRateLimiter = LoginRateLimiter { 0L },
        onSuccess: () -> Unit = {},
        onDenied: (Int) -> Unit = {},
    ): Pair<Router, SessionManager> {
        var n = 0
        val sessions = SessionManager { "sess-${++n}" }
        val router = Router(
            auth = SessionValidator(sessions),
            onAuthSuccess = onSuccess,
            onAuthDenied = onDenied,
            handler = WebHandler { _, _, _, _ -> mapOf("ok" to true) },
            static = object : StaticFiles {
                override fun indexHtml(): ByteArray? = "<html/>".toByteArray()
                override fun font(name: String): ByteArray? = null
            },
            login = LoginHandler { body -> LoginService(verify, sessions, limiter).handle(body) },
        )
        return router to sessions
    }

    @Test fun `login is public and returns a working session token`() = runTest {
        var success = 0
        val (router, sessions) = loginRouter(onSuccess = { success++ })
        val resp = router.route("POST", "/api/login", emptyMap(), """{"passphrase":"کتاب"}""")
        assertEquals(200, resp.status)
        @Suppress("UNCHECKED_CAST")
        val env = gson.fromJson(resp.bytes.toString(Charsets.UTF_8), Map::class.java) as Map<*, *>
        assertEquals(true, env["ok"])
        @Suppress("UNCHECKED_CAST")
        val token = ((env["data"] as Map<*, *>)["token"] as String)
        assertEquals(1, success) // successful login counts as activity
        val authed = router.route("GET", "/api/status", mapOf("authorization" to "Bearer $token"), "")
        assertEquals(200, authed.status)
        assertEquals(2, success)
        assertTrue(sessions.count() == 1)
    }

    @Test fun `login failure is 401 and fires denied, never success`() = runTest {
        var success = 0
        var denied: Int? = null
        val (router, _) = loginRouter(onSuccess = { success++ }, onDenied = { denied = it })
        val resp = router.route("POST", "/api/login", emptyMap(), """{"passphrase":"wrong"}""")
        assertEquals(401, resp.status)
        assertEquals(0, success)
        assertEquals(401, denied)
    }

    @Test fun `locked-out login is 429 with retry-after in the body`() = runTest {
        var now = 0L
        val limiter = LoginRateLimiter { now }
        var denied: Int? = null
        val (router, _) = loginRouter(limiter = limiter, onDenied = { denied = it })
        repeat(5) { router.route("POST", "/api/login", emptyMap(), """{"passphrase":"x"}""") }
        val resp = router.route("POST", "/api/login", emptyMap(), """{"passphrase":"کتاب"}""")
        assertEquals(429, resp.status)
        assertEquals(429, denied)
        @Suppress("UNCHECKED_CAST")
        val env = gson.fromJson(resp.bytes.toString(Charsets.UTF_8), Map::class.java) as Map<*, *>
        assertEquals(false, env["ok"])
        assertEquals(60.0, env["retryAfterSec"])
        now = 60_000L
        assertEquals(200, router.route("POST", "/api/login", emptyMap(), """{"passphrase":"کتاب"}""").status)
    }

    @Test fun `login rejects GET and malformed bodies`() = runTest {
        val (router, _) = loginRouter()
        assertEquals(405, router.route("GET", "/api/login", emptyMap(), "").status)
        assertEquals(400, router.route("POST", "/api/login", emptyMap(), "{oops").status)
    }
}
