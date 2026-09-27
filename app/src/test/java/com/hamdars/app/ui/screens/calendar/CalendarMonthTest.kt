package com.hamdars.app.ui.screens.calendar

import com.hamdars.app.core.time.JalaliDate
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Month-grid math: Saturday-first, dimmed neighbours, whole weeks. */
class CalendarMonthTest {

    @Test fun `shahrivar 1405 starts saturday-led`() {
        // 1 Shahrivar 1405 = 2026-08-23, a Sunday -> 1 leading dimmed cell,
        // 31 in-month days, 3 trailing (1+31+3 = 35).
        val cells = monthCells(1405, 6)
        assertEquals(35, cells.size)
        assertEquals(LocalDate.of(2026, 8, 22), cells.first().date)
        assertEquals(false, cells.first().inMonth)
        assertEquals(LocalDate.of(2026, 8, 23), cells[1].date)
        assertEquals(true, cells[1].inMonth)
        assertEquals(LocalDate.of(2026, 9, 25), cells.last().date)
        assertEquals(false, cells.last().inMonth)
        assertEquals(31, cells.count { it.inMonth })
    }

    @Test fun `columns align saturday first`() {
        val cells = monthCells(1405, 8)
        cells.forEachIndexed { i, cell ->
            // Every 7-cell row starts on a Saturday.
            if (i % 7 == 0) {
                assertEquals(0, JalaliDate.iranDayOfWeek(cell.date))
            }
        }
        assertEquals(0, cells.size % 7)
    }

    @Test fun `esfand length follows leap rule`() {
        // 1405 is common -> Esfand has 29 days.
        val cells = monthCells(1405, 12)
        assertEquals(29, cells.count { it.inMonth })
    }

    @Test fun `mehr 1405 anchors correctly`() {
        // Spot-check a mid-year month against the converter both ways.
        val cells = monthCells(1405, 7)
        val first = cells.first { it.inMonth }
        val j = JalaliDate.fromGregorian(first.date)
        assertEquals(1405, j.jy)
        assertEquals(7, j.jm)
        assertEquals(1, j.jd)
    }

    /**
     * The trailing-days loop, pinned because the converter's contract changed.
     *
     * `monthCells` pads the grid to whole weeks with `toGregorian(ny, nm,
     * trailing++)`, incrementing a day counter with **no upper bound**. Under the
     * old normalising contract that was safe by luck: if it ever overran the next
     * month's length the converter quietly rolled into the month after. Under the
     * corrected contract it would THROW and take the calendar screen down.
     *
     * The margin is large — at most 6 trailing cells against a minimum month
     * length of 29 — but "large margin" is a comment, and this is a test. Swept
     * over 11 years so a future month-length rule change cannot quietly shrink it.
     */
    @Test fun `the trailing-day counter never overruns the next month`() {
        var widest = 0
        for (jy in 1400..1410) {
            for (jm in 1..12) {
                val cells = monthCells(jy, jm)
                assertEquals("$jy-$jm must be whole weeks", 0, cells.size % 7)
                assertEquals("$jy-$jm in-month count", JalaliDate.daysInMonth(jy, jm), cells.count { it.inMonth })

                val trailing = cells.count { !it.inMonth && it.date > cells.first { c -> c.inMonth }.date }
                widest = maxOf(widest, cells.size)
                // The last cell must be a real date in the next month, which is
                // exactly what the old contract would have faked.
                val nextMonthLen = JalaliDate.daysInMonth(
                    if (jm == 12) jy + 1 else jy,
                    if (jm == 12) 1 else jm + 1,
                )
                assertTrue(
                    "$jy-$jm grid needs more trailing cells than a month has",
                    trailing < nextMonthLen,
                )
            }
        }
        assertTrue("grid width should stay at six weeks: $widest", widest <= 42)
    }

    @Test fun `the next-month padding really lands in the next month`() {
        // Some months need ZERO trailing cells — the grid already ends exactly on
        // the last in-month day — so the last cell is then still in THIS month.
        // Asserting "always next month" (as a first draft of this test did) is
        // simply wrong; the invariant is "next month, or the last day of this one".
        var withPadding = 0
        var withoutPadding = 0
        for (jy in 1400..1405) {
            for (jm in 1..12) {
                val cells = monthCells(jy, jm)
                val ny = if (jm == 12) jy + 1 else jy
                val nm = if (jm == 12) 1 else jm + 1
                val last = JalaliDate.fromGregorian(cells.last().date)
                val inNext = last.jy == ny && last.jm == nm
                val isLastOfThis = last.jy == jy && last.jm == jm &&
                    last.jd == JalaliDate.daysInMonth(jy, jm)
                if (inNext) withPadding++ else {
                    assertTrue("$jy-$jm last cell is neither padded nor final", isLastOfThis)
                    withoutPadding++
                }
            }
        }
        // Both shapes must actually occur, or the assertion above is vacuous.
        assertTrue("expected some months with trailing padding", withPadding > 0)
        assertTrue("expected some months that need no padding", withoutPadding > 0)
    }
}
