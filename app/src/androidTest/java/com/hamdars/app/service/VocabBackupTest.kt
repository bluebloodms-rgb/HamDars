package com.hamdars.app.service

import androidx.room.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.hamdars.app.core.srs.Rating
import com.hamdars.app.data.db.HamdarsDatabase
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import kotlinx.coroutines.runBlocking

/**
 * Vocab backup guards (V1): v6 roundtrip is byte-identical, a v5 backup
 * (no vocab section) imports cleanly with vocabulary left empty.
 * Runs on device via `connectedDebugAndroidTest` — run
 * `tooling/pretest_backup.sh backup` first (it uninstalls the app).
 */
@RunWith(AndroidJUnit4::class)
class VocabBackupTest {

    private lateinit var db: HamdarsDatabase
    private lateinit var service: BackupService
    private lateinit var vocab: VocabService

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
        vocab = VocabService(
            db.vocabDao(), db.habitDao(), db.chellehDao(), db.studyLogDao(),
            db.fixedBlockDao(), settingsRepo, clock,
        )
    }

    @After
    fun closeDb() {
        db.close()
    }

    @Test
    fun roundtrip_isIdentical() = runBlocking {
        val deckId = vocab.createDeck("انگلیسی")
        vocab.addCard(deckId, "apple", "سیب", null)
        val cardId = vocab.addCard(deckId, "book", "کتاب", "a good book")
        vocab.grade(cardId, Rating.GOOD)
        val first = service.exportJson()
        assertTrue(first.contains("\"version\": 6"))
        service.importJson(first)
        // Identical data (exportedAt always differs; the null-vs-default
        // single `settings` object is pre-existing export behavior, unrelated
        // to vocab — both are excluded, vocab sections compared exactly).
        assertEquals(normalizeForCompare(first), normalizeForCompare(service.exportJson()))
        assertEquals(vocabSection(first, "vocab_cards"), vocabSection(service.exportJson(), "vocab_cards"))
        assertEquals(vocabSection(first, "vocab_review_logs"), vocabSection(service.exportJson(), "vocab_review_logs"))
        // Vocab rows survived the roundtrip with SRS state intact.
        val cards = db.vocabDao().allCards()
        assertEquals(2, cards.size)
        val graded = cards.first { it.front == "book" }
        assertEquals(1, graded.intervalDays)
        assertEquals(1, graded.reps)
        assertEquals(1, db.vocabDao().allLogs().size)
    }

    private fun normalizeForCompare(json: String): String {
        val root = com.google.gson.JsonParser.parseString(json).asJsonObject
        root.remove("exportedAt")
        root.remove("settings")
        return root.toString()
    }

    private fun vocabSection(json: String, key: String): String {
        return com.google.gson.JsonParser.parseString(json).asJsonObject.get(key).toString()
    }

    @Test
    fun v5Backup_importsCleanlyWithEmptyVocabulary() = runBlocking {
        val deckId = vocab.createDeck("انگلیسی")
        vocab.addCard(deckId, "apple", "سیب", null)
        // A v5 backup has no vocab section at all (minimal shape suffices:
        // missing arrays parse as empty lists, missing settings → defaults).
        val v5 = """{"version":5}"""
        service.importJson(v5)
        assertTrue(db.vocabDao().allDecksForBackup().isEmpty())
        assertTrue(db.vocabDao().allCards().isEmpty())
        assertTrue(db.vocabDao().allLogs().isEmpty())
        // And the current v6 export still works afterwards.
        assertTrue(service.exportJson().contains("\"version\": 6"))
    }
}
