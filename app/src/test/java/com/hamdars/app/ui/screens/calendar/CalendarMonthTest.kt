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
}
