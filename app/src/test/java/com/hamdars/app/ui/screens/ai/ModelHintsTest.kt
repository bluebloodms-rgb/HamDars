package com.hamdars.app.ui.screens.ai

import com.hamdars.app.ai.model.ModelInfo
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The model list's two new rules — the «پیشنهاد همیار» badge and search — pinned
 * here because both are pure, and because both are places where a plausible
 * inline `if` grows a subtly different copy of the policy.
 */
class ModelHintsTest {

    private fun m(id: String, name: String? = null, description: String? = null) =
        ModelInfo(id = id, name = name, description = description)

    // ---- the recommended badge ----

    @Test fun `fast families are badged`() {
        // The mockup badges Gemini 2.5 Flash.
        for (id in listOf(
            "gemini-2.5-flash", "gemini-2.5-flash-latest", "GPT-4.1-mini",
            "claude-3-5-haiku", "gpt-4o-mini", "phi-3-mini-4k-instruct",
        )) {
            assertEquals("must be badged: $id", ModelHints.BADGE, ModelHints.recommendationFa(id))
        }
    }

    @Test fun `a big model is NOT badged`() {
        for (id in listOf(
            "gemini-2.5-pro", "gpt-4.1", "claude-3-5-sonnet", "llama-3.1-70b",
            "gemma-2-9b-it", "mistral-nemo", "qwen2.5-7b-instruct",
        )) {
            assertNull("must not be badged: $id", ModelHints.recommendationFa(id))
        }
    }

    @Test fun `the badge is case and separator insensitive`() {
        // Two gateways spell one model differently; the badge must not care.
        for (id in listOf("Gemini-2.5-Flash", "GEMINI_2_5_FLASH", "gemini 2.5 flash")) {
            assertEquals("missed: $id", ModelHints.BADGE, ModelHints.recommendationFa(id))
        }
    }

    @Test fun `a family name inside a LONGER word does not badge`() {
        // The regression this file exists for: `mini` occurs inside `g-mini`, so a
        // substring match badged gemini-2.5-PRO — labelling the expensive model
        // the recommended one. Whole-token matching is the fix, and this pins it.
        assertNull(
            "gemini-2.5-pro must NOT be badged (mini is inside gemini)",
            ModelHints.recommendationFa("gemini-2.5-pro"),
        )
        assertNull("gpt-4.1-nano-free is not a family", ModelHints.recommendationFa("x-flashy-1"))
    }

    @Test fun `a size difference does not change the badge`() {
        // No size-based rule: 8b and 18b must be treated identically, because any
        // rule reading the parameter count would badge a 70b model as cheap.
        assertEquals(
            ModelHints.recommendationFa("llama-3.1-8b"),
            ModelHints.recommendationFa("llama-3.1-18b"),
        )
        assertNull(ModelHints.recommendationFa("qwen-18b"))
    }

    @Test fun `an id with no separators is left unbadged rather than guessed at`() {
        // Wrong-way-round on purpose: a missing badge costs nothing, a wrong one
        // sends the user to the expensive model.
        assertNull(
            ModelHints.recommendationFa("gemini2.5flash"),
        )
    }

    @Test fun `an empty id is not badged`() {
        assertNull(ModelHints.recommendationFa(""))
        assertNull(ModelHints.recommendationFa("   "))
    }

    @Test fun `the badge wording matches the reference mockup verbatim`() {
        // GAP-1, design-package audit 2026-09-27: the shipped badge read
        // «پیشنهاد همیار» while `19-ai-settings.html` reads «پیشنهاد هم‌درس».
        // Pinned as a literal here rather than only through the constant, because a
        // test that asserts a constant against itself proves nothing — the whole
        // point is that the WORD is the reference's word, so the reference's word
        // has to appear in this file.
        assertEquals("پیشنهاد هم‌درس", ModelHints.BADGE)
    }

    // ---- search ----

    private val list = listOf(
        m("gemini-2.5-flash", "Gemini 2.5 Flash"),
        m("gemini-2.5-pro", "Gemini 2.5 Pro"),
        m("gpt-4.1-mini", "GPT-4.1 mini"),
        m("llama-3.1-70b", "مدل محلی"),
    )

    @Test fun `a blank query returns the list untouched`() {
        assertEquals(list, ModelSearch.filter(list, ""))
        assertEquals(list, ModelSearch.filter(list, "   "))
    }

    @Test fun `search matches the display name`() {
        assertEquals(
            listOf("Gemini 2.5 Flash", "Gemini 2.5 Pro"),
            ModelSearch.filter(list, "gemini").map { it.display },
        )
        assertEquals(
            listOf("مدل محلی"),
            ModelSearch.filter(list, "مدل محلی").map { it.display },
        )
    }

    @Test fun `search matches the id when the display name does not help`() {
        // The user is often copying an id off a gateway's docs page.
        assertEquals(
            listOf("llama-3.1-70b"),
            ModelSearch.filter(list, "70b").map { it.id },
        )
    }

    @Test fun `search is case and separator insensitive`() {
        assertEquals(2, ModelSearch.filter(list, "GEMINI-2.5").size)
        assertEquals(2, ModelSearch.filter(list, "gemini_2_5").size)
        assertEquals(1, ModelSearch.filter(list, "2.5 pro").size)
    }

    @Test fun `search preserves the incoming order so it reads as a filter`() {
        val hits = ModelSearch.filter(list, "gemini")
        assertEquals(listOf("gemini-2.5-flash", "gemini-2.5-pro"), hits.map { it.id })
    }

    @Test fun `a query that matches nothing yields an empty list, not the full one`() {
        // The bug this guards: a failed search falling back to "show everything",
        // which silently hides the fact that the term was wrong.
        assertTrue(ModelSearch.filter(list, "zzzz").isEmpty())
    }

    @Test fun `the empty state is worded differently for no-models vs no-match`() {
        // "the service returned nothing" and "nothing matched what you typed" are
        // different problems with different fixes, so they get different text.
        assertEquals("سرویس هیچ مدلی برنگرداند.", ModelSearch.noMatchFa(""))
        assertEquals("مدلی با این نام پیدا نشد.", ModelSearch.noMatchFa("zzz"))
        assertFalse(ModelSearch.noMatchFa("") == ModelSearch.noMatchFa("zzz"))
    }
}
