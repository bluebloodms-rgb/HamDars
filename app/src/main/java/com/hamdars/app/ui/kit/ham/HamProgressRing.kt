package com.hamdars.app.ui.kit.ham

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.LayoutDirection
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.ui.theme.HamMotion

/**
 * Progress ring (DESIGN_SPEC §7): habit rings, session progress, the Chelleh
 * dial. Center labels use Persian digits.
 *
 * **Fills anticlockwise in RTL.** The sweep direction is not a detail here: a
 * ring that fills the "wrong" way reads as a countdown in a Persian app, and
 * the mockups mirror it deliberately. Compose's `Canvas` does not inherit
 * layout direction, so the direction is read explicitly — the same trap that
 * makes hand-drawn arcs wrong in any RTL surface.
 */
@Composable
fun HamProgressRing(
    progress: Float,
    size: Dp,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = HamMotion.RingStroke,
    label: String? = null,
    /**
     * Rich centre content, preferred over [label] when the ring needs more than
     * one line — the Chelleh dial wants a numeral plus a caption, and
     * concatenating them into a single string is how the two end up fighting
     * over the same baseline.
     */
    content: (@Composable () -> Unit)? = null,
) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val fill = MaterialTheme.colorScheme.primary
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            val diameter = size.toPx() - strokePx
            val topLeft = Offset(strokePx / 2f, strokePx / 2f)
            val arcSize = Size(diameter, diameter)
            val style = Stroke(width = strokePx, cap = StrokeCap.Round)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = style)
            val sweep = 360f * progress.coerceIn(0f, 1f)
            drawArc(
                color = fill,
                startAngle = -90f,
                sweepAngle = if (rtl) -sweep else sweep,
                useCenter = false,
                topLeft = topLeft,
                size = arcSize,
                style = style,
            )
        }
        if (content != null) {
            content()
        } else if (label != null) {
            Text(
                PersianDigits.toPersian(label),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
        }
    }
}
