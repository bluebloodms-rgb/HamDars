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

    @Test
    fun migrate6To7_addsWorkDomainTables() {
        var db = helper.createDatabase(TEST_DB, 6)
        db.execSQL(
            "INSERT INTO tasks (title, type, courseId, dueAt, priority, estimateMinutes, status, notes, createdAt, completedAt) " +
                "VALUES ('گزارش آزمایشگاه', 'STUDY', NULL, '2026-10-15T18:00', 'HIGH', 50, 'TODO', NULL, '2026-10-14T09:00', NULL)",
        )
        db.close()
        db = helper.runMigrationsAndValidate(TEST_DB, 7, true, MIGRATION_6_7)
        // The v6 task survives, and the three new columns are readable (nullable, no DEFAULT).
        val t = db.query("SELECT title, domain, projectId, milestoneId FROM tasks")
        assertTrue(t.moveToFirst())
        assertEquals("گزارش آزمایشگاه", t.getString(0))
        assertTrue(t.isNull(1))
        assertTrue(t.isNull(2))
        assertTrue(t.isNull(3))
        t.close()
        // New tables are usable at the exact migrated shape. The v6→v7 crash this
        // locks: hand-written CREATE TABLE without the comma before FOREIGN KEY.
        db.execSQL(
            "INSERT INTO work_projects (name, domain, color, createdAt) " +
                "VALUES ('پروژه الکترونیک', 'WORK', '#315A4A', '2026-10-14T09:00')",
        )
        db.execSQL(
            "INSERT INTO milestones (projectId, name, targetDate, status, createdAt) " +
                "VALUES (1, 'آزمایش سخت‌افزار', '2026-11-01', 'OPEN', '2026-10-14T09:00')",
        )
        db.execSQL(
            "INSERT INTO meeting_notes (projectId, milestoneId, title, content, isPrivate, domain, createdAt) " +
                "VALUES (1, 1, 'جلسه هفتگی', 'یادداشت جلسه', 0, 'WORK', '2026-10-14T09:00')",
        )
        val m = db.query("SELECT title FROM meeting_notes WHERE milestoneId = 1")
        assertTrue(m.moveToFirst())
        assertEquals("جلسه هفتگی", m.getString(0))
        m.close()
        // The typed task columns can carry the new domain payload.
        db.execSQL("UPDATE tasks SET domain = 'WORK', projectId = 1, milestoneId = 1 WHERE id = 1")
        val d = db.query("SELECT domain, projectId, milestoneId FROM tasks WHERE id = 1")
        assertTrue(d.moveToFirst())
        assertEquals("WORK", d.getString(0))
        assertEquals(1, d.getInt(1))
        assertEquals(1, d.getInt(2))
        d.close()
        // The FK clauses the comma fix surrounds belong to this migration.
        // validateEntities=true already compares them against the entities; this
        // pins the rules explicitly. They are read as schema metadata because FK
        // *enforcement* is a per-connection pragma (Room enables it at runtime,
        // this harness does not) — so the assertion must not depend on it.
        val fk = db.query("PRAGMA foreign_key_list('meeting_notes')")
        var sawProjectsCascade = false
        var sawMilestonesSetNull = false
        while (fk.moveToNext()) {
            val to = fk.getString(fk.getColumnIndexOrThrow("table"))
            val onDelete = fk.getString(fk.getColumnIndexOrThrow("on_delete"))
            if (to == "work_projects" && onDelete == "CASCADE") sawProjectsCascade = true
            if (to == "milestones" && onDelete == "SET NULL") sawMilestonesSetNull = true
        }
        fk.close()
        assertTrue("meeting_notes → work_projects must be ON DELETE CASCADE", sawProjectsCascade)
        assertTrue("meeting_notes → milestones must be ON DELETE SET NULL", sawMilestonesSetNull)
        // Deleting a milestone must never delete the note (SET NULL by schema).
        db.execSQL("DELETE FROM milestones WHERE id = 1")
        val left = db.query("SELECT COUNT(*) FROM meeting_notes")
        assertTrue(left.moveToFirst())
        assertEquals(1, left.getInt(0))
        left.close()
        db.close()
    }

    @Test
    fun migrate7To8_completesUnifiedDataLayer() {
        var db = helper.createDatabase(TEST_DB, 7)
        // Seed v7 rows across every table this migration touches.
        db.execSQL(
            "INSERT INTO work_projects (name, domain, color, createdAt) " +
                "VALUES ('پروژه الکترونیک', 'work', '#315A4A', '2026-10-30T09:00')",
        )
        db.execSQL(
            "INSERT INTO milestones (projectId, name, targetDate, status, createdAt) " +
                "VALUES (1, 'آزمایش سخت‌افزار', '2026-11-01', 'ACTIVE', '2026-10-30T09:00')",
        )
        db.execSQL(
            "INSERT INTO meeting_notes (projectId, milestoneId, title, content, isPrivate, domain, createdAt) " +
                "VALUES (1, 1, 'جلسه هفتگی', 'یادداشت جلسه', 0, 'work', '2026-10-30T09:00')",
        )
        db.execSQL(
            "INSERT INTO ai_local_model (id, displayName, fileName, expectedSha256, sizeBytes, status) " +
                "VALUES (1, 'qwen', 'qwen.task', 'abc', 1000, 'READY')",
        )
        db.close()
        db = helper.runMigrationsAndValidate(TEST_DB, 8, true, MIGRATION_7_8)
        // Existing project rows default to ACTIVE and survive untouched.
        val p = db.query("SELECT name, status, description, startDate, endDate FROM work_projects")
        assertTrue(p.moveToFirst())
        assertEquals("پروژه الکترونیک", p.getString(0))
        assertEquals("ACTIVE", p.getString(1))
        assertTrue(p.isNull(2))
        assertTrue(p.isNull(3))
        assertTrue(p.isNull(4))
        p.close()
        // The seeded meeting note survives; actionItemsJson starts NULL.
        val n = db.query("SELECT title, actionItemsJson FROM meeting_notes")
        assertTrue(n.moveToFirst())
        assertEquals("جلسه هفتگی", n.getString(0))
        assertTrue(n.isNull(1))
        n.close()
        // ai_local_model.fileExists defaults to 1 (true) for existing rows.
        val f = db.query("SELECT fileExists FROM ai_local_model WHERE id = 1")
        assertTrue(f.moveToFirst())
        assertEquals(1, f.getInt(0))
        f.close()
        // The new notes table is usable at the exact migrated shape.
        db.execSQL(
            "INSERT INTO notes (domain, ownerEntity, ownerId, title, payloadEncrypted, nonce, isPrivate, createdAt, updatedAt) " +
                "VALUES ('WORK', 'project', 1, 'یادداشت خصوصی', x'00112233', x'0a0b0c0d0e0f10111213', 1, '2026-10-30T10:00', '2026-10-30T10:00')",
        )
        val no = db.query("SELECT title, isPrivate FROM notes WHERE ownerEntity = 'project' AND ownerId = 1")
        assertTrue(no.moveToFirst())
        assertEquals("یادداشت خصوصی", no.getString(0))
        assertEquals(1, no.getInt(1))
        no.close()
        // settings gained the nullable WebRemote token hash column.
        val s = db.query("SELECT webremoteTokenHash FROM settings")
        s.close()
        db.close()
    }

    companion object {
        private const val TEST_DB = "migration-test"
    }
}
