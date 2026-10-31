package com.hamdars.app.service

import com.hamdars.app.ai.data.AiHistoryRow
import com.hamdars.app.ai.data.AiLocalModel
import com.hamdars.app.ai.data.AiRemoteConfig
import com.hamdars.app.ai.data.AiSettings
import com.hamdars.app.ai.data.AiSuggestionRow
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.Chelleh
import com.hamdars.app.data.db.Course
import com.hamdars.app.data.db.DailyBite
import com.hamdars.app.data.db.FixedBlock
import com.hamdars.app.data.db.GrowthHabit
import com.hamdars.app.data.db.Habit
import com.hamdars.app.data.db.HabitCheck
import com.hamdars.app.data.db.MeetingNote
import com.hamdars.app.data.db.Milestone
import com.hamdars.app.data.db.Note
import com.hamdars.app.data.db.PlanChunk
import com.hamdars.app.data.db.Session
import com.hamdars.app.data.db.Settings
import com.hamdars.app.data.db.StudyLog
import com.hamdars.app.data.db.Task
import com.hamdars.app.data.db.VocabCard
import com.hamdars.app.data.db.VocabDeck
import com.hamdars.app.data.db.VocabReviewLog
import com.hamdars.app.data.db.WorkProject
import java.io.File

/**
 * Part C: import self-protection.
 *
 * `BackupService.importJson` used to rely on a "caller must safety-export
 * first" contract (`BackupVm` did it, `BackupDebugReceiver` did not). That
 * contract depended on every caller remembering — it has now been removed.
 * The import writes its own safety copy of the current DB through
 * [SafetyBackupStore] after validation and before any destructive write, so
 * calling `importJson` directly is always safe.
 */
interface SafetyBackupStore {
    /** Persist [json] (a safety copy of the current DB); returns where it went. */
    fun save(json: String): String
}

/** Production store: one dated file under the app cache dir (never exported). */
class CacheSafetyBackupStore(
    private val dir: File,
    private val clock: AppClock,
) : SafetyBackupStore {
    override fun save(json: String): String {
        dir.mkdirs()
        val f = File(dir, "hamdars-safety-${clock.today()}.json")
        f.writeText(json)
        return f.absolutePath
    }
}

/** A fully validated backup, ready to replace the DB with. */
data class ParsedBackup(
    val courses: List<Course> = emptyList(),
    val sessions: List<Session> = emptyList(),
    val tasks: List<Task> = emptyList(),
    val blocks: List<FixedBlock> = emptyList(),
    val chunks: List<PlanChunk> = emptyList(),
    val logs: List<StudyLog> = emptyList(),
    val habits: List<Habit> = emptyList(),
    val checks: List<HabitCheck> = emptyList(),
    val growthHabits: List<GrowthHabit> = emptyList(),
    val chellehs: List<Chelleh> = emptyList(),
    val bites: List<DailyBite> = emptyList(),
    val aiSettings: AiSettings? = null,
    val aiRemote: AiRemoteConfig? = null,
    val aiLocal: AiLocalModel? = null,
    val aiHistory: List<AiHistoryRow> = emptyList(),
    val aiSuggestions: List<AiSuggestionRow> = emptyList(),
    val settings: Settings? = null,
    /** Vocab module (v6): absent in v5 backups → empty lists. */
    val vocabDecks: List<VocabDeck> = emptyList(),
    val vocabCards: List<VocabCard> = emptyList(),
    val vocabLogs: List<VocabReviewLog> = emptyList(),
    /** Work domain (v7): absent in v1–v6 backups → empty lists. */
    val workProjects: List<WorkProject> = emptyList(),
    val milestones: List<Milestone> = emptyList(),
    val meetingNotes: List<MeetingNote> = emptyList(),
    /** Private notes (v7): absent in v1–v6 backups → empty lists. */
    val notes: List<Note> = emptyList(),
)

/**
 * The self-protecting import sequence, extracted so the ordering is unit-testable:
 * parse+validate first (throws: nothing written, nothing replaced), then export
 * the current DB and save it as the safety copy, then replace. The caller does
 * nothing beforehand — safety is produced inside, unconditionally.
 */
object BackupImportRunner {
    suspend fun run(
        json: String,
        parse: (String) -> ParsedBackup,
        exportCurrent: suspend () -> String,
        saveSafety: (String) -> String,
        replace: suspend (ParsedBackup) -> Unit,
    ): String {
        val parsed = parse(json)
        val safetyPath = saveSafety(exportCurrent())
        replace(parsed)
        return safetyPath
    }
}
