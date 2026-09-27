package com.hamdars.app.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.dp

/**
 * «حاشیه‌نویس» shapes (DESIGN_SPEC §5). Modest, paper-like corners: the design
 * deliberately avoids the pill-everything look of a generic dashboard. The only
 * fully-round shape is the chip, which is meant to read as a small pasted label.
 */
object HamShapes {
    /** List rows. */
    val Row = 12.dp
    /** Standard cards. */
    val Card = 18.dp
    /** Hero surfaces (Today focal point, summary). */
    val Hero = 22.dp
    /** Bottom-sheet top corners. */
    val Sheet = 28.dp
    /** Chips — the one shape that is a full pill. */
    val Chip = 999.dp
    /** FAB. */
    val Fab = 18.dp
    /** Inputs and buttons. */
    val Control = 14.dp
    /** The signature margin rule and its ticks. */
    val MarginRuleWidth = 4.dp
    val MarginTickLength = 8.dp
    val MarginTickWidth = 2.dp
}

/** Wired into [HamdarsTheme]; M3 component defaults inherit from these. */
val HamDarsShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(HamShapes.Row),
    medium = RoundedCornerShape(HamShapes.Card),
    large = RoundedCornerShape(HamShapes.Hero),
    extraLarge = RoundedCornerShape(HamShapes.Sheet),
)
