package com.hamdars.app.ai.provider.local

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Overnight P5: the native session budget covers input AND output tokens,
 * and this MediaPipe build SIGABRTs (uncatchable) on OUT_OF_RANGE. The
 * prompt fitter is the guardrail — pure and JVM-tested here.
 */
class TokenBudgetTest {

    @Test fun `short prompt passes through untouched`() {
        val out = LocalAiProvider.fitPrompt("sys", "user", 1024, 256)!!
        assertEquals("sys\n\nuser", out)
    }

    @Test fun `budget floors at the local minimum`() {
        // complete() uses maxOf(request.maxTokens, LOCAL_MIN_BUDGET).
        assertTrue(LocalAiProvider.LOCAL_MIN_BUDGET >= 1024)
        assertTrue(LocalAiProvider.OUTPUT_RESERVE_TOKENS >= 128)
    }

    @Test fun `long user part is truncated, system intact`() {
        val system = "S".repeat(100)
        val user = "U".repeat(10_000)
        val out = LocalAiProvider.fitPrompt(system, user, 1024, 256)!!
        assertTrue(out.startsWith("S".repeat(100)))
        assertTrue(out.length < system.length + user.length)
        // Still leaves the reserve free under the conservative estimate.
        val estTokens = out.length / LocalAiProvider.CHARS_PER_TOKEN
        assertTrue(estTokens <= 1024 - 256)
    }

    @Test fun `oversized system alone returns null (never call native)`() {
        val system = "S".repeat(10_000)
        assertNull(LocalAiProvider.fitPrompt(system, "hi", 1024, 256))
    }

    @Test fun `realistic persian quick-add prompt fits a 1024 budget`() {
        // The crash prompt: ~507 native tokens. The conservative estimator
        // must keep it (possibly trimmed) inside budget - reserve.
        val system = "تو یک دستیار فارسی هستی. " .repeat(60)
        val user = "فردا ساعت ۸ ریاضی"
        val out = LocalAiProvider.fitPrompt(system, user, 1024, 256)!!
        assertTrue(out.length / LocalAiProvider.CHARS_PER_TOKEN <= 1024 - 256)
    }
}
