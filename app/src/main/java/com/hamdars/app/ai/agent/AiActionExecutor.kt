package com.hamdars.app.ai.agent

import com.google.gson.JsonObject
import com.hamdars.app.ai.history.AiHistoryRepository
import com.hamdars.app.core.model.BiteKind
import com.hamdars.app.core.model.TaskPriority
import com.hamdars.app.core.model.TaskStatus
import com.hamdars.app.core.model.TaskType
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.CourseDao
import com.hamdars.app.data.db.TaskDao
import com.hamdars.app.service.TaskDraft
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Mutating tools, in two phases.
 *
 * [propose] never touches data. It validates, resolves references, writes ONE
 * `ai_suggestions` row in PENDING, and returns [ActionResult.RequiresConfirmation].
 * [commit] is the only thing that mutates, and it records ACCEPTED on that same
 * row.
 *
 * Why two phases rather than an `execute()` that does the work: the app already
 * ships this exact lifecycle — `ai_suggestions` PENDING → ACCEPTED /
 * REJECTED / DISMISSED, gated on still-PENDING so it fires exactly once, and
 * "nothing is saved until the user confirms the form" (REBUILD §5.1). A second
 * confirmation mechanism would be a second source of truth about whether the
 * user agreed. This reuses the first.
 *
 * Every write goes through a **service** — via the narrow [TaskWriter] /
 * [HabitChecker] seams, which `TaskService` and `ChellehService` satisfy — never
 * a DAO, because the services own validation and the deadline-alarm side
 * effects. DAO access here is read-only and exists to resolve a reference
 * (`taskId` → the entity the service needs).
 */
@Singleton
class AiActionExecutor @Inject constructor(
    private val taskService: TaskWriter,
    private val chellehService: HabitChecker,
    private val taskDao: TaskDao,
    private val courseDao: CourseDao,
    private val history: AiHistoryRepository,
    private val clock: AppClock,
) {

    private companion object {
        val ISO: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME
        const val PENDING = "PENDING"
    }

    /** Validates and records the intent. Performs nothing. */
    suspend fun propose(tool: AiTool, params: JsonObject): ActionResult {
        if (!tool.mutates) {
            return ActionResult.Error("این کار فقط خواندنی است", ErrorKind.REJECTED)
        }
        if (!ToolRegistry.isRegistered(tool)) {
            return ActionResult.Error("این عملیات شناخته نشد", ErrorKind.BAD_PARAMS)
        }
        return try {
            val prepared = prepare(tool, ToolArgs(params))
            val spec = ToolRegistry.spec(tool)
            val suggestionId = history.addSuggestion(
                capability = tool.name,
                payloadJson = params.toString(),
            )
            ActionResult.RequiresConfirmation(
                AiAction(
                    tool = tool,
                    params = params.deepCopy(),
                    summary = prepared.summary,
                    destructive = spec.destructive,
                    suggestionId = suggestionId,
                ),
            )
        } catch (e: ToolRefError) {
            ActionResult.Error(e.message, ErrorKind.NOT_FOUND)
        } catch (e: ToolArgError) {
            ActionResult.Error("ورودی «${e.field}» درست نیست", ErrorKind.BAD_PARAMS)
        } catch (e: IllegalArgumentException) {
            // TaskService validates with require() and throws these. Its message
            // is already Persian and user-facing, so it is passed through.
            ActionResult.Error(e.message ?: "این کار انجام نشد", ErrorKind.REJECTED)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            ActionResult.Error("نشد؛ دوباره بزن", ErrorKind.UNEXPECTED)
        }
    }

    /**
     * Performs a previously-proposed action. The only path that mutates.
     *
     * Gated on the suggestion still being PENDING, exactly like the quick-add
     * path (`QuickAddViewModel:164`). Without this, a double-tap on the confirm
     * button would create the task twice and log two ACCEPTED rows — the
     * exactly-once property is the reason the lifecycle lives in a table at all.
     */
    suspend fun confirm(action: AiAction): ActionResult {
        if (!action.tool.mutates) {
            return ActionResult.Error("این کار فقط خواندنی است", ErrorKind.REJECTED)
        }
        if (history.suggestionStatus(action.suggestionId) != PENDING) {
            return ActionResult.Error("این درخواست قبلاً بررسی شده", ErrorKind.REJECTED)
        }
        return try {
            val result = perform(action.tool, ToolArgs(action.params))
            history.markAccepted(action.suggestionId, targetId = result.targetId)
            result.toActionResult()
        } catch (e: ToolRefError) {
            history.markRejected(action.suggestionId)
            ActionResult.Error(e.message, ErrorKind.NOT_FOUND)
        } catch (e: ToolArgError) {
            ActionResult.Error("ورودی «${e.field}» درست نیست", ErrorKind.BAD_PARAMS)
        } catch (e: IllegalArgumentException) {
            history.markRejected(action.suggestionId)
            ActionResult.Error(e.message ?: "این کار انجام نشد", ErrorKind.REJECTED)
        } catch (e: kotlinx.coroutines.CancellationException) {
            throw e
        } catch (e: Exception) {
            history.markRejected(action.suggestionId)
            ActionResult.Error("نشد؛ دوباره بزن", ErrorKind.UNEXPECTED)
        }
    }

    /** Records that the user declined. Nothing was performed. */
    suspend fun decline(action: AiAction) {
        if (history.suggestionStatus(action.suggestionId) == PENDING) {
            history.markRejected(action.suggestionId)
        }
    }

    // ---- phase 1: validation and reference resolution ---------------------

    private data class Prepared(val summary: String, val draft: TaskDraft? = null)

    private suspend fun prepare(tool: AiTool, args: ToolArgs): Prepared = when (tool) {
        AiTool.CREATE_TASK -> {
            val title = args.requiredString("title")
            val dueAt = parseDue(args.requiredString("dueAt"))
                ?: throw ToolArgError("dueAt", "تاریخ باید به شکل yyyy-MM-ddTHH:mm باشد")
            val type = enumOr(args, "type", TaskType.entries.map { it.name })?.let { name ->
                TaskType.entries.first { it.name == name }
            } ?: TaskType.OTHER
            val priority = enumOr(args, "priority", TaskPriority.entries.map { it.name })?.let { name ->
                TaskPriority.entries.first { it.name == name }
            } ?: TaskPriority.MEDIUM
            val courseId = args.optionalLong("courseId")?.also { id ->
                if (courseDao.byId(id) == null) throw ToolRefError("courseId", "چنین درسی نداری")
            }
            val estimate = args.optionalInt("estimateMinutes")?.takeIf { it > 0 } ?: 60
            val draft = TaskDraft(
                title = title,
                type = type,
                courseId = courseId,
                dueAt = dueAt,
                priority = priority,
                estimateMinutes = estimate,
                notes = args.optionalString("notes"),
            )
            Prepared("کار «$title» ساخته می‌شود", draft)
        }

        AiTool.UPDATE_TASK -> {
            val id = args.requiredLong("taskId")
            val task = taskDao.byId(id) ?: throw ToolRefError("taskId", "چنین کاری نداری")
            val parts = buildList {
                args.optionalString("title")?.let { add("عنوان «$it»") }
                enumOr(args, "priority", TaskPriority.entries.map { it.name })
                    ?.let { add("اولویت ${priorityFa(it)}") }
                args.optionalString("dueAt")?.let {
                    if (parseDue(it) == null) throw ToolArgError("dueAt", "تاریخ باید به شکل yyyy-MM-ddTHH:mm باشد")
                    add("مهلت ${com.hamdars.app.core.format.PersianDigits.toPersian(it)}")
                }
                enumOr(args, "status", TaskStatus.entries.map { it.name })?.let { add("وضعیت ${statusFa(it)}") }
            }
            // Nothing to change is a bad request, not a silent no-op the user
            // would read as "done".
            if (parts.isEmpty()) throw ToolArgError("title", "هیچ تغییری نگفته شد")
            Prepared("کار «${task.title}» تغییر می‌کند: ${parts.joinToString("، ")}")
        }

        AiTool.DELETE_TASK -> {
            val id = args.requiredLong("taskId")
            val task = taskDao.byId(id) ?: throw ToolRefError("taskId", "چنین کاری نداری")
            Prepared("کار «${task.title}» برای همیشه حذف می‌شود")
        }

        AiTool.ADD_HABIT_CHECK -> {
            val id = args.requiredLong("habitId")
            val kind = enumOr(args, "kind", BiteKind.entries.map { it.name })?.let { name ->
                BiteKind.entries.first { it.name == name }
            } ?: BiteKind.SMALL
            Prepared("عادت امروز ثبت می‌شود", null).also {
                // checkIn is the validator for habit state; calling it here means
                // an impossible check (no active chelleh, quota spent) is refused
                // at PROPOSE time, not after the user has said yes.
                val error = chellehService.checkIn(id, clock.today(), kind)
                if (error != null) throw IllegalArgumentException(error)
            }
        }

        else -> throw ToolArgError("tool", "این عملیات شناخته نشد")
    }

    // ---- phase 2: the only mutations --------------------------------------

    private data class Performed(val message: String, val targetId: Long? = null) {
        fun toActionResult() = ActionResult.Success(message)
    }

    private suspend fun perform(tool: AiTool, args: ToolArgs): Performed = when (tool) {
        AiTool.CREATE_TASK -> {
            val prepared = prepare(tool, args)
            val draft = prepared.draft ?: throw ToolArgError("title", "کار ساخته نشد")
            val id = taskService.createTask(draft)
            Performed("کار «${draft.title}» ساخته شد", id)
        }

        AiTool.UPDATE_TASK -> {
            val id = args.requiredLong("taskId")
            val current = taskDao.byId(id) ?: throw ToolRefError("taskId", "چنین کاری نداری")
            // Task is an immutable entity, so the change is a copy — which also
            // makes it obvious that the row the service validates is the whole
            // row, not a patch.
            val newTitle = args.optionalString("title")?.trim()?.takeIf { it.isNotEmpty() }
                ?: current.title
            val newPriority = enumOr(args, "priority", TaskPriority.entries.map { it.name })
                ?: current.priority
            val newDue = args.optionalString("dueAt")?.let { raw ->
                parseDue(raw)?.format(ISO) ?: throw ToolArgError("dueAt", "تاریخ نادرست")
            } ?: current.dueAt
            val updated = current.copy(
                title = newTitle,
                priority = newPriority,
                dueAt = newDue,
            )
            val status = enumOr(args, "status", TaskStatus.entries.map { it.name })
            if (status != null && status != current.status) {
                // setStatus owns completedAt and the alarm cancellation, so a
                // status change goes through it rather than through updateTask.
                taskService.setStatus(updated, status == TaskStatus.DONE.name)
            } else {
                taskService.updateTask(updated)
            }
            Performed("کار «${updated.title}» به‌روزرسانی شد", id)
        }

        AiTool.DELETE_TASK -> {
            val id = args.requiredLong("taskId")
            val task = taskDao.byId(id) ?: throw ToolRefError("taskId", "چنین کاری نداری")
            taskService.deleteTask(task)
            Performed("کار «${task.title}» حذف شد", id)
        }

        AiTool.ADD_HABIT_CHECK -> {
            val id = args.requiredLong("habitId")
            val kind = enumOr(args, "kind", BiteKind.entries.map { it.name })?.let { name ->
                BiteKind.entries.first { it.name == name }
            } ?: BiteKind.SMALL
            // checkIn is idempotent for the same day+kind (it returns the same
            // success), so a double-tap cannot double-count.
            val error = chellehService.checkIn(id, clock.today(), kind)
            if (error != null) throw IllegalArgumentException(error)
            Performed("عادت امروز ثبت شد", id)
        }

        else -> throw ToolArgError("tool", "این عملیات شناخته نشد")
    }

    // ---- helpers -----------------------------------------------------------

    private fun enumOr(args: ToolArgs, field: String, options: List<String>): String? =
        args.optionalEnum(field, options)

    /** Accepts `yyyy-MM-ddTHH:mm` and a bare `yyyy-MM-dd` (23:59). Never throws. */
    private fun parseDue(raw: String): LocalDateTime? {
        val t = raw.trim()
        runCatching { return LocalDateTime.parse(t, ISO) }
        val d: LocalDate = runCatching { LocalDate.parse(t) }.getOrNull() ?: return null
        return d.atTime(23, 59)
    }

    private fun priorityFa(name: String): String = when (name) {
        "HIGH" -> "بالا"
        "LOW" -> "کم"
        else -> "متوسط"
    }

    private fun statusFa(name: String): String = when (name) {
        "DONE" -> "تمام‌شده"
        "IN_PROGRESS" -> "در حال انجام"
        else -> "انجام‌نشده"
    }
}
