package com.hamdars.app.core.report

import com.hamdars.app.core.time.JalaliDate
import com.hamdars.app.data.db.Habit
import com.hamdars.app.data.db.HabitCheck
import com.hamdars.app.data.db.StudyLog
import com.hamdars.app.data.db.Task
import java.time.LocalDate

/** Aggregated weekly report data (§4.6). Pure Kotlin — unit-testable. */
data class WeeklyReport(
    /** Study minutes grouped by courseId. */
    val minutesByCourse: Map<Long, Int> = emptyMap(),
    val tasksCompleted: Int = 0,
    val tasksCreated: Int = 0,
    val tasksMissed: Int = 0,
    /** Current streak (consecutive days up to the week's end). */
    val habitStreaks: Map<Long, Int> = emptyMap(),
    val habitPercent: Map<Long, Int> = emptyMap(),
)

/**
 * Computes the weekly report for the Jalali (Sat..Fri) week containing [today].
 * All dates are handled in the Gregorian domain of the stored ISO strings.
 */
object WeeklyReportBuilder {

    /** Saturday..Friday of the week containing [today], as Gregorian dates. */
    fun weekRange(today: LocalDate): Pair<LocalDate, LocalDate> {
        val dow = (today.dayOfWeek.value + 1) % 7 // 0=Sat..6=Fri (Iranian)
        val sat = today.minusDays(dow.toLong())
        return sat to sat.plusDays(6)
    }

    fun build(
        today: LocalDate,
        studyLogs: List<StudyLog>,
        tasks: List<Task>,
        habits: List<Habit>,
        checks: List<HabitCheck>,
        courseIfNull: Long? = null,
    ): WeeklyReport {
        val (sat, fri) = weekRange(today)
        val from = sat.toString()
        val to = fri.toString()

        val minutesByCourse = mutableMapOf<Long, Int>()
        studyLogs.filter { it.date >= from && it.date <= to }.forEach { log ->
            val key = log.courseId ?: 0L
            minutesByCourse.merge(key, log.minutes, Int::plus)
        }

        val tasksInWeek = tasks.filter { t -> t.createdAt.substring(0, 10) >= from && t.createdAt.substring(0, 10) <= to }
        val doneInWeek = tasksInWeek.count { t -> t.status == "DONE" }
        val missedInWeek = tasksInWeek.count { t ->
            t.status != "DONE" && t.dueAt.substring(0, 10) < sat.toString() || (t.dueAt >= from && t.dueAt <= to && t.status != "DONE")
        }

        // Habit streaks: consecutive checked days ending at the most recent
        // checked day in this week (current streak); percent of target met.
        val checkByHabit = checks.groupBy { it.habitId }
        val streaks = mutableMapOf<Long, Int>()
        val percent = mutableMapOf<Long, Int>()
        habits.forEach { h ->
            val checked = checkByHabit[h.id].orEmpty().map { it.date }.toSet()
            // Most recent checked day in the week (back from Friday).
            var latest: LocalDate? = null
            for (d in 0..6) {
                val day = fri.minusDays(d.toLong())
                if (day < sat) break
                if (day.toString() in checked) { latest = day; break }
            }
            var streak = 0
            if (latest != null) {
                var cur: LocalDate = latest
                while (cur >= sat && cur.toString() in checked) {
                    streak += 1
                    cur = cur.minusDays(1)
                }
            }
            streaks[h.id] = streak
            val target = h.targetPerWeek.coerceAtMost(7)
            val actual = (0..6).count { i -> (sat.plusDays(i.toLong()).toString()) in checked }
            percent[h.id] = if (target <= 0) 0 else (actual * 100 / target)
        }

        return WeeklyReport(
            minutesByCourse = minutesByCourse,
            tasksCompleted = doneInWeek,
            tasksCreated = tasksInWeek.size,
            tasksMissed = missedInWeek,
            habitStreaks = streaks,
            habitPercent = percent,
        )
    }
}