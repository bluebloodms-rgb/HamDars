package com.hamdars.app.ui.lazhvard.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween

/**
 * Motion answers touch: check, sheet, tab and flip. Nothing animates on load
 * except the medallion fill. All durations ≤ 350 ms; with the system animator
 * scale at 0 they collapse to ~0, which is the correct reduced-motion result.
 */
object LzMotion {
    val standardEasing = CubicBezierEasing(0.2f, 0f, 0f, 1f)
    val emphasizedEasing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

    val fast = tween<Float>(120, easing = standardEasing)
    val standard = tween<Float>(200, easing = standardEasing)
    val emphasized = tween<Float>(320, easing = emphasizedEasing)

    val fastInt = tween<Int>(120, easing = standardEasing)
    val standardInt = tween<Int>(200, easing = standardEasing)
    val emphasizedInt = tween<Int>(320, easing = emphasizedEasing)

    /** Check marks and presses: quick, slightly bouncy return. */
    val tactile = spring<Float>(dampingRatio = 0.78f, stiffness = 520f)

    /** Medallion fill: settles without a visible wobble. */
    val soft = spring<Float>(dampingRatio = 0.9f, stiffness = 280f)
}
