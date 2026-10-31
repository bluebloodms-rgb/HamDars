package com.hamdars.app.data.repo

import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.Task
import com.hamdars.app.data.db.TaskDao
import com.hamdars.app.service.TaskReminderSink
import com.hamdars.app.service.TaskService
import com.hamdars.app.service.TaskDraft
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single mutation point for all task operations (Slice 3), keeping only the
 * task surface. The Work-domain CRUD that Slice 3 parked here moved to
 * [WorkRepository] in Slice 4 (one owner per domain; TODO 2026-10-31).
 * Wraps TaskService (which handles deadline alarms); validation lives in the
 * service layer, never in ViewModels or WebRemote.
 */
@Singleton
class TaskRepository @Inject constructor(
    private val taskDao: TaskDao,
    private val taskService: TaskService,
    private val reminderSink: TaskReminderSink,
    private val clock: AppClock,
) {

    // ---- Task queries ----

    fun observeAllTasks(): Flow<List<Task>> = taskDao.observeAll()

    fun observeTasksByDomain(domain: String?): Flow<List<Task>> = taskDao.observeByDomain(domain)

    suspend fun getTask(id: Long): Task? = taskDao.byId(id)

    suspend fun getOpenTasks(): List<Task> = taskDao.openTasks()

    // ---- Task mutations (delegate to TaskService for alarm handling) ----

    suspend fun createTask(draft: TaskDraft): Long = taskService.createTask(draft)

    suspend fun createTasks(drafts: List<TaskDraft>): List<Long> = taskService.createTasks(drafts)

    suspend fun updateTask(task: Task) {
        validateTask(task)
        taskService.updateTask(task)
    }

    suspend fun deleteTask(task: Task) {
        taskService.deleteTask(task)
    }

    suspend fun setTaskStatus(task: Task, done: Boolean) {
        taskService.setStatus(task, done)
    }

    // ---- Validation helpers ----

    private fun validateTask(task: Task) {
        require(task.title.isNotBlank()) { "عنوان تسک نمی‌تونه خالی باشه" }
        require(task.estimateMinutes > 0) { "زمان تخمینی باید بیشتر از صفر باشه" }
    }
}
