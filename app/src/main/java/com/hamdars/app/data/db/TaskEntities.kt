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
    indices = [Index("domain")]
)
data class WorkProject(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val domain: String, // "study" | "work" | "personal"
    val color: String,  // ARGB hex
    val createdAt: String, // ISO datetime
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
)
