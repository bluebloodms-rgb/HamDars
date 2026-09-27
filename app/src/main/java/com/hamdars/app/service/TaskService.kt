package com.hamdars.app.service

import com.hamdars.app.core.model.TaskPriority
import com.hamdars.app.core.model.TaskStatus
import com.hamdars.app.core.model.TaskType
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.Task
import com.hamdars.app.data.db.TaskDao
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Everything needed to create a task, isolated in one draft. This is the
 * Phase-2 hook (§9): a future NLU parser (on-device LLM or Ollama) can build
 * a TaskDraft from Persian natural language and call createTask() — nothing
 * else in the app needs to change.
 */
data class TaskDraft(
    val title: String,
    val type: TaskType = TaskType.OTHER,
    val courseId: Long? = null,
    val dueAt: LocalDateTime,
    val priority: TaskPriority = TaskPriority.MEDIUM,
    val estimateMinutes: Int = 60,
    val notes: String? = null,
)

/**
 * Single service entry point for task creation (and related mutations),
 * so all invariants live in one place.
 */
@Singleton
class TaskService @Inject constructor(
    private val taskDao: TaskDao,
    private val clock: AppClock,
    private val scheduler: TaskReminderSink,
) {
    companion object {
        private val ISO: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME
    }

    /** Validates and persists a task. Returns the new row id. */
    suspend fun createTask(draft: TaskDraft): Long {
        // The same two helpers the batch path uses, so `createTask` and
        // `createTasks` cannot drift apart on validation or on field mapping.
        validateDraft(draft)
        val task = toTask(draft)
        val id = taskDao.insert(task)
        // Deadline reminders (§7): schedule at each configured offset.
        // EXAM is a dated event, not a deadline — no alarms for it.
        if (task.type != TaskType.EXAM.name) scheduler.scheduleDeadlineReminders(task.copy(id = id))
        return id
    }

    /**
     * Creates several tasks or **none** — the batch behind the quick-add
     * multi-clause confirm.
     *
     * The rule the owner set is all-or-the-checked, with no silent partial
     * success. Three separate things have to be undone for that to be true, and
     * each fails differently:
     *
     * 1. **Validation.** Every draft is validated *before* the first insert, so a
     *    bad draft in position 3 of 4 cannot leave positions 1-2 already written.
     * 2. **Rows.** The inserts run in one Room transaction
     *    ([TaskDao.insertAllAtomic]), so a database-level failure partway through
     *    rolls the whole batch back instead of committing a prefix of it.
     * 3. **Reminders.** These are `AlarmManager` calls, not rows, so they cannot
     *    join the transaction and must be compensated: if scheduling task 3 throws,
     *    the alarms already set for tasks 1-2 are cancelled **and** the rows are
     *    deleted, because a task with no reminder is a silently broken deadline.
     *
     * The compensation is idempotent — [rollbackRows] and the cancels are both
     * best-effort and tolerate ids that are already gone — so a retry after a
     * failed batch cannot itself throw and mask the original error.
     */
    suspend fun createTasks(drafts: List<TaskDraft>): List<Long> {
        require(drafts.isNotEmpty()) { "دستهٔ خالی" }
        // (1) Validate everything up front.
        drafts.forEach(::validateDraft)
        val tasks = drafts.map(::toTask)
        // (2) One transaction for the rows.
        val ids = taskDao.insertAllAtomic(tasks)
        // (3) Reminders, compensated.
        val scheduled = mutableListOf<Long>()
        try {
            tasks.forEachIndexed { i, task ->
                if (task.type != TaskType.EXAM.name) {
                    scheduler.scheduleDeadlineReminders(task.copy(id = ids[i]))
                }
                scheduled += ids[i]
            }
        } catch (e: kotlinx.coroutines.CancellationException) {
            compensate(scheduled)
            rollbackRows(ids)
            throw e
        } catch (e: Exception) {
            compensate(scheduled)
            rollbackRows(ids)
            throw e
        }
        return ids
    }

    private fun compensate(ids: List<Long>) {
        for (id in ids) runCatching { scheduler.cancelDeadlineReminders(id) }
    }

    private suspend fun rollbackRows(ids: List<Long>) {
        runCatching { taskDao.deleteByIds(ids) }
    }

    private fun validateDraft(draft: TaskDraft) {
        require(draft.title.isNotBlank()) { "عنوان تسک نمی‌تونه خالی باشه" }
        require(draft.estimateMinutes > 0) { "زمان تخمینی باید بیشتر از صفر باشه" }
    }

    private fun toTask(draft: TaskDraft) = Task(
        title = draft.title.trim(),
        type = draft.type.name,
        courseId = draft.courseId,
        dueAt = draft.dueAt.format(ISO),
        priority = draft.priority.name,
        estimateMinutes = draft.estimateMinutes,
        status = TaskStatus.TODO.name,
        notes = draft.notes?.takeIf { it.isNotBlank() },
        createdAt = clock.now().format(ISO),
    )

    /** Marks done / un-done, maintaining completedAt and reminders. */
    suspend fun setStatus(task: Task, done: Boolean) {
        if (done) {
            scheduler.cancelDeadlineReminders(task.id)
            taskDao.setStatus(task.id, TaskStatus.DONE.name, clock.now().format(ISO))
        } else {
            taskDao.setStatus(task.id, TaskStatus.TODO.name, null)
            if (task.type != TaskType.EXAM.name) {
                scheduler.scheduleDeadlineReminders(task.copy(status = TaskStatus.TODO.name))
            }
        }
    }

    /** Updates a task (edit form) and rebuilds its deadline reminders. */
    suspend fun updateTask(task: Task) {
        require(task.title.isNotBlank()) { "عنوان تسک نمی‌تونه خالی باشه" }
        require(task.estimateMinutes > 0) { "زمان تخمینی باید بیشتر از صفر باشه" }
        taskDao.update(task)
        scheduler.cancelDeadlineReminders(task.id)
        if (task.status != TaskStatus.DONE.name && task.type != TaskType.EXAM.name) {
            scheduler.scheduleDeadlineReminders(task)
        }
    }

    /** Deletes a task and cancels its deadline reminders. */
    suspend fun deleteTask(task: Task) {
        scheduler.cancelDeadlineReminders(task.id)
        taskDao.delete(task.id)
    }
}

