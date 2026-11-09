package com.hamdars.app.ui.lazhvard.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Shapes
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Spacing scale — only these values: 4, 8, 12, 16, 24, 32, 48. */
object Space {
    val S1: Dp = 4.dp
    val S2: Dp = 8.dp
    val S3: Dp = 12.dp
    val S4: Dp = 16.dp
    val S5: Dp = 24.dp
    val S6: Dp = 32.dp
    val S7: Dp = 48.dp
}

/** Corner radii. Rows have none; only objects (cards, sheets, inputs) round. */
object Corner {
    val Input: Dp = 12.dp
    val Card: Dp = 16.dp
    val Sheet: Dp = 28.dp
}

object Stroke {
    val Hairline: Dp = 1.dp
    /** Width of the time thread on the start edge. */
    val Thread: Dp = 2.dp
}

/** Minimum touch target for every interactive element. */
val MinTarget: Dp = 48.dp

internal val LazhvardShapes = Shapes(
    extraSmall = RoundedCornerShape(8.dp),
    small = RoundedCornerShape(Corner.Input),
    medium = RoundedCornerShape(Corner.Card),
    large = RoundedCornerShape(Corner.Card),
    extraLarge = RoundedCornerShape(Corner.Sheet),
)
