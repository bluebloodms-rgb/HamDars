package com.hamdars.app.ai.parse

import com.hamdars.app.core.model.TaskPriority
import com.hamdars.app.core.model.TaskType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

/** PRD §8 quick-add rule parsing (the always-on fallback of the AI bar). */
class QuickAddParserTest {

    private val today: LocalDate = LocalDate.of(2026, 9, 16) // Wednesday

    private fun parse(s: String) = QuickAddParser.parse(s, today)!!

    @Test
    fun `farda saat 14 azmoon madar`() {
        val r = parse("فردا ساعت ۱۴ آزمون مدار دارم")
        assertEquals(LocalDateTime.of(2026, 9, 17, 14, 0), r.dueAt!!)
        assertEquals(TaskType.EXAM_PREP, r.type)
        assertTrue(r.title.contains("مدار"))
    }

    @Test
    fun `emrooz defaults to today late evening`() {
        val r = parse("امروز تکلیف آمار")
        assertEquals(today, r.dueAt!!.toLocalDate())
        assertEquals(LocalDateTime.of(2026, 9, 16, 23, 59), r.dueAt!!)
        assertEquals(TaskType.ASSIGNMENT, r.type)
    }

    @Test
    fun `weekday name resolves to next occurrence`() {
        val r = parse("شنبه ساعت ۱۰:۳۰ گزارش کار فیزیک")
        assertEquals(DayOfWeek.SATURDAY, r.dueAt!!.dayOfWeek)
        assertEquals(LocalDateTime.of(2026, 9, 19, 10, 30), r.dueAt!!)
        assertEquals(TaskType.LAB_REPORT, r.type)
    }

    @Test
    fun `posfarda works with ZWNJ`() {
        val r = parse("پس‌فردا پروژه شبکه")
        assertEquals(today.plusDays(2), r.dueAt!!.toLocalDate())
        assertEquals(TaskType.PROJECT, r.type)
    }

    @Test
    fun `fouri raises priority`() {
        val r = parse("فوری تکلیف مدار")
        assertEquals(TaskPriority.HIGH, r.priority)
    }

    @Test
    fun `bare number in title is not eaten as time`() {
        val r = parse("خواندن فصل ۲ کتاب")
        assertTrue(r.title.contains("فصل ۲"))
        assertEquals(LocalDateTime.of(2026, 9, 16, 23, 59), r.dueAt!!)
    }

    @Test
    fun `garbage never crashes and falls back to whole sentence as title`() {
        val r = parse("!!! ###")
        assertTrue(r.title.isNotBlank())
    }

    @Test
    fun `empty returns null`() {
        assertTrue(QuickAddParser.parse("  ", today) == null)
    }

    @Test
    fun `next sunday from wednesday`() {
        val r = parse("یکشنبه جلسه با استاد")
        assertEquals(DayOfWeek.SUNDAY, r.dueAt!!.dayOfWeek)
        assertEquals(LocalDate.of(2026, 9, 20), r.dueAt!!.toLocalDate())
    }
}
