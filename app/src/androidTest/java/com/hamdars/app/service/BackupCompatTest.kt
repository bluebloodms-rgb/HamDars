package com.hamdars.app.service

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.hamdars.app.data.db.HamdarsDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlinx.coroutines.runBlocking

/**
 * Item-3 backup compatibility: fixtures backup_v1..v4.json
 * (test-evidence/fixtures, also androidTest assets) must all import cleanly
 * on the current (v6) code, with version-appropriate defaults.
 * v1 + v2 are the mandatory PRD cases; v3/v4 ride the same harness.
 * NOTE: no v3 backup ever shipped (1→2→4); backup_v3.json is a faithful
 * reconstruction (v2 shape + chelleh settings columns), labeled as such.
 * Runs on device via `connectedDebugAndroidTest` — run
 * `tooling/pretest_backup.sh backup` first (it uninstalls the app).
 */
@RunWith(AndroidJUnit4::class)
class BackupCompatTest {

    private lateinit var db: HamdarsDatabase
    private lateinit var service: BackupService

    @Before
    fun createDb() {
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        db = Room.inMemoryDatabaseBuilder(ctx, HamdarsDatabase::class.java)
            .allowMainThreadQueries()
            .build()
        val clock = com.hamdars.app.core.time.DefaultAppClock(ctx.applicationContext)
        val settingsRepo = com.hamdars.app.data.repo.SettingsRepository(db.settingsDao())
        val scheduler = ReminderScheduler(
            ctx.applicationContext, db.taskDao(), db.sessionDao(), db.courseDao(),
            settingsRepo, db.chellehDao(), db.vocabDao(), clock,
        )
        val safety = object : SafetyBackupStore {
            override fun save(json: String): String = json
        }
        service = BackupService(db, clock, scheduler, safety)
    }

    @After
    fun closeDb() {
        db.close()
    }

    private fun fixture(name: String): String =
        InstrumentationRegistry.getInstrumentation().context.assets
            .open(name).bufferedReader().use { it.readText() }

    @Test fun importV1_baseTablesAndDefaults() = runBlocking {
        service.importJson(fixture("backup_v1.json"))
        val course = db.courseDao().allOrdered().single()
        assertEquals("مدار الکتریکی ۱", course.name)
        // v1 courses lack study-plan attributes → normalized, not zero.
        assertEquals(3, course.importance)
        assertEquals(3, course.difficulty)
        assertEquals(0, course.volumePages)
        assertEquals(1, db.sessionDao().all().size)
        assertEquals(1, db.taskDao().all().size)
        assertEquals(1, db.fixedBlockDao().all().size)
        assertEquals(1, db.habitDao().all().size)
        assertEquals(1, db.habitDao().allChecks().size)
        assertEquals(1, db.planDao().all().size)
        assertEquals(1, db.studyLogDao().all().size)
        // Missing sections → defaults, nothing crashes.
        val settings = db.settingsDao().get()!!
        assertEquals(true, settings.chellehGraceEnabled)
        assertEquals(1260, settings.chellehNudgeTime)
        assertEquals(1290, settings.vocabReminderTime)
        assertEquals("NONE", db.aiDao().settings()?.mode)
        assertTrue(db.vocabDao().allDecksForBackup().isEmpty())
    }

    @Test fun importV2_chellehTables() = runBlocking {
        service.importJson(fixture("backup_v2.json"))
        assertEquals(1, db.courseDao().allOrdered().size)
        assertEquals("مطالعه", db.chellehDao().allHabits().single().name)
        assertEquals(1, db.chellehDao().allChellehs().size)
        assertEquals("SMALL", db.chellehDao().allBites().single().bite)
    }

    @Test fun importV3_chellehSettingsPassthrough() = runBlocking {
        service.importJson(fixture("backup_v3.json"))
        // Custom values survive — defaults must NOT overwrite present fields.
        val settings = db.settingsDao().get()!!
        assertEquals(false, settings.chellehGraceEnabled)
        assertEquals(1200, settings.chellehNudgeTime)
        assertEquals(1, db.chellehDao().allHabits().size)
    }

    @Test fun importV4_aiTables() = runBlocking {
        service.importJson(fixture("backup_v4.json"))
        assertEquals("REMOTE", db.aiDao().settings()?.mode)
        assertEquals("ba/gpt-5-mini", db.aiDao().remoteConfig()?.model)
        assertEquals("READY", db.aiDao().localModel()?.status)
        assertEquals(1, db.aiDao().recentHistory(100).size)
        assertEquals(1, db.aiDao().allSuggestions().size)
        assertEquals(1, db.courseDao().allOrdered().size)
    }
}
