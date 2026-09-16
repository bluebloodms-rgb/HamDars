package com.hamdars.app.ai.parse

import com.hamdars.app.core.format.toLatinDigits
import com.hamdars.app.core.model.TaskPriority
import com.hamdars.app.core.model.TaskType
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/** Result of parsing an AI draft: always safe to render, never crashes. */
sealed class TaskDraftResult {
    data class Parsed(
        val title: String,
        val type: TaskType?,
        val dueAt: LocalDateTime?,
        val priority: TaskPriority?,
        val estimateMinutes: Int?,
        val courseName: String?,
        val notes: String?,
    ) : TaskDraftResult()

    object Failed : TaskDraftResult()
}

/**
 * Lenient parser for the AI model's JSON reply (AI execution doc §11 phase 5).
 * Accepts raw JSON / fenced JSON / JSON with surrounding prose. Any invalid
 * enum or date becomes null instead of throwing — parsing NEVER crashes.
 */
object TaskDraftParser {

    fun parse(raw: String, today: LocalDate): TaskDraftResult {
        val obj = JsonLite.firstObject(raw) ?: return TaskDraftResult.Failed
        val m = JsonLite.flatObject(obj)
        val title = m["title"]?.trim().orEmpty()
        if (title.isEmpty()) return TaskDraftResult.Failed

        val type = m["type"]?.trim()?.let { t -> TaskType.entries.firstOrNull { it.name.equals(t, true) } }
        val priority = m["priority"]?.trim()?.let { p -> TaskPriority.entries.firstOrNull { it.name.equals(p, true) } }
        val estimate = m["estimateMinutes"]?.toLatinDigits()?.trim()?.toIntOrNull()?.takeIf { it > 0 }
        val courseName = m["courseName"]?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", true) }
        val notes = m["notes"]?.trim()?.takeIf { it.isNotEmpty() && !it.equals("null", true) }
        val dueAt = parseDue(m["dueAt"])

        return TaskDraftResult.Parsed(title, type, dueAt, priority, estimate, courseName, notes)
    }

    /** Accepts Jalali ISO like 1404-07-02T14:00 (converter handles leap years). */
    private fun parseDue(raw: String?): LocalDateTime? {
        val v = raw?.toLatinDigits()?.trim().orEmpty()
        if (v.isEmpty() || v.equals("null", true)) return null
        val parts = v.split('T', ' ')
        val datePart = parts.first()
        val timePart = if (parts.size >= 2) parts[1] else ""
        val time = try {
            if (timePart.isEmpty()) LocalTime.of(23, 59)
            else LocalTime.parse(timePart.take(5))
        } catch (e: Exception) {
            return null
        }
        val segments = datePart.split('-')
        if (segments.size != 3) return null
        val jy = segments[0].toIntOrNull() ?: return null
        val jm = segments[1].toIntOrNull() ?: return null
        val jd = segments[2].toIntOrNull() ?: return null
        return try {
            LocalDateTime.of(com.hamdars.app.core.time.JalaliDate.toGregorian(jy, jm, jd), time)
        } catch (e: Exception) {
            null
        }
    }
}
