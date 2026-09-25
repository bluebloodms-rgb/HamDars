package com.hamdars.app.data.db

import androidx.room.testing.MigrationTestHelper
import androidx.sqlite.db.framework.FrameworkSQLiteOpenHelperFactory
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * Migration guards (BUG_REPORT B5): hand-written SQL must match Room's generated
 * CREATE TABLE exactly (see the v3→v4 crash; REBUILD.md gotchas, "Migration
 * SQL"). Runs on device via
 * `connectedDebugAndroidTest` — needs an unlocked device for `am instrument`.
 */
@RunWith(AndroidJUnit4::class)
class MigrationTest {

    @get:Rule
    val helper = MigrationTestHelper(
        InstrumentationRegistry.getInstrumentation(),
        HamdarsDatabase::class.java,
    )

    @org.junit.Before
    fun createDbDir() {
        // Fresh installs (or a device that has never launched the app, e.g. right
        // after reboot) have no databases/ dir yet; the helper does not make it.
        val ctx = InstrumentationRegistry.getInstrumentation().targetContext
        ctx.getDatabasePath(TEST_DB).parentFile?.mkdirs()
    }

    @Test
    fun migrate1To2_keepsCourses() {
        var db = helper.createDatabase(TEST_DB, 1)
        db.execSQL(
            "INSERT INTO courses (name, professor, color, credits, notes) " +
                "VALUES ('مدار', 'x', '#fff', 3, NULL)",
        )
        db.close()
        db = helper.runMigrationsAndValidate(TEST_DB, 2, true, MIGRATION_1_2)
        val c = db.query("SELECT name FROM courses")
        assertTrue(c.moveToFirst())
        assertEquals("مدار", c.getString(0))
        c.close()
        assertTrue(db.query("SELECT * FROM growth_habits").count >= 0)
        db.close()
    }

    @Test
    fun migrate2To3_addsChellehSettings() {
        var db = helper.createDatabase(TEST_DB, 2)
        db.close()
        db = helper.runMigrationsAndValidate(TEST_DB, 3, true, MIGRATION_2_3)
        val c = db.query("SELECT chellehGraceEnabled, chellehNudgeTime FROM settings")
        // Fresh v2-vintage DBs carry the single settings row only after app start;
        // the migration itself must at least validate without drift.
        c.close()
        db.close()
    }

    @Test
    fun migrate3To4_createsAiTables() {
        var db = helper.createDatabase(TEST_DB, 3)
        db.execSQL(
            "INSERT INTO courses (name, professor, color, credits, notes) " +
                "VALUES ('مدار', 'x', '#fff', 3, NULL)",
        )
        db.close()
        db = helper.runMigrationsAndValidate(TEST_DB, 4, true, MIGRATION_3_4)
        // The exact regression behind the v3→v4 crash: Room re-validates migrated tables
        // against the entities — validate=true above already asserts it. Probe rows:
        db.execSQL("INSERT INTO ai_settings (id, mode, consentVersion, consentAt) VALUES (1, 'NONE', 0, NULL)")
        val c = db.query("SELECT mode FROM ai_settings WHERE id = 1")
        assertTrue(c.moveToFirst())
        assertEquals("NONE", c.getString(0))
        c.close()
        val courses = db.query("SELECT name FROM courses")
        assertTrue(courses.moveToFirst())
        courses.close()
        db.close()
    }

    @Test
    fun migrate4To5_addsStudyPlanColumns() {
        var db = helper.createDatabase(TEST_DB, 4)
        db.execSQL(
            "INSERT INTO courses (name, professor, color, credits, notes) " +
                "VALUES ('مدار', 'x', '#fff', 3, NULL)",
        )
        db.close()
        db = helper.runMigrationsAndValidate(TEST_DB, 5, true, MIGRATION_4_5)
        val c = db.query("SELECT importance, difficulty, volumePages FROM courses")
        assertTrue(c.moveToFirst())
        assertEquals(3, c.getInt(0))
        assertEquals(3, c.getInt(1))
        assertEquals(0, c.getInt(2))
        c.close()
        db.close()
    }

    @Test
    fun migrate5To6_addsVocabTables() {
        var db = helper.createDatabase(TEST_DB, 5)
        db.execSQL(
            "INSERT INTO courses (name, professor, color, credits, notes, importance, difficulty, volumePages) " +
                "VALUES ('مدار', 'x', '#fff', 3, NULL, 3, 3, 0)",
        )
        db.close()
        db = helper.runMigrationsAndValidate(TEST_DB, 6, true, MIGRATION_5_6)
        // Vocab tables are usable with the exact migrated shape.
        db.execSQL(
            "INSERT INTO vocab_decks (name, courseId, habitId, dailyNewLimit, dailyReviewLimit, createdAt) " +
                "VALUES ('انگلیسی', NULL, NULL, 10, 200, 0)",
        )
        db.execSQL(
            "INSERT INTO vocab_cards (deckId, front, back, example, ease, intervalDays, reps, lapses, " +
                "dueEpochDay, lastReviewedAt, suspended, createdAt) " +
                "VALUES (1, 'apple', 'سیب', NULL, 2.5, 0, 0, 0, NULL, NULL, 0, 0)",
        )
        db.execSQL(
            "INSERT INTO vocab_review_logs (cardId, rating, reviewedAt, prevIntervalDays, newIntervalDays) " +
                "VALUES (1, 4, 0, 0, 1)",
        )
        val c = db.query("SELECT front FROM vocab_cards WHERE deckId = 1")
        assertTrue(c.moveToFirst())
        assertEquals("apple", c.getString(0))
        c.close()
        // Nightly reminder default rides the settings ALTER (21:30 = 1290).
        val m = db.query("SELECT sql FROM sqlite_master WHERE name = 'settings'")
        assertTrue(m.moveToFirst())
        assertTrue(m.getString(0).contains("DEFAULT 1290"))
        m.close()
        val courses = db.query("SELECT name FROM courses")
        assertTrue(courses.moveToFirst())
        assertEquals("مدار", courses.getString(0))
        courses.close()
        db.close()
    }

    companion object {
        private const val TEST_DB = "migration-test"
    }
}
