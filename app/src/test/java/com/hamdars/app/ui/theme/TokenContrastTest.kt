package com.hamdars.app.ui.theme

import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * D7: AA contrast guard for the v3 token pairs.
 * Hex values mirror Theme.kt / DESIGN_SPEC.md exactly — if the theme changes,
 * update both sides deliberately (this test fails loudly on drift).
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
        val a = lum(fg)
        val b = lum(bg)
        return (maxOf(a, b) + 0.05) / (minOf(a, b) + 0.05)
    }

    private fun aa(fg: Long, bg: Long, name: String) {
        assertTrue("$name ratio=${"%.2f".format(ratio(fg, bg))} < 4.5", ratio(fg, bg) >= 4.5)
    }

    @Test fun `light body-text pairs pass AA`() {
        aa(0xFF1C1B17, 0xFFFAF8F5, "light onBackground/bg")
        aa(0xFF23211C, 0xFFFFFFFF, "light onSurface/surface")
        aa(0xFF6B6557, 0xFFF1EDE6, "light onSurfaceVariant/surfaceVariant")
        aa(0xFF0B2E1F, 0xFFB7E4C7, "light onPrimaryContainer/primaryContainer")
        aa(0xFF3A2A1A, 0xFFF0E3D5, "light onSecondaryContainer/secondaryContainer")
        aa(0xFF4A1F19, 0xFFF5DDD8, "light onTertiaryContainer/tertiaryContainer")
        aa(0xFFFFFFFF, 0xFFA44A3F, "light onTertiary/tertiary")
        aa(0xFFFFFFFF, 0xFF2D6A4F, "light onPrimary/primary")
        aa(0xFFFFFFFF, 0xFFB3261E, "light onError/error")
        aa(0xFF5C100B, 0xFFF9DAD8, "light onErrorContainer/errorContainer")
    }

    @Test fun `dark body-text pairs pass AA`() {
        aa(0xFFE6E1E5, 0xFF14161A, "dark onBackground/bg")
        aa(0xFFE6E1E5, 0xFF1B1E23, "dark onSurface/surface")
        aa(0xFFB0A99E, 0xFF23262C, "dark onSurfaceVariant/surfaceVariant")
        aa(0xFFD7F0E0, 0xFF1F4735, "dark onPrimaryContainer/primaryContainer")
        aa(0xFFF0E3D5, 0xFF4A3524, "dark onSecondaryContainer/secondaryContainer")
        aa(0xFFF5DDD8, 0xFF5C2822, "dark onTertiaryContainer/tertiaryContainer")
        aa(0xFF2A0E0B, 0xFFE08A7E, "dark onTertiary/tertiary")
        aa(0xFF0B2B1D, 0xFF7FC79E, "dark onPrimary/primary")
        aa(0xFF1C1B17, 0xFFD4A373, "dark onSecondary/secondary")
        aa(0xFF4B130C, 0xFFF2B8B5, "dark onError/error")
        aa(0xFFFFDCD7, 0xFF8C2B24, "dark onErrorContainer/errorContainer")
    }

    @Test fun `light onSecondary is large-text-only`() {
        // #FFFFFF on #A47148 ≈ 4.0: below body AA, above the 3.0 large-text
        // bar. Theme.kt documents large/bold-only usage for solid secondary.
        val r = ratio(0xFFFFFFFF, 0xFFA47148)
        assertTrue("light onSecondary/secondary ratio=$r < 3.0", r >= 3.0)
    }
}
