package com.hamdars.app.webremote

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * SPEC B per-start auth state — MEMORY ONLY (sessions, strikes, lockout,
 * counters). A new instance per server start is a full trust reset.
 * Pure Kotlin (time via [nowMs]) so lockout + signal semantics are JVM-tested.
 *
 * Lockout strikes come ONLY from /api/login failures; bad Bearer tokens bump
 * the 401 counter but never strike (a stale browser tab must not lock the
 * owner out). During lockout every auth attempt gets Locked — even a correct
 * passphrase — and attempts neither extend the lockout nor reset it; expiry
 * or a post-expiry success resets the counter.
 */
class WebAuthSession(
    saltHex: String,
    hashHex: String,
    private val nowMs: () -> Long,
) {
    companion object {
        const val MAX_FAILS = 5
        const val LOCKOUT_MS = 60_000L
    }

    sealed interface LoginResult {
        data class Success(val token: String) : LoginResult
        data class Failed(val fails: Int) : LoginResult
        data class Locked(val retryAfterSec: Long) : LoginResult
    }

    private val salt = PassphraseAuth.fromHex(saltHex)
    private val hash = PassphraseAuth.fromHex(hashHex)
    private val sessions = mutableSetOf<String>()

    var fails: Int = 0
        private set
    var lockedUntilMs: Long = 0L
        private set
    /** In-memory cumulative 401s (bad/missing Bearer), reset per start. */
    var unauth401: Int = 0
        private set
    /** 429s served, reset per start. */
    var limited429: Int = 0
        private set
    /** Resets ONLY on successful auth (authed request or successful login). */
    var lastActivityMs: Long = nowMs()
        private set

    val activeSessions: Int get() = sessions.size

    fun retryAfterSec(now: Long = nowMs()): Long =
        ((lockedUntilMs - now + 999) / 1000).coerceAtLeast(1)

    fun isLocked(now: Long = nowMs()): Boolean = now < lockedUntilMs

    fun login(passphrase: String): LoginResult {
        val now = nowMs()
        if (now < lockedUntilMs) {
            limited429++
            return LoginResult.Locked((lockedUntilMs - now + 999) / 1000)
        }
        if (lockedUntilMs != 0L) {
            // Expiry resets the counter (a post-expiry success also resets below).
            fails = 0
            lockedUntilMs = 0
        }
        return if (PassphraseAuth.verify(hash, salt, passphrase)) {
            fails = 0
            lockedUntilMs = 0
            lastActivityMs = now
            val token = newSessionToken()
            sessions.add(token)
            LoginResult.Success(token)
        } else {
            fails++
            if (fails >= MAX_FAILS) {
                lockedUntilMs = now + LOCKOUT_MS
                limited429++
                LoginResult.Locked(LOCKOUT_MS / 1000)
            } else {
                LoginResult.Failed(fails)
            }
        }
    }

    /** Bearer gate for API routes (login endpoint excluded). */
    fun checkBearer(given: String?): Boolean {
        if (isLocked()) {
            limited429++
            return false
        }
        val ok = !given.isNullOrEmpty() && sessions.any {
            MessageDigest.isEqual(it.toByteArray(), given.toByteArray())
        }
        if (ok) lastActivityMs = nowMs() else unauth401++
        return ok
    }

    /** Successful authed request (non-auth signal kept separate for tests). */
    fun noteAuthedRequest() {
        lastActivityMs = nowMs()
    }

    private fun newSessionToken(): String {
        val bytes = ByteArray(24)
        SecureRandom().nextBytes(bytes)
        return PassphraseAuth.toHex(bytes)
    }
}
