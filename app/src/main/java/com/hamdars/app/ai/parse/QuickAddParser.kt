package com.hamdars.app.ai.parse

import com.hamdars.app.core.format.toLatinDigits
import com.hamdars.app.core.model.TaskPriority
import com.hamdars.app.core.model.TaskType
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

/**
 * Rule-based Persian quick-add (original PRD §8, reused as the always-on
 * fallback of the AI quick-add bar — AI execution doc §7). Plain regex /
 * keyword matching only: هرگز کرش نمی‌کند؛ هر چه نشناخت دست‌نخورده برمی‌گردد.
 *
 * Understands: امروز / فردا / پس‌فردا / weekday names (شنبه..جمعه),
 * Jalali month-days («۲۱ آبان», «اول فروردین», optional year «۱۴۰۴»),
 * «ساعت ۱۴» / «ساعت ۱۴:۳۰» / «۱۴:۳۰», آزمون(=EXAM, a dated event) /
 * تکلیف(تمرین) / گزارش کار / پروژه, و برچسب فوریت «فوری/مهم».
 */
object QuickAddParser {

    private val WEEKDAYS = mapOf(
        "شنبه" to DayOfWeek.SATURDAY,
        "یکشنبه" to DayOfWeek.SUNDAY, "یک‌شنبه" to DayOfWeek.SUNDAY,
        "دوشنبه" to DayOfWeek.MONDAY,
        "سه‌شنبه" to DayOfWeek.TUESDAY, "سه شنبه" to DayOfWeek.TUESDAY, "سهشنبه" to DayOfWeek.TUESDAY,
        "چهارشنبه" to DayOfWeek.WEDNESDAY,
        "پنجشنبه" to DayOfWeek.THURSDAY, "پنج‌شنبه" to DayOfWeek.THURSDAY, "پنج شنبه" to DayOfWeek.THURSDAY,
        "جمعه" to DayOfWeek.FRIDAY,
    )

    private val TYPES = listOf(
        "گزارش کار" to TaskType.LAB_REPORT,
        "آزمون" to TaskType.EXAM,
        "امتحان" to TaskType.EXAM,
        "تکلیف" to TaskType.ASSIGNMENT,
        "تمرین" to TaskType.ASSIGNMENT,
        "پروژه" to TaskType.PROJECT,
    )

    private val JALALI_MONTHS = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند",
    )

    /**
     * Returns a partially-filled draft result. Fields the sentence doesn't
     * mention stay null (title falls back to the cleaned sentence itself).
     */
    fun parse(sentence: String, today: LocalDate): TaskDraftResult.Parsed? {
        val cleaned = sentence.trim().replace('\u064a', 'ی').replace('\u0643', 'ک')
        if (cleaned.isEmpty()) return null
        var rest = cleaned

        // ---- date ----
        // Jalali month-day first («۲۱ آبان», «اول فروردین», «۲۱ آبان ۱۴۰۴»):
        // an exam/day without a deadline belongs on the calendar, not today.
        val monthDay = parseJalaliMonthDay(rest, today)
        val date: LocalDate = if (monthDay != null) {
            rest = monthDay.first
            monthDay.second
        } else when {
            rest.contains("پس‌فردا") || rest.contains("پسفردا") || rest.contains("پس فردا") -> {
                rest = rest.replace("پس‌فردا", "").replace("پسفردا", "").replace("پس فردا", "")
                today.plusDays(2)
            }
            rest.contains("فردا") -> { rest = rest.replace("فردا", ""); today.plusDays(1) }
            rest.contains("امروز") -> { rest = rest.replace("امروز", ""); today }
            else -> {
                val wd = WEEKDAYS.entries.sortedByDescending { it.key.length }.firstOrNull { rest.contains(it.key) }
                if (wd != null) {
                    rest = rest.replace(wd.key, "")
                    var d = today.plusDays(1)
                    while (d.dayOfWeek != wd.value) d = d.plusDays(1)
                    d
                } else today
            }
        }

        // ---- time — «ساعت ۱۴» یا «۱۴:۳۰» (bare numbers in the title are NOT eaten) ----
        var time: LocalTime = LocalTime.of(23, 59)
        val hourRegex = Regex("ساعت\\s*(\\d{1,2})(?::(\\d{2}))?")
        val colonRegex = Regex("(\\d{1,2}):(\\d{2})")
        val normalizedTime = rest.toLatinDigits()
        val timeMatch = hourRegex.find(normalizedTime) ?: colonRegex.find(normalizedTime)
        timeMatch?.let { m ->
            val h = m.groupValues[1].toIntOrNull()?.takeIf { it in 0..23 } ?: return@let
            val min = m.groupValues[2].toIntOrNull()?.takeIf { it in 0..59 } ?: 0
            rest = rest.removeRange(m.range)
            time = LocalTime.of(h, min)
        }

        // ---- type ----
        var type: TaskType? = null
        for ((kw, t) in TYPES) {
            if (rest.contains(kw)) {
                type = t
                rest = rest.replace(kw, " ")
                break
            }
        }

        // ---- priority ----
        val priority: TaskPriority? = when {
            rest.contains("فوری") || rest.contains("مهم") -> { rest = rest.replace("فوری", " ").replace("مهم", " "); TaskPriority.HIGH }
            else -> null
        }

        val title = rest.replace(Regex("\\s+"), " ").trim().trim('،', ',').ifEmpty { cleaned.trim() }
        return TaskDraftResult.Parsed(
            title = title,
            type = type,
            dueAt = LocalDateTime.of(date, time),
            priority = priority,
            estimateMinutes = null,
            courseName = null,
            notes = null,
        )
    }

    /**
     * Finds «day month [year]» in Jalali («۲۱ آبان», «اول فروردین»,
     * «۲۱ آبان ۱۴۰۴»). Returns (remaining text, gregorian date) or null.
     * No year → this year's occurrence if still ahead, else next year.
     * Day is clamped to the month length (e.g. ۳۰ اسفند in a common year
     * becomes ۲۹ اسفند) instead of failing. Never throws.
     */
    private fun parseJalaliMonthDay(rest: String, today: LocalDate): Pair<String, LocalDate>? {
        val months = JALALI_MONTHS.joinToString("|")
        val m = Regex("(اول|\\d{1,2})\\s*($months)(?:\\s+(\\d{4}))?").find(rest.toLatinDigits()) ?: return null
        val day = if (m.groupValues[1] == "اول") 1 else m.groupValues[1].toIntOrNull() ?: return null
        val month = JALALI_MONTHS.indexOf(m.groupValues[2]) + 1
        if (month < 1) return null
        val todayJ = com.hamdars.app.core.time.JalaliDate.fromGregorian(today)
        val year = m.groupValues[3].toIntOrNull() ?: todayJ.jy
        val len = monthLength(year, month)
        val jd = day.coerceIn(1, len)
        var date = runCatching {
            com.hamdars.app.core.time.JalaliDate.toGregorian(year, month, jd)
        }.getOrNull() ?: return null
        if (m.groupValues[3].isEmpty() && date.isBefore(today)) {
            date = runCatching {
                com.hamdars.app.core.time.JalaliDate.toGregorian(year + 1, month, jd)
            }.getOrNull() ?: return null
        }
        return rest.removeRange(m.range) to date
    }

    private fun monthLength(jy: Int, jm: Int): Int =
        com.hamdars.app.core.time.JalaliDate.daysInMonth(jy, jm)
}
