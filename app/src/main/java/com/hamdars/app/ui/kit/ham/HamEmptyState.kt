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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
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
                    initialValue = -3.dp.value,
                    targetValue = 3.dp.value,
                    animationSpec = infiniteRepeatable(
                        animation = tween(2500),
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
    val scheme = MaterialTheme.colorScheme
    Canvas(modifier = modifier) {
        when (art) {
            HamEmptyArt.Courses -> drawCourses(scheme.outline, scheme.primary, scheme.secondary)
            HamEmptyArt.Tasks -> drawTasks(scheme.outline, scheme.primary, scheme.secondary)
            HamEmptyArt.Vocab -> drawVocab(scheme.outline, scheme.primary, scheme.tertiary)
            HamEmptyArt.Report -> drawReport(scheme.outline, scheme.primary, scheme.secondary, scheme.tertiary)
        }
    }
}

// The four empty-state marks are a direct port of
// `docs/design/HamDars_Hashiynevis_Design_Package/assets/empty-*.svg`, which are drawn on a
// 180x150 grid. They are Canvas rather than XML vector drawables on purpose:
// the SVGs colour their strokes with `currentColor` and the accent custom
// properties `--p/--s/--t`, and Compose's palettes publish no XML theme
// attributes, so an XML port would have to freeze the colours and go dark-blind.
// Canvas keeps them bound to the live scheme.
//
// `currentColor` in the SVGs maps to `outline` — a quiet line-art mark on paper,
// with the single accent stroke doing the actual signalling.

private const val ART_W = 180f
private const val ART_H = 150f

private fun DrawScope.artPoint(x: Float, y: Float) =
    Offset(x / ART_W * size.width, y / ART_H * size.height)

private fun DrawScope.artLength(v: Float) = v / ART_W * size.width

/** Book cover: hexagon outline, spine, two page lines, one accent rule. */
private fun DrawScope.drawCourses(outline: Color, primary: Color, secondary: Color) {
    val cover = Path().apply {
        moveTo(28f, 112f); lineTo(28f, 42f)
        lineTo(90f, 24f); lineTo(152f, 42f)
        lineTo(152f, 112f); lineTo(90f, 130f)
        close()
    }
    drawPath(cover, outline, style = Stroke(artLength(4f)))
    val folds = Path().apply {
        moveTo(90f, 24f); lineTo(90f, 130f)
        moveTo(28f, 42f); lineTo(90f, 62f); lineTo(152f, 42f)
        moveTo(28f, 82f); lineTo(90f, 102f); lineTo(152f, 82f)
    }
    drawPath(folds, outline, style = Stroke(artLength(3f)))
    drawLine(
        primary,
        artPoint(54f, 58f), artPoint(84f, 58f),
        strokeWidth = artLength(6f), cap = StrokeCap.Round,
    )
    drawLine(
        secondary,
        artPoint(28f, 112f), artPoint(90f, 130f),
        strokeWidth = artLength(2f),
    )
}

/** A task card: rounded frame, three text lines, one filled accent dot. */
private fun DrawScope.drawTasks(outline: Color, primary: Color, secondary: Color) {
    drawRoundRect(
        color = outline,
        topLeft = artPoint(28f, 28f),
        size = androidx.compose.ui.geometry.Size(
            artLength(124f), 94f / ART_H * size.height,
        ),
        cornerRadius = CornerRadius(artLength(14f)),
        style = Stroke(artLength(4f)),
    )
    listOf(62f to 54f, 84f to 76f, 106f to 36f).forEach { (y, len) ->
        drawLine(
            outline,
            artPoint(52f, y), artPoint(52f + len, y),
            strokeWidth = artLength(6f), cap = StrokeCap.Round,
        )
    }
    drawCircle(primary, artLength(8f), artPoint(130f, 62f))
    drawLine(
        secondary,
        artPoint(52f, 122f), artPoint(104f, 122f),
        strokeWidth = artLength(2f),
    )
}

/** A vocabulary card with a check: frame, three lines, accent check mark. */
private fun DrawScope.drawVocab(outline: Color, primary: Color, tertiary: Color) {
    drawRoundRect(
        color = outline,
        topLeft = artPoint(34f, 26f),
        size = androidx.compose.ui.geometry.Size(
            artLength(88f), 108f / ART_H * size.height,
        ),
        cornerRadius = CornerRadius(artLength(10f)),
        style = Stroke(artLength(4f)),
    )
    listOf(48f to 45f, 70f to 34f, 92f to 45f).forEach { (y, len) ->
        drawLine(
            outline,
            artPoint(55f, y), artPoint(55f + len, y),
            strokeWidth = artLength(6f), cap = StrokeCap.Round,
        )
    }
    val check = Path().apply {
        moveTo(111f, 102f); lineTo(129f, 120f); lineTo(156f, 85f)
    }
    drawPath(
        check, primary,
        style = Stroke(
            width = artLength(6f),
            cap = StrokeCap.Round,
            join = StrokeJoin.Round,
        ),
    )
    drawLine(
        tertiary,
        artPoint(34f, 26f), artPoint(122f, 26f),
        strokeWidth = artLength(2f),
    )
}

/** A report: L-shaped axes and three bars in the three brand accents. */
private fun DrawScope.drawReport(outline: Color, primary: Color, secondary: Color, tertiary: Color) {
    drawLine(
        outline, artPoint(30f, 120f), artPoint(30f, 54f),
        strokeWidth = artLength(5f), cap = StrokeCap.Round,
    )
    drawLine(
        outline, artPoint(30f, 120f), artPoint(150f, 120f),
        strokeWidth = artLength(5f), cap = StrokeCap.Round,
    )
    val barWidth = 16f
    listOf(
        Triple(52f, 84f, primary),
        Triple(88f, 66f, secondary),
        Triple(124f, 42f, tertiary),
    ).forEach { (x, top, color) ->
        drawLine(
            color,
            artPoint(x, 104f), artPoint(x, top),
            strokeWidth = artLength(barWidth), cap = StrokeCap.Round,
        )
    }
}
