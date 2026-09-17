package com.hamdars.app.ai.parse

import com.hamdars.app.core.model.TaskPriority
import com.hamdars.app.core.model.TaskType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

/** AI execution doc §13 — 12+ real Persian inputs, malformed JSON, never crashes. */
class TaskDraftParserTest {

    private val today: LocalDate = LocalDate.of(2026, 9, 16)

    private fun parsed(raw: String) = TaskDraftParser.parse(raw, today) as TaskDraftResult.Parsed

    @Test
    fun `plain JSON parses`() {
        val r = parsed(
            """{"title":"آزمون مدار","type":"EXAM_PREP","dueAt":"1405-06-25T14:00","priority":"HIGH","estimateMinutes":90}""",
        )
        assertEquals("آزمون مدار", r.title)
        assertEquals(TaskType.EXAM_PREP, r.type)
        assertEquals(LocalDateTime.of(2026, 9, 16, 14, 0), r.dueAt)
        assertEquals(TaskPriority.HIGH, r.priority)
        assertEquals(90, r.estimateMinutes)
    }

    @Test
    fun `fenced JSON parses`() {
        val r = parsed("```json\n{\"title\":\"گزارش کار آ\"}\n```")
        assertEquals("گزارش کار آ", r.title)
    }

    @Test
    fun `JSON inside prose parses`() {
        val r = parsed("بفرمایید: {\"title\":\"تکلیف ب\"} موفق باشید")
        assertEquals("تکلیف ب", r.title)
    }

    @Test
    fun `persian digits in estimate and date`() {
        val r = parsed("""{"title":"x","estimateMinutes":"۱۲۰","dueAt":"۱۴۰۵-۰۶-۲۵T۱۴:۰۰"}""")
        assertEquals(120, r.estimateMinutes)
        assertEquals(LocalDateTime.of(2026, 9, 16, 14, 0), r.dueAt)
    }

    @Test
    fun `invalid enum becomes null`() {
        val r = parsed("""{"title":"x","type":"QUIZ","priority":"URGENT"}""")
        assertNull(r.type)
        assertNull(r.priority)
    }

    @Test
    fun `missing time defaults to 23_59`() {
        val r = parsed("""{"title":"x","dueAt":"1405-06-25"}""")
        assertEquals(LocalDateTime.of(2026, 9, 16, 23, 59), r.dueAt)
    }

    @Test
    fun `half-broken json fails safely`() {
        assertTrue(TaskDraftParser.parse("{\"title\":", today) is TaskDraftResult.Failed)
    }

    @Test
    fun `empty title fails safely`() {
        assertTrue(TaskDraftParser.parse("{\"title\":\"\"}", today) is TaskDraftResult.Failed)
    }

    @Test
    fun `garbage input fails safely`() {
        assertTrue(TaskDraftParser.parse("چینی‌چینی 中文 不明", today) is TaskDraftResult.Failed)
        assertTrue(TaskDraftParser.parse("", today) is TaskDraftResult.Failed)
    }

    @Test
    fun `invalid date becomes null not crash`() {
        val r = parsed("""{"title":"x","dueAt":"not-a-date"}""")
        assertNull(r.dueAt)
    }

    @Test
    fun `unbalanced json fails safely`() {
        assertTrue(TaskDraftParser.parse("{\"title\":\"x\"", today) is TaskDraftResult.Failed)
    }

    @Test
    fun `escaped quotes inside strings survive`() {
        val r = parsed("""{"title":"آزمون \"مدار\""}""")
        assertEquals("آزمون \"مدار\"", r.title)
    }
}
