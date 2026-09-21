package com.hamdars.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Design tokens v2 (§15.1) — single source of truth for spacing, radius,
 * type scale and status colors. New kit widgets (ui/kit) reference these;
 * legacy literal .dp call sites are migrated incrementally (target: all).
 */

/** Spacing scale — only these values (§15.1): 4,8,12,16,24,32,48. */
object Spacing {
    val S1: Dp = 4.dp
    val S2: Dp = 8.dp
    val S3: Dp = 12.dp
    val S4: Dp = 16.dp
    val S5: Dp = 24.dp
    val S6: Dp = 32.dp
    val S7: Dp = 48.dp
}

/** Corner radius (v3 "Blossom"): inputs 14, cards 20, sheets 28, full elsewhere. */
object Radius {
    val Input: Dp = 14.dp
    val Card: Dp = 20.dp
    val Sheet: Dp = 28.dp
    // chips/avatars use CircleShape (full).
}

/** Type scale (v3): Vazirmatn 500/600/700, Persian line-height ≈1.6. */
object TypeScale {
    // Sizes (sp). Label 13, Body 16, Title 18, Headline 26, Display 34.
    val LABEL_SP: Float = 13f
    val BODY_SP: Float = 16f
    val TITLE_SP: Float = 18f
    val HEADLINE_SP: Float = 26f
    val DISPLAY_SP: Float = 34f
    val LINE_HEIGHT: Float = 1.6f
}

/** Elevation levels 0-3 (dark theme uses tonal elevation, not shadows). */
object Elevation {
    val Level0: Float = 0f
    val Level1: Float = 1f
    val Level2: Float = 4f
    val Level3: Float = 8f
}

/** Same levels as Dp for tonalElevation/surface APIs. */
object ElevationDp {
    val Level0: Dp = 0.dp
    val Level1: Dp = 1.dp
    val Level2: Dp = 4.dp
    val Level3: Dp = 8.dp
}

/** Outline widths (v3): hairlines, standard borders, thick overlap emphasis. */
object StrokeWidth {
    val Hairline: Dp = 1.dp
    val Thick: Dp = 3.dp
}

/** Unified status colors (§15.1) with AA on both themes. */
object Status {
    val Success = Color(0xFF2E7D32)
    val Warning = Color(0xFFF9A825)
    val Error = Color(0xFFB3261E)
}

/** Theme-independent neutrals (corrupt-color fallback, fixed-block rows). */
object Neutral {
    val Gray = Color(0xFF9E9E9E)
}

/** Single brand seed for the M3 tonal palette (§15.1) — student green. */
object Brand {
    val Seed = Color(0xFF2D6A4F)
}