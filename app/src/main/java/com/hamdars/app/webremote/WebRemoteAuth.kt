package com.hamdars.app.webremote

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * Part B: user-chosen passphrase auth (replaces the per-start hex token).
 *
 * Final decisions (binding):
 * - Length counts UNICODE CODE POINTS (`codePointCount`), 4..32 inclusive,
 *   measured AFTER [normalize]. Never bytes, never graphemes.
 * - [normalize] trims leading/trailing `Character.isWhitespace` symmetrically
 *   and is the ONE shared function for both set and verify paths.
 * - Storage is SHA-256(random per-install salt + UTF-8 normalized
 *   passphrase); comparison stays timing-safe (`MessageDigest.isEqual`).
 * - Sessions are memory-only; a restart inherently invalidates everything.
 */
object PassphraseRules {
    const val MIN_CODE_POINTS = 4
    const val MAX_CODE_POINTS = 32

    /** Single shared normalization for set-passphrase AND verify/login. */
    fun normalize(raw: String): String {
        var start = 0
        var end = raw.length
        while (start < end && raw[start].isWhitespace()) start++
        while (end > start && raw[end - 1].isWhitespace()) end--
        return raw.substring(start, end)
    }

    fun codePoints(s: String): Int = s.codePointCount(0, s.length)

    /**
     * Null = acceptable; otherwise a Persian inline error. Applied to the
     * NORMALIZED value. Allowed: Persian, Latin, digits, spaces, common
     * punctuation, ZWNJ. Rejected: empty/blank, NUL + control characters,
     * out-of-range code-point length.
     */
    fun validate(normalized: String): String? {
        if (normalized.isBlank()) return "گذرواژه نمی‌تواند خالی باشد"
        for (c in normalized) {
            if (c == '\u0000' || c.isISOControl()) return "گذرواژه نویسه نامعتبر دارد"
        }
        val n = codePoints(normalized)
        if (n < MIN_CODE_POINTS) return "گذرواژه باید دست‌کم ۴ نویسه باشد"
        if (n > MAX_CODE_POINTS) return "گذرواژه باید حداکثر ۳۲ نویسه باشد"
        return null
    }
}

/** SHA-256(salt + UTF-8 passphrase); salt is random per install (Part B). */
object PassphraseHash {
    fun hash(salt: ByteArray, normalized: String): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        md.update(normalized.toByteArray(Charsets.UTF_8))
        return md.digest()
    }

    fun newSalt(): ByteArray = ByteArray(16).also { SecureRandom().nextBytes(it) }

    fun matches(salt: ByteArray, normalized: String, expected: ByteArray): Boolean =
        MessageDigest.isEqual(hash(salt, normalized), expected)
}

/**
 * Global, memory-only login rate limiter (NOT per-IP: single-user app, the
 * only legitimate client is the owner). 5 consecutive failed logins → 60s
 * lockout; attempts during a lockout do NOT extend it; the counter resets on
 * lockout expiry or successful login. Server stop/start and passphrase change
 * reset it (controller calls [reset]).
 */
class LoginRateLimiter(private val nowMs: () -> Long) {

    private var consecutiveFails = 0
    private var lockedUntilMs = 0L

    /** True if this attempt may proceed; false = locked (caller emits 429). */
    fun tryBegin(): Boolean {
        val now = nowMs()
        if (now < lockedUntilMs) return false
        if (lockedUntilMs != 0L) {
            consecutiveFails = 0
            lockedUntilMs = 0L
        }
        return true
    }

    fun onSuccess() {
        consecutiveFails = 0
        lockedUntilMs = 0L
    }

    fun onFailure() {
        consecutiveFails++
        if (consecutiveFails >= MAX_FAILS) {
            lockedUntilMs = nowMs() + LOCKOUT_MS
        }
    }

    fun lockedRemainingSec(): Long {
        val left = lockedUntilMs - nowMs()
        return if (left > 0) (left + 999) / 1000 else 0L
    }

    fun reset() {
        consecutiveFails = 0
        lockedUntilMs = 0L
    }

    companion object {
        const val MAX_FAILS = 5
        const val LOCKOUT_MS = 60_000L
    }
}

/** Memory-only browser sessions. Cleared on start/stop/passphrase change. */
class SessionManager(private val newToken: () -> String) {
    private val sessions = mutableSetOf<String>()

    @Synchronized
    fun issue(): String {
        val t = newToken()
        sessions.add(t)
        return t
    }

    @Synchronized
    fun snapshot(): Set<String> = sessions.toSet()

    @Synchronized
    fun invalidateAll() {
        sessions.clear()
    }

    @Synchronized
    fun count(): Int = sessions.size
}

/** Bearer gate over the live session set (Part B validator). */
class SessionValidator(private val sessions: SessionManager) : AuthValidator {
    override fun verify(authorization: String?): Boolean {
        val given = authorization?.removePrefix("Bearer ")?.trim().orEmpty()
        if (given.isEmpty()) return false
        val bytes = given.toByteArray()
        return sessions.snapshot().any { MessageDigest.isEqual(bytes, it.toByteArray()) }
    }
}

/**
 * Passphrase-login flow (Part B), shared by the controller and unit tests.
 * [verify] is `WebRemoteStore::checkPassphrase` in production, a fake in
 * tests. Rule failures and wrong passphrases report the same 401 so login
 * cannot probe the rules. Only [LoginResult.Ok] counts as activity.
 *
 * P0 (fail-closed): an unreadable passphrase store is NOT a wrong passphrase
 * and NOT "no passphrase required" — it is a 503 with no session issued, and it
 * does not consume a rate-limit attempt (the caller did nothing wrong).
 */
class LoginService(
    private val verify: (String) -> PassphraseCheck,
    private val sessions: SessionManager,
    private val limiter: LoginRateLimiter,
) {
    fun handle(body: Map<String, Any?>): LoginResult {
        // Same shared normalize as the set-passphrase path (symmetric by
        // construction — trimming here cannot desync verification).
        val normalized = PassphraseRules.normalize((body["passphrase"] as? String).orEmpty())
        if (PassphraseRules.validate(normalized) == null) {
            when (verify(normalized)) {
                is PassphraseCheck.Match -> {
                    if (!limiter.tryBegin()) {
                        return LoginResult.Rejected(429, "چند لحظه دیگر تلاش کن", limiter.lockedRemainingSec())
                    }
                    limiter.onSuccess()
                    return LoginResult.Ok(sessions.issue())
                }
                is PassphraseCheck.Mismatch -> Unit // fall through to the locked/401 path below
                is PassphraseCheck.Unavailable ->
                    return LoginResult.Rejected(503, "گذرواژه خوانده نشد؛ دسترسی بسته است")
            }
        }
        if (!limiter.tryBegin()) {
            return LoginResult.Rejected(429, "چند لحظه دیگر تلاش کن", limiter.lockedRemainingSec())
        }
        limiter.onFailure()
        return LoginResult.Rejected(401, "گذرواژه درست نیست")
    }
}
