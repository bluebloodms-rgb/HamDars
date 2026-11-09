package com.hamdars.app.ui.lazhvard.kit

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke as DrawStroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.hamdars.app.ui.lazhvard.theme.LzMotion
import com.hamdars.app.ui.lazhvard.theme.MinTarget
import com.hamdars.app.ui.lazhvard.theme.lz

/**
 * Round check for tasks and habits. Turquoise = done. 48dp target with a 24dp
 * mark; spring on the fill and a haptic tick. The tick is symmetric, so no RTL
 * mirroring is needed.
 */
@Composable
fun LzCheck(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    description: String,
    modifier: Modifier = Modifier,
) {
    val fill by animateFloatAsState(if (checked) 1f else 0f, LzMotion.tactile, label = "checkFill")
    val haptic = LocalHapticFeedback.current
    val done = MaterialTheme.lz.done
    val outline = MaterialTheme.colorScheme.outline
    val onDone = MaterialTheme.colorScheme.surface
    Box(
        modifier
            .size(MinTarget)
            .semantics { contentDescription = description }
            .toggleable(value = checked, role = Role.Checkbox) {
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onCheckedChange(it)
            },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.size(24.dp).graphicsLayer { scaleX = 0.9f + 0.1f * fill; scaleY = 0.9f + 0.1f * fill }) {
            val r = size.minDimension / 2f - 1.dp.toPx()
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(outline, radius = r, center = c, style = DrawStroke(2.dp.toPx()))
            if (fill > 0f) {
                drawCircle(done.copy(alpha = fill), radius = r, center = c)
                val w = 2.2f.dp.toPx()
                val a = Offset(size.width * 0.28f, size.height * 0.52f)
                val b = Offset(size.width * 0.44f, size.height * 0.68f)
                val d = Offset(size.width * 0.74f, size.height * 0.34f)
                drawLine(onDone.copy(alpha = fill), a, b, strokeWidth = w, cap = StrokeCap.Round)
                drawLine(onDone.copy(alpha = fill), b, d, strokeWidth = w, cap = StrokeCap.Round)
            }
        }
    }
}
