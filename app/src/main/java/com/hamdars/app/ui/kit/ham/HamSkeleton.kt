package com.hamdars.app.ui.kit.ham

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import com.hamdars.app.core.format.Motion
import com.hamdars.app.ui.theme.Radius

/**
 * Loading placeholder (v3): rounded box with a gentle pulse. Honors the
 * system remove-animations setting (static when the animator scale is 0).
 * Used for Today and vocab queue loading skeletons (D6).
 */
@Composable
fun HamSkeleton(
    width: Dp,
    height: Dp,
    modifier: Modifier = Modifier,
) {
    val scale = Motion.systemAnimatorScale(LocalContext.current)
    if (scale <= 0f) {
        Box(
            modifier
                .width(width)
                .height(height)
                .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(Radius.Card)),
        )
        return
    }
    val pulse by rememberInfiniteTransition(label = "skeleton").animateFloat(
        initialValue = 0.45f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(Motion.STANDARD_MS, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "alpha",
    )
    Box(
        modifier
            .width(width)
            .height(height)
            .alpha(pulse)
            .background(MaterialTheme.colorScheme.surfaceVariant, RoundedCornerShape(Radius.Card)),
    )
}
