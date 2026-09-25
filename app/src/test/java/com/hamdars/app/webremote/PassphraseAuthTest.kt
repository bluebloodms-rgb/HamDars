package com.hamdars.app.webremote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/** SPEC B1: code-point length, symmetric trim, control rejection, hash roundtrip. */
class PassphraseAuthTest {

    @Test fun `four Persian chars are valid`() {
        val n = PassphraseAuth.normalize("خانه")
        PassphraseAuth.validateLength(n)
        assertEquals("خانه", n)
    }

    @Test(expected = IllegalArgumentException::class)
    fun `three chars rejected`() {
        PassphraseAuth.validateLength(PassphraseAuth.normalize("نان"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `thirty-three rejected`() {
        PassphraseAuth.validateLength(PassphraseAuth.normalize("a".repeat(33)))
    }

    @Test fun `thirty-two accepted`() {
        PassphraseAuth.validateLength(PassphraseAuth.normalize("a".repeat(32)))
    }

    @Test fun `emoji counts as one code point`() {
        // 4 emoji = 4 code points but 8 UTF-16 units — must be valid.
        val four = "🔑".repeat(4)
        assertEquals(8, four.length)
        PassphraseAuth.validateLength(PassphraseAuth.normalize(four))
    }

    @Test fun `symmetric trim keeps inner spaces and ZWNJ`() {
        assertEquals("a b", PassphraseAuth.normalize("  a b  "))
        assertEquals("می‌خواهم درس", PassphraseAuth.normalize("می‌خواهم درس"))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `blank-only rejected`() {
        PassphraseAuth.normalize("   ")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `NUL rejected`() {
        PassphraseAuth.normalize("ab\u0000cd")
    }

    @Test(expected = IllegalArgumentException::class)
    fun `control chars rejected`() {
        PassphraseAuth.normalize("ab\u0007cd")
    }

    @Test fun `hash verify roundtrip with Persian passphrase`() {
        val norm = PassphraseAuth.normalize("خانه‌ی من ۱۲۳")
        PassphraseAuth.validateLength(norm)
        val salt = PassphraseAuth.newSalt()
        val hash = PassphraseAuth.hash(salt, norm)
        assertTrue(PassphraseAuth.verify(hash, salt, "خانه‌ی من ۱۲۳"))
        assertTrue(PassphraseAuth.verify(hash, salt, "  خانه‌ی من ۱۲۳  ")) // same normalize
        assertFalse(PassphraseAuth.verify(hash, salt, "خانه‌ی من ۱۲۴"))
        assertFalse(PassphraseAuth.verify(hash, salt, "   ")) // invalid = failed login
    }

    @Test fun `salts differ, hashes differ`() {
        val norm = PassphraseAuth.normalize("secret-phrase")
        val h1 = PassphraseAuth.hash(PassphraseAuth.newSalt(), norm)
        val h2 = PassphraseAuth.hash(PassphraseAuth.newSalt(), norm)
        assertFalse(h1.contentEquals(h2))
    }

    @Test fun `hex roundtrip`() {
        val salt = PassphraseAuth.newSalt()
        assertEquals(salt.toList(), PassphraseAuth.fromHex(PassphraseAuth.toHex(salt)).toList())
    }
}
