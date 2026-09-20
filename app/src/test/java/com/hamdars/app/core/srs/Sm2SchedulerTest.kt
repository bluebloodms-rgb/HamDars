package com.hamdars.app.core.srs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Locked SM-2 goldens (vocab module). Any formula change must update these
 * numbers deliberately — they are the spec, not incidental snapshots.
 */
class Sm2SchedulerTest {

    private val t = 20_000L // arbitrary epoch day
    private val fresh = SrsState()

    private fun seq(vararg ratings: Rating): SrsState {
        var s = fresh
        ratings.forEach { s = Sm2Scheduler.grade(s, it, t) }
        return s
    }

    @Test fun `good good good gives 1 6 15`() {
        val s1 = Sm2Scheduler.grade(fresh, Rating.GOOD, t)
        assertEquals(1, s1.intervalDays)
        assertEquals(1, s1.reps)
        assertEquals(2.5, s1.ease, 1e-9)
        val s2 = Sm2Scheduler.grade(s1, Rating.GOOD, t)
        assertEquals(6, s2.intervalDays)
        assertEquals(2, s2.reps)
        val s3 = Sm2Scheduler.grade(s2, Rating.GOOD, t)
        assertEquals(15, s3.intervalDays)
        assertEquals(3, s3.reps)
        assertEquals(2.5, s3.ease, 1e-9)
    }

    @Test fun `good good easy gives 1 6 20`() {
        val s = seq(Rating.GOOD, Rating.GOOD, Rating.EASY)
        assertEquals(20, s.intervalDays)
        assertEquals(3, s.reps)
        assertEquals(2.6, s.ease, 1e-9)
    }

    @Test fun `good again good gives 1 lapse 1`() {
        val s1 = Sm2Scheduler.grade(fresh, Rating.GOOD, t)
        assertEquals(1, s1.intervalDays)
        val s2 = Sm2Scheduler.grade(s1, Rating.AGAIN, t)
        assertEquals(1, s2.lapses)
        assertEquals(0, s2.reps)
        assertEquals(0, s2.intervalDays)
        assertEquals(2.3, s2.ease, 1e-9)
        val s3 = Sm2Scheduler.grade(s2, Rating.GOOD, t)
        assertEquals(1, s3.intervalDays)
        assertEquals(1, s3.reps)
    }

    @Test fun `interval caps at 365`() {
        val s = Sm2Scheduler.grade(SrsState(ease = 2.5, intervalDays = 300, reps = 5), Rating.GOOD, t)
        assertEquals(365, s.intervalDays)
        val e = Sm2Scheduler.grade(SrsState(ease = 2.5, intervalDays = 300, reps = 5), Rating.EASY, t)
        assertEquals(365, e.intervalDays)
    }

    @Test fun `ease floors at 1_3`() {
        val s = seq(*Array(10) { Rating.AGAIN })
        assertEquals(1.3, s.ease, 1e-9)
        assertEquals(10, s.lapses)
        // q>=3 path also clamps: hammer Hard from a low ease.
        var low = SrsState(ease = 1.35, intervalDays = 5, reps = 3)
        repeat(5) { low = Sm2Scheduler.grade(low, Rating.HARD, t) }
        assertEquals(1.3, low.ease, 1e-9)
    }

    @Test fun `leech on the eighth lapse`() {
        val seven = seq(*Array(7) { Rating.AGAIN })
        assertEquals(7, seven.lapses)
        assertFalse(Sm2Scheduler.isLeech(seven))
        val eight = Sm2Scheduler.grade(seven, Rating.AGAIN, t)
        assertEquals(8, eight.lapses)
        assertTrue(Sm2Scheduler.isLeech(eight))
    }

    @Test fun `hard scales prev by 1_2 with floor 1`() {
        val first = Sm2Scheduler.grade(fresh, Rating.HARD, t)
        assertEquals(1, first.intervalDays)
        assertEquals(2.36, first.ease, 1e-9)
        val later = Sm2Scheduler.grade(SrsState(ease = 2.5, intervalDays = 10, reps = 3), Rating.HARD, t)
        assertEquals(12, later.intervalDays)
    }

    @Test fun `easy first rep is 3`() {
        val s = Sm2Scheduler.grade(fresh, Rating.EASY, t)
        assertEquals(3, s.intervalDays)
        assertEquals(2.6, s.ease, 1e-9)
    }

    @Test fun `ease formula rejects q below 3`() {
        try {
            Sm2Scheduler.updateEase(2.5, 2)
            assertTrue("expected IllegalArgumentException", false)
        } catch (e: IllegalArgumentException) {
            // expected — Again uses the fixed -0.20 path
        }
    }
}
