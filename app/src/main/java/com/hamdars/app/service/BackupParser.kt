package com.hamdars.app.service

import com.google.gson.GsonBuilder
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.hamdars.app.data.db.Settings

/**
 * Pure-JVM backup parsing + validation, extracted from [BackupService] so the
 * v7 work-domain FK rules and the version gate are unit-testable without a
 * Room database. The service delegates here; the Gson instance is injected so
 * tests use the exact same configuration as production.
 */
internal object BackupParser {

    private val gson = GsonBuilder().create()

    /** Parse EVERYTHING + FK sanity; throws on any problem, touches no state. */
    fun parseAndValidate(json: String): ParsedBackup {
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
        // Work domain (v7): v6-and-older backups have no work section — empty lists.
        val workProjects = parseList<com.hamdars.app.data.db.WorkProject>(root, "work_projects")
        val milestones = parseList<com.hamdars.app.data.db.Milestone>(root, "milestones")
        val meetingNotes = parseList<com.hamdars.app.data.db.MeetingNote>(root, "meeting_notes")
        val notes = parseList<com.hamdars.app.data.db.Note>(root, "notes")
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
        // FK sanity (v7): milestone → project, meeting note → project + milestone,
        // task → project/milestone (only when the task carries them).
        val projectIds = workProjects.map { it.id }.toSet()
        milestones.forEach {
            if (it.projectId !in projectIds) {
                throw IllegalArgumentException("میلستون بدون پروژه معتبر در فایل وجود دارد")
            }
        }
        val milestoneIds = milestones.map { it.id }.toSet()
        meetingNotes.forEach {
            if (it.projectId !in projectIds) {
                throw IllegalArgumentException("یادداشت جلسه بدون پروژه معتبر در فایل وجود دارد")
            }
            if (it.milestoneId != null && it.milestoneId !in milestoneIds) {
                throw IllegalArgumentException("یادداشت جلسه به میلستون نامعتبر اشاره می‌کند")
            }
        }
        tasks.forEach {
            if (it.projectId != null && it.projectId !in projectIds) {
                throw IllegalArgumentException("تسک به پروژه نامعتبر اشاره می‌کند")
            }
            if (it.milestoneId != null && it.milestoneId !in milestoneIds) {
                throw IllegalArgumentException("تسک به میلستون نامعتبر اشاره می‌کند")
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
            workProjects = workProjects,
            milestones = milestones,
            meetingNotes = meetingNotes,
            notes = notes,
        )
    }


    fun parseRoot(json: String): JsonObject {
        val root = try {
            JsonParser.parseString(json).asJsonObject
        } catch (e: Exception) {
            throw IllegalArgumentException("فایل پشتیبان معتبر نیست")
        }
        val version = root.get("version")?.asInt
            ?: throw IllegalArgumentException("نسخه فایل پشتیبان مشخص نیست")
        if (version < BackupService.LEGACY_VERSION || version > BackupService.BACKUP_VERSION) {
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
