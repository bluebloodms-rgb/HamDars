package com.hamdars.app.core.plan

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDateTime

/** Unit tests for the deterministic auto-planner (§5) with a fixed fake "now". */
class AutoPlannerTest {

    private val now = LocalDateTime.of(2026, 9, 10, 8, 0) // Thursday
    private val dayStart = 7 * 60
    private val dayEnd = 23 * 60

    private fun task(
        id: Long, due: LocalDateTime, pri: Int = 1, est: Int = 60, credits: Int = 0,
    ) = AutoPlanner.TaskInput(id, due, pri, est, credits)

    @Test fun freeGaps_complementOfBusy() {
        val gaps = AutoPlanner.freeGaps(
            listOf(AutoPlanner.Busy(480, 570), AutoPlanner.Busy(600, 720)),
            dayStart, dayEnd,
        )
        // 07:00-08:00 kept, 08:00-09:30 busy, 09:30-10:00 kept, 10:00-12:00 busy, 12:00-23:00 kept
        assertEquals(listOf(420..480, 570..600, 720..1380), gaps)
    }

    @Test fun freeGaps_dropsSmallGaps() {
        val gaps = AutoPlanner.freeGaps(listOf(AutoPlanner.Busy(420, 1360)), dayStart, dayEnd)
        assertTrue(gaps.isEmpty()) // 20-min leftover < 30
    }

    @Test fun sort_overdueFirstThenDueThenPriority() {
        val late = task(1, now.minusDays(1), pri = 2)
        val soonLow = task(2, now.plusHours(2), pri = 2)
        val soonHigh = task(3, now.plusHours(2), pri = 0)
        val later = task(4, now.plusDays(3), pri = 0)
        val sorted = AutoPlanner.sortTasks(listOf(later, soonLow, late, soonHigh), now)
        assertEquals(listOf(1L, 3L, 2L, 4L), sorted.map { it.id })
    }

    @Test fun plan_splitsInto50MinChunksAndRespectsBuffer() {
        // Two tasks so the max-2-consecutive rule doesn't cap a lone task.
        val t = task(1, now.plusDays(2), est = 120) // 50+50+20
        val t2 = task(2, now.plusDays(2), est = 200)
        val out = AutoPlanner.plan(
            mapOf("2026-09-10" to AutoPlanner.DayInput()),
            listOf(t, t2), now, dayStart, dayEnd,
        )
        val first = out.filter { it.taskId == 1L }.map { it.durationMinutes }
        assertEquals(listOf(50, 50, 20), first)
        // Budget: free = 960 min, 80% = 768; booked must stay within it.
        val booked = out.sumOf { it.durationMinutes }
        assertTrue(booked <= (960 * 0.8).toInt())
        // Chronological, non-overlapping.
        val starts = out.map { it.startMinute }
        assertEquals(starts.sorted(), starts)
        for (i in 0 until out.size - 1) {
            assertTrue(out[i].startMinute + out[i].durationMinutes <= out[i + 1].startMinute)
        }
        assertTrue(out.none { it.atRisk })
    }

    @Test fun plan_neverOverlapsBusy() {
        val t = task(1, now.plusDays(2), est = 60)
        val t2 = task(2, now.plusDays(2), est = 200)
        val busy = listOf(AutoPlanner.Busy(420, 480)) // 07:00-08:00
        val out = AutoPlanner.plan(
            mapOf("2026-09-10" to AutoPlanner.DayInput(busy = busy)),
            listOf(t, t2), now, dayStart, dayEnd,
        )
        assertTrue(out.isNotEmpty())
        // `now` is 08:00 on the very day being planned, so today's floor is
        // now+guard (08:05), not dayStart — the chunk sits right after the busy
        // block AND after the guard, which is what the fix is for.
        assertEquals(AutoPlanner.minuteOfDay(now) + AutoPlanner.PAST_GUARD_MINUTES, out[0].startMinute)
        assertTrue(out[0].startMinute >= busy[0].endMinute) // still never overlaps
    }

    @Test fun plan_marksAtRiskPastDue() {
        // Due today 09:00; busy until 12:00 forces placement after due.
        val t = task(1, LocalDateTime.of(2026, 9, 10, 9, 0), est = 60)
        val busy = listOf(AutoPlanner.Busy(420, 720))
        val out = AutoPlanner.plan(
            mapOf("2026-09-10" to AutoPlanner.DayInput(busy = busy)),
            listOf(t), now, dayStart, dayEnd,
        )
        assertTrue(out.isNotEmpty())
        assertTrue(out.all { it.atRisk })
    }

    @Test fun plan_maxTwoConsecutiveSameTask() {
        val big = task(1, now.plusDays(5), est = 300) // six 50-min chunks
        val small = task(2, now.plusDays(5), est = 50)
        val out = AutoPlanner.plan(
            mapOf("2026-09-10" to AutoPlanner.DayInput()),
            listOf(big, small), now, dayStart, dayEnd,
        )
        // After 2 chunks of task 1, task 2 must be interleaved.
        val ids = out.map { it.taskId }
        var run = 1
        for (i in 1 until ids.size) {
            run = if (ids[i] == ids[i - 1]) run + 1 else 1
            assertTrue("3 consecutive chunks of task ${ids[i]}", run <= 2)
        }
        assertTrue(ids.contains(2L))
    }

    @Test fun plan_respectsKeptChunks() {
        val t = task(1, now.plusDays(2), est = 60)
        val kept = listOf(AutoPlanner.Kept(420, 470)) // 07:00-07:50 kept
        val out = AutoPlanner.plan(
            mapOf("2026-09-10" to AutoPlanner.DayInput(kept = kept)),
            listOf(t), now, dayStart, dayEnd,
        )
        assertTrue(out.isNotEmpty())
        // Kept 07:00-07:50 frees 07:50, but `now` is 08:00 on this same day, so
        // today's floor is 08:05 — the kept chunk is respected *and* nothing new
        // is placed in the 50 minutes that have already gone by.
        assertEquals(AutoPlanner.minuteOfDay(now) + AutoPlanner.PAST_GUARD_MINUTES, out[0].startMinute)
        assertTrue(out[0].startMinute >= kept[0].endMinute) // never on the kept chunk
    }

    @Test fun plan_skipsDayWithNoFreeGap() {
        val t = task(1, now.plusDays(2), est = 60)
        val busy = listOf(AutoPlanner.Busy(420, 1380))
        val out = AutoPlanner.plan(
            mapOf(
                "2026-09-10" to AutoPlanner.DayInput(busy = busy),
                "2026-09-11" to AutoPlanner.DayInput(),
            ),
            listOf(t), now, dayStart, dayEnd,
        )
        assertTrue(out.isNotEmpty())
        assertTrue(out.all { it.date == "2026-09-11" })
    }

    @Test fun plan_emptyTaskListYieldsNothing() {
        val out = AutoPlanner.plan(
            mapOf("2026-09-10" to AutoPlanner.DayInput()),
            emptyList(), now, dayStart, dayEnd,
        )
        assertTrue(out.isEmpty())
    }

    @Test fun effectiveEstimate_scalesByCredits() {
        // 60 min x 3 credits (x1.5) = 90 min; unknown credits unchanged.
        assertEquals(90, AutoPlanner.effectiveEstimate(task(1, now.plusDays(1), est = 60, credits = 3)))
        assertEquals(60, AutoPlanner.effectiveEstimate(task(2, now.plusDays(1), est = 60, credits = 0)))
        assertEquals(75, AutoPlanner.effectiveEstimate(task(3, now.plusDays(1), est = 60, credits = 2)))
    }

    @Test fun sort_creditsBreakTies() {
        // Same due + priority: 3-credit task goes first (needs more study time).
        val low = task(1, now.plusDays(1), pri = 1, credits = 1)
        val high = task(2, now.plusDays(1), pri = 1, credits = 3)
        val sorted = AutoPlanner.sortTasks(listOf(low, high), now)
        assertEquals(listOf(2L, 1L), sorted.map { it.id })
    }

    @Test fun plan_creditsScaleChunks() {
        // 60-min estimate on a 3-credit course becomes 90 min = 50 + 40.
        val t = task(1, now.plusDays(2), est = 60, credits = 3)
        val t2 = task(2, now.plusDays(2), est = 200)
        val out = AutoPlanner.plan(
            mapOf("2026-09-10" to AutoPlanner.DayInput()),
            listOf(t, t2), now, dayStart, dayEnd,
        )
        val first = out.filter { it.taskId == 1L }.map { it.durationMinutes }
        assertEquals(listOf(50, 40), first)
    }

    @Test fun effectiveEstimate_scalesByDifficulty() {
        val base = AutoPlanner.TaskInput(1, now.plusDays(1), 1, 60, 0, 3, 3)
        assertEquals(60, AutoPlanner.effectiveEstimate(base))
        val hard = base.copy(courseDifficulty = 5)
        assertTrue(AutoPlanner.effectiveEstimate(hard) > 60)
        val easy = base.copy(courseDifficulty = 1)
        assertTrue(AutoPlanner.effectiveEstimate(easy) < 60)
        // Unknown (0) behaves as neutral 3.
        assertEquals(60, AutoPlanner.effectiveEstimate(base.copy(courseDifficulty = 0)))
    }

    @Test fun sort_importanceBreaksTies() {
        val due = now.plusDays(2)
        val low = AutoPlanner.TaskInput(1, due, 1, 60, 0, 1, 3)
        val high = AutoPlanner.TaskInput(2, due, 1, 60, 0, 5, 3)
        val sorted = AutoPlanner.sortTasks(listOf(low, high), now)
        assertEquals(listOf(2L, 1L), sorted.map { it.id })
    }

    @Test fun sort_importanceLosesToEarlierDue() {
        // Importance only breaks ties — an earlier deadline still wins.
        val important = AutoPlanner.TaskInput(1, now.plusDays(5), 1, 60, 0, 5, 3)
        val urgent = AutoPlanner.TaskInput(2, now.plusDays(1), 1, 60, 0, 1, 3)
        val sorted = AutoPlanner.sortTasks(listOf(important, urgent), now)
        assertEquals(listOf(2L, 1L), sorted.map { it.id })
    }
}
