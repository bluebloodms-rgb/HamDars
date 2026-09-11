package com.hamdars.app.core.format

import org.junit.Assert.assertEquals
import org.junit.Test

/** Unit tests for §13.3 system-aware motion mapping. */
class MotionTest {

    @Test fun scaled_zero_scale_removes_animation() {
        assertEquals(0, Motion.scaled(220, 0f))
        assertEquals(0, Motion.scaled(300, 0f))
    }

    @Test fun scaled_full_scale_unchanged() {
        assertEquals(220, Motion.scaled(220, 1f))
        assertEquals(450, Motion.scaled(300, 1.5f))
    }

    @Test fun scaled_half_scale_halves() {
        assertEquals(110, Motion.scaled(220, 0.5f))
    }

    @Test fun scaled_zero_duration_stays_zero() {
        assertEquals(0, Motion.scaled(0, 1f))
    }
}
