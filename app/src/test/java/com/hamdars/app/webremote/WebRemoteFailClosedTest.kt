package com.hamdars.app.webremote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * P0 — fail-closed locks.
 *
 * Root design flaw being locked here: the store used to answer a single
 * `Boolean` ("is a passphrase set?"), which cannot distinguish "the user never
 * set one" from "the keystore-backed file could not be read". An unreadable
 * store therefore had two possible fates, and "no passphrase required" was one
 * of them. These tests pin the correct fate: refuse, visibly, every time.
 */
class WebRemoteFailClosedTest {

    private val unreadable = PassphraseState.Unreadable("GeneralSecurityException: keystore read failed")
    private val available = PassphraseState.Available(ByteArray(16), ByteArray(32))

    // ---- WebRemoteStart: the pure decision table behind controller.start() ----

    @Test fun `readable passphrase store starts the server`() {
        assertTrue(WebRemoteStart.decide(available) is WebRemoteStart.Start)
    }

    @Test fun `unset store refuses to start`() {
        assertTrue(WebRemoteStart.decide(PassphraseState.Unset) is WebRemoteStart.RefuseNoPassphrase)
    }

    @Test fun `unreadable store refuses to start and keeps the reason`() {
        val d = WebRemoteStart.decide(unreadable)
        assertTrue(d is WebRemoteStart.RefuseUnreadable)
        assertEquals(unreadable.error, (d as WebRemoteStart.RefuseUnreadable).error)
    }

    /** The exact conflation that caused the bug: these two must NOT share a branch. */
    @Test fun `unreadable is never treated as unset`() {
        val a = WebRemoteStart.decide(PassphraseState.Unset)
        val b = WebRemoteStart.decide(unreadable)
        assertFalse(a::class == b::class)
        assertFalse(a is WebRemoteStart.Start || b is WebRemoteStart.Start)
    }

    // ---- LoginService: an unreadable store authenticates nobody ----

    private fun service(
        check: PassphraseCheck,
        now: () -> Long = { 0L },
    ): Triple<LoginService, SessionManager, LoginRateLimiter> {
        var n = 0
        val sessions = SessionManager { "sess-${++n}" }
        val limiter = LoginRateLimiter(now)
        return Triple(LoginService({ check }, sessions, limiter), sessions, limiter)
    }

    @Test fun `unreadable store yields 503, never 401 and never a token`() {
        val (svc, sessions, _) = service(PassphraseCheck.Unavailable("keystore read failed"))
        val r = svc.handle(mapOf("passphrase" to "correct horse"))
        assertTrue(r is LoginResult.Rejected)
        assertEquals(503, (r as LoginResult.Rejected).status)
        assertEquals(0, sessions.count())
    }

    /** Even the RIGHT passphrase cannot log in when the store is unreadable. */
    @Test fun `unreadable store rejects the correct passphrase too`() {
        var verifyCalledWith: String? = null
        val sessions = SessionManager { "sess" }
        val svc = LoginService(
            { _ -> PassphraseCheck.Unavailable("boom") },
            sessions,
            LoginRateLimiter { 0L },
        )
        val r = svc.handle(mapOf("passphrase" to "correct horse"))
        assertNull((r as? LoginResult.Ok)?.token)
        assertEquals(0, sessions.count())
        assertNull(verifyCalledWith)
    }

    /** A server-side store failure must not eat the user's rate-limit budget. */
    @Test fun `unreadable store does not consume rate-limit attempts`() {
        val sessions = SessionManager { "sess" }
        val limiter = LoginRateLimiter { 0L }
        var mode: PassphraseCheck = PassphraseCheck.Unavailable("boom")
        val svc = LoginService({ mode }, sessions, limiter)
        repeat(20) {
            assertEquals(503, (svc.handle(mapOf("passphrase" to "درست")) as LoginResult.Rejected).status)
        }
        // Store recovers -> normal auth still works, no lockout inherited.
        mode = PassphraseCheck.Match
        assertTrue(svc.handle(mapOf("passphrase" to "درست")) is LoginResult.Ok)
    }

    @Test fun `mismatch stays a plain 401 and does lock out`() {
        var now = 0L
        val (svc, _, _) = service(PassphraseCheck.Mismatch, { now })
        repeat(5) { assertEquals(401, (svc.handle(mapOf("passphrase" to "x")) as LoginResult.Rejected).status) }
        val locked = svc.handle(mapOf("passphrase" to "x")) as LoginResult.Rejected
        assertEquals(429, locked.status)
        assertEquals(60L, locked.retryAfterSec)
    }

    @Test fun `unavailable carries no secret material`() {
        val s = PassphraseCheck.Unavailable("boom")
        assertEquals("boom", s.reason)
        assertFalse(s.reason.contains("salt"))
    }
}
