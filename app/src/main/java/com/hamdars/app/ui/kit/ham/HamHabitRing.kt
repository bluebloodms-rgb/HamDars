package com.hamdars.app.ui.kit.ham

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.hamdars.app.core.format.Motion

/**
 * Habit ring check (v3 catalog): 48dp target, ring fills over 300ms +
 * light haptic. Static when animations are off.
 */
@Composable
fun HamHabitRing(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = "ثبت عادت",
) {
    val context = LocalContext.current
    val scale = Motion.systemAnimatorScale(context)
    val haptics = LocalHapticFeedback.current
    val fill by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = tween(Motion.scaled(300, scale)),
        label = "ring",
    )
    Box(
        contentAlignment = Alignment.Center,
        modifier = modifier
            .size(48.dp)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                role = Role.Checkbox,
                onClick = {
                    if (scale > 0f) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                    onCheckedChange(!checked)
                },
            ),
    ) {
        val track = MaterialTheme.colorScheme.surfaceVariant
        val active = MaterialTheme.colorScheme.primary
        val onActive = MaterialTheme.colorScheme.onPrimary
        Canvas(Modifier.size(28.dp)) {
            val strokePx = 3.dp.toPx()
            val diameter = size.width - strokePx
            val topLeft = Offset(strokePx / 2f, strokePx / 2f)
            val arcSize = Size(diameter, diameter)
            val style = Stroke(width = strokePx, cap = StrokeCap.Round)
            drawArc(track, 0f, 360f, false, topLeft, arcSize, style = style)
            if (fill > 0f) {
                drawArc(active, -90f, 360f * fill, true, topLeft, arcSize)
            }
            if (fill > 0.9f) {
                val w = size.width
                val check = androidx.compose.ui.graphics.Path().apply {
                    moveTo(w * 0.32f, w * 0.54f)
                    lineTo(w * 0.46f, w * 0.68f)
                    lineTo(w * 0.7f, w * 0.34f)
                }
                drawPath(check, onActive, style = Stroke(3.dp.toPx(), cap = StrokeCap.Round))
            }
        }
    }
}
