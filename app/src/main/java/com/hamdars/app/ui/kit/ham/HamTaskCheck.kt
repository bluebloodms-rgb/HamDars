package com.hamdars.app.ui.kit.ham

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.hamdars.app.core.format.Motion
import com.hamdars.app.ui.theme.Spacing

/**
 * Task checkbox (v3 catalog): 48dp target, check icon scales 0→1 with the
 * interaction spring + light haptic. Static when animations are off.
 */
@Composable
fun HamTaskCheck(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    contentDescription: String = "انجام شد",
) {
    val context = LocalContext.current
    val scale = Motion.systemAnimatorScale(context)
    val haptics = LocalHapticFeedback.current
    val iconScale by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = if (scale <= 0f) {
            tween(0)
        } else {
            spring(dampingRatio = Motion.SPRING_DAMPING, stiffness = Motion.SPRING_STIFFNESS)
        },
        label = "check",
    )
    val fill = MaterialTheme.colorScheme.primary
    val track = MaterialTheme.colorScheme.outline
    val mark = MaterialTheme.colorScheme.onPrimary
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
        // Sharp box (no radius token fits a 24dp check; square reads classic).
        Canvas(Modifier.size(Spacing.S5)) {
            if (checked) {
                drawRect(fill)
            } else {
                drawRect(track, style = Stroke(2.dp.toPx()))
            }
        }
        // Check mark scales in (drawn on top of the box).
        Canvas(
            Modifier
                .size(Spacing.S5)
                .scale(iconScale.coerceAtLeast(0.001f))
                .alpha(if (checked) 1f else 0f),
        ) {
            val w = size.width
            val h = size.height
            val check = Path().apply {
                moveTo(w * 0.28f, h * 0.54f)
                lineTo(w * 0.46f, h * 0.7f)
                lineTo(w * 0.74f, h * 0.3f)
            }
            drawPath(check, mark, style = Stroke(3.dp.toPx()))
        }
    }
}
