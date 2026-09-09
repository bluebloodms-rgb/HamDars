package com.hamdars.app.di

import android.content.Context
import androidx.room.Room
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.core.time.DefaultAppClock
import com.hamdars.app.data.db.HamdarsDatabase
import dagger.Binds
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import javax.inject.Singleton

@Module
@InstallIn(SingletonComponent::class)
object DatabaseModule {

    @Provides
    @Singleton
    fun provideDatabase(@ApplicationContext context: Context): HamdarsDatabase =
        Room.databaseBuilder(context, HamdarsDatabase::class.java, HamdarsDatabase.NAME)
            .fallbackToDestructiveMigrationOnDowngrade()
            .build()

    @Provides fun courseDao(db: HamdarsDatabase) = db.courseDao()
    @Provides fun sessionDao(db: HamdarsDatabase) = db.sessionDao()
    @Provides fun fixedBlockDao(db: HamdarsDatabase) = db.fixedBlockDao()
    @Provides fun taskDao(db: HamdarsDatabase) = db.taskDao()
    @Provides fun habitDao(db: HamdarsDatabase) = db.habitDao()
    @Provides fun planDao(db: HamdarsDatabase) = db.planDao()
    @Provides fun studyLogDao(db: HamdarsDatabase) = db.studyLogDao()
    @Provides fun settingsDao(db: HamdarsDatabase) = db.settingsDao()
}

@Module
@InstallIn(SingletonComponent::class)
abstract class ClockModule {
    /** Binds the clock abstraction (§12.4). Swap for a fake in tests. */
    @Binds
    @Singleton
    abstract fun bindAppClock(impl: DefaultAppClock): AppClock
}
