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

// ============================================================================
// Chelleh (روش چله) — growth-habit engine tables, schema v2 (§17.2)
// Values are REAL to support fractional minutes/bites (e.g. 2.5).
// ============================================================================

/** A growth habit: a 40-day chelleh progression toward a final bite. */
@Entity(tableName = "growth_habits")
data class GrowthHabit(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val name: String,
    val emoji: String,
    val metric: String,        // ChellehMetric.name
    val unit: String? = null,  // only for QUANTITY (e.g. «صفحه»)
    val finalValue: Double,    // the final bite (لقمه نهایی)
    val startDate: String,     // ISO "yyyy-MM-dd", required (R: start REQUIRED)
    val status: String,        // GrowthStatus.name
    val createdAt: String,     // ISO datetime
)

/** One chelleh = 40 consecutive successful days. attempt starts at 1. */
@Entity(
    tableName = "chellehs",
    foreignKeys = [
        ForeignKey(
            entity = GrowthHabit::class, parentColumns = ["id"], childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [Index("habitId")],
)
data class Chelleh(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val attempt: Int,          // 1, 2, 3... (resets bump the attempt counter)
    val number: Int,           // chelleh number within the attempt (1, 2, ... R6)
    val smallValue: Double,    // لقمه کوچک
    val specialValue: Double,  // لقمه ویژه (fallback)
    val emergencyValue: Double,// لقمه اضطراری (tiny fallback)
    val startDate: String,     // ISO date of day 1
    val endDate: String? = null,
    val status: String,        // ChellehStatus.name
)

/** One check-in day. UNIQUE(habitId, date) — exactly one bite per day (R2). */
@Entity(
    tableName = "daily_bites",
    foreignKeys = [
        ForeignKey(
            entity = GrowthHabit::class, parentColumns = ["id"], childColumns = ["habitId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = Chelleh::class, parentColumns = ["id"], childColumns = ["chellehId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("habitId"), Index("chellehId"),
        Index(value = ["habitId", "date"], unique = true),
    ],
)
data class DailyBite(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val habitId: Long,
    val chellehId: Long,
    val date: String,          // ISO "yyyy-MM-dd"
    val bite: String,          // BiteKind.name
    val recordedAt: String,    // ISO datetime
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
    /** §17.4g — Chelleh growth-habit settings. */
    val chellehGraceEnabled: Boolean = true,   // R5: grace-window backfill until 12:00
    val chellehNudgeTime: Int = 21 * 60,       // evening nudge (default 21:00), minutes from midnight
    /** Vocab module: nightly review reminder (default 21:30), minutes from midnight. */
    val vocabReminderTime: Int = 21 * 60 + 30,
    /** WebRemote bearer-token hash (BUG-018); the token itself lives in EncryptedSharedPreferences. */
    val webremoteTokenHash: String? = null,
)
