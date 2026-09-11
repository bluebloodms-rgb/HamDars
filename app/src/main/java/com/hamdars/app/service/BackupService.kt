package com.hamdars.app.service

import androidx.room.withTransaction
import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.HamdarsDatabase
import com.hamdars.app.data.db.Settings
import java.time.format.DateTimeFormatter
import javax.inject.Inject
import javax.inject.Singleton

/** Human-readable summary shown before confirming an import (§6). */
data class BackupSummary(
    val courses: Int,
    val sessions: Int,
    val tasks: Int,
    val fixedBlocks: Int,
    val habits: Int,
    val habitChecks: Int,
    val planChunks: Int,
    val studyLogs: Int,
)

/**
 * Backup & restore (§6): serialize the ENTIRE database to a single JSON file
 * and restore it transactionally (abort with no partial writes on any error).
 */
@Singleton
class BackupService @Inject constructor(
    private val db: HamdarsDatabase,
    private val clock: AppClock,
    private val scheduler: ReminderScheduler,
) {
    companion object {
        const val BACKUP_VERSION = 1
    }

    private val gson = GsonBuilder().setPrettyPrinting().create()

    /** Export the whole DB as a JSON string (§6). */
    suspend fun exportJson(): String {
        val root = JsonObject()
        root.addProperty("version", BACKUP_VERSION)
        root.addProperty("exportedAt", clock.now().format(DateTimeFormatter.ISO_LOCAL_DATE_TIME))
        root.add("courses", gson.toJsonTree(db.courseDao().allOrdered()))
        root.add("sessions", gson.toJsonTree(db.sessionDao().all()))
        root.add("tasks", gson.toJsonTree(db.taskDao().all()))
        root.add("fixed_blocks", gson.toJsonTree(db.fixedBlockDao().all()))
        root.add("habits", gson.toJsonTree(db.habitDao().all()))
        root.add("habit_checks", gson.toJsonTree(db.habitDao().allChecks()))
        root.add("plan_chunks", gson.toJsonTree(db.planDao().all()))
        root.add("study_logs", gson.toJsonTree(db.studyLogDao().all()))
        root.add("settings", gson.toJsonTree(db.settingsDao().get()))
        return gson.toJson(root)
    }

    fun preview(json: String): BackupSummary {
        val root = parseRoot(json)
        fun count(key: String): Int = try {
            root.get(key)?.asJsonArray?.size() ?: 0
        } catch (e: Exception) {
            throw IllegalArgumentException("بخش «$key» در فایل خراب است")
        }
        return BackupSummary(
            courses = count("courses"),
            sessions = count("sessions"),
            tasks = count("tasks"),
            fixedBlocks = count("fixed_blocks"),
            habits = count("habits"),
            habitChecks = count("habit_checks"),
            planChunks = count("plan_chunks"),
            studyLogs = count("study_logs"),
        )
    }

    /**
     * Replace ALL data with the backup, transactionally.
     * On any error the DB is untouched (no partial writes).
     * Caller must safety-export first — use [exportJson] for that.
     */
    suspend fun importJson(json: String) {
        val root = parseRoot(json)
        // Parse EVERYTHING before touching the DB: any failure aborts early.
        val courses = parseList<com.hamdars.app.data.db.Course>(root, "courses")
        val sessions = parseList<com.hamdars.app.data.db.Session>(root, "sessions")
        val tasks = parseList<com.hamdars.app.data.db.Task>(root, "tasks")
        val blocks = parseList<com.hamdars.app.data.db.FixedBlock>(root, "fixed_blocks")
        val habits = parseList<com.hamdars.app.data.db.Habit>(root, "habits")
        val checks = parseList<com.hamdars.app.data.db.HabitCheck>(root, "habit_checks")
        val chunks = parseList<com.hamdars.app.data.db.PlanChunk>(root, "plan_chunks")
        val logs = parseList<com.hamdars.app.data.db.StudyLog>(root, "study_logs")
        val settings: Settings? = try {
            root.get("settings")?.takeIf { !it.isJsonNull }?.let {
                gson.fromJson(it, Settings::class.java)
            }
        } catch (e: Exception) {
            throw IllegalArgumentException("بخش تنظیمات فایل خراب است")
        }
        // FK sanity: every session must reference an existing course.
        val courseIds = courses.map { it.id }.toSet()
        sessions.forEach {
            if (it.courseId !in courseIds) {
                throw IllegalArgumentException("کلاس بدون درس معتبر در فایل وجود دارد")
            }
        }
        db.withTransaction {
            db.courseDao().clearAll()
            db.sessionDao().clearAll()
            db.taskDao().clearAll()
            db.fixedBlockDao().clearAll()
            db.habitDao().clearAll()
            db.planDao().clearAll()
            db.studyLogDao().clearAll()
            courses.forEach { db.courseDao().insert(it) }
            sessions.forEach { db.sessionDao().insert(it) }
            tasks.forEach { db.taskDao().insert(it) }
            blocks.forEach { db.fixedBlockDao().insert(it) }
            habits.forEach { db.habitDao().insert(it) }
            checks.forEach { db.habitDao().insertCheck(it) }
            chunks.forEach { db.planDao().insert(it) }
            logs.forEach { db.studyLogDao().insert(it) }
            db.settingsDao().clear()
            db.settingsDao().insert(settings ?: Settings())
        }
        // Rebuild all alarms to match the restored data (§7).
        scheduler.scheduleAll()
    }

    private fun parseRoot(json: String): JsonObject {
        val root = try {
            JsonParser.parseString(json).asJsonObject
        } catch (e: Exception) {
            throw IllegalArgumentException("فایل پشتیبان معتبر نیست")
        }
        val version = root.get("version")?.asInt
            ?: throw IllegalArgumentException("نسخه فایل پشتیبان مشخص نیست")
        if (version != BACKUP_VERSION) {
            throw IllegalArgumentException("نسخه فایل پشتیبان پشتیبانی نمی‌شود (نسخه $version)")
        }
        return root
    }

    private inline fun <reified T> parseList(root: JsonObject, key: String): List<T> {
        return try {
            val arr = root.get(key)?.takeIf { !it.isJsonNull }?.asJsonArray
                ?: return emptyList()
            arr.map { gson.fromJson(it, T::class.java) }
        } catch (e: Exception) {
            throw IllegalArgumentException("بخش «$key» در فایل خراب است")
        }
    }
}
