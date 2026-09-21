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
import com.hamdars.app.core.format.PersianDigits

/**
 * Progress ring (v3): habit rings, session progress, pomodoro dial (D4).
 * Center label uses Persian digits.
 */
@Composable
fun HamProgressRing(
    progress: Float,
    size: Dp,
    modifier: Modifier = Modifier,
    strokeWidth: Dp = 10.dp,
    label: String? = null,
) {
    val track = MaterialTheme.colorScheme.surfaceVariant
    val fill = MaterialTheme.colorScheme.primary
    Box(modifier = modifier.size(size), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(size)) {
            val strokePx = strokeWidth.toPx()
            val diameter = size.toPx() - strokePx
            val topLeft = Offset(strokePx / 2f, strokePx / 2f)
            val arcSize = Size(diameter, diameter)
            val style = Stroke(width = strokePx, cap = StrokeCap.Round)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = style)
            drawArc(fill, -90f, 360f * progress.coerceIn(0f, 1f), false, topLeft, arcSize, style = style)
        }
        if (label != null) {
            Text(
                PersianDigits.toPersian(label),
                style = MaterialTheme.typography.titleLarge,
                textAlign = TextAlign.Center,
            )
        }
    }
}
