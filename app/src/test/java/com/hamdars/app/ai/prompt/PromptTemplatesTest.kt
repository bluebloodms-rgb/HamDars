package com.hamdars.app.ai.prompt

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/** AI execution doc §13 — prompt construction (fake clock via parameters). */
class PromptTemplatesTest {

    @Test
    fun `system prompt contains today date`() {
        val p = PromptTemplates.nlTaskParse(LocalDate.of(2026, 9, 16))
        assertTrue(p.contains("2026-09-16"))
        assertTrue(p.contains("JSON"))
    }

    @Test
    fun `different today produces different prompt`() {
        val a = PromptTemplates.nlTaskParse(LocalDate.of(2026, 9, 16))
        val b = PromptTemplates.nlTaskParse(LocalDate.of(2026, 9, 17))
        assertFalse(a == b)
    }

    @Test
    fun `course names only when provided`() {
        val with = PromptTemplates.nlTaskParseUser("جمله", listOf("مدار", "ریاضی"))
        assertTrue(with.contains("مدار، ریاضی"))
        val without = PromptTemplates.nlTaskParseUser("جمله", emptyList())
        assertFalse(without.contains("نام درس‌های موجود"))
    }

    @Test
    fun `user prompt wraps the raw sentence`() {
        val p = PromptTemplates.nlTaskParseUser("فردا آزمون دارم", emptyList())
        assertTrue(p.contains("فردا آزمون دارم"))
    }
}
