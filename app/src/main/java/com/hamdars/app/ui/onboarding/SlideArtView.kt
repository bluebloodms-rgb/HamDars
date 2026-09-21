package com.hamdars.app.ui.onboarding

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import com.hamdars.app.ui.theme.Spacing
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import com.hamdars.app.ui.theme.Brand

/** Flat brand-palette mark per slide — drawn, never loaded (§15.5). */
@Composable
fun SlideArt(kind: SlideArt) {
    val seed = MaterialTheme.colorScheme.primary
    val tertiary = MaterialTheme.colorScheme.tertiary
    Canvas(Modifier.size(120.dp).clip(RoundedCornerShape(com.hamdars.app.ui.theme.Radius.Sheet))) {
        when (kind) {
            SlideArt.TODAY -> {
                drawCircle(seed.copy(alpha = 0.15f), radius = size.minDimension / 2f)
                val half = 28.dp.toPx()
                val y = center.y
                drawLine(seed, Offset(center.x - half, y), Offset(center.x + half, y), 10.dp.toPx(), StrokeCap.Round)
                drawCircle(tertiary, radius = 14.dp.toPx(), center = Offset(center.x + half, y))
            }
            SlideArt.TASKS -> {
                drawRoundRect(seed.copy(alpha = 0.2f), cornerRadius = CornerRadius(16.dp.toPx()))
                repeat(3) { i ->
                    val y = center.y - 24.dp.toPx() + i * 24.dp.toPx()
                    drawLine(seed, Offset(center.x - 26.dp.toPx(), y), Offset(center.x + 26.dp.toPx(), y), 8.dp.toPx(), StrokeCap.Round)
                }
            }
            SlideArt.PROGRESS -> {
                val r = size.minDimension / 2f - 12.dp.toPx()
                val box = Size(r * 2, r * 2)
                val tl = center - Offset(r, r)
                val stroke = Stroke(14.dp.toPx(), cap = StrokeCap.Round)
                drawArc(seed.copy(alpha = 0.2f), 0f, 360f, false, topLeft = tl, size = box, style = stroke)
                drawArc(seed, -90f, 240f, false, topLeft = tl, size = box, style = stroke)
            }
            SlideArt.COURSE -> {
                val path = Path().apply {
                    moveTo(center.x, center.y - 34.dp.toPx())
                    lineTo(center.x + 30.dp.toPx(), center.y)
                    lineTo(center.x, center.y + 34.dp.toPx())
                    lineTo(center.x - 30.dp.toPx(), center.y)
                    close()
                }
                drawPath(path, seed.copy(alpha = 0.2f))
                drawPath(path, seed, style = Stroke(6.dp.toPx()))
            }
            SlideArt.START -> {
                drawCircle(Brand.Seed.copy(alpha = 0.2f), radius = size.minDimension / 2f)
                drawCircle(seed, radius = 26.dp.toPx())
            }
        }
    }
}

/** Progress dots for the carousel pager. */
@Composable
fun PagerDots(current: Int, total: Int, modifier: Modifier = Modifier) {
    androidx.compose.foundation.layout.Row(modifier, horizontalArrangement = androidx.compose.foundation.layout.Arrangement.Center) {
        repeat(total) { i ->
            Box(
                Modifier
                    .padding(horizontal = Spacing.S1)
                    .size(if (i == current) Spacing.S5 else Spacing.S2, Spacing.S2)
                    .clip(CircleShape)
                    .background(
                        if (i == current) MaterialTheme.colorScheme.primary
                        else MaterialTheme.colorScheme.surfaceVariant,
                    ),
            )
        }
    }
}
