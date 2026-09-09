package com.hamdars.app.data.db

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/** A habit the user wants to track weekly (targetPerWeek = 7 means daily). */
@Entity(tableName = "habits")
data class Habit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val targetPerWeek: Int,
)

/** One checked day for one habit. date is ISO "yyyy-MM-dd". */
@Entity(
    tableName = "habit_checks",
    foreignKeys = [
        ForeignKey(
            entity = Habit::class, parentColumns = ["id"], childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("habitId"), Index("date")],
)
data class HabitCheck(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val date: String,
)

/** One scheduled work block on a daily plan. date is ISO "yyyy-MM-dd". */
@Entity(
    tableName = "plan_chunks",
    foreignKeys = [
        ForeignKey(
            entity = Task::class, parentColumns = ["id"], childColumns = ["taskId"],
            onDelete = ForeignKey.SET_NULL,
        ),
    ],
    indices = [Index("taskId"), Index("date")],
)
data class PlanChunk(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val startMinute: Int,
    val durationMinutes: Int,
    val taskId: Long? = null,
    val source: String, // PlanSource.name
    val pinned: Boolean = false,
    val status: String, // PlanStatus.name
    /** True when the planner had to schedule it after the deadline (§5, red). */
    val atRisk: Boolean = false,
)

/** Study minutes log. date is ISO "yyyy-MM-dd". */
@Entity(tableName = "study_logs", indices = [Index("date"), Index("courseId"), Index("taskId")])
data class StudyLog(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val date: String,
    val courseId: Long? = null,
    val taskId: Long? = null,
    val minutes: Int,
    val source: String, // StudySource.name
)

/** App settings — always a single row with id = 1. */
@Entity(tableName = "settings")
data class Settings(
    @PrimaryKey val id: Int = 1,
    val dayStartMinute: Int = 7 * 60,   // 07:00
    val dayEndMinute: Int = 23 * 60,    // 23:00
    val pomodoroWork: Int = 25,
    val shortBreak: Int = 5,
    val longBreak: Int = 15,
    val classReminderLeadMinutes: Int = 30,
    /** Comma-separated hours before deadline for reminders, default "24,1". */
    val deadlineReminderOffsetsHours: String = "24,1",
    val classRemindersEnabled: Boolean = true,
    val dailySummaryEnabled: Boolean = false,
    val persianDigits: Boolean = true,
    val semesterStartDate: String? = null,
    val semesterEndDate: String? = null,
)
