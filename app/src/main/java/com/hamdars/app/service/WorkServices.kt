package com.hamdars.app.service

import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.MeetingNote
import com.hamdars.app.data.db.MeetingNoteDao
import com.hamdars.app.data.db.Milestone
import com.hamdars.app.data.db.MilestoneDao
import com.hamdars.app.data.db.WorkProject
import com.hamdars.app.data.db.WorkProjectDao
import com.hamdars.app.data.repo.ActionItemCodec
import com.hamdars.app.data.repo.NoteCrypto
import javax.inject.Inject
import javax.inject.Singleton

/** Work-project lifecycle statuses (DOMAIN_MODEL `ProjectStatus`). */
object ProjectStatus {
    const val ACTIVE = "ACTIVE"
    const val COMPLETED = "COMPLETED"
    const val ARCHIVED = "ARCHIVED"
    val ALL = setOf(ACTIVE, COMPLETED, ARCHIVED)

    /**
     * Forward-only lifecycle: ACTIVE → COMPLETED → ARCHIVED, with ACTIVE →
     * ARCHIVED allowed as the "abandon" shortcut. Nothing leaves ARCHIVED and
     * nothing re-enters ACTIVE (reopen is a product decision deliberately not
     * taken — recorded in docs/TODO.md Slice 4).
     */
    private val ALLOWED = setOf(
        ACTIVE to COMPLETED,
        ACTIVE to ARCHIVED,
        COMPLETED to ARCHIVED,
    )

    fun canTransition(from: String, to: String): Boolean = (from to to) in ALLOWED
}

/** Milestone lifecycle (DOMAIN_MODEL `MilestoneStatus` plus the shipped ARCHIVED). */
object MilestoneStatus {
    const val ACTIVE = "ACTIVE"
    const val COMPLETED = "COMPLETED"
    const val ARCHIVED = "ARCHIVED"
    val ALL = setOf(ACTIVE, COMPLETED, ARCHIVED)
}

/**
 * Work-domain services (Slice 4): validation + write orchestration live HERE,
 * never in ViewModels or WebRemote (AGENTS.md invariant). Mirrors the
 * TaskService pattern: services own the rules, repositories are the single
 * door the UI talks to.
 */
@Singleton
class WorkProjectService @Inject constructor(
    private val workProjectDao: WorkProjectDao,
    private val clock: AppClock,
) {
    suspend fun create(project: WorkProject): Long {
        validate(project, checkTransitions = false)
        return workProjectDao.insert(project.copy(createdAt = clock.now().toString()))
    }

    suspend fun update(project: WorkProject) {
        val current = workProjectDao.byId(project.id)
            ?: throw IllegalArgumentException("پروژه پیدا نشد")
        if (current.status != project.status &&
            !ProjectStatus.canTransition(current.status, project.status)
        ) {
            throw IllegalArgumentException(
                "تغییر وضعیت از «${label(current.status)}» به «${label(project.status)}» مجاز نیست"
            )
        }
        validate(project, checkTransitions = true)
        workProjectDao.update(project)
    }

    /** Targeted lifecycle change with the same transition rules as [update]. */
    suspend fun setStatus(id: Long, newStatus: String) {
        require(newStatus in ProjectStatus.ALL) { "وضعیت پروژه نامعتبر است" }
        val current = workProjectDao.byId(id) ?: throw IllegalArgumentException("پروژه پیدا نشد")
        if (current.status != newStatus && !ProjectStatus.canTransition(current.status, newStatus)) {
            throw IllegalArgumentException(
                "تغییر وضعیت از «${label(current.status)}» به «${label(newStatus)}» مجاز نیست"
            )
        }
        workProjectDao.setStatus(id, newStatus)
    }

    /** Milestones and meeting notes follow the FK cascade; tasks keep their rows. */
    suspend fun delete(id: Long) {
        workProjectDao.delete(id)
    }

    private fun validate(project: WorkProject, checkTransitions: Boolean) {
        require(project.name.isNotBlank()) { "نام پروژه نمی‌تونه خالی باشه" }
        if (!checkTransitions) {
            require(project.status in ProjectStatus.ALL) { "وضعیت پروژه نامعتبر است" }
        }
        if (project.startDate != null && project.endDate != null) {
            require(project.startDate <= project.endDate) { "تاریخ پایان نمی‌تونه قبل از شروع باشه" }
        }
    }

    private fun label(status: String): String = when (status) {
        ProjectStatus.ACTIVE -> "فعال"
        ProjectStatus.COMPLETED -> "تکمیل‌شده"
        ProjectStatus.ARCHIVED -> "بایگانی‌شده"
        else -> status
    }
}

@Singleton
class MilestoneService @Inject constructor(
    private val milestoneDao: MilestoneDao,
    private val workProjectDao: WorkProjectDao,
    private val clock: AppClock,
) {
    suspend fun create(milestone: Milestone): Long {
        validate(milestone)
        require(workProjectDao.byId(milestone.projectId) != null) { "پروژه پیدا نشد" }
        return milestoneDao.insert(milestone.copy(createdAt = clock.now().toString()))
    }

    suspend fun update(milestone: Milestone) {
        validate(milestone)
        milestoneDao.update(milestone)
    }

    /** Toggle-style completion: ACTIVE ↔ COMPLETED (un-marking a mistake must be possible). */
    suspend fun setCompleted(id: Long, completed: Boolean) {
        val current = milestoneDao.byId(id) ?: throw IllegalArgumentException("میلستون پیدا نشد")
        val target = if (completed) MilestoneStatus.COMPLETED else MilestoneStatus.ACTIVE
        if (current.status == MilestoneStatus.ARCHIVED) {
            throw IllegalArgumentException("میلستون بایگانی‌شده قابل تغییر نیست")
        }
        milestoneDao.update(current.copy(status = target))
    }

    suspend fun delete(id: Long) {
        milestoneDao.delete(id)
    }

    private fun validate(milestone: Milestone) {
        require(milestone.name.isNotBlank()) { "نام میلستون نمی‌تونه خالی باشه" }
        require(milestone.status in MilestoneStatus.ALL) { "وضعیت میلستون نامعتبر است" }
    }
}

@Singleton
class MeetingNoteService @Inject constructor(
    private val meetingNoteDao: MeetingNoteDao,
    private val workProjectDao: WorkProjectDao,
    private val clock: AppClock,
    private val noteCrypto: NoteCrypto,
) {
    /** Creates a note; [actionItems] are encrypted into `actionItemsJson`. */
    suspend fun create(note: MeetingNote, actionItems: List<String> = emptyList()): Long {
        validate(note)
        require(workProjectDao.byId(note.projectId) != null) { "پروژه پیدا نشد" }
        val sealed = ActionItemCodec.sealItems(noteCrypto, actionItems)
        return meetingNoteDao.insert(
            note.copy(createdAt = clock.now().toString(), actionItemsJson = sealed)
        )
    }

    /**
     * Updates a note. Pass `actionItems = null` to keep the existing encrypted
     * payload untouched, or a list to re-seal it.
     */
    suspend fun update(note: MeetingNote, actionItems: List<String>? = null) {
        validate(note)
        val sealed = if (actionItems == null) {
            note.actionItemsJson
        } else {
            ActionItemCodec.sealItems(noteCrypto, actionItems)
        }
        meetingNoteDao.update(note.copy(actionItemsJson = sealed))
    }

    /**
     * Decrypts and returns the note's action items. A tampered or undecryptable
     * payload fails closed with a Persian error — it never silently degrades
     * to "no items" (that would hide data loss).
     */
    suspend fun actionItems(note: MeetingNote): List<String> =
        ActionItemCodec.openItems(noteCrypto, note)

    suspend fun delete(id: Long) {
        meetingNoteDao.delete(id)
    }

    private fun validate(note: MeetingNote) {
        require(note.title.isNotBlank()) { "عنوان یادداشت نمی‌تونه خالی باشه" }
        require(note.content.isNotBlank()) { "محتوای یادداشت نمی‌تونه خالی باشه" }
    }
}
