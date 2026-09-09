package com.hamdars.app.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** A task/assignment/exam prep item. dueAt is ISO-8601 "yyyy-MM-ddTHH:mm". */
@Entity(tableName = "tasks", indices = [Index("courseId"), Index("dueAt"), Index("status")])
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
