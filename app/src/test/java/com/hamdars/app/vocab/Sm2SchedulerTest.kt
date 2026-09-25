package com.hamdars.app.vocab

import org.junit.Assert.assertEquals
import org.junit.Test
import kotlin.math.abs

/** SPEC A locked scheduler formulas — golden interval/ease sequences. */
class Sm2SchedulerTest {

    private val fresh = SrsState(ease = 2.5, intervalDays = 0, reps = 0, lapses = 0)

    private fun seq(ratings: List<Rating>): List<SrsState> {
        var s = fresh
        return ratings.map { s = Sm2Scheduler.grade(s, it, todayEpochDay = 20000L); s }
    }

    @Test fun `good good good gives 1 6 15`() {
        val out = seq(listOf(Rating.GOOD, Rating.GOOD, Rating.GOOD))
        assertEquals(listOf(1, 6, 15), out.map { it.intervalDays })
        assertEquals(2.5, out.last().ease, 1e-9)
    }

    @Test fun `good good easy gives 1 6 20`() {
        val out = seq(listOf(Rating.GOOD, Rating.GOOD, Rating.EASY))
        assertEquals(listOf(1, 6, 20), out.map { it.intervalDays })
        assertEquals(2.6, out.last().ease, 1e-9)
    }

    @Test fun `good again good lapses back to 1`() {
        val out = seq(listOf(Rating.GOOD, Rating.AGAIN, Rating.GOOD))
        assertEquals(listOf(1, 0, 1), out.map { it.intervalDays })
        assertEquals(1, out[1].lapses)
        assertEquals(0, out[1].reps)
        // ease penalized 2.5 -> 2.3, Good keeps it (q4 delta 0)
        assertEquals(2.3, out.last().ease, 1e-9)
    }

    @Test fun `hard scales by 1_2 with floor 1`() {
        val out = seq(listOf(Rating.GOOD, Rating.GOOD, Rating.HARD))
        // prev 6 * 1.2 = 7.2 -> 7
        assertEquals(7, out.last().intervalDays)
        // ease 2.5 + 0.1 - 2*(0.08+2*0.02) = 2.36
        assertEquals(2.36, out.last().ease, 1e-9)
    }

    @Test fun `interval capped at 365`() {
        val big = SrsState(ease = 2.5, intervalDays = 300, reps = 5, lapses = 0)
        val out = Sm2Scheduler.grade(big, Rating.GOOD, 20000L)
        assertEquals(365, out.intervalDays)
    }

    @Test fun `ease floored at 1_3`() {
        var s = fresh
        repeat(10) { s = Sm2Scheduler.grade(s, Rating.AGAIN, 20000L) }
        assertEquals(1.3, s.ease, 1e-9)
        // hard on floored ease never goes below either
        val h = Sm2Scheduler.grade(s.copy(reps = 3, intervalDays = 10), Rating.HARD, 20000L)
        assertEquals(1.3, h.ease, 1e-9)
    }

    @Test fun `easy on fresh card gives 3`() {
        val out = Sm2Scheduler.grade(fresh, Rating.EASY, 20000L)
        assertEquals(3, out.intervalDays)
        assertEquals(1, out.reps)
    }

    @Test fun `today param is carried but unused by SM-2`() {
        val a = Sm2Scheduler.grade(fresh, Rating.GOOD, 1L)
        val b = Sm2Scheduler.grade(fresh, Rating.GOOD, 99999L)
        assertEquals(a, b)
    }

    @Test fun `rating fromQ roundtrips`() {
        assertEquals(Rating.AGAIN, Rating.fromQ(2))
        assertEquals(Rating.EASY, Rating.fromQ(5))
    }

    @Test(expected = IllegalArgumentException::class)
    fun `rating fromQ rejects unknown`() {
        Rating.fromQ(9)
    }

    @Test fun `ease formula spot check`() {
        // q5 on 2.5 -> 2.6 ; q3 on 2.6 -> 2.6 + 0.1 - 2*(0.08+0.04) = 2.46
        assertEquals(2.6, Sm2Scheduler.easeAfter(2.5, Rating.EASY), 1e-9)
        assertEquals(2.46, Sm2Scheduler.easeAfter(2.6, Rating.HARD), 1e-9)
        assert(abs(Sm2Scheduler.easeAfter(2.5, Rating.GOOD) - 2.5) < 1e-9)
    }
}
