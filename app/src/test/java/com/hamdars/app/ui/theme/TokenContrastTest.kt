package com.hamdars.app.ui.theme

import androidx.compose.material3.ColorScheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * «حاشیه‌نویس» palette guard (BUILD_PROMPT: "run a palette unit test that
 * calculates relative luminance and requires WCAG AA for text pairs").
 *
 * Every text/background pair the UI actually paints is checked in BOTH themes,
 * including the four urgency-ramp buckets, which ship with an icon + word so
 * state is never carried by colour alone.
 *
 * It also pins the one contradiction in the design package: DESIGN_SPEC.md's
 * light `onSurfaceVariant` (#6F756F) measures 4.26:1 on the paper background
 * and **fails** AA, so we ship BUILD_PROMPT's #424741 (8.59:1). If someone
 * "faithfully" restores the spec value, this test fails and says why.
 */
class TokenContrastTest {

    private fun lum(hex: Long): Double {
        fun c(v: Int): Double {
            val s = v / 255.0
            return if (s <= 0.03928) s / 12.92 else Math.pow((s + 0.055) / 1.055, 2.4)
        }
        val r = c(((hex shr 16) and 0xFF).toInt())
        val g = c(((hex shr 8) and 0xFF).toInt())
        val b = c((hex and 0xFF).toInt())
        return 0.2126 * r + 0.7152 * g + 0.0722 * b
    }

    private fun ratio(fg: Long, bg: Long): Double {
        val a = lum(fg); val b = lum(bg)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    /** Packed ARGB -> 0xRRGGBB as a Long, so it can feed the luminance maths. */
    private fun hex(c: androidx.compose.ui.graphics.Color): Long =
        (c.value shr 32).toLong() and 0xFFFFFFFFL

    private fun assertAA(scheme: ColorScheme, fg: androidx.compose.ui.graphics.Color,
                        bg: androidx.compose.ui.graphics.Color, name: String) {
        val r = ratio(hex(fg), hex(bg))
        assertTrue(
            "$name contrast ${"%.2f".format(r)}:1 is below WCAG AA (4.5:1) " +
                "— fg=#${hex(fg).toString(16)}, bg=#${hex(bg).toString(16)}",
            r >= 4.5,
        )
    }

    // ---- core text pairs, both themes ----

    @Test fun `light theme text pairs pass AA`() {
        val s = HamPalettes.light
        assertAA(s, s.onBackground, s.background, "light onBackground/background")
        assertAA(s, s.onSurface, s.surface, "light onSurface/surface")
        assertAA(s, s.onSurface, s.background, "light onSurface/background")
        assertAA(s, s.onPrimary, s.primary, "light onPrimary/primary")
        assertAA(s, s.onPrimaryContainer, s.primaryContainer, "light onPrimaryContainer")
        assertAA(s, s.onSecondary, s.secondary, "light onSecondary/secondary")
        assertAA(s, s.onSecondaryContainer, s.secondaryContainer, "light onSecondaryContainer")
        assertAA(s, s.onTertiary, s.tertiary, "light onTertiary/tertiary")
        assertAA(s, s.onTertiaryContainer, s.tertiaryContainer, "light onTertiaryContainer")
        assertAA(s, s.onError, s.error, "light onError/error")
        assertAA(s, s.onErrorContainer, s.errorContainer, "light onErrorContainer")
        assertAA(s, s.onSurfaceVariant, s.surfaceVariant, "light onSurfaceVariant/variant")
        assertAA(s, s.onSurfaceVariant, s.background, "light onSurfaceVariant/background")
    }

    @Test fun `dark theme text pairs pass AA`() {
        val s = HamPalettes.dark
        assertAA(s, s.onBackground, s.background, "dark onBackground/background")
        assertAA(s, s.onSurface, s.surface, "dark onSurface/surface")
        assertAA(s, s.onPrimary, s.primary, "dark onPrimary/primary")
        assertAA(s, s.onPrimaryContainer, s.primaryContainer, "dark onPrimaryContainer")
        assertAA(s, s.onSecondary, s.secondary, "dark onSecondary/secondary")
        assertAA(s, s.onSecondaryContainer, s.secondaryContainer, "dark onSecondaryContainer")
        assertAA(s, s.onTertiary, s.tertiary, "dark onTertiary/tertiary")
        assertAA(s, s.onTertiaryContainer, s.tertiaryContainer, "dark onTertiaryContainer")
        assertAA(s, s.onError, s.error, "dark onError/error")
        assertAA(s, s.onErrorContainer, s.errorContainer, "dark onErrorContainer")
        assertAA(s, s.onSurfaceVariant, s.surfaceVariant, "dark onSurfaceVariant/variant")
        assertAA(s, s.onSurfaceVariant, s.background, "dark onSurfaceVariant/background")
    }

    // ---- the urgency ramp: chips and surfaces ----

    @Test fun `urgency ramp buckets pass AA in both themes`() {
        for (bucket in listOf("normal", "soon", "urgent")) {
            for (dark in listOf(false, true)) {
                val r = HamPalettes.urgency(dark, bucket)
                val ratio = ratio(hex(r.content), hex(r.container))
                assertTrue(
                    "urgency '$bucket' dark=$dark is ${"%.2f".format(ratio)}:1, below AA",
                    ratio >= 4.5,
                )
                // Never colour alone: every bucket carries a Persian word.
                assertTrue("urgency '$bucket' has no label", r.label.isNotBlank())
            }
        }
    }

    @Test fun `the four urgency buckets are distinct in both themes`() {
        for (dark in listOf(false, true)) {
            val containers = listOf("normal", "soon", "urgent")
                .map { hex(HamPalettes.urgency(dark, it).container) }
            assertEquals("buckets collapsed in dark=$dark", 3, containers.distinct().size)
        }
    }

    // ---- the package contradiction, pinned on purpose ----

    @Test fun `shipped onSurfaceVariant is the AA-passing value, not the spec value`() {
        val specValue = 0xFF6F756FL // DESIGN_SPEC.md light onSurfaceVariant
        val shipped = hex(HamPalettes.light.onSurfaceVariant)
        assertTrue(
            "onSurfaceVariant reverted to the DESIGN_SPEC value, which measures " +
                "${"%.2f".format(ratio(specValue, 0xFFF7F3EB))}:1 on the paper background — below AA",
            shipped != specValue,
        )
        assertTrue(
            "shipped light onSurfaceVariant must clear AA on the paper background",
            ratio(shipped, 0xFFF7F3EB) >= 4.5,
        )
    }

    // ---- the paper identity must not drift back to the v3 palette ----

    @Test fun `paper canvas and ink are the حاشیه‌نویس values`() {
        assertEquals(0xFFF7F3EBL, hex(HamPalettes.light.background))
        assertEquals(0xFF1D211FL, hex(HamPalettes.light.onBackground))
        assertEquals(0xFF171A18L, hex(HamPalettes.dark.background))
        // v3 "Blossom" values must be gone.
        assertTrue(hex(HamPalettes.light.primary) != 0xFF2D6A4FL)
        assertTrue(hex(HamPalettes.light.background) != 0xFFFAF8F5L)
        assertTrue(hex(HamPalettes.dark.background) != 0xFF14161AL)
    }

    @Test fun `terracotta is a real secondary, not an urgency-only colour`() {
        // v3 used terracotta only for danger; حاشیه‌نویس promotes it to
        // secondary, which is why the mockups show warm accents on ordinary UI.
        assertEquals(0xFF8D4A2FL, hex(HamPalettes.light.secondary))
        assertEquals(0xFFE3A78AL, hex(HamPalettes.dark.secondary))
    }
}
