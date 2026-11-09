package com.hamdars.app.ui.lazhvard.kit

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.hamdars.app.ui.lazhvard.theme.LzMotion
import com.hamdars.app.ui.lazhvard.theme.lz
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin

/**
 * Circular progress. Canvas does NOT inherit layout direction, so the sweep
 * direction is chosen explicitly: clockwise in LTR, counter-clockwise in RTL,
 * starting at 12 o'clock either way (RTL check: arc direction ✔).
 */
@Composable
fun LzRing(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 56.dp,
    strokeWidth: Dp = 6.dp,
    color: Color = MaterialTheme.colorScheme.primary,
    track: Color = MaterialTheme.colorScheme.surfaceVariant,
    content: @Composable () -> Unit = {},
) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), LzMotion.soft, label = "ring")
    val rtl = LocalLayoutDirection.current == LayoutDirection.Rtl
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val w = strokeWidth.toPx()
            val inset = w / 2f
            val arcSize = Size(this.size.width - w, this.size.height - w)
            drawArc(track, 0f, 360f, false, Offset(inset, inset), arcSize, style = DrawStroke(w))
            if (p > 0f) {
                drawArc(
                    color, -90f, 360f * p * (if (rtl) -1f else 1f), false,
                    Offset(inset, inset), arcSize, style = DrawStroke(w, cap = StrokeCap.Round),
                )
            }
        }
        content()
    }
}

private const val TIPS = 8
private const val INNER_RATIO = 0.7654f // inner vertex radius / tip radius for an {8/2} star

/**
 * The eight-point tile star that fills as the day's tasks complete. Each of the
 * eight tips lights up in turquoise; the core fills at 100 %. Symmetric about
 * the vertical axis, so it needs no RTL mirroring.
 */
@Composable
fun LzMedallion(
    progress: Float,
    modifier: Modifier = Modifier,
    size: Dp = 72.dp,
    content: @Composable () -> Unit = {},
) {
    val p by animateFloatAsState(progress.coerceIn(0f, 1f), LzMotion.soft, label = "medallion")
    val lit = (p * TIPS).roundToInt()
    val done = MaterialTheme.lz.done
    val line = MaterialTheme.colorScheme.outline
    val core = MaterialTheme.colorScheme.surfaceVariant
    Box(modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val c = Offset(this.size.width / 2f, this.size.height / 2f)
            val r = this.size.minDimension / 2f - 2.dp.toPx()
            fun tip(i: Int): Offset {
                val a = (-PI / 2 + i * 2 * PI / TIPS).toFloat()
                return Offset(c.x + r * cos(a), c.y + r * sin(a))
            }
            fun inner(i: Int): Offset { // between tip i and tip i+1
                val a = (-PI / 2 + (i + 0.5) * 2 * PI / TIPS).toFloat()
                return Offset(c.x + r * INNER_RATIO * cos(a), c.y + r * INNER_RATIO * sin(a))
            }
            val star = Path().apply {
                for (i in 0 until TIPS) {
                    val t = tip(i)
                    if (i == 0) moveTo(t.x, t.y) else lineTo(t.x, t.y)
                    lineTo(inner(i).x, inner(i).y)
                }
                close()
            }
            val coreShape = Path().apply {
                for (i in 0 until TIPS) {
                    val v = inner(i)
                    if (i == 0) moveTo(v.x, v.y) else lineTo(v.x, v.y)
                }
                close()
            }
            drawPath(coreShape, if (lit == TIPS) done.copy(alpha = 0.22f) else core)
            for (i in 0 until lit.coerceAtMost(TIPS)) {
                val tri = Path().apply {
                    moveTo(tip(i).x, tip(i).y)
                    lineTo(inner(i).x, inner(i).y)
                    lineTo(inner((i + TIPS - 1) % TIPS).x, inner((i + TIPS - 1) % TIPS).y)
                    close()
                }
                drawPath(tri, done)
            }
            drawPath(star, line, style = DrawStroke(1.5.dp.toPx()))
        }
        content()
    }
}
