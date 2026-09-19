package com.hamdars.app.ai.parse

import com.hamdars.app.core.model.TaskType
import com.hamdars.app.core.time.JalaliDate
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * The AI missed «آزمون سیگنال ۲۱ آبان»: Jalali month-day dates were never
 * parsed (left in the title, dueAt defaulted to today). Locks the fix.
 * Reference today: 2026-09-19 = 28 Shahrivar 1405.
 */
class QuickAddJalaliDateTest {

    private val today = LocalDate.of(2026, 9, 19)

    @Test fun `user report - exam signal 21 aban`() {
        val p = QuickAddParser.parse("آزمون سیگنال ۲۱ آبان", today)!!
        assertEquals("سیگنال", p.title)
        assertEquals(TaskType.EXAM, p.type)
        assertEquals(JalaliDate.toGregorian(1405, 8, 21), p.dueAt!!.toLocalDate())
    }

    @Test fun `month-day with explicit time`() {
        val p = QuickAddParser.parse("۲۱ آبان ساعت ۸", today)!!
        assertEquals(JalaliDate.toGregorian(1405, 8, 21), p.dueAt!!.toLocalDate())
        assertEquals(8, p.dueAt!!.hour)
    }

    @Test fun `past month-day rolls to next year`() {
        // 1 Farvardin 1405 is before today (28 Shahrivar) -> 1406.
        val p = QuickAddParser.parse("اول فروردین", today)!!
        assertEquals(JalaliDate.toGregorian(1406, 1, 1), p.dueAt!!.toLocalDate())
    }

    @Test fun `explicit year is used as-is`() {
        val p = QuickAddParser.parse("۲۱ آبان ۱۴۰۴", today)!!
        assertEquals(JalaliDate.toGregorian(1404, 8, 21), p.dueAt!!.toLocalDate())
    }

    @Test fun `esfand boundary resolves`() {
        val p = QuickAddParser.parse("۲۹ اسفند", today)!!
        assertEquals(JalaliDate.toGregorian(1405, 12, 29), p.dueAt!!.toLocalDate())
    }
}
