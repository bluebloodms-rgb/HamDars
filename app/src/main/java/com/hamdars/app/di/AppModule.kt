package com.hamdars.app.di

import android.content.Context
import androidx.room.Room
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.core.time.DefaultAppClock
import com.hamdars.app.data.db.HamdarsDatabase
import com.hamdars.app.data.db.MIGRATION_1_2
import com.hamdars.app.data.db.MIGRATION_2_3
import com.hamdars.app.data.db.MIGRATION_3_4
import com.hamdars.app.data.db.MIGRATION_4_5
import com.hamdars.app.data.db.MIGRATION_5_6
import com.hamdars.app.data.db.MIGRATION_6_7
import com.hamdars.app.data.db.MIGRATION_7_8
import com.hamdars.app.data.repo.KeystoreNoteKeyProvider
import com.hamdars.app.data.repo.NoteCrypto
import com.hamdars.app.service.CacheSafetyBackupStore
import com.hamdars.app.service.ChellehSettingsStore
import com.hamdars.app.service.DefaultChellehSettingsStore
import com.hamdars.app.service.SafetyBackupStore
import java.io.File
import dagger.Binds
import com.hamdars.app.service.ReminderScheduler
import com.hamdars.app.service.TaskReminderSink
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
            .addMigrations(MIGRATION_1_2, MIGRATION_2_3, MIGRATION_3_4, MIGRATION_4_5, MIGRATION_5_6, MIGRATION_6_7, MIGRATION_7_8)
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
    @Provides fun chellehDao(db: HamdarsDatabase) = db.chellehDao()
    @Provides fun aiDao(db: HamdarsDatabase) = db.aiDao()
    @Provides fun vocabDao(db: HamdarsDatabase) = db.vocabDao()
    @Provides fun workProjectDao(db: HamdarsDatabase) = db.workProjectDao()
    @Provides fun milestoneDao(db: HamdarsDatabase) = db.milestoneDao()
    @Provides fun meetingNoteDao(db: HamdarsDatabase) = db.meetingNoteDao()
    @Provides fun noteDao(db: HamdarsDatabase) = db.noteDao()

    /**
     * NoteCrypto with the production Keystore key provider (Slice 4/5).
     * Unit tests construct NoteCrypto directly with a raw AES key — they never
     * touch this binding.
     */
    @Provides
    @Singleton
    fun noteCrypto(provider: KeystoreNoteKeyProvider): NoteCrypto = NoteCrypto(provider)

    /** Part C: where `BackupService.importJson` writes its internal safety copy. */
    @Provides @Singleton
    fun safetyStore(
        @ApplicationContext context: Context,
        clock: AppClock,
    ): SafetyBackupStore =
        CacheSafetyBackupStore(File(context.cacheDir, "hamdars-safety"), clock)
}

@Module
@InstallIn(SingletonComponent::class)
abstract class ClockModule {
    /** Binds the clock abstraction (§12.4). Swap for a fake in tests. */
    @Binds
    @Singleton
    abstract fun bindAppClock(impl: DefaultAppClock): AppClock

    /** Binds the Chelleh settings bridge (grace toggle + nudge time, §17.4g). */
    @Binds
    @Singleton
    abstract fun bindChellehSettingsStore(
        impl: DefaultChellehSettingsStore,
    ): ChellehSettingsStore

    /**
     * The batch transaction's compensation path is only testable through this seam;
     * see [TaskReminderSink] for why it exists.
     */
    @Binds
    @Singleton
    abstract fun bindTaskReminderSink(impl: ReminderScheduler): TaskReminderSink
}
