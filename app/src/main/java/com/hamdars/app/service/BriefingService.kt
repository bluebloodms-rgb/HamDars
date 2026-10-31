package com.hamdars.app.service

import com.hamdars.app.core.chelleh.ChellehEngine
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.core.time.JalaliDate
import com.hamdars.app.data.db.ChellehDao
import com.hamdars.app.data.db.CourseDao
import com.hamdars.app.data.db.HabitDao
import com.hamdars.app.data.db.SessionDao
import com.hamdars.app.data.db.TaskDao
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Slice 6 daily briefing: one Persian paragraph-card summarizing today's
 * classes, deadlines, habit status and Chelleh progress. Local template only
 * — no AI, no network, and STRICTLY read-only (the Chelleh lines use the
 * lazy [ChellehService.computeEvaluation] projection, never evaluateAll).
 */
@Singleton
class BriefingService @Inject constructor(
    private val sessionDao: SessionDao,
    private val courseDao: CourseDao,
    private val taskDao: TaskDao,
    private val habitDao: HabitDao,
    private val chellehDao: ChellehDao,
    private val chellehService: ChellehService,
    private val clock: AppClock,
) {
    data class Briefing(val lines: List<String>) {
        val isEmpty: Boolean get() = lines.isEmpty()
    }

    suspend fun build(): Briefing {
        val today = clock.today()
        val nowIso = clock.now().toString()
        val todayIso = today.toString()
        val lines = mutableListOf<String>()

        // 1) Today's classes with start times.
        val courses = courseDao.allOrdered().associateBy { it.id }
        val sessions = sessionDao.byDay(JalaliDate.iranDayOfWeek(today))
        if (sessions.isNotEmpty()) {
            val list = sessions.joinToString("، ") { s ->
                "${courses[s.courseId]?.name ?: "؟"} ساعت ${PersianDigits.time(s.startMinute)}"
            }
            lines += "کلاس‌ها: $list"
        }

        // 2) Deadlines: due today first, then the overdue count.
        val open = taskDao.openTasks()
        val dueToday = open.filter { it.dueAt.substringBefore("T") == todayIso }
        if (dueToday.isNotEmpty()) {
            val first = dueToday.take(2).joinToString("، ") { t ->
                "${t.title} (${PersianDigits.time(dueMinute(t.dueAt))})"
            }
            val more = dueToday.size - 2
            lines += "مهلت امروز: $first" + if (more > 0) " و ${PersianDigits.num(more)} مورد دیگر" else ""
        }
        val overdue = open.count { it.dueAt < nowIso }
        if (overdue > 0) {
            lines += "${PersianDigits.num(overdue)} تسک عقب‌افتاده داری"
        }

        // 3) Habits: checked today vs total.
        val habits = habitDao.all()
        if (habits.isNotEmpty()) {
            val checked = habitDao.checksForDate(todayIso).map { it.habitId }.toSet()
            lines += "عادت‌ها: ${PersianDigits.num(checked.size)} از ${PersianDigits.num(habits.size)} امروز انجام شد"
        }

        // 4) Chelleh progress — the lazy, write-free projection (BUG-005).
        for (habit in chellehDao.activeHabits()) {
            val chelleh = chellehDao.activeChelleh(habit.id) ?: continue
            val day = ChellehEngine.dayNumber(
                ChellehEngine.ChellehState(
                    id = chelleh.id, attempt = chelleh.attempt, number = chelleh.number,
                    smallValue = chelleh.smallValue, specialValue = chelleh.specialValue,
                    emergencyValue = chelleh.emergencyValue,
                    startDate = java.time.LocalDate.parse(chelleh.startDate), status = chelleh.status,
                ),
                today,
            ).coerceIn(1, ChellehEngine.CHELLEH_DAYS)
            val lazy = runCatching { chellehService.computeEvaluation(habit.id) }.getOrNull()
            lines += when (lazy) {
                is ChellehEngine.RolloverResult.Failed ->
                    "چله «${habit.name}» طبق ارزیابی ناتمام مونه — بازش کن تا دور بعدی شروع شود"
                is ChellehEngine.RolloverResult.Completed ->
                    "چله «${habit.name}» تکمیل شده — برای شروع چله بعدی بازش کن"
                else ->
                    "چله «${habit.name}»: روز ${PersianDigits.num(day)} از ${PersianDigits.num(ChellehEngine.CHELLEH_DAYS)}"
            }
        }

        return Briefing(lines)
    }

    private fun dueMinute(dueAt: String): Int = try {
        val t = java.time.LocalDateTime.parse(dueAt)
        t.hour * 60 + t.minute
    } catch (e: Exception) {
        0
    }
}
