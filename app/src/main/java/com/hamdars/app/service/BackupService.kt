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
    val growthHabits: Int,
    val chellehs: Int,
    val dailyBites: Int,
    val aiSuggestions: Int = 0,
    val vocabDecks: Int = 0,
    val vocabCards: Int = 0,
    val workProjects: Int = 0,
    val milestones: Int = 0,
    val meetingNotes: Int = 0,
    val notes: Int = 0,
)

/**
 * Backup & restore (§6): serialize the ENTIRE database to a single JSON file
 * and restore it transactionally (abort with no partial writes on any error).
 * Schema v2 (§17.2): includes Chelleh growth-habit tables (version 2 export).
 * Version-1 backups (no growth tables) are still importable.
 */
@Singleton
class BackupService @Inject constructor(
    private val db: HamdarsDatabase,
    private val clock: AppClock,
    private val scheduler: ReminderScheduler,
    private val safety: SafetyBackupStore,
) {
    companion object {
        const val BACKUP_VERSION = 7
        const val LEGACY_VERSION = 1
    }

    private val gson = GsonBuilder().setPrettyPrinting().create()

    /** Export the whole DB as a JSON string (§6, v2 incl. Chelleh tables). */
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
        root.add("growth_habits", gson.toJsonTree(db.chellehDao().allHabits()))
        root.add("chellehs", gson.toJsonTree(db.chellehDao().allChellehs()))
        root.add("daily_bites", gson.toJsonTree(db.chellehDao().allBites()))
        root.add("settings", gson.toJsonTree(db.settingsDao().get()))
        root.add("ai_settings", gson.toJsonTree(db.aiDao().settings() ?: com.hamdars.app.ai.data.AiSettings()))
        root.add("ai_remote_config", gson.toJsonTree(db.aiDao().remoteConfig() ?: com.hamdars.app.ai.data.AiRemoteConfig()))
        root.add("ai_local_model", gson.toJsonTree(db.aiDao().localModel() ?: com.hamdars.app.ai.data.AiLocalModel()))
        root.add("ai_history", gson.toJsonTree(db.aiDao().recentHistory(100)))
        root.add("ai_suggestions", gson.toJsonTree(db.aiDao().allSuggestions()))
        root.add("vocab_decks", gson.toJsonTree(db.vocabDao().allDecksForBackup()))
        root.add("vocab_cards", gson.toJsonTree(db.vocabDao().allCards()))
        root.add("vocab_review_logs", gson.toJsonTree(db.vocabDao().allLogs()))
        // Work domain (v7): projects + milestones + meeting notes + private notes.
        root.add("work_projects", gson.toJsonTree(db.workProjectDao().all()))
        root.add("milestones", gson.toJsonTree(db.milestoneDao().all()))
        root.add("meeting_notes", gson.toJsonTree(db.meetingNoteDao().all()))
        root.add("notes", gson.toJsonTree(db.noteDao().all()))
        return gson.toJson(root)
    }

    fun preview(json: String): BackupSummary {
        val root = BackupParser.parseRoot(json)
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
            growthHabits = count("growth_habits"),
            chellehs = count("chellehs"),
            dailyBites = count("daily_bites"),
            aiSuggestions = count("ai_suggestions"),
            vocabDecks = count("vocab_decks"),
            vocabCards = count("vocab_cards"),
            workProjects = count("work_projects"),
            milestones = count("milestones"),
            meetingNotes = count("meeting_notes"),
            notes = count("notes"),
        )
    }

    /**
     * Replace ALL data with the backup, transactionally.
     * Self-protecting (Part C): validates first, then writes a safety copy of
     * the current DB through [SafetyBackupStore], then replaces. Callers must
     * NOT pre-export — the safety copy is produced inside, unconditionally.
     * On any validation error the DB is untouched (no partial writes).
     * @return where the safety copy was written.
     */
    suspend fun importJson(json: String): String {
        return BackupImportRunner.run(
            json,
            parse = ::parseAndValidate,
            exportCurrent = ::exportJson,
            saveSafety = safety::save,
            replace = ::replaceAll,
        )
    }

    /** Destructive replace + alarm rebuild; call only after safety is saved. */
    private suspend fun replaceAll(p: ParsedBackup) {
        val courses = p.courses
        val sessions = p.sessions
        val tasks = p.tasks
        val blocks = p.blocks
        val chunks = p.chunks
        val logs = p.logs
        val habits = p.habits
        val checks = p.checks
        val growthHabits = p.growthHabits
        val chellehs = p.chellehs
        val bites = p.bites
        val aiSettings = p.aiSettings
        val aiRemote = p.aiRemote
        val aiLocal = p.aiLocal
        val aiHistory = p.aiHistory
        val aiSuggestions = p.aiSuggestions
        val settings = p.settings
        val vocabDecks = p.vocabDecks
        val vocabCards = p.vocabCards
        val vocabLogs = p.vocabLogs
        val workProjects = p.workProjects
        val milestones = p.milestones
        val meetingNotes = p.meetingNotes
        val notes = p.notes
        db.withTransaction {
            db.courseDao().clearAll()
            db.sessionDao().clearAll()
            db.taskDao().clearAll()
            db.fixedBlockDao().clearAll()
            db.habitDao().clearAll()
            db.planDao().clearAll()
            db.studyLogDao().clearAll()
            db.chellehDao().clearGrowthHabits() // cascades to chellehs + bites
            db.vocabDao().clearLogs()
            db.vocabDao().clearCards()
            db.vocabDao().clearDecks()
            // Work tables clear children-first (meeting notes → milestones →
            // projects); notes have no FK, order irrelevant. Tasks are already
            // cleared above, so project deletion cannot violate their FKs.
            db.meetingNoteDao().clearAll()
            db.milestoneDao().clearAll()
            db.workProjectDao().clearAll()
            db.noteDao().clearAll()
            courses.forEach {
                // v4 backups lack the study-plan attributes (Gson leaves 0):
                // normalize to defaults instead of importing 0s.
                db.courseDao().insert(
                    it.copy(
                        importance = it.importance.takeIf { v -> v in 1..5 } ?: 3,
                        difficulty = it.difficulty.takeIf { v -> v in 1..5 } ?: 3,
                        volumePages = it.volumePages.coerceAtLeast(0),
                    ),
                )
            }
            sessions.forEach { db.sessionDao().insert(it) }
            // Work parents BEFORE tasks: a restored task may reference a
            // project/milestone, and Room enforces the FK at insert time.
            workProjects.forEach { db.workProjectDao().insert(it) }
            milestones.forEach { db.milestoneDao().insert(it) }
            tasks.forEach { db.taskDao().insert(it) }
            blocks.forEach { db.fixedBlockDao().insert(it) }
            habits.forEach { db.habitDao().insert(it) }
            checks.forEach { db.habitDao().insertCheck(it) }
            chunks.forEach { db.planDao().insert(it) }
            logs.forEach { db.studyLogDao().insert(it) }
            growthHabits.forEach { db.chellehDao().insertHabit(it) }
            chellehs.forEach { db.chellehDao().insertChelleh(it) }
            bites.forEach { db.chellehDao().insertBite(it) }
            db.settingsDao().clear()
            db.settingsDao().insert(settings ?: Settings())
            // AI tables: restored from v4 backups, reset to defaults for v1–v3.
            db.aiDao().clearSuggestions()
            db.aiDao().clearHistory()
            db.aiDao().upsertSettings(aiSettings ?: com.hamdars.app.ai.data.AiSettings())
            db.aiDao().upsertRemoteConfig(aiRemote ?: com.hamdars.app.ai.data.AiRemoteConfig())
            db.aiDao().upsertLocalModel(aiLocal ?: com.hamdars.app.ai.data.AiLocalModel())
            aiHistory.forEach { db.aiDao().insertHistory(it) }
            aiSuggestions.forEach { db.aiDao().insertSuggestion(it) }
            // Vocab tables: restored from v6 backups, empty for v1–v5.
            vocabDecks.forEach { db.vocabDao().insertDeck(it) }
            vocabCards.forEach { db.vocabDao().insertCard(it) }
            vocabLogs.forEach { db.vocabDao().insertLog(it) }
            // Meeting notes + private notes (v7): children of the projects
            // inserted above; no ordering constraint among themselves.
            meetingNotes.forEach { db.meetingNoteDao().insert(it) }
            notes.forEach { db.noteDao().insert(it) }
        }
        // Rebuild all alarms to match the restored data (§7).
        scheduler.scheduleAll()
    }

    /** Parse EVERYTHING + FK sanity; throws on any problem, touches no state. */
    internal fun parseAndValidate(json: String): ParsedBackup =
        BackupParser.parseAndValidate(json)
}
