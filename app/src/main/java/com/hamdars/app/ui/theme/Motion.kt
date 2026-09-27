package com.hamdars.app.ui.theme

import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.Easing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.ui.unit.dp

/**
 * «حاشیه‌نویس» motion (DESIGN_SPEC §7, MICRO-INTERACTIONS.md).
 *
 * The emotional contract is a notebook responding to a hand: immediate, quiet,
 * tactile. Nothing here is playful for its own sake, and nothing exceeds 350ms.
 * Under the system animator scale of 0 these durations collapse to ~0, which is
 * the correct reduced-motion behaviour — semantic feedback is carried by colour
 * and state, never by the movement alone.
 */
object HamMotion {
    /** Enter/expand: chips, tabs, row press. */
    val standardEasing: Easing = CubicBezierEasing(0.2f, 0f, 0f, 1f)

    /** Focus moments: sheets, hero transitions. */
    val emphasizedEasing: Easing = CubicBezierEasing(0.05f, 0.7f, 0.1f, 1f)

    /** Dismiss. */
    val exitEasing: Easing = CubicBezierEasing(0.3f, 0f, 1f, 1f)

    /** 120ms — icon/check micro response. */
    val fast = tween<Float>(120, easing = standardEasing)

    /** 180ms — chips, tab, row press. */
    val standard = tween<Float>(180, easing = standardEasing)

    /** 300ms — sheet, hero. */
    val emphasized = tween<Float>(300, easing = emphasizedEasing)

    /** 350ms — completion / reveal. */
    val settle = tween<Float>(350, easing = emphasizedEasing)

    /** Int sizes for the same four steps (sp usage drives text/layout). */
    val fastInt = tween<Int>(120, easing = standardEasing)
    val standardInt = tween<Int>(180, easing = standardEasing)
    val emphasizedInt = tween<Int>(300, easing = emphasizedEasing)
    val settleInt = tween<Int>(350, easing = emphasizedEasing)

    /** Check mark and FAB press: a small, quick, slightly bouncy return. */
    val tactile = spring<Float>(dampingRatio = 0.78f, stiffness = 520f)

    /** Celebration ring: settles without a visible wobble. */
    val soft = spring<Float>(dampingRatio = 0.9f, stiffness = 280f)

    // The two spring parameters are also exposed bare, for call sites that build
    // their own spec through `spring(...)` — currently `hamPress`, which has to
    // swap in the v3 curve when the system animator scale is 0.

    /** Damping of [tactile] (.78). */
    const val TactileDamping = 0.78f

    /** Stiffness of [tactile] (520). */
    const val TactileStiffness = 520f

    /** Ring stroke (DESIGN_SPEC §7: 9dp; 12dp for the 224dp hero dial). */
    val RingStroke = 9.dp

    /** Hero dial stroke, paired with [RingHeroSize]. */
    val RingHeroStroke = 12.dp

    /** Standard ring size: habit rows, session progress. */
    val RingSize = 92.dp

    /** Hero dial size: the Today focal point. */
    val RingHeroSize = 224.dp

    /**
     * Press-down scale (DESIGN_SPEC §8: 0.985). Deliberately shallow — at the
     * v3 0.97 a 224dp hero visibly shrinks and the numeral inside it appears to
     * move, which is the wrong message for a confirm action.
     */
    const val PressScale = 0.985f

    /** Duration budget in ms, for docs and the gallery. */
    const val FAST_MS = 120
    const val STANDARD_MS = 180
    const val EMPHASIZED_MS = 300
    const val SETTLE_MS = 350
}
