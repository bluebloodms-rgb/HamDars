package com.hamdars.app.webremote

import android.content.Context
import android.os.SystemClock
import com.hamdars.app.ai.AiAssistant
import com.hamdars.app.ai.parse.TaskDraftResult
import com.hamdars.app.ai.provider.AiMode
import com.hamdars.app.ai.settings.AiSettingsRepository
import com.hamdars.app.core.model.BiteKind
import com.hamdars.app.core.model.TaskPriority
import com.hamdars.app.core.model.TaskStatus
import com.hamdars.app.core.model.TaskType
import com.hamdars.app.core.report.WeeklyReportBuilder
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.core.time.JalaliDate
import com.hamdars.app.data.db.ChellehDao
import com.hamdars.app.data.db.Course
import com.hamdars.app.data.db.CourseDao
import com.hamdars.app.data.db.Habit
import com.hamdars.app.data.db.HabitCheck
import com.hamdars.app.data.db.HabitDao
import com.hamdars.app.data.db.PlanChunk
import com.hamdars.app.data.db.PlanDao
import com.hamdars.app.data.db.Session
import com.hamdars.app.data.db.SessionDao
import com.hamdars.app.data.db.StudyLogDao
import com.hamdars.app.data.db.Task
import com.hamdars.app.data.db.TaskDao
import com.hamdars.app.service.BackupService
import com.hamdars.app.service.ChellehService
import com.hamdars.app.service.PlanService
import com.hamdars.app.service.PomodoroService
import com.hamdars.app.service.PomodoroState
import com.hamdars.app.service.TaskDraft
import com.hamdars.app.service.TaskService
import com.hamdars.app.ui.screens.ai.errorFa
import dagger.hilt.android.qualifiers.ApplicationContext
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

/** Raw file payload (backup download): bypasses the JSON envelope. */
data class FileDownload(val name: String, val bytes: ByteArray)

/**
 * All `/api/{endpoint}` implementations. Every mutation reuses the same
 * services + validation as the on-device UI, so invariants (reminders,
 * chelleh rules, suggestion-free direct saves) hold for browser edits too.
 * Nothing here touches the AI key: quick-add runs server-side like the app.
 */
@Singleton
class WebApi @Inject constructor(
    @ApplicationContext private val ctx: Context,
    private val clock: AppClock,
    private val taskService: TaskService,
    private val taskDao: TaskDao,
    private val courseService: com.hamdars.app.service.CourseService,
    private val habitService: com.hamdars.app.service.HabitService,
    private val chellehDao: ChellehDao,
    private val chellehService: ChellehService,
    private val planDao: PlanDao,
    private val planService: PlanService,
    private val studyLogDao: StudyLogDao,
    private val assistant: AiAssistant,
    private val aiSettings: AiSettingsRepository,
    private val backup: BackupService,
) : WebHandler {

    override suspend fun handle(
        method: String,
        segments: List<String>,
        query: Map<String, String>,
        body: Map<String, Any?>,
    ): Any? {
        if (segments.isEmpty()) throw WebException(404, "چنین نشانی‌ای وجود ندارد")
        // BUG-014 boundary: services validate with Persian IllegalArgumentExceptions;
        // for an HTTP caller that is a 400, never a 500.
        return try {
            dispatch(method, segments, query, body)
        } catch (e: IllegalArgumentException) {
            throw WebException(400, e.message ?: "درخواست نامعتبر است")
        }
    }

    private suspend fun dispatch(
        method: String,
        segments: List<String>,
        query: Map<String, String>,
        body: Map<String, Any?>,
    ): Any? {
        return when (segments[0]) {
            "status" -> get(method) { status() }
            "today" -> get(method) { today() }
            "tasks" -> when {
                segments.size == 1 && method == "GET" -> taskList(query["status"])
                segments.size == 1 && method == "POST" -> taskCreate(body)
                segments.size == 2 && method == "PATCH" -> taskUpdate(id(segments[1]), body)
                segments.size == 2 && method == "DELETE" -> taskDelete(id(segments[1]))
                else -> throw WebException(404, "چنین نشانی‌ای وجود ندارد")
            }
            "parse" -> post(method) {
                parse(body)
            }
            "courses" -> when {
                segments.size == 1 && method == "GET" -> courseService.courses().map { courseMap(it) }
                segments.size == 1 && method == "POST" -> courseCreate(body)
                segments.size == 2 && method == "PATCH" -> courseUpdate(id(segments[1]), body)
                segments.size == 2 && method == "DELETE" -> courseDelete(id(segments[1]))
                segments.size == 3 && segments[2] == "sessions" && method == "GET" ->
                    sessionsFor(id(segments[1])).map { sessionMap(it, null) }
                segments.size == 3 && segments[2] == "sessions" && method == "POST" ->
                    sessionCreate(id(segments[1]), body)
                else -> throw WebException(404, "چنین نشانی‌ای وجود ندارد")
            }
            "sessions" -> when {
                segments.size == 2 && method == "DELETE" -> sessionDelete(id(segments[1]))
                else -> throw WebException(404, "چنین نشانی‌ای وجود ندارد")
            }
            "habits" -> when {
                segments.size == 1 && method == "GET" -> habitList()
                segments.size == 1 && method == "POST" -> habitCreate(body)
                segments.size == 2 && method == "PATCH" -> habitUpdate(id(segments[1]), body)
                segments.size == 2 && method == "DELETE" -> habitDelete(id(segments[1]))
                segments.size == 3 && segments[2] == "check" && method == "POST" ->
                    habitCheck(id(segments[1]), body["done"] as? Boolean ?: true)
                else -> throw WebException(404, "چنین نشانی‌ای وجود ندارد")
            }
            "growth" -> when {
                segments.size == 1 && method == "GET" -> growthList()
                segments.size == 3 && segments[2] == "checkin" && method == "POST" ->
                    growthCheckIn(id(segments[1]), (body["kind"] as? String).orEmpty())
                segments.size == 3 && segments[2] == "checkin" && method == "DELETE" ->
                    growthUncheck(id(segments[1]))
                else -> throw WebException(404, "چنین نشانی‌ای وجود ندارد")
            }
            "pomodoro" -> when {
                segments.size == 1 && method == "GET" -> pomoStatus()
                segments.size == 1 && method == "POST" -> pomoAction(body)
                else -> throw WebException(404, "چنین نشانی‌ای وجود ندارد")
            }
            "report" -> get(method) { report() }
            "backup" -> get(method) {
                FileDownload("hamdars-backup-${clock.today()}.json", backup.exportJson().toByteArray())
            }
            "plan" -> when {
                segments.size == 1 && method == "GET" ->
                    planFor(query["date"]?.takeIf { it.isNotBlank() } ?: clock.today().toString())
                segments.size == 2 && segments[1] == "generate" && method == "POST" ->
                    planGenerate((body["scope"] as? String).orEmpty())
                else -> throw WebException(404, "چنین نشانی‌ای وجود ندارد")
            }
            else -> throw WebException(404, "چنین نشانی‌ای وجود ندارد")
        }
    }

    // ---- guardrails ----

    private inline fun <T> get(method: String, block: () -> T): T {
        if (method != "GET") throw WebException(405, "این روش پشتیبانی نمی‌شود")
        return block()
    }

    private inline fun <T> post(method: String, block: () -> T): T {
        if (method != "POST") throw WebException(405, "این روش پشتیبانی نمی‌شود")
        return block()
    }

    private fun id(raw: String): Long = raw.toLongOrNull()?.takeIf { it > 0 }
        ?: throw WebException(400, "شناسه نامعتبر است")

    private fun reqStr(body: Map<String, Any?>, key: String, what: String): String {
        val v = (body[key] as? String)?.trim()
        if (v.isNullOrEmpty()) throw WebException(400, "$what نمی‌تواند خالی باشد")
        return v
    }

    private fun num(body: Map<String, Any?>, key: String): Long? =
        (body[key] as? Number)?.toLong()
            ?: (body[key] as? String)?.toLongOrNull()

    private fun parseDueAt(raw: String): LocalDateTime = try {
        if ("T" in raw) LocalDateTime.parse(raw) else LocalDate.parse(raw).atStartOfDay()
    } catch (e: Exception) {
        throw WebException(400, "زمان کار نامعتبر است")
    }

    private fun parseDate(raw: String): LocalDate = try {
        LocalDate.parse(raw)
    } catch (e: Exception) {
        throw WebException(400, "تاریخ نامعتبر است")
    }

    // ---- status / today ----

    private suspend fun status(): Map<String, Any?> {
        val today = clock.today()
        return mapOf(
            "todayIso" to today.toString(),
            "todayFa" to todayFa(today),
            "weekdayFa" to JalaliDate.WEEKDAYS[JalaliDate.iranDayOfWeek(today)],
            "openTasks" to taskDao.openTasks().size,
            "courses" to courseService.courses().size,
            "habits" to habitService.habits().size,
            "growth" to chellehDao.allHabits().count { it.status != "ARCHIVED" },
            "pomodoro" to pomoStatus(),
        )
    }

    private suspend fun today(): Map<String, Any?> {
        val today = clock.today()
        val iso = today.toString()
        val courses = courseService.courses().associateBy { it.id }
        val open = taskDao.openTasks().filter { it.dueAt.substring(0, 10) <= iso }
        return mapOf(
            "todayIso" to iso,
            "todayFa" to todayFa(today),
            "weekdayFa" to JalaliDate.WEEKDAYS[JalaliDate.iranDayOfWeek(today)],
            "tasks" to open.map { taskMap(it, courses[it.courseId]?.name) },
            "chunks" to planDao.forDate(iso).map { chunkMap(it, null) },
            "sessions" to courseService.sessionsByDay(JalaliDate.iranDayOfWeek(today)).map {
                sessionMap(it, courses[it.courseId]?.name)
            },
            "pomodoro" to pomoStatus(),
        )
    }

    private fun todayFa(date: LocalDate): String {
        val j = JalaliDate.fromGregorian(date)
        return "${j.jd} ${j.monthName} ${j.jy}"
    }

    // ---- tasks ----

    private suspend fun taskList(status: String?): List<Map<String, Any?>> {
        val courses = courseService.courses().associateBy { it.id }
        val all = taskDao.all()
        val filtered = when (status) {
            "done" -> all.filter { it.status == TaskStatus.DONE.name }
            "all" -> all
            else -> all.filter { it.status != TaskStatus.DONE.name }
        }
        return filtered.map { taskMap(it, courses[it.courseId]?.name) }
    }

    private suspend fun taskCreate(body: Map<String, Any?>): Map<String, Any?> {
        val title = reqStr(body, "title", "عنوان کار")
        val courseId = num(body, "courseId")
        if (courseId != null && courseService.course(courseId) == null) {
            throw WebException(404, "درس پیدا نشد")
        }
        val dueRaw = (body["dueAt"] as? String)?.trim()
            ?: throw WebException(400, "زمان کار مشخص نیست")
        val id = try {
            taskService.createTask(
                TaskDraft(
                    title = title,
                    type = runCatching {
                        TaskType.valueOf(((body["type"] as? String).orEmpty()).ifBlank { "OTHER" })
                    }.getOrDefault(TaskType.OTHER),
                    courseId = courseId,
                    dueAt = parseDueAt(dueRaw),
                    priority = runCatching {
                        TaskPriority.valueOf(((body["priority"] as? String).orEmpty()).ifBlank { "MEDIUM" })
                    }.getOrDefault(TaskPriority.MEDIUM),
                    estimateMinutes = (num(body, "estimateMinutes") ?: 60L).toInt(),
                    notes = (body["notes"] as? String)?.trim()?.takeIf { it.isNotEmpty() },
                ),
            )
        } catch (e: WebException) {
            throw e
        } catch (e: IllegalArgumentException) {
            throw WebException(400, e.message ?: "ورودی نامعتبر است")
        }
        val created = taskDao.byId(id) ?: throw WebException(500, "خطای داخلی")
        return taskMap(created, created.courseId?.let { courseService.course(it)?.name })
    }

    private suspend fun taskUpdate(taskId: Long, body: Map<String, Any?>): Map<String, Any?> {
        var task = taskDao.byId(taskId) ?: throw WebException(404, "کار پیدا نشد")
        (body["done"] as? Boolean)?.let { done ->
            taskService.setStatus(task, done)
            task = taskDao.byId(taskId) ?: throw WebException(500, "خطای داخلی")
            return taskMap(task, task.courseId?.let { courseService.course(it)?.name })
        }
        (body["title"] as? String)?.trim()?.takeIf { it.isNotEmpty() }?.let { task = task.copy(title = it) }
        (body["type"] as? String)?.let {
            task = task.copy(type = runCatching { TaskType.valueOf(it) }.getOrDefault(TaskType.OTHER).name)
        }
        num(body, "courseId")?.let { cid ->
            if (courseService.course(cid) == null) throw WebException(404, "درس پیدا نشد")
            task = task.copy(courseId = cid)
        }
        if (body.containsKey("courseId") && body["courseId"] == null) task = task.copy(courseId = null)
        (body["dueAt"] as? String)?.trim()?.takeIf { it.isNotEmpty() }?.let {
            task = task.copy(dueAt = parseDueAt(it).toString())
        }
        (body["priority"] as? String)?.let {
            task = task.copy(priority = runCatching { TaskPriority.valueOf(it) }.getOrDefault(TaskPriority.MEDIUM).name)
        }
        num(body, "estimateMinutes")?.let { task = task.copy(estimateMinutes = it.toInt()) }
        if (body.containsKey("notes")) {
            task = task.copy(notes = (body["notes"] as? String)?.trim()?.takeIf { it.isNotEmpty() })
        }
        try {
            taskService.updateTask(task)
        } catch (e: IllegalArgumentException) {
            throw WebException(400, e.message ?: "ورودی نامعتبر است")
        }
        return taskMap(task, task.courseId?.let { courseService.course(it)?.name })
    }

    private suspend fun taskDelete(taskId: Long): Map<String, Any?> {
        val task = taskDao.byId(taskId) ?: throw WebException(404, "کار پیدا نشد")
        taskService.deleteTask(task)
        return mapOf("deleted" to taskId)
    }

    private fun taskMap(t: Task, courseName: String?): Map<String, Any?> = mapOf(
        "id" to t.id,
        "title" to t.title,
        "type" to t.type,
        "courseId" to t.courseId,
        "courseName" to courseName,
        "dueAt" to t.dueAt,
        "priority" to t.priority,
        "estimateMinutes" to t.estimateMinutes,
        "status" to t.status,
        "done" to (t.status == TaskStatus.DONE.name),
        "notes" to t.notes,
        "createdAt" to t.createdAt,
    )

    // ---- natural-language parse (quick-add without saving) ----

    private suspend fun parse(body: Map<String, Any?>): Map<String, Any?> {
        val sentence = reqStr(body, "sentence", "متن")
        val rule = assistant.ruleBasedParse(sentence)
        val aiOn = try {
            aiSettings.mode() != AiMode.NONE
        } catch (e: Exception) {
            false
        }
        var refined: TaskDraftResult.Parsed? = null
        var aiError: String? = null
        if (aiOn) {
            try {
                val courses = courseService.courses().map { it.name }
                val bundle = assistant.refineWithAi(sentence, courses)
                refined = bundle.aiRefined
                aiError = bundle.aiError?.let { errorFa(it) }
            } catch (e: Exception) {
                aiError = "خطای شبکه"
            }
        }
        val best = refined ?: rule
        return mapOf(
            "draft" to best?.let { draftMap(it) },
            "aiUsed" to (refined != null),
            "aiError" to aiError,
        )
    }

    private fun draftMap(p: TaskDraftResult.Parsed): Map<String, Any?> = mapOf(
        "title" to p.title,
        "type" to p.type?.name,
        "dueAt" to p.dueAt?.toString(),
        "priority" to p.priority?.name,
        "estimateMinutes" to p.estimateMinutes,
        "courseName" to p.courseName,
        "notes" to p.notes,
    )

    // ---- courses & sessions ----

    private fun courseMap(c: Course): Map<String, Any?> = mapOf(
        "id" to c.id,
        "name" to c.name,
        "professor" to c.professor,
        "color" to c.color,
        "credits" to c.credits,
        "notes" to c.notes,
    )

    private suspend fun courseCreate(body: Map<String, Any?>): Map<String, Any?> {
        val name = reqStr(body, "name", "نام درس")
        val id = courseService.createCourse(
            name = name,
            professor = body["professor"] as? String,
            color = ((body["color"] as? String)?.trim()?.takeIf { it.isNotEmpty() }) ?: "#4a7fa5",
            credits = num(body, "credits")?.toInt(),
            notes = body["notes"] as? String,
        )
        return courseMap(courseService.course(id) ?: throw WebException(500, "خطای داخلی"))
    }

    private suspend fun courseUpdate(courseId: Long, body: Map<String, Any?>): Map<String, Any?> {
        var c = courseService.course(courseId) ?: throw WebException(404, "درس پیدا نشد")
        (body["name"] as? String)?.trim()?.takeIf { it.isNotEmpty() }?.let { c = c.copy(name = it) }
        if (body.containsKey("professor")) {
            c = c.copy(professor = (body["professor"] as? String)?.trim()?.takeIf { it.isNotEmpty() })
        }
        (body["color"] as? String)?.trim()?.takeIf { it.isNotEmpty() }?.let { c = c.copy(color = it) }
        num(body, "credits")?.let { c = c.copy(credits = it.toInt()) }
        if (body.containsKey("notes")) {
            c = c.copy(notes = (body["notes"] as? String)?.trim()?.takeIf { it.isNotEmpty() })
        }
        courseService.updateCourse(c)
        return courseMap(c)
    }

    private suspend fun courseDelete(courseId: Long): Map<String, Any?> {
        courseService.course(courseId) ?: throw WebException(404, "درس پیدا نشد")
        courseService.deleteCourse(courseId)
        return mapOf("deleted" to courseId)
    }

    private suspend fun sessionsFor(courseId: Long): List<Session> {
        courseService.course(courseId) ?: throw WebException(404, "درس پیدا نشد")
        return courseService.sessionsFor(courseId)
    }

    private fun sessionMap(s: Session, courseName: String?): Map<String, Any?> = mapOf(
        "id" to s.id,
        "courseId" to s.courseId,
        "courseName" to courseName,
        "dayOfWeek" to s.dayOfWeek,
        "startMinute" to s.startMinute,
        "endMinute" to s.endMinute,
        "location" to s.location,
        "type" to s.type,
    )

    private suspend fun sessionCreate(courseId: Long, body: Map<String, Any?>): Map<String, Any?> {
        courseService.course(courseId) ?: throw WebException(404, "درس پیدا نشد")
        val day = (num(body, "dayOfWeek") ?: throw WebException(400, "روز کلاس مشخص نیست")).toInt()
        if (day !in 0..6) throw WebException(400, "روز کلاس نامعتبر است")
        val start = (num(body, "startMinute") ?: throw WebException(400, "ساعت شروع مشخص نیست")).toInt()
        val end = (num(body, "endMinute") ?: throw WebException(400, "ساعت پایان مشخص نیست")).toInt()
        if (end <= start) throw WebException(400, "ساعت پایان باید بعد از شروع باشد")
        val id = courseService.createSession(
            courseId = courseId,
            dayOfWeek = day,
            startMinute = start,
            endMinute = end,
            location = body["location"] as? String,
            type = ((body["type"] as? String)?.trim()?.takeIf { it.isNotEmpty() }) ?: "LECTURE",
        )
        val created = courseService.session(id) ?: throw WebException(500, "خطای داخلی")
        return sessionMap(created, courseService.course(courseId)?.name)
    }

    private suspend fun sessionDelete(sessionId: Long): Map<String, Any?> {
        courseService.session(sessionId) ?: throw WebException(404, "کلاس پیدا نشد")
        courseService.deleteSession(sessionId)
        return mapOf("deleted" to sessionId)
    }

    // ---- weekly habits ----

    private suspend fun habitList(): List<Map<String, Any?>> {
        val today = clock.today().toString()
        val checks = habitService.checksForDate(today).associateBy { it.habitId }
        return habitService.habits().map { h ->
            mapOf(
                "id" to h.id,
                "name" to h.name,
                "targetPerWeek" to h.targetPerWeek,
                "doneToday" to (checks[h.id] != null),
            )
        }
    }

    private suspend fun habitCreate(body: Map<String, Any?>): Map<String, Any?> {
        val name = reqStr(body, "name", "نام عادت")
        val target = (num(body, "targetPerWeek") ?: 7L).toInt().coerceIn(1, 7)
        val id = habitService.createHabit(name, target)
        return mapOf("id" to id, "name" to name, "targetPerWeek" to target, "doneToday" to false)
    }

    private suspend fun habitUpdate(habitId: Long, body: Map<String, Any?>): Map<String, Any?> {
        var h = habitService.habit(habitId) ?: throw WebException(404, "عادت پیدا نشد")
        (body["name"] as? String)?.trim()?.takeIf { it.isNotEmpty() }?.let { h = h.copy(name = it) }
        num(body, "targetPerWeek")?.let { h = h.copy(targetPerWeek = it.toInt().coerceIn(1, 7)) }
        habitService.updateHabit(h)
        val done = habitService.checkFor(habitId, clock.today().toString()) != null
        return mapOf("id" to h.id, "name" to h.name, "targetPerWeek" to h.targetPerWeek, "doneToday" to done)
    }

    private suspend fun habitDelete(habitId: Long): Map<String, Any?> {
        if (habitService.habit(habitId) == null) throw WebException(404, "عادت پیدا نشد")
        habitService.deleteHabit(habitId)
        return mapOf("deleted" to habitId)
    }

    private suspend fun habitCheck(habitId: Long, done: Boolean): Map<String, Any?> {
        if (habitService.habit(habitId) == null) throw WebException(404, "عادت پیدا نشد")
        habitService.setCheck(habitId, clock.today().toString(), done)
        return mapOf("id" to habitId, "doneToday" to done)
    }

    // ---- growth (چله) ----

    private suspend fun growthList(): List<Map<String, Any?>> {
        val today = clock.today().toString()
        return chellehDao.allHabits().filter { it.status != "ARCHIVED" }.map { h ->
            val active = chellehDao.activeChelleh(h.id)
            val bite = chellehDao.biteForDate(h.id, today)
            mapOf(
                "id" to h.id,
                "name" to h.name,
                "emoji" to h.emoji,
                "unit" to h.unit,
                "status" to h.status,
                "hasActive" to (active != null),
                "todayBite" to bite?.bite,
            )
        }
    }

    private suspend fun growthCheckIn(habitId: Long, kindRaw: String): Map<String, Any?> {
        val kind = runCatching { BiteKind.valueOf(kindRaw.ifBlank { "SMALL" }) }.getOrNull()
            ?: throw WebException(400, "نوع لقمه نامعتبر است")
        val err = chellehService.checkIn(habitId, clock.today(), kind)
        if (err != null) throw WebException(400, err)
        return mapOf("id" to habitId, "todayBite" to kind.name)
    }

    private suspend fun growthUncheck(habitId: Long): Map<String, Any?> {
        val err = chellehService.uncheck(habitId, clock.today())
        if (err != null) throw WebException(400, err)
        return mapOf("id" to habitId, "todayBite" to null)
    }

    // ---- pomodoro ----

    private fun pomoStatus(): Map<String, Any?> {
        val snap = PomodoroState.value
        val remaining = if (snap.phase == null) {
            0L
        } else if (snap.running) {
            (snap.endAtMillis - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        } else {
            snap.remainingMs
        }
        return mapOf(
            "phase" to snap.phase?.name,
            "running" to snap.running,
            "remainingMs" to remaining,
            "totalMs" to snap.totalMs,
            "taskId" to snap.taskId,
            "completedWork" to snap.completedWork,
        )
    }

    private suspend fun pomoAction(body: Map<String, Any?>): Map<String, Any?> {
        val action = (body["action"] as? String)?.trim()
            ?: throw WebException(400, "دستور نامعتبر است")
        val before = PomodoroState.value
        // No-op guards: answer instantly instead of waiting out the poll below.
        if (action == "start" && before.phase != null && before.running) return pomoStatus()
        if (action in listOf("pause", "resume", "skip") && before.phase == null) {
            throw WebException(400, "تایمر خاموش است")
        }
        when (action) {
            "start" -> PomodoroService.start(ctx, num(body, "taskId"))
            "pause" -> PomodoroService.pause(ctx)
            "resume" -> PomodoroService.resume(ctx)
            "skip" -> PomodoroService.skip(ctx)
            "reset" -> PomodoroService.reset(ctx)
            else -> throw WebException(400, "دستور نامعتبر است")
        }
        // The service applies the action on its own scope; wait (max 2s) until
        // the snapshot reflects it so the browser never renders stale state.
        val wantRunning = when (action) {
            "pause" -> false
            "resume", "start" -> true
            else -> null
        }
        val t0 = SystemClock.elapsedRealtime()
        while (SystemClock.elapsedRealtime() - t0 < 2000) {
            val cur = PomodoroState.value
            if (wantRunning == null && cur != before) break
            if (wantRunning != null && cur.running == wantRunning &&
                (action != "start" || cur.phase != null)
            ) {
                break
            }
            kotlinx.coroutines.delay(50)
        }
        return pomoStatus()
    }

    // ---- report ----

    private suspend fun report(): Map<String, Any?> {
        val today = clock.today()
        val (sat, fri) = WeeklyReportBuilder.weekRange(today)
        val from = sat.toString()
        val to = fri.toString()
        val r = WeeklyReportBuilder.build(
            today,
            studyLogDao.between(from, to),
            taskDao.all(),
            habitService.habits(),
            habitService.checksBetween(from, to),
        )
        val courses = courseService.courses().associateBy { it.id }
        val minutesTotal = r.minutesByCourse.values.sum()
        return mapOf(
            "from" to from,
            "to" to to,
            "minutesTotal" to minutesTotal,
            "minutesByCourse" to r.minutesByCourse.entries.map {
                mapOf(
                    "courseId" to it.key,
                    "courseName" to (courses[it.key]?.name ?: "بدون درس"),
                    "minutes" to it.value,
                )
            },
            "tasksCompleted" to r.tasksCompleted,
            "tasksCreated" to r.tasksCreated,
            "tasksMissed" to r.tasksMissed,
            "habitPercent" to r.habitPercent.entries.map { e ->
                val h = habitService.habits().firstOrNull { it.id == e.key }
                mapOf("habitId" to e.key, "name" to (h?.name ?: ""), "percent" to e.value)
            },
        )
    }

    // ---- plan ----

    private suspend fun planFor(dateIso: String): Map<String, Any?> {
        val date = parseDate(dateIso)
        val tasks = taskDao.all().associateBy { it.id }
        return mapOf(
            "date" to date.toString(),
            "chunks" to planDao.forDate(date.toString()).map { chunkMap(it, tasks[it.taskId]?.title) },
        )
    }

    private fun chunkMap(c: PlanChunk, taskTitle: String?): Map<String, Any?> = mapOf(
        "id" to c.id,
        "date" to c.date,
        "startMinute" to c.startMinute,
        "durationMinutes" to c.durationMinutes,
        "taskId" to c.taskId,
        "taskTitle" to taskTitle,
        "source" to c.source,
        "pinned" to c.pinned,
        "status" to c.status,
        "atRisk" to c.atRisk,
    )

    private suspend fun planGenerate(scope: String): Map<String, Any?> {
        val r = when (scope) {
            "week" -> planService.generateWeekly()
            "day", "" -> planService.generateDaily()
            else -> throw WebException(400, "بازه نامعتبر است")
        }
        return mapOf("placed" to r.placed, "atRisk" to r.atRisk, "emptyTasks" to r.emptyTasks)
    }
}
