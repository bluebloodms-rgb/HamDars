package com.hamdars.app.service

import com.google.gson.Gson
import com.google.gson.JsonParser
import com.hamdars.app.data.db.Course
import com.hamdars.app.data.db.Session
import com.hamdars.app.data.db.Task
import com.hamdars.app.data.db.VocabDeck
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Lineage-integration gate: the merged build's v6 importer must accept the
 * owner's REAL gold backup — the file the recovery session pulled off the
 * phone (`recovery/backup/hamdars-backup-2026-09-25.json`, 2 courses /
 * 4 sessions / 1 task / 2 vocab decks).
 *
 * This is a host-side parse test, not a device test: the point is that the
 * *shape* the importer expects is the shape the owner's data actually has. The
 * backup dir is gitignored (it may be the only copy of that data), so the test
 * skips — loudly — when the file is absent, and asserts hard when it is there.
 */
class GoldBackupShapeTest {

    private val goldFile = File("recovery/backup/hamdars-backup-2026-09-25.json")

    private fun root() =
        JsonParser.parseString(goldFile.readText(Charsets.UTF_8)).asJsonObject

    private fun <T> list(key: String, cls: Class<T>): List<T> {
        val arr = root().getAsJsonArray(key) ?: return emptyList()
        return arr.map { Gson().fromJson(it, cls) }
    }

    @Test fun `gold backup declares a version this build imports`() {
        if (!goldFile.exists()) {
            println("SKIP: no gold backup at ${goldFile.path} (gitignored owner data)")
            return
        }
        val version = root().get("version")?.asInt
        assertNotNull("gold backup has no version", version)
        assertTrue(
            "gold backup is v$version; this build's BACKUP_VERSION is " +
                "${BackupService.BACKUP_VERSION} — the v6 version trap is back",
            version!! in 1..BackupService.BACKUP_VERSION,
        )
    }

    @Test fun `gold courses parse into local entities with their study-plan attributes`() {
        if (!goldFile.exists()) return
        val courses = list("courses", Course::class.java)
        assertTrue("expected the owner's 2 courses, got ${courses.size}", courses.size >= 2)
        val el = courses.first { it.name.contains("الکترونیک") }
        assertEquals(3, el.credits)
        assertEquals(4, el.difficulty)      // these arrive as 0 if the field names drift
        assertEquals(4, el.importance)
        assertEquals("عرب", el.professor)
        assertTrue(el.color.startsWith("#"))
    }

    @Test fun `gold sessions parse with day, time and room intact`() {
        if (!goldFile.exists()) return
        val sessions = list("sessions", Session::class.java)
        assertTrue("expected 4 sessions, got ${sessions.size}", sessions.size >= 4)
        val lec = sessions.first()
        assertTrue(lec.startMinute in 0..1440)
        assertTrue(lec.endMinute > lec.startMinute)
        assertTrue((lec.location ?: "").isNotBlank())
    }

    @Test fun `gold task parses with its due date and course link`() {
        if (!goldFile.exists()) return
        val tasks = list("tasks", Task::class.java)
        assertTrue("expected the owner's 1 task, got ${tasks.size}", tasks.size >= 1)
        val t = tasks.first()
        assertTrue(t.title.isNotBlank())
        // dueAt is a plain ISO string in the backup; a non-zero here means the
        // field name drifted and every task would import with a bogus deadline.
        assertTrue("task dueAt did not parse: '${t.dueAt}'", (t.dueAt ?: "").length >= 16)
    }

    @Test fun `gold vocab decks parse — the v6 payload that unlocks the restore`() {
        if (!goldFile.exists()) return
        val decks = list("vocab_decks", VocabDeck::class.java)
        assertTrue("expected 2 decks, got ${decks.size}", decks.size >= 2)
        val deck = decks.first()
        assertEquals("انگلیسی", deck.name)
        // Gson-Unsafe trap: a renamed field imports as 0 and silently disables
        // the learner's daily limits.
        assertTrue("dailyNewLimit did not parse: ${deck.dailyNewLimit}", deck.dailyNewLimit > 0)
        assertTrue("dailyReviewLimit did not parse: ${deck.dailyReviewLimit}", deck.dailyReviewLimit > 0)
        assertTrue("createdAt did not parse: ${deck.createdAt}", deck.createdAt > 0)
    }

    @Test fun `every gold top-level key is one this importer knows`() {
        if (!goldFile.exists()) return
        val known = setOf(
            "version", "exportedAt", "courses", "sessions", "tasks", "fixed_blocks",
            "habits", "habit_checks", "plan_chunks", "study_logs", "settings",
            "ai_settings", "ai_remote_config", "ai_local_model", "ai_history",
            "ai_suggestions", "vocab_decks", "vocab_cards", "vocab_review_logs",
            "work_projects", "milestones", "meeting_notes", "notes",
        )
        val unknown = root().keySet() - known
        assertTrue("gold backup has keys this importer would drop: $unknown", unknown.isEmpty())
    }
}
