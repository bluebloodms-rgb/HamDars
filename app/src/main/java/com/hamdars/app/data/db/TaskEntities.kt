package com.hamdars.app.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** A task/assignment/exam prep item. dueAt is ISO-8601 "yyyy-MM-ddTHH:mm". */
@Entity(
    tableName = "tasks",
    indices = [
        Index("courseId"),
        Index("dueAt"),
        Index("status"),
        Index("domain"),
        Index("projectId"),
        Index("milestoneId"),
    ]
)
data class Task(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val title: String,
    val type: String, // TaskType.name
    val courseId: Long? = null,
    val dueAt: String,
    val priority: String, // TaskPriority.name
    val estimateMinutes: Int = 60,
    val status: String, // TaskStatus.name
    val notes: String? = null,
    val createdAt: String,
    val completedAt: String? = null,
    /** Domain for Today hub filtering: study/work/personal. Null = legacy/unassigned. */
    val domain: String? = null,
    /** Optional link to a WorkProject. */
    val projectId: Long? = null,
    /** Optional link to a Milestone within a project. */
    val milestoneId: Long? = null,
)

/** A recurring personal commitment (sleep, meals...). dayMask bit i = day i (0=Sat). */
@Entity(tableName = "fixed_blocks")
data class FixedBlock(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val dayMask: Int,
    val startMinute: Int,
    val endMinute: Int,
    val kind: String, // FixedKind.name
)

/** Work project grouping tasks by domain (study/work/personal). */
@Entity(
    tableName = "work_projects",
    indices = [Index("domain"), Index("status")]
)
data class WorkProject(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val domain: String, // "study" | "work" | "personal"
    val color: String,  // ARGB hex
    val createdAt: String, // ISO datetime
    /** Lifecycle: ACTIVE → COMPLETED → ARCHIVED (enforced in WorkRepository). */
    val status: String = "ACTIVE",
    val description: String? = null,
    /** ISO date "yyyy-MM-dd". */
    val startDate: String? = null,
    /** ISO date "yyyy-MM-dd". */
    val endDate: String? = null,
)

/** Milestone within a work project (target date + status). */
@Entity(
    tableName = "milestones",
    foreignKeys = [
        ForeignKey(
            entity = WorkProject::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("projectId"), Index("targetDate")]
)
data class Milestone(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val name: String,
    val targetDate: String, // ISO date "yyyy-MM-dd"
    val status: String,     // "ACTIVE" | "COMPLETED" | "ARCHIVED"
    val createdAt: String,  // ISO datetime
)

/** Meeting note attached to a project (and optionally a milestone). */
@Entity(
    tableName = "meeting_notes",
    foreignKeys = [
        ForeignKey(
            entity = WorkProject::class,
            parentColumns = ["id"],
            childColumns = ["projectId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Milestone::class,
            parentColumns = ["id"],
            childColumns = ["milestoneId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("projectId"), Index("milestoneId"), Index("domain"), Index("createdAt")]
)
data class MeetingNote(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val projectId: Long,
    val milestoneId: Long? = null,
    val title: String,
    val content: String,
    val isPrivate: Boolean = false,
    val domain: String, // "study" | "work" | "personal"
    val createdAt: String, // ISO datetime
    /** Encrypted JSON array of action items (AES-256-GCM, NoteCrypto). Null = none. */
    val actionItemsJson: String? = null,
)

/**
 * Private note with an AES-256-GCM encrypted payload (DATA_MODEL §3, PD-010).
 * [payloadEncrypted] is ciphertext+tag; [nonce] is the 12-byte per-note nonce.
 * `ownerEntity` is a logical pointer ("task" | "project" | "milestone"), no FK by design.
 */
@Entity(
    tableName = "notes",
    indices = [
        Index("domain"),
        Index("ownerEntity", "ownerId"),
        Index("isPrivate"),
        Index("createdAt"),
    ]
)
data class Note(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val domain: String, // TaskDomain.name: STUDY | WORK | PERSONAL
    val ownerEntity: String? = null,
    val ownerId: Long? = null,
    val title: String,
    val payloadEncrypted: ByteArray,
    val nonce: ByteArray,
    val isPrivate: Boolean = true,
    val createdAt: String, // ISO datetime
    val updatedAt: String, // ISO datetime
) {
    override fun equals(other: Any?): Boolean =
        other is Note && other.id == id && other.domain == domain &&
            other.ownerEntity == ownerEntity && other.ownerId == ownerId &&
            other.title == title && other.payloadEncrypted.contentEquals(payloadEncrypted) &&
            other.nonce.contentEquals(nonce) && other.isPrivate == isPrivate &&
            other.createdAt == createdAt && other.updatedAt == updatedAt

    override fun hashCode(): Int {
        var result = id.hashCode()
        result = 31 * result + domain.hashCode()
        result = 31 * result + (ownerEntity?.hashCode() ?: 0)
        result = 31 * result + (ownerId?.hashCode() ?: 0)
        result = 31 * result + title.hashCode()
        result = 31 * result + payloadEncrypted.contentHashCode()
        result = 31 * result + nonce.contentHashCode()
        result = 31 * result + isPrivate.hashCode()
        result = 31 * result + createdAt.hashCode()
        result = 31 * result + updatedAt.hashCode()
        return result
    }
}
