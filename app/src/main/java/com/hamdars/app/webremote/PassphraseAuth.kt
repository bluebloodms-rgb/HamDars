package com.hamdars.app.webremote

import java.security.MessageDigest
import java.security.SecureRandom

/**
 * SPEC B user passphrase (pure Kotlin — JVM-testable, no Android deps).
 * Length is counted in UNICODE CODE POINTS (an emoji is 1 code point but 2
 * UTF-16 units; never validate in bytes or String.length).
 * The single [normalize] below is used by BOTH set-passphrase and verify/login.
 */
object PassphraseAuth {
    const val MIN_CODE_POINTS = 4
    const val MAX_CODE_POINTS = 32
    const val SALT_BYTES = 16

    /**
     * Symmetric trim of leading/trailing whitespace only; internal characters
     * (mid-phrase spaces, ZWNJ U+200C) preserved literally. Rejects blank-only
     * input and control characters (incl. NUL).
     */
    fun normalize(raw: String): String {
        val t = raw.trim()
        require(t.isNotEmpty()) { "گذرواژه نمی‌تونه خالی باشه" }
        require(t.none { it.isISOControl() }) { "گذرواژه کاراکتر نامعتبر داره" }
        return t
    }

    /** Code-point length gate (call after [normalize]). */
    fun validateLength(normalized: String) {
        val n = normalized.codePointCount(0, normalized.length)
        require(n >= MIN_CODE_POINTS) { "گذرواژه باید دست‌کم ۴ نویسه باشه" }
        require(n <= MAX_CODE_POINTS) { "گذرواژه باید حداکثر ۳۲ نویسه باشه" }
    }

    fun newSalt(): ByteArray = ByteArray(SALT_BYTES).also { SecureRandom().nextBytes(it) }

    /** SHA-256(salt + UTF-8 normalized passphrase). */
    fun hash(salt: ByteArray, normalized: String): ByteArray {
        val md = MessageDigest.getInstance("SHA-256")
        md.update(salt)
        return md.digest(normalized.toByteArray(Charsets.UTF_8))
    }

    /**
     * Login-path verify: same [normalize], then timing-safe compare.
     * Normalization failure (blank/controls) is a failed login, not a crash.
     */
    fun verify(expectedHash: ByteArray, salt: ByteArray, candidate: String): Boolean {
        val normalized = try {
            normalize(candidate)
        } catch (e: IllegalArgumentException) {
            return false
        }
        return MessageDigest.isEqual(expectedHash, hash(salt, normalized))
    }

    fun toHex(bytes: ByteArray): String = buildString(bytes.size * 2) {
        for (b in bytes) append(String.format("%02x", b))
    }

    fun fromHex(hex: String): ByteArray {
        require(hex.length % 2 == 0 && hex.all { it in '0'..'9' || it in 'a'..'f' || it in 'A'..'F' }) {
            "مقدار ذخیره‌شده خراب است"
        }
        return ByteArray(hex.length / 2) { i ->
            hex.substring(i * 2, i * 2 + 2).toInt(16).toByte()
        }
    }
}
