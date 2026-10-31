package com.hamdars.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.hamdars.app.ai.data.AiHistoryRow
import com.hamdars.app.ai.data.AiRemoteConfig
import com.hamdars.app.ai.data.AiSettings
import com.hamdars.app.ai.data.AiLocalModel
import com.hamdars.app.ai.data.AiSuggestionRow

/**
 * HamDars local database — schema version 8 (v8 completes the unified data
 * layer: work-project lifecycle columns, encrypted meeting-note action items,
 * the private `notes` table, AI model file-integrity flag and the WebRemote
 * token hash; see docs/05-tech/DATA_MODEL.md and docs/TODO.md 2026-10-31).
 * All dates/times are stored as ISO strings ("yyyy-MM-dd", "yyyy-MM-ddTHH:mm")
 * or minutes-from-midnight ints to keep the data layer UI- and locale-agnostic.
 * Vocab SRS day math uses epoch days / epoch millis (AppClock-derived).
 */
@Database(
    entities = [
        Course::class,
        Session::class,
        Task::class,
        FixedBlock::class,
        Habit::class,
        HabitCheck::class,
        PlanChunk::class,
        StudyLog::class,
        Settings::class,
        GrowthHabit::class,
        Chelleh::class,
        DailyBite::class,
        AiSettings::class,
        AiRemoteConfig::class,
        AiLocalModel::class,
        AiHistoryRow::class,
        AiSuggestionRow::class,
        VocabDeck::class,
        VocabCard::class,
        VocabReviewLog::class,
        WorkProject::class,
        Milestone::class,
        MeetingNote::class,
        Note::class,
    ],
    version = 8,
    exportSchema = true,
)
abstract class HamdarsDatabase : RoomDatabase() {
    abstract fun courseDao(): CourseDao
    abstract fun sessionDao(): SessionDao
    abstract fun fixedBlockDao(): FixedBlockDao
    abstract fun taskDao(): TaskDao
    abstract fun habitDao(): HabitDao
    abstract fun planDao(): PlanDao
    abstract fun studyLogDao(): StudyLogDao
    abstract fun settingsDao(): SettingsDao
    abstract fun chellehDao(): ChellehDao
    abstract fun aiDao(): com.hamdars.app.ai.data.AiDao
    abstract fun vocabDao(): VocabDao
    abstract fun workProjectDao(): WorkProjectDao
    abstract fun milestoneDao(): MilestoneDao
    abstract fun meetingNoteDao(): MeetingNoteDao
    abstract fun noteDao(): NoteDao

    companion object {
        const val NAME = "hamdars.db"
    }
}
