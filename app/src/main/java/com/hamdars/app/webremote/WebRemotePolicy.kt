package com.hamdars.app.webremote

import java.security.MessageDigest
import java.util.concurrent.atomic.AtomicInteger

/**
 * Part A hardening seam: how the router decides a request is authenticated.
 * Part A validates the single per-start token; Part B swaps in
 * passphrase-issued sessions without touching [Router].
 */
interface AuthValidator {
    /** Raw `Authorization` header value (or null); true = authenticated. */
    fun verify(authorization: String?): Boolean
}

/** Part-A validator: one per-start token, timing-safe compare, never logged. */
class TokenValidator(private val tokenOf: () -> String?) : AuthValidator {
    override fun verify(authorization: String?): Boolean {
        val token = tokenOf() ?: return false
        val given = authorization?.removePrefix("Bearer ")?.trim().orEmpty()
        if (given.isEmpty()) return false
        return MessageDigest.isEqual(given.toByteArray(), token.toByteArray())
    }
}

/**
 * In-memory auth-failure counters (never persisted, never logged).
 * Reset on every server start. 401s (bad/missing Bearer) and 429s
 * (rate-limit rejections) are counted — and displayed — separately.
 */
class AuthCounters {
    val unauthorized = AtomicInteger(0)
    val rateLimited = AtomicInteger(0)

    fun failed401(): Int = unauthorized.get()
    fun failed429(): Int = rateLimited.get()

    fun reset() {
        unauthorized.set(0)
        rateLimited.set(0)
    }
}

/**
 * Idle auto-stop bookkeeping (Part A). Time source is injected so tests use a
 * fake; production passes `SystemClock.elapsedRealtime` (monotonic — the same
 * B1 exception as Pomodoro, deliberately NOT `AppClock`, which is freezable
 * via SET_FAKE_NOW in debug builds).
 */
class InactivityTracker(private val nowMs: () -> Long) {

    @Volatile private var lastActivityMs: Long = nowMs()

    /** Record successful authentication (valid Bearer, or successful login). */
    fun markActive() {
        lastActivityMs = nowMs()
    }

    /** ms until auto-stop; null when auto-stop is off. Never negative. */
    fun remainingMs(timeoutMs: Long, enabled: Boolean): Long? {
        if (!enabled) return null
        return (timeoutMs - (nowMs() - lastActivityMs)).coerceAtLeast(0L)
    }

    fun expired(timeoutMs: Long, enabled: Boolean): Boolean =
        enabled && (nowMs() - lastActivityMs) >= timeoutMs

    companion object {
        const val AUTO_STOP_MS: Long = 30L * 60 * 1000
    }
}
