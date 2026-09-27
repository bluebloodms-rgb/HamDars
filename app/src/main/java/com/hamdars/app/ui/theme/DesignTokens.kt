package com.hamdars.app.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * «حاشیه‌نویس» tokens (DESIGN_SPEC §4-§6) — single source of truth for
 * spacing, radius, type scale and status colors. Kit widgets (ui/kit) reference
 * these; legacy literal .dp call sites migrate incrementally.
 *
 * Supersedes the v2/v3 "Blossom" tokens. The palette itself lives in Theme.kt
 * (MaterialTheme is the single source of colour); what stays here is the
 * spacing/rhythm and the couple of colours Material has no role for.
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

/** Corner radius (DESIGN_SPEC §5): modest, paper-like. Chips are the only pill. */
object Radius {
    val Input: Dp = HamShapes.Control // 14
    val Card: Dp = HamShapes.Card // 18
    val Hero: Dp = HamShapes.Hero // 22
    val Sheet: Dp = HamShapes.Sheet // 28
    val Chip: Dp = HamShapes.Chip // 999
}

/** Type scale (DESIGN_SPEC §3): label 13, body 15, title 18, headline 24, display 30. */
object TypeScale {
    val LABEL_SP: Float = 13f
    val BODY_SP: Float = 15f
    val TITLE_SP: Float = 18f
    val HEADLINE_SP: Float = 24f
    val DISPLAY_SP: Float = 30f
    val NUMERAL_HERO_SP: Float = 42f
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

/** Status colours with AA on both themes. Error mirrors the M3 error role so
 *  a status badge and an error surface are never two different reds. */
object Status {
    val Success = Color(0xFF2E7D32)
    val WarningLight = Color(0xFFF2D1A6)
    val OnWarningLight = Color(0xFF4E3217)
    val WarningDark = Color(0xFF644823)
    val OnWarningDark = Color(0xFFFFE4B9)
    val ErrorLight = Color(0xFFA64032)
    val OnErrorLight = Color(0xFFFFFFFF)
    val ErrorDark = Color(0xFFFFB4A8)
    val OnErrorDark = Color(0xFF561F18)
}

/** Theme-independent neutrals (corrupt-color fallback, fixed-block rows). */
object Neutral {
    val Gray = Color(0xFF9E9E9E)
}

/** Brand seed — the paper-and-ink green of the حاشیه‌نویس direction. */
object Brand {
    val Seed = Color(0xFF315A4A)
    val SeedDark = Color(0xFF9ED2B8)
    /** Terracotta: the restrained warning/warmth accent (M3 secondary). */
    val Terracotta = Color(0xFF8D4A2F)
}