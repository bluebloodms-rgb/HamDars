package com.hamdars.app.data.db

import androidx.room.Database
import androidx.room.RoomDatabase

/**
 * HamDars local database — schema version 1.
 * All dates/times are stored as ISO strings ("yyyy-MM-dd", "yyyy-MM-ddTHH:mm")
 * or minutes-from-midnight ints to keep the data layer UI- and locale-agnostic.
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
    ],
    version = 3,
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

    companion object {
        const val NAME = "hamdars.db"
    }
}
