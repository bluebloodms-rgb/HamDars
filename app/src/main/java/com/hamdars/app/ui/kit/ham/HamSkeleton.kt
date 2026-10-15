package com.hamdars.app.ui.kit.ham

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.hamdars.app.core.format.Motion
import com.hamdars.app.ui.theme.Radius

/**
 * Loading placeholder (v3): rounded box with a gradient shimmer moving
 * linearly across. Honors the system remove-animations setting (static
 * when the animator scale is 0). Used for Today and vocab queue loading
 * skeletons (D6).
 */
@Composable
fun HamSkeleton(
    modifier: Modifier = Modifier,
    width: Dp? = null,
    height: Dp? = null,
    shape: RoundedCornerShape = RoundedCornerShape(8.dp),
) {
    val scale = Motion.systemAnimatorScale(LocalContext.current)
    val colors = MaterialTheme.colorScheme
    val baseColor = colors.surfaceContainer
    val highlightColor = colors.surfaceContainerHigh

    if (scale <= 0f) {
        Box(
            modifier
                .width(width ?: Dp.Unspecified)
                .height(height ?: Dp.Unspecified)
                .background(baseColor, shape),
        )
        return
    }

    val infiniteTransition = rememberInfiniteTransition(label = "skeleton_shimmer")
    val fraction = infiniteTransition.animateFloat(
        initialValue = -1f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(1500, easing = androidx.compose.animation.core.FastOutSlowInEasing),
            repeatMode = RepeatMode.Restart,
        ),
        label = "shimmer_fraction",
    )

    val shimmerBrush = Brush.linearGradient(
        colors = listOf(
            baseColor.copy(alpha = 0f),
            highlightColor,
            baseColor.copy(alpha = 0f),
        ),
        start = Offset(fraction.value * 300f, 0f),
        end = Offset(fraction.value * 300f + 300f, 0f),
    )

    Box(
        modifier
            .width(width ?: Dp.Unspecified)
            .height(height ?: Dp.Unspecified)
            .graphicsLayer { translationX = fraction.value * 300f }
            .background(shimmerBrush, shape),
    )
}

/**
 * Single shimmering line — useful for text-like placeholders.
 * [width] = null means fill available width (intrinsic min when constrained).
 */
@Composable
fun HamSkeletonLine(
    modifier: Modifier = Modifier,
    width: Dp? = null,
    height: Dp = 16.dp,
    shape: RoundedCornerShape = RoundedCornerShape(4.dp),
) {
    HamSkeleton(
        modifier = modifier
            .width(width ?: Dp.Unspecified)
            .height(height),
        shape = shape,
    )
}

/**
 * Card-sized shimmering placeholder — useful for card list loading states.
 */
@Composable
fun HamSkeletonCard(
    modifier: Modifier = Modifier,
    height: Dp = 80.dp,
    shape: RoundedCornerShape = RoundedCornerShape(Radius.Card),
) {
    HamSkeleton(
        modifier = modifier
            .fillMaxWidth()
            .height(height),
        shape = shape,
    )
}