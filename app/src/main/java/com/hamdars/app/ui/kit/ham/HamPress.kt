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
import com.hamdars.app.ui.theme.HamMotion

/**
 * Press modifier (DESIGN_SPEC §8): scale 0.985 on the `springTactile` curve +
 * light haptic. Static when the system remove-animations setting is on.
 *
 * No ripple — the scale IS the feedback. A ripple on a paper-textured surface
 * reads as a smudge, and this app is full of small dense targets where a
 * ripple is more noise than confirmation. 0.985 rather than the v3 0.97: at
 * 0.97 a 224dp hero visibly shrinks and the number inside it appears to move,
 * which is the wrong message for "confirm this".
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
    val target = if (pressed && scale > 0f) HamMotion.PressScale else 1f
    val animated by animateFloatAsState(
        targetValue = target,
        // springTactile (.78, 520), read through the animator-scale guard so
        // the app still honours the system "remove animations" setting.
        animationSpec = spring(
            dampingRatio = if (scale > 0f) HamMotion.TactileDamping else Motion.SPRING_DAMPING,
            stiffness = if (scale > 0f) HamMotion.TactileStiffness else Motion.SPRING_STIFFNESS,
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
