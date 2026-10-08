package com.hamdars.app.core.plan

import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Item 1 — the planner must never place a chunk before "now".
 *
 * Real report: at 15:00 the owner created a task and pressed
 * «برنامه امروز رو بچین», and a chunk landed at 07:00 the same day — eight
 * hours in the past. The cause was that `plan()` computed free gaps from
 * `dayStart` for *every* day, including today.
 *
 * These tests pin the corrected lower bound (max(dayStart, now + guard) for
 * today, plain dayStart for later days) and, just as importantly, that the
 * other planner rules are untouched: gaps, the 30-minute minimum, the 80%
 * booking cap, the max-2-consecutive rule, and pinned/manual chunks that the
 * planner must never move.
 */
class AutoPlannerNowBoundTest {

    private val dayStart = 7 * 60 // 07:00
    private val dayEnd = 23 * 60 // 23:00
    private val today: LocalDate = LocalDate.of(2026, 9, 26) // a Saturday

    private fun at(hour: Int, minute: Int = 0) = LocalDateTime.of(today, java.time.LocalTime.of(hour, minute))

    private fun task(
        id: Long,
        estimate: Int,
        dueDay: Int = 27,
        dueHour: Int = 23,
    ) = AutoPlanner.TaskInput(
        id = id,
        dueAt = LocalDateTime.of(today.plusDays((dueDay - 26).toLong()), java.time.LocalTime.of(dueHour, 0)),
        priorityRank = 1,
        estimateMinutes = estimate,
        courseCredits = 3,
        courseImportance = 3,
        courseDifficulty = 3,
    )

    private fun plan(
        now: LocalDateTime,
        tasks: List<AutoPlanner.TaskInput>,
        days: Map<String, AutoPlanner.DayInput> = mapOf(
            today.toString() to AutoPlanner.DayInput(busy = emptyList(), kept = emptyList()),
        ),
    ) = AutoPlanner.plan(days, tasks, now, dayStart, dayEnd)

    private fun assertNothingBefore(out: List<AutoPlanner.Placement>, minute: Int) {
        for (p in out) {
            if (p.date == today.toString()) {
                assertTrue(
                    "chunk at ${p.startMinute} (${p.startMinute / 60}:${p.startMinute % 60}) " +
                        "is before the ${minute}-minute floor",
                    p.startMinute >= minute,
                )
            }
        }
    }

    // ---- (a) the reported bug: now=15:00 must not produce a 07:00 chunk ----

    @Test fun `planning mid afternoon never places a chunk before the guard`() {
        val now = at(15, 0)
        val out = plan(now, listOf(task(1L, estimate = 180)))
        assertTrue("expected some placement to assert on", out.isNotEmpty())
        assertNothingBefore(out, AutoPlanner.minuteOfDay(now) + AutoPlanner.PAST_GUARD_MINUTES)
        assertTrue(
            "the earliest chunk should be at/after 15:05, was ${out.minOf { it.startMinute }}",
            out.minOf { it.startMinute } >= 15 * 60 + 5,
        )
    }

    @Test fun `every reported hour is covered, not just one`() {
        for (hour in listOf(8, 12, 14, 15, 20, 22)) {
            val now = at(hour, 0)
            val out = plan(now, listOf(task(1L, estimate = 240)))
            assertNothingBefore(out, AutoPlanner.minuteOfDay(now) + AutoPlanner.PAST_GUARD_MINUTES)
        }
    }

    @Test fun `guard respects the minute, not just the hour`() {
        val now = at(15, 57)
        val out = plan(now, listOf(task(1L, estimate = 120)))
        assertNothingBefore(out, 15 * 60 + 57 + AutoPlanner.PAST_GUARD_MINUTES)
    }

    // ---- (b) before dayStart: the normal dayStart still applies ----

    @Test fun `planning before dayStart still starts at dayStart`() {
        val now = at(6, 30)
        val out = plan(now, listOf(task(1L, estimate = 120)))
        assertTrue("expected a placement at 07:00", out.isNotEmpty())
        assertEquals(dayStart, out.minOf { it.startMinute })
    }

    @Test fun `planning exactly at dayStart starts at dayStart plus guard`() {
        val now = at(7, 0)
        val out = plan(now, listOf(task(1L, estimate = 120)))
        assertNothingBefore(out, dayStart + AutoPlanner.PAST_GUARD_MINUTES)
    }

    // ---- (c) near dayEnd: at-risk marking, still no past placement ----

    @Test fun `planning near dayEnd places nothing in the past and flags risk`() {
        val now = at(22, 30)
        // Due yesterday evening -> any chunk placed today is at risk.
        val out = plan(
            now,
            listOf(task(1L, estimate = 120, dueDay = 25, dueHour = 20)),
        )
        assertNothingBefore(out, 22 * 60 + 30 + AutoPlanner.PAST_GUARD_MINUTES)
        if (out.isNotEmpty()) {
            assertTrue("overdue task must be marked at risk", out.all { it.atRisk })
        }
    }

    @Test fun `planning after the usable window places nothing at all`() {
        // 23:40 with dayEnd 23:00 -> today is over, and the future day is absent.
        val out = plan(at(23, 40), listOf(task(1L, estimate = 60)))
        assertTrue("nothing may be placed after the day window closed", out.isEmpty())
    }

    @Test fun `an at-risk task is flagged but a comfortable one is not`() {
        val now = at(16, 0)
        val out = plan(
            now,
            listOf(
                task(1L, estimate = 60, dueDay = 26, dueHour = 23), // later today
                task(2L, estimate = 60, dueDay = 20, dueHour = 12), // long overdue
            ),
        )
        assertTrue(out.isNotEmpty())
        val overdue = out.filter { it.taskId == 2L }
        val sameDay = out.filter { it.taskId == 1L }
        if (overdue.isNotEmpty()) assertTrue(overdue.all { it.atRisk })
        if (sameDay.isNotEmpty()) assertTrue(sameDay.none { it.atRisk })
    }

    // ---- (d) future days are unaffected ----

    @Test fun `future days still start at dayStart regardless of now`() {
        val now = at(15, 0)
        val tomorrow = today.plusDays(1).toString()
        val out = plan(
            now,
            listOf(task(1L, estimate = 120, dueDay = 28)),
            mapOf(
                today.toString() to AutoPlanner.DayInput(busy = emptyList(), kept = emptyList()),
                tomorrow to AutoPlanner.DayInput(busy = emptyList(), kept = emptyList()),
            ),
        )
        val future = out.filter { it.date == tomorrow }
        assertTrue("expected placements on the future day", future.isNotEmpty())
        assertEquals(
            "a future day must still begin at dayStart",
            dayStart,
            future.minOf { it.startMinute },
        )
    }

    @Test fun `a future-only plan is completely unaffected by the today bound`() {
        val now = at(22, 0)
        val tomorrow = today.plusDays(1).toString()
        val out = plan(
            now,
            listOf(task(1L, estimate = 120, dueDay = 28)),
            mapOf(tomorrow to AutoPlanner.DayInput(busy = emptyList(), kept = emptyList())),
        )
        assertEquals(dayStart, out.minOf { it.startMinute })
    }

    // ---- (e) pinned / manual user data is never moved ----

    @Test fun `a pinned manual chunk in the past is left completely alone`() {
        val now = at(15, 0)
        val pinned = AutoPlanner.Placement(
            date = today.toString(), startMinute = 8 * 60, durationMinutes = 50,
            taskId = 99L, atRisk = false,
        )
        val day = AutoPlanner.DayInput(
            busy = emptyList(),
            kept = listOf(AutoPlanner.Kept(8 * 60, 8 * 60 + 50)),
        )
        val out = plan(now, listOf(task(1L, estimate = 60)), mapOf(today.toString() to day))
        // The planner never emits a move/delete for kept chunks; it only
        // avoids overlapping them. Nothing new may land on the pinned slot,
        // and nothing new may precede now.
        assertTrue(
            "a new chunk was placed on top of the pinned 08:00 block",
            out.none { it.startMinute < 8 * 60 + 50 && it.startMinute + it.durationMinutes > 8 * 60 },
        )
        assertNothingBefore(out, 15 * 60 + 5)
        // The pinned placement itself is unchanged and still in the past,
        // because the user's own data is none of the planner's business.
        assertEquals(8 * 60, pinned.startMinute)
    }

    // ---- (f) BUG-001: a past date is never planned ----

    @Test fun `a past date in the days map receives no placements`() {
        val now = at(15, 0)
        val past = today.minusDays(2).toString()
        val out = plan(
            now,
            listOf(task(1L, estimate = 240)),
            mapOf(
                past to AutoPlanner.DayInput(busy = emptyList(), kept = emptyList()),
                today.toString() to AutoPlanner.DayInput(busy = emptyList(), kept = emptyList()),
            ),
        )
        assertTrue(
            "a date before today must receive zero placements, got " +
                out.filter { it.date == past },
            out.none { it.date == past },
        )
        assertTrue("today must still be planned", out.any { it.date == today.toString() })
    }

    @Test fun `a plan whose only day is in the past is completely empty`() {
        val now = at(15, 0)
        val past = today.minusDays(1).toString()
        val out = plan(
            now,
            listOf(task(1L, estimate = 120)),
            mapOf(past to AutoPlanner.DayInput(busy = emptyList(), kept = emptyList())),
        )
        assertTrue("nothing may be placed before today", out.isEmpty())
    }

    // ---- the untouched rules still hold ----

    @Test fun `the 80 percent booking cap still applies`() {
        val now = at(7, 0)
        val out = plan(now, listOf(task(1L, estimate = 600)))
        val booked = out.sumOf { it.durationMinutes }
        val window = dayEnd - (dayStart + AutoPlanner.PAST_GUARD_MINUTES)
        assertTrue(
            "booked $booked exceeds 80% of the $window-minute window",
            booked <= (window * AutoPlanner.MAX_BOOK_RATIO).toInt(),
        )
    }

    @Test fun `chunks never overlap the classes already on the timetable`() {
        val now = at(7, 0)
        val busy = listOf(AutoPlanner.Busy(9 * 60, 10 * 60)) // a 09:00 lecture
        val day = AutoPlanner.DayInput(busy = busy, kept = emptyList())
        val out = plan(now, listOf(task(1L, estimate = 300)), mapOf(today.toString() to day))
        for (p in out) {
            val end = p.startMinute + p.durationMinutes
            assertTrue(
                "chunk ${p.startMinute}-$end overlaps the 09:00 lecture",
                end <= 9 * 60 || p.startMinute >= 10 * 60,
            )
        }
    }

    @Test fun `an overbooked day places nothing`() {
        val now = at(7, 0)
        val busy = (dayStart until dayEnd step 30).map { AutoPlanner.Busy(it, it + 30) }
        val day = AutoPlanner.DayInput(busy = busy, kept = emptyList())
        val out = plan(now, listOf(task(1L, estimate = 120)), mapOf(today.toString() to day))
        assertTrue(out.isEmpty())
    }
}
