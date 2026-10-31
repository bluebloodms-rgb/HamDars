package com.hamdars.app.data.repo

import com.hamdars.app.data.db.MeetingNote
import com.hamdars.app.data.db.MeetingNoteDao
import com.hamdars.app.data.db.Milestone
import com.hamdars.app.data.db.MilestoneDao
import com.hamdars.app.data.db.Task
import com.hamdars.app.data.db.TaskDao
import com.hamdars.app.data.db.WorkProject
import com.hamdars.app.data.db.WorkProjectDao
import com.hamdars.app.service.MeetingNoteService
import com.hamdars.app.service.MilestoneService
import com.hamdars.app.service.WorkProjectService
import kotlinx.coroutines.flow.Flow
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Single door for the whole Work domain (Slice 4). Reads stream straight from
 * the DAOs; every mutation is delegated to the services that own validation
 * and the status-transition rules — the same shape TaskRepository gives tasks.
 *
 * The work CRUD that Slice 3 parked inside TaskRepository moved here untouched
 * (TODO deviation 2, 2026-10-31): one owner per domain, TaskRepository keeps
 * the task-only surface.
 */
@Singleton
class WorkRepository @Inject constructor(
    private val workProjectDao: WorkProjectDao,
    private val milestoneDao: MilestoneDao,
    private val meetingNoteDao: MeetingNoteDao,
    private val taskDao: TaskDao,
    private val workProjectService: WorkProjectService,
    private val milestoneService: MilestoneService,
    private val meetingNoteService: MeetingNoteService,
) {

    // ---- Projects: reads ----

    fun observeProjects(status: String?): Flow<List<WorkProject>> =
        workProjectDao.observeByStatus(status)

    fun observeProjectsByDomain(domain: String): Flow<List<WorkProject>> =
        workProjectDao.observeByDomain(domain)

    fun observeAllProjects(): Flow<List<WorkProject>> = workProjectDao.observeAllByLifecycle()

    suspend fun getProject(id: Long): WorkProject? = workProjectDao.byId(id)

    // ---- Projects: writes (rules in WorkProjectService) ----

    suspend fun createProject(project: WorkProject): Long =
        workProjectService.create(project)

    suspend fun updateProject(project: WorkProject) =
        workProjectService.update(project)

    suspend fun setProjectStatus(id: Long, status: String) =
        workProjectService.setStatus(id, status)

    /** Cascade to milestones + meeting notes is enforced by the FK schema. */
    suspend fun deleteProject(id: Long) = workProjectService.delete(id)

    // ---- Milestones ----

    fun observeMilestones(projectId: Long): Flow<List<Milestone>> =
        milestoneDao.observeByProject(projectId)

    fun observeActiveMilestones(projectId: Long): Flow<List<Milestone>> =
        milestoneDao.observeActiveByProject(projectId)

    suspend fun getMilestone(id: Long): Milestone? = milestoneDao.byId(id)

    suspend fun createMilestone(milestone: Milestone): Long =
        milestoneService.create(milestone)

    suspend fun updateMilestone(milestone: Milestone) =
        milestoneService.update(milestone)

    suspend fun setMilestoneCompleted(id: Long, completed: Boolean) =
        milestoneService.setCompleted(id, completed)

    suspend fun deleteMilestone(id: Long) = milestoneService.delete(id)

    // ---- Meeting notes ----

    fun observeMeetingNotes(projectId: Long): Flow<List<MeetingNote>> =
        meetingNoteDao.observeByProject(projectId)

    fun observeSharedMeetingNotes(projectId: Long): Flow<List<MeetingNote>> =
        meetingNoteDao.observeSharedByProject(projectId)

    suspend fun getMeetingNote(id: Long): MeetingNote? = meetingNoteDao.byId(id)

    suspend fun createMeetingNote(note: MeetingNote, actionItems: List<String> = emptyList()): Long =
        meetingNoteService.create(note, actionItems)

    suspend fun updateMeetingNote(note: MeetingNote, actionItems: List<String>? = null) =
        meetingNoteService.update(note, actionItems)

    /** Decrypted action items; tampered payloads fail closed (Persian error). */
    suspend fun actionItems(note: MeetingNote): List<String> =
        meetingNoteService.actionItems(note)

    suspend fun deleteMeetingNote(id: Long) = meetingNoteService.delete(id)

    // ---- Project tasks (unified tasks, read side) ----

    fun observeTasksForProject(projectId: Long): Flow<List<Task>> =
        taskDao.observeByProject(projectId)

    fun observeOpenTaskCount(projectId: Long): Flow<Int> =
        taskDao.observeOpenCountForProject(projectId)
}
