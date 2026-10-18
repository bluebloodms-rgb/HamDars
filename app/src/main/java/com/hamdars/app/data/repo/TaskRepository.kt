package com.hamdars.app.data.repo

import com.hamdars.app.core.model.TaskPriority
import com.hamdars.app.core.model.TaskStatus
import com.hamdars.app.core.model.TaskType
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.MeetingNote
import com.hamdars.app.data.db.Milestone
import com.hamdars.app.data.db.Task
import com.hamdars.app.data.db.TaskDao
import com.hamdars.app.data.db.WorkProject
import com.hamdars.app.data.db.WorkProjectDao
import com.hamdars.app.data.db.MilestoneDao
import com.hamdars.app.data.db.MeetingNoteDao
import com.hamdars.app.service.TaskReminderSink
import com.hamdars.app.service.TaskService
import com.hamdars.app.service.TaskDraft
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single mutation point for all task-related operations.
 * Wraps TaskService (which handles deadline alarms) and exposes project/milestone/note CRUD.
 * Validation lives here (not in ViewModels or WebRemote layer).
 */
@Singleton
class TaskRepository @Inject constructor(
    private val taskDao: TaskDao,
    private val workProjectDao: WorkProjectDao,
    private val milestoneDao: MilestoneDao,
    private val meetingNoteDao: MeetingNoteDao,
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

    // ---- WorkProject CRUD ----

    fun observeAllProjects(): Flow<List<WorkProject>> = workProjectDao.observeAll()

    fun observeProjectsByDomain(domain: String): Flow<List<WorkProject>> = workProjectDao.observeByDomain(domain)

    suspend fun getProject(id: Long): WorkProject? = workProjectDao.byId(id)

    suspend fun createWorkProject(project: WorkProject): Long {
        validateWorkProject(project)
        return workProjectDao.insert(project.copy(createdAt = clock.now().toString()))
    }

    suspend fun updateWorkProject(project: WorkProject) {
        validateWorkProject(project)
        workProjectDao.update(project)
    }

    suspend fun deleteWorkProject(id: Long) {
        // Cascades to milestones and meeting_notes via FK
        workProjectDao.delete(id)
    }

    // ---- Milestone CRUD ----

    fun observeMilestonesByProject(projectId: Long): Flow<List<Milestone>> = milestoneDao.observeByProject(projectId)

    fun observeActiveMilestonesByProject(projectId: Long): Flow<List<Milestone>> = milestoneDao.observeActiveByProject(projectId)

    suspend fun getMilestone(id: Long): Milestone? = milestoneDao.byId(id)

    suspend fun createMilestone(milestone: Milestone): Long {
        validateMilestone(milestone)
        return milestoneDao.insert(milestone.copy(createdAt = clock.now().toString()))
    }

    suspend fun updateMilestone(milestone: Milestone) {
        validateMilestone(milestone)
        milestoneDao.update(milestone)
    }

    suspend fun deleteMilestone(id: Long) {
        milestoneDao.delete(id)
    }

    suspend fun deleteMilestonesByProject(projectId: Long) {
        milestoneDao.deleteByProject(projectId)
    }

    // ---- MeetingNote CRUD ----

    fun observeNotesByProject(projectId: Long): Flow<List<MeetingNote>> = meetingNoteDao.observeByProject(projectId)

    fun observeNotesByMilestone(projectId: Long, milestoneId: Long): Flow<List<MeetingNote>> = meetingNoteDao.observeByMilestone(projectId, milestoneId)

    fun observeSharedNotesByProject(projectId: Long): Flow<List<MeetingNote>> = meetingNoteDao.observeSharedByProject(projectId)

    suspend fun getNote(id: Long): MeetingNote? = meetingNoteDao.byId(id)

    suspend fun createMeetingNote(note: MeetingNote): Long {
        validateMeetingNote(note)
        return meetingNoteDao.insert(note.copy(createdAt = clock.now().toString()))
    }

    suspend fun updateMeetingNote(note: MeetingNote) {
        validateMeetingNote(note)
        meetingNoteDao.update(note)
    }

    suspend fun deleteMeetingNote(id: Long) {
        meetingNoteDao.delete(id)
    }

    suspend fun deleteMeetingNotesByProject(projectId: Long) {
        meetingNoteDao.deleteByProject(projectId)
    }

    // ---- Validation helpers ----

    private fun validateTask(task: Task) {
        require(task.title.isNotBlank()) { "عنوان تسک نمی‌تونه خالی باشه" }
        require(task.estimateMinutes > 0) { "زمان تخمینی باید بیشتر از صفر باشه" }
    }

    private fun validateWorkProject(project: WorkProject) {
        require(project.name.isNotBlank()) { "نام پروژه نمی‌تونه خالی باشه" }
        require(project.domain in setOf("study", "work", "personal")) { "دامنه نامعتبره" }
        require(project.color.startsWith("#") && project.color.length == 9) { "فرمت رنگ نامعتبره (ARGB hex)" }
    }

    private fun validateMilestone(milestone: Milestone) {
        require(milestone.name.isNotBlank()) { "نام میلستون نمی‌تونه خالی باشه" }
        require(milestone.status in setOf("ACTIVE", "COMPLETED", "ARCHIVED")) { "وضعیت میلستون نامعتبره" }
    }

    private fun validateMeetingNote(note: MeetingNote) {
        require(note.title.isNotBlank()) { "عنوان یادداشت نمی‌تونه خالی باشه" }
        require(note.content.isNotBlank()) { "محتوای یادداشت نمی‌تونه خالی باشه" }
        require(note.domain in setOf("study", "work", "personal")) { "دامنه نامعتبره" }
    }
}