package com.hamdars.app.ui.kit.ham

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.Role
import com.hamdars.app.core.format.Motion

/**
 * Press modifier (v3 catalog): scale 0.97 + springy return + light haptic.
 * Static when the system remove-animations setting is on. No ripple —
 * the scale IS the feedback.
 */
@Composable
fun Modifier.hamPress(
    enabled: Boolean = true,
    onClick: () -> Unit,
): Modifier {
    if (!enabled) return this
    val context = LocalContext.current
    val scale = Motion.systemAnimatorScale(context)
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val target = if (pressed && scale > 0f) 0.97f else 1f
    val animated by animateFloatAsState(
        targetValue = target,
        animationSpec = spring(
            dampingRatio = Motion.SPRING_DAMPING,
            stiffness = Motion.SPRING_STIFFNESS,
        ),
        label = "press",
    )
    val haptics = LocalHapticFeedback.current
    return this
        .scale(animated)
        .clickable(
            interactionSource = interaction,
            indication = null,
            role = Role.Button,
            onClick = {
                if (scale > 0f) haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        )
}
