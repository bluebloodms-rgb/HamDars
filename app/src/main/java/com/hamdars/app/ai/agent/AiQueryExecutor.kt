package com.hamdars.app.ai.agent

import com.google.gson.JsonObject
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.report.WeeklyReportBuilder
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.CourseDao
import com.hamdars.app.data.db.HabitDao
import com.hamdars.app.data.db.SessionDao
import com.hamdars.app.data.db.StudyLogDao
import com.hamdars.app.data.db.TaskDao
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Read-only tools. Nothing here mutates, so nothing here needs a confirmation.
 *
 * DAO **reads** are used directly, which is the same split `webremote/WebApi.kt`
 * already draws: reads go to the DAO, writes go through a service. The rule that
 * matters is that a write never bypasses a service, because the services own
 * validation and the alarm side effects.
 *
 * All formatting is Persian, with Persian digits, and every result is bounded —
 * an agent that answers with 400 task rows has not answered.
 */
@Singleton
class AiQueryExecutor @Inject constructor(
    private val taskDao: TaskDao,
    private val courseDao: CourseDao,
    private val sessionDao: SessionDao,
    private val studyLogDao: StudyLogDao,
    private val habitDao: HabitDao,
    private val vocabQueries: VocabQueries,
    private val clock: AppClock,
) {

    /** Hard cap on rows in any answer. The UI is a chat line, not a table. */
    private val maxRows = 12

    suspend fun run(tool: AiTool, params: JsonObject): ActionResult {
        val args = ToolArgs(params)
        return try {
            when (tool) {
                AiTool.GET_TODAY -> today()
                AiTool.LIST_TASKS -> listTasks(args.optionalBoolean("onlyOverdue"))
                AiTool.GET_COURSE_INFO -> courseInfo(args.requiredLong("courseId"))
                AiTool.GET_WEEKLY_REPORT -> weeklyReport()
                AiTool.GET_VOCAB_PROGRESS -> vocabProgress(args.optionalLong("deckId"))
                // Reached only if a caller ignores AiTool.mutates; refusing is
                // the whole reason the two executors are separate types.
                else -> ActionResult.Error(
                    "این عملیات نیاز به تایید دارد",
                    ErrorKind.REJECTED,
                )
            }
        } catch (e: ToolArgError) {
            ActionResult.Error("ورودی «${e.field}» درست نیست", ErrorKind.BAD_PARAMS)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            ActionResult.Error("نشد؛ دوباره بزن", ErrorKind.UNEXPECTED)
        }
    }

    private suspend fun today(): ActionResult {
        val t = clock.today()
        val open = taskDao.openTasks()
        val due = open.filter { it.dueAt.startsWith(t.toString()) }
        val todaySessions = sessionDao.byDay((t.dayOfWeek.value + 1) % 7)
        val rows = buildList {
            if (due.isEmpty()) {
                add("کار" to "برای امروز چیزی ثبت نشده")
            } else {
                due.take(maxRows).forEach { add(it.title to PersianDigits.toPersian(it.dueAt)) }
                if (due.size > maxRows) add("…" to "${PersianDigits.num(due.size - maxRows)} کار دیگر")
            }
        }
        return ActionResult.Success(
            message = "امروز ${PersianDigits.num(due.size)} کار داری و ${PersianDigits.num(todaySessions.size)} کلاس.",
            data = rows,
        )
    }

    private suspend fun listTasks(onlyOverdue: Boolean): ActionResult {
        val t = clock.today()
        var open = taskDao.openTasks()
        if (onlyOverdue) open = open.filter { it.dueAt.substring(0, 10) < t.toString() }
        if (open.isEmpty()) {
            return ActionResult.Success(
                message = if (onlyOverdue) "هیچ کار عقب‌افتاده‌ای نداری." else "کار بازی نداری.",
            )
        }
        val rows = open.take(maxRows).map { task ->
            task.title to "${PersianDigits.toPersian(task.dueAt)} · ${priorityFa(task.priority)}"
        }
        val extra = if (open.size > maxRows) listOf("…" to "${PersianDigits.num(open.size - maxRows)} کار دیگر") else emptyList()
        return ActionResult.Success(
            message = "${PersianDigits.num(open.size)} کار باز داری.",
            data = rows + extra,
        )
    }

    private suspend fun courseInfo(courseId: Long): ActionResult {
        val course = courseDao.byId(courseId)
            ?: return ActionResult.Error("چنین درسی نداری", ErrorKind.NOT_FOUND)
        val sessions = sessionDao.all().filter { it.courseId == courseId }
        val open = taskDao.openTasks().filter { it.courseId == courseId }
        val rows = buildList {
            add("اهمیت" to PersianDigits.num(course.importance))
            add("سختی" to PersianDigits.num(course.difficulty))
            if (course.volumePages > 0) add("حجم" to "${PersianDigits.num(course.volumePages)} صفحه")
            add("کلاس‌ها" to if (sessions.isEmpty()) "—" else "${PersianDigits.num(sessions.size)} جلسه")
            add("کارهای باز" to PersianDigits.num(open.size))
        }
        val taskRows = open.take(6).map { it.title to PersianDigits.toPersian(it.dueAt) }
        return ActionResult.Success(
            message = "درس «${course.name}»: ${PersianDigits.num(sessions.size)} کلاس و ${PersianDigits.num(open.size)} کار باز.",
            data = rows + taskRows,
        )
    }

    private suspend fun weeklyReport(): ActionResult {
        val t = clock.today()
        val (sat, fri) = WeeklyReportBuilder.weekRange(t)
        val logs = studyLogDao.between(sat.toString(), fri.toString())
        val report = WeeklyReportBuilder.build(
            today = t,
            studyLogs = logs,
            tasks = taskDao.all(),
            habits = habitDao.all(),
            checks = habitDao.allChecks(),
        )
        val totalMinutes = report.minutesByCourse.values.sum()
        return ActionResult.Success(
            message = "این هفته ${PersianDigits.num(totalMinutes)} دقیقه مطالعه کردی.",
            data = listOf(
                "ساخته" to PersianDigits.num(report.tasksCreated),
                "تمام‌شده" to PersianDigits.num(report.tasksCompleted),
                "عقب‌افتاده" to PersianDigits.num(report.tasksMissed),
                "بازه" to "${jalaliRangeFa(sat, fri)}",
            ),
        )
    }

    private suspend fun vocabProgress(deckId: Long?): ActionResult {
        val summaries = vocabQueries.deckSummaries()
        if (summaries.isEmpty()) return ActionResult.Success("هنوز دستهٔ واژگانی نساخته‌ای.")
        val wanted = if (deckId == null) summaries else summaries.filter { it.deck.id == deckId }
        if (wanted.isEmpty()) return ActionResult.Error("چنین دسته‌ای نداری", ErrorKind.NOT_FOUND)
        val rows = wanted.take(maxRows).map {
            it.deck.name to "${PersianDigits.num(it.readyCount)} آمادهٔ مرور"
        }
        val ready = wanted.sumOf { it.readyCount }
        return ActionResult.Success(
            message = "${PersianDigits.num(ready)} کارت آمادهٔ مرور داری.",
            data = rows,
        )
    }

    /**
     * The week range in Jalali, matching what `WeeklyReportScreen`'s own header
     * prints. The agent must not answer in Gregorian while the screen the user
     * is looking at says «۴ مهر تا ۱۰ مهر» — two different calendars for the same
     * week is worse than either one alone.
     */
    private fun jalaliRangeFa(sat: LocalDate, fri: LocalDate): String {
        val a = com.hamdars.app.core.time.JalaliDate.fromGregorian(sat)
        val b = com.hamdars.app.core.time.JalaliDate.fromGregorian(fri)
        val left = "${PersianDigits.num(a.jd)} ${a.monthName}"
        val right = "${PersianDigits.num(b.jd)} ${b.monthName}"
        return if (a.jy == b.jy) "$left تا $right" else "$left تا $right ${PersianDigits.num(b.jy)}"
    }

    private fun priorityFa(priority: String): String = when (priority) {
        "HIGH" -> "بالا"
        "LOW" -> "کم"
        else -> "متوسط"
    }
}
