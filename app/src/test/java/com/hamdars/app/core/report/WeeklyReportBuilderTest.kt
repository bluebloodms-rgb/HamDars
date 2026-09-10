package com.hamdars.app.core.report

import com.hamdars.app.data.db.Habit
import com.hamdars.app.data.db.HabitCheck
import com.hamdars.app.data.db.StudyLog
import com.hamdars.app.data.db.Task
import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class WeeklyReportBuilderTest {

    @Test
    fun `week range for Thursday is the current Sat to Fri`() {
        // 2026-09-10 is Thursday (Jalali 19 Shahrivar 1405).
        val (sat, fri) = WeeklyReportBuilder.weekRange(LocalDate.of(2026, 9, 10))
        assertEquals(LocalDate.of(2026, 9, 5), sat)  // Saturday
        assertEquals(LocalDate.of(2026, 9, 11), fri) // Friday
    }

    @Test
    fun `minutes by course and task counts`() {
        val today = LocalDate.of(2026, 9, 10) // within week 09-05..09-11
        val logs = listOf(
            StudyLog(date = "2026-09-07", courseId = 1, minutes = 50, source = "POMODORO"),
            StudyLog(date = "2026-09-08", courseId = 1, minutes = 25, source = "POMODORO"),
            StudyLog(date = "2026-09-08", courseId = 2, minutes = 40, source = "MANUAL"),
            StudyLog(date = "2026-09-03", courseId = 1, minutes = 999, source = "POMODORO"), // outside
        )
        val tasks = listOf(
            Task(title = "a", type = "ASSIGNMENT", dueAt = "2026-09-09T12:00", priority = "HIGH",
                estimateMinutes = 60, status = "DONE", createdAt = "2026-09-08T10:00"),
            Task(title = "b", type = "OTHER", dueAt = "2026-09-10T12:00", priority = "LOW",
                estimateMinutes = 30, status = "TODO", createdAt = "2026-09-09T10:00"),
            Task(title = "c", type = "OTHER", dueAt = "2026-08-30T12:00", priority = "LOW",
                estimateMinutes = 30, status = "TODO", createdAt = "2026-08-28T10:00"), // created outside week
        )
        val r = WeeklyReportBuilder.build(today, logs, tasks, emptyList(), emptyList())
        assertEquals(75, r.minutesByCourse[1]!!)
        assertEquals(40, r.minutesByCourse[2]!!)
        assertEquals(2, r.tasksCreated)   // a (09-08) and b (09-09); c created 08-28 outside
        assertEquals(1, r.tasksCompleted) // only a is DONE
    }

    @Test
    fun `habit streak and percent`() {
        val today = LocalDate.of(2026, 9, 10) // Sat 09-05 .. Fri 09-11
        val habit = Habit(id = 1, name = "ورزش", targetPerWeek = 7)
        // Checks: Mon, Tue, Wed, Thu (consecutive -> streak 4; 4/7 days = 57%)
        val checks = listOf(
            HabitCheck(habitId = 1, date = "2026-09-07"),
            HabitCheck(habitId = 1, date = "2026-09-08"),
            HabitCheck(habitId = 1, date = "2026-09-09"),
            HabitCheck(habitId = 1, date = "2026-09-10"),
        )
        val r = WeeklyReportBuilder.build(today, emptyList(), emptyList(), listOf(habit), checks, null)
        assertEquals(4, r.habitStreaks[1]!!)
        assertEquals(57, r.habitPercent[1]!!)
    }
}