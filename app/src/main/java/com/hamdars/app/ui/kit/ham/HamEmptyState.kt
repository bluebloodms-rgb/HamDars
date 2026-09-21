package com.hamdars.app.ui.kit.ham

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.hamdars.app.core.format.Motion
import com.hamdars.app.ui.theme.Spacing

/** Empty-state illustration set (v3): geometric vectors, brand palette, ≤12 paths each. */
enum class HamEmptyArt { Courses, Tasks, Vocab, Report }

/**
 * Standard empty state (v3): geometric art + message + hint + optional action.
 * Gentle 4s float lands in the D5 motion pass.
 */
@Composable
fun HamEmptyState(
    art: HamEmptyArt,
    message: String,
    actionHint: String = "",
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(Spacing.S4),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        // Gentle float (v3 catalog): 4s loop, 8dp bob. Static when off.
        val scale = Motion.systemAnimatorScale(LocalContext.current)
        val bob =
            if (scale <= 0f) {
                0.dp
            } else {
                val infinite = rememberInfiniteTransition(label = "float")
                val y by infinite.animateFloat(
                    initialValue = -4.dp.value,
                    targetValue = 4.dp.value,
                    animationSpec = infiniteRepeatable(
                        animation = tween(2000),
                        repeatMode = RepeatMode.Reverse,
                    ),
                    label = "bob",
                )
                y.dp
            }
        EmptyArt(art, Modifier.size(120.dp).offset(y = bob))
        Spacer(Modifier.height(Spacing.S4))
        Text(message, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        if (actionHint.isNotBlank()) {
            Spacer(Modifier.height(Spacing.S2))
            Text(
                actionHint,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
            )
        }
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(Spacing.S4))
            HamButton(label = actionLabel, onClick = onAction)
        }
    }
}

@Composable
private fun EmptyArt(art: HamEmptyArt, modifier: Modifier = Modifier) {
    val primary = MaterialTheme.colorScheme.primary
    val secondary = MaterialTheme.colorScheme.secondary
    val tertiary = MaterialTheme.colorScheme.tertiary
    val container = MaterialTheme.colorScheme.primaryContainer
    Canvas(modifier = modifier) {
        when (art) {
            HamEmptyArt.Courses -> drawCourses(container, primary, secondary)
            HamEmptyArt.Tasks -> drawTasks(container, primary, secondary)
            HamEmptyArt.Vocab -> drawVocab(container, primary, tertiary)
            HamEmptyArt.Report -> drawReport(container, primary, secondary)
        }
    }
}

// Open book: cover rect + spine line + two page lines + sun dot.
private fun DrawScope.drawCourses(container: Color, primary: Color, secondary: Color) {
    val w = size.width
    val h = size.height
    drawRoundRect(container, Offset(w * 0.15f, h * 0.25f), Size(w * 0.7f, h * 0.55f), CornerRadius(24f))
    drawLine(primary, Offset(w * 0.5f, h * 0.25f), Offset(w * 0.5f, h * 0.8f), 6f)
    drawLine(secondary, Offset(w * 0.24f, h * 0.4f), Offset(w * 0.42f, h * 0.4f), 5f)
    drawLine(secondary, Offset(w * 0.24f, h * 0.52f), Offset(w * 0.42f, h * 0.52f), 5f)
    drawLine(secondary, Offset(w * 0.58f, h * 0.4f), Offset(w * 0.76f, h * 0.4f), 5f)
    drawCircle(primary, 9f, Offset(w * 0.78f, h * 0.18f))
}

// Checkbox card: rounded square + check polyline + two text lines.
private fun DrawScope.drawTasks(container: Color, primary: Color, secondary: Color) {
    val w = size.width
    val h = size.height
    drawRoundRect(container, Offset(w * 0.2f, h * 0.2f), Size(w * 0.6f, h * 0.6f), CornerRadius(28f))
    val check = Path().apply {
        moveTo(w * 0.36f, h * 0.52f); lineTo(w * 0.47f, h * 0.63f); lineTo(w * 0.66f, h * 0.38f)
    }
    drawPath(check, primary, style = Stroke(10f))
    drawLine(secondary, Offset(w * 0.32f, h * 0.74f), Offset(w * 0.68f, h * 0.74f), 5f)
}

// Flashcard stack: back rect rotated feel via offset + front rect + center dot row.
private fun DrawScope.drawVocab(container: Color, primary: Color, tertiary: Color) {
    val w = size.width
    val h = size.height
    drawRoundRect(tertiary.copy(alpha = 0.35f), Offset(w * 0.28f, h * 0.16f), Size(w * 0.52f, h * 0.6f), CornerRadius(20f))
    drawRoundRect(container, Offset(w * 0.2f, h * 0.26f), Size(w * 0.52f, h * 0.6f), CornerRadius(20f))
    drawLine(primary, Offset(w * 0.32f, h * 0.5f), Offset(w * 0.6f, h * 0.5f), 6f)
    drawCircle(primary, 7f, Offset(w * 0.4f, h * 0.66f))
    drawCircle(primary, 7f, Offset(w * 0.52f, h * 0.66f))
}

// Bar chart: baseline + three bars ascending.
private fun DrawScope.drawReport(container: Color, primary: Color, secondary: Color) {
    val w = size.width
    val h = size.height
    drawLine(secondary, Offset(w * 0.15f, h * 0.82f), Offset(w * 0.85f, h * 0.82f), 6f)
    drawRoundRect(primary, Offset(w * 0.22f, h * 0.55f), Size(w * 0.14f, h * 0.27f), CornerRadius(8f))
    drawRoundRect(container, Offset(w * 0.43f, h * 0.38f), Size(w * 0.14f, h * 0.44f), CornerRadius(8f))
    drawRoundRect(secondary, Offset(w * 0.64f, h * 0.22f), Size(w * 0.14f, h * 0.6f), CornerRadius(8f))
}
