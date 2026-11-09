package com.hamdars.app.ui.lazhvard.theme

import androidx.compose.material3.ColorScheme
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import org.junit.Assert.assertTrue
import org.junit.Test

/** WCAG contrast proofs for DESIGN_V5: ≥ 4.5 for text pairs, ≥ 3.0 for marks. */
class LazhvardContrastTest {

    private fun ratio(a: Color, b: Color): Double {
        val hi = maxOf(a.luminance(), b.luminance()).toDouble()
        val lo = minOf(a.luminance(), b.luminance()).toDouble()
        return (hi + 0.05) / (lo + 0.05)
    }

    private fun check(name: String, fg: Color, bg: Color, min: Double) {
        val r = ratio(fg, bg)
        assertTrue("$name = ${"%.2f".format(r)} (< $min)", r >= min)
    }

    private fun textPairs(s: ColorScheme, tag: String) {
        for ((bgName, bg) in listOf("background" to s.background, "surface" to s.surface, "surfaceVariant" to s.surfaceVariant)) {
            check("$tag onSurface/$bgName", s.onSurface, bg, 4.5)
            check("$tag onSurfaceVariant/$bgName", s.onSurfaceVariant, bg, 4.5)
        }
        check("$tag primary/background", s.primary, s.background, 4.5)
        check("$tag primary/surface", s.primary, s.surface, 4.5)
        check("$tag secondary/background", s.secondary, s.background, 4.5)
        check("$tag tertiary/background", s.tertiary, s.background, 4.5)
        check("$tag error/background", s.error, s.background, 4.5)
        check("$tag onPrimary/primary", s.onPrimary, s.primary, 4.5)
        check("$tag onPrimaryContainer/primaryContainer", s.onPrimaryContainer, s.primaryContainer, 4.5)
        check("$tag onSecondary/secondary", s.onSecondary, s.secondary, 4.5)
        check("$tag onSecondaryContainer/secondaryContainer", s.onSecondaryContainer, s.secondaryContainer, 4.5)
        check("$tag onTertiary/tertiary", s.onTertiary, s.tertiary, 4.5)
        check("$tag onTertiaryContainer/tertiaryContainer", s.onTertiaryContainer, s.tertiaryContainer, 4.5)
        check("$tag onError/error", s.onError, s.error, 4.5)
        check("$tag onErrorContainer/errorContainer", s.onErrorContainer, s.errorContainer, 4.5)
        check("$tag outline/background", s.outline, s.background, 3.0)
    }

    @Test fun lightTextPairsPass() = textPairs(LazhvardLight, "light")

    @Test fun darkTextPairsPass() = textPairs(LazhvardDark, "dark")

    @Test fun lightMarksPass() {
        check("light now", LzExtrasLight.now, LazhvardLight.background, 3.0)
        check("light done", LzExtrasLight.done, LazhvardLight.background, 3.0)
        check("light late", LzExtrasLight.late, LazhvardLight.background, 3.0)
    }

    @Test fun darkMarksPass() {
        check("dark now", LzExtrasDark.now, LazhvardDark.background, 3.0)
        check("dark done", LzExtrasDark.done, LazhvardDark.background, 3.0)
        check("dark late", LzExtrasDark.late, LazhvardDark.background, 3.0)
    }
}
