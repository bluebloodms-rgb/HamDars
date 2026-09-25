package com.hamdars.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase
import com.hamdars.app.ai.data.AiHistoryRow
import com.hamdars.app.ai.data.AiRemoteConfig
import com.hamdars.app.ai.data.AiSettings
import com.hamdars.app.ai.data.AiLocalModel
import com.hamdars.app.ai.data.AiSuggestionRow
import com.hamdars.app.vocab.VocabCard
import com.hamdars.app.vocab.VocabDeck
import com.hamdars.app.vocab.VocabReviewLog

/**
 * HamDars local database — schema version 6.
 * All dates/times are stored as ISO strings ("yyyy-MM-dd", "yyyy-MM-ddTHH:mm")
 * or minutes-from-midnight ints to keep the data layer UI- and locale-agnostic.
 * Vocab SRS uses epoch ms (createdAt/reviewedAt) and epoch days (dueEpochDay).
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
    ],
    version = 6,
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
    abstract fun vocabDao(): com.hamdars.app.vocab.VocabDao

    companion object {
        const val NAME = "hamdars.db"
    }
}
