package com.hamdars.app.ui.screens.more

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Item 5 — status-mapping unit test: `isIgnoringBatteryOptimizations` ->
 * row text, action label, and whether the guidance block is visible.
 */
class BatteryOptimizationTest {

    // ---- status mapping ----

    @Test fun `not exempt warns, offers the fix, shows guidance`() {
        val s = BatteryOptimization.status(exempt = false, isSamsung = false)
        assertFalse(s.exempt)
        assertTrue(s.title.contains("روشن"))
        assertEquals("خاموش کردن", s.actionLabel)
        assertTrue(s.showGuidance)
    }

    @Test fun `exempt confirms and drops the nagging guidance`() {
        val s = BatteryOptimization.status(exempt = true, isSamsung = false)
        assertTrue(s.exempt)
        assertTrue(s.title.contains("خاموش"))
        assertEquals("مدیریت", s.actionLabel)
        assertFalse(s.showGuidance)
    }

    /** A failed query is not an exemption: keep nagging, keep the deep link. */
    @Test fun `unknown state is treated as not exempt`() {
        val s = BatteryOptimization.status(exempt = null, isSamsung = false)
        assertFalse(s.exempt)
        assertTrue(s.showGuidance)
        assertEquals("خاموش کردن", s.actionLabel)
    }

    @Test fun `title never leaks raw API jargon`() {
        for (e in listOf(true, false, null)) {
            val title = BatteryOptimization.status(e, isSamsung = false).title
            for (bad in listOf("isIgnoring", "true", "false", "null", "PowerManager")) {
                assertFalse("title leaked '$bad'", title.contains(bad))
            }
        }
    }

    // ---- Samsung-specific guidance ----

    @Test fun `samsung guidance names the real path`() {
        val g = BatteryOptimization.guidance(isSamsung = true)
        assertTrue(g.contains("سامسونگ"))
        assertTrue(g.contains("تنظیمات"))
        assertTrue(g.contains("باتری"))
        assertTrue(g.contains("بدون محدودیت"))
    }

    @Test fun `generic guidance stays generic`() {
        val g = BatteryOptimization.guidance(isSamsung = false)
        assertFalse(g.contains("سامسونگ"))
    }

    @Test fun `guidance is Persian, not latin jargon`() {
        val g = BatteryOptimization.guidance(isSamsung = true)
        assertTrue(g.contains("یادآوری"))
        assertFalse(g.contains("Unrestricted"))
        assertFalse(g.contains("battery"))
    }

    // ---- manufacturer detection ----

    @Test fun `samsung is detected case-insensitively`() {
        assertTrue(BatteryOptimization.isSamsung("samsung"))
        assertTrue(BatteryOptimization.isSamsung("Samsung"))
        assertFalse(BatteryOptimization.isSamsung("Xiaomi"))
        assertFalse(BatteryOptimization.isSamsung(null))
    }

    // ---- deep-link target choice (Samsung's AOSP dialog is a silent no-op) ----

    @Test fun `samsung opens the battery list page, not the per-app dialog`() {
        assertEquals(
            BatteryOptimization.DeepLinkTarget.APP_LIST,
            BatteryOptimization.deepLinkTarget(isSamsung = true),
        )
    }

    @Test fun `other makers keep the direct per-app dialog`() {
        assertEquals(
            BatteryOptimization.DeepLinkTarget.APP_REQUEST,
            BatteryOptimization.deepLinkTarget(isSamsung = false),
        )
    }

    @Test fun `fallback chain always contains both screens exactly once`() {
        for (s in listOf(true, false)) {
            val chain = BatteryOptimization.deepLinkTargets(s)
            assertEquals(2, chain.size)
            assertEquals(chain.size, chain.distinct().size)
            assertTrue(chain.contains(BatteryOptimization.DeepLinkTarget.APP_REQUEST))
            assertTrue(chain.contains(BatteryOptimization.DeepLinkTarget.APP_LIST))
        }
    }

    @Test fun `samsung tries the list page first, others the dialog first`() {
        assertEquals(
            BatteryOptimization.DeepLinkTarget.APP_LIST,
            BatteryOptimization.deepLinkTargets(true).first(),
        )
        assertEquals(
            BatteryOptimization.DeepLinkTarget.APP_REQUEST,
            BatteryOptimization.deepLinkTargets(false).first(),
        )
    }
}
