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
    private val scheduler: ReminderScheduler,
) {
    companion object {
        private val ISO: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME
    }

    /** Validates and persists a task. Returns the new row id. */
    suspend fun createTask(draft: TaskDraft): Long {
        require(draft.title.isNotBlank()) { "عنوان تسک نمی‌تونه خالی باشه" }
        require(draft.estimateMinutes > 0) { "زمان تخمینی باید بیشتر از صفر باشه" }
        val task = Task(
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
        val id = taskDao.insert(task)
        // Deadline reminders (§7): schedule at each configured offset.
        // EXAM is a dated event, not a deadline — no alarms for it.
        if (task.type != TaskType.EXAM.name) scheduler.scheduleDeadlineReminders(task.copy(id = id))
        return id
    }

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

