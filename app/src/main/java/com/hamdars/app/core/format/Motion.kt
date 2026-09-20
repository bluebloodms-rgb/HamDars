package com.hamdars.app.core.format

import android.content.Context
import android.provider.Settings

/**
 * System-aware motion helpers (§13.3).
 *
 * Compose animations ignore the system animator scale by default. This util
 * maps every app duration through the system "Animation duration scale" and
 * the accessibility "remove animations" setting (scale = 0), so motion can be
 * turned off globally by the user.
 */
object Motion {

    /** Read the system animator duration scale (1x default, 0 = remove animations). */
    fun systemAnimatorScale(context: Context): Float {
        val s = Settings.Global.getFloat(
            context.contentResolver,
            Settings.Global.ANIMATOR_DURATION_SCALE,
            1f,
        )
        return s.coerceIn(0f, 2f)
    }

    /**
     * Map an app duration (ms) through the system scale.
     * scale = 0  -> 0 (remove animations); scale = 0.5 -> half; scale >= 1 -> unchanged.
     */
    fun scaled(durationMs: Int, scale: Float): Int {
        if (durationMs <= 0) return durationMs
        if (scale <= 0f) return 0
        return (durationMs * scale).toInt().coerceAtLeast(1)
    }

    // Canonical durations (v3 "Blossom"): micro 120, standard 240, emphasized 320.
    const val MICRO_MS: Int = 120
    const val STANDARD_MS: Int = 240
    const val EMPHASIZED_MS: Int = 320

    /** M3 standard easing (fast-out, gentle stop): cubic-bezier(0.2, 0, 0, 1). */
    const val EASING_X1: Float = 0.2f
    const val EASING_Y1: Float = 0f
    const val EASING_X2: Float = 0f
    const val EASING_Y2: Float = 1f

    /** Interaction spring (press return, icon bounce): snappy, no overshoot. */
    const val SPRING_DAMPING: Float = 0.85f
    const val SPRING_STIFFNESS: Float = 380f

    /** Celebration spring (session complete only): soft with mild overshoot. */
    const val CELEBRATION_STIFFNESS: Float = 260f
}
