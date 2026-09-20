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
        const val BACKUP_VERSION = 6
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
            growthHabits = count("growth_habits"),
            chellehs = count("chellehs"),
            dailyBites = count("daily_bites"),
            aiSuggestions = count("ai_suggestions"),
            vocabDecks = count("vocab_decks"),
            vocabCards = count("vocab_cards"),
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

    /** Parse EVERYTHING + FK sanity; throws on any problem, touches no state. */
    internal fun parseAndValidate(json: String): ParsedBackup {
        val root = parseRoot(json)
        // Parse EVERYTHING before touching the DB: any failure aborts early.
        val courses = parseList<com.hamdars.app.data.db.Course>(root, "courses")
        val sessions = parseList<com.hamdars.app.data.db.Session>(root, "sessions")
        val tasks = parseList<com.hamdars.app.data.db.Task>(root, "tasks")
        val blocks = parseList<com.hamdars.app.data.db.FixedBlock>(root, "fixed_blocks")
        val chunks = parseList<com.hamdars.app.data.db.PlanChunk>(root, "plan_chunks")
        val logs = parseList<com.hamdars.app.data.db.StudyLog>(root, "study_logs")
        val habits = parseList<com.hamdars.app.data.db.Habit>(root, "habits")
        val checks = parseList<com.hamdars.app.data.db.HabitCheck>(root, "habit_checks")
        val growthHabits = parseList<com.hamdars.app.data.db.GrowthHabit>(root, "growth_habits")
        val chellehs = parseList<com.hamdars.app.data.db.Chelleh>(root, "chellehs")
        val bites = parseList<com.hamdars.app.data.db.DailyBite>(root, "daily_bites")
        // AI tables (v4): older backups have no AI section — reset to defaults.
        val aiSettings: com.hamdars.app.ai.data.AiSettings? = try {
            root.get("ai_settings")?.takeIf { !it.isJsonNull }?.let {
                gson.fromJson(it, com.hamdars.app.ai.data.AiSettings::class.java)
            }
        } catch (e: Exception) {
            throw IllegalArgumentException("بخش تنظیمات هوش مصنوعی فایل خراب است")
        }
        val aiRemote: com.hamdars.app.ai.data.AiRemoteConfig? = try {
            root.get("ai_remote_config")?.takeIf { !it.isJsonNull }?.let {
                gson.fromJson(it, com.hamdars.app.ai.data.AiRemoteConfig::class.java)
            }
        } catch (e: Exception) {
            throw IllegalArgumentException("بخش پیکربندی هوش مصنوعی فایل خراب است")
        }
        val aiLocal: com.hamdars.app.ai.data.AiLocalModel? = try {
            root.get("ai_local_model")?.takeIf { !it.isJsonNull }?.let {
                gson.fromJson(it, com.hamdars.app.ai.data.AiLocalModel::class.java)
            }
        } catch (e: Exception) {
            throw IllegalArgumentException("بخش مدل هوش مصنوعی فایل خراب است")
        }
        val aiHistory = parseList<com.hamdars.app.ai.data.AiHistoryRow>(root, "ai_history")
        val aiSuggestions = parseList<com.hamdars.app.ai.data.AiSuggestionRow>(root, "ai_suggestions")
        // Vocab tables (v6): v5 backups have no vocab section — empty lists.
        val vocabDecks = parseList<com.hamdars.app.data.db.VocabDeck>(root, "vocab_decks")
        val vocabCards = parseList<com.hamdars.app.data.db.VocabCard>(root, "vocab_cards")
        val vocabLogs = parseList<com.hamdars.app.data.db.VocabReviewLog>(root, "vocab_review_logs")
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
        // FK sanity (v2): every chelleh → habit, every bite → habit + chelleh.
        val growthIds = growthHabits.map { it.id }.toSet()
        chellehs.forEach {
            if (it.habitId !in growthIds) {
                throw IllegalArgumentException("چله بدون عادت معتبر در فایل وجود دارد")
            }
        }
        val chellehIds = chellehs.map { it.id }.toSet()
        bites.forEach {
            if (it.habitId !in growthIds || it.chellehId !in chellehIds) {
                throw IllegalArgumentException("لقمه بدون عادت یا چله معتبر در فایل وجود دارد")
            }
        }
        // FK sanity (v6): every card → deck, every review log → card.
        val deckIds = vocabDecks.map { it.id }.toSet()
        vocabCards.forEach {
            if (it.deckId !in deckIds) {
                throw IllegalArgumentException("کارت بدون دسته معتبر در فایل وجود دارد")
            }
        }
        val vocabCardIds = vocabCards.map { it.id }.toSet()
        vocabLogs.forEach {
            if (it.cardId !in vocabCardIds) {
                throw IllegalArgumentException("مرور بدون کارت معتبر در فایل وجود دارد")
            }
        }
        return ParsedBackup(
            courses = courses,
            sessions = sessions,
            tasks = tasks,
            blocks = blocks,
            chunks = chunks,
            logs = logs,
            habits = habits,
            checks = checks,
            growthHabits = growthHabits,
            chellehs = chellehs,
            bites = bites,
            aiSettings = aiSettings,
            aiRemote = aiRemote,
            aiLocal = aiLocal,
            aiHistory = aiHistory,
            aiSuggestions = aiSuggestions,
            settings = settings,
            vocabDecks = vocabDecks,
            vocabCards = vocabCards,
            vocabLogs = vocabLogs,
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
        if (version < LEGACY_VERSION || version > BACKUP_VERSION) {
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
