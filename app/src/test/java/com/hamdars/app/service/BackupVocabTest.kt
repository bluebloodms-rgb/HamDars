package com.hamdars.app.service

import com.google.gson.GsonBuilder
import com.google.gson.JsonParser
import com.hamdars.app.data.db.Settings
import com.hamdars.app.vocab.VocabCard
import com.hamdars.app.vocab.VocabDeck
import com.hamdars.app.vocab.VocabReviewLog
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assume.assumeTrue
import org.junit.Test

/**
 * SPEC A backup contract without Room (full BackupService needs a database —
 * withTransaction cannot run on JVM): the v6 vocab section roundtrips through
 * the SAME Gson + parseVocabSection path importJson uses, v5 files yield empty
 * vocab, and the real gold file parses to its 2 decks. On-device import of the
 * gold file is acceptance A-V3.
 */
class BackupVocabTest {

    private val gson = GsonBuilder().setPrettyPrinting().create()

    private fun deck(id: Long) = VocabDeck(
        id = id, name = "انگلیسی", courseId = null, habitId = 7L,
        dailyNewLimit = 10, dailyReviewLimit = 200, createdAt = 1790090539546L,
    )

    @Test fun `vocab section roundtrips byte-stable field names`() {
        val root = com.google.gson.JsonObject()
        root.add("vocab_decks", gson.toJsonTree(listOf(deck(2))))
        root.add(
            "vocab_cards",
            gson.toJsonTree(
                listOf(
                    VocabCard(
                        id = 5, deckId = 2, front = "apple", back = "سیب", example = null,
                        ease = 2.5, intervalDays = 1, reps = 1, lapses = 0,
                        dueEpochDay = 20356L, lastReviewedAt = 1790090600000L,
                        suspended = false, createdAt = 1790090539600L,
                    ),
                ),
            ),
        )
        root.add(
            "vocab_review_logs",
            gson.toJsonTree(
                listOf(
                    VocabReviewLog(
                        id = 9, cardId = 5, rating = 4, reviewedAt = 1790090600000L,
                        prevIntervalDays = 0, newIntervalDays = 1,
                    ),
                ),
            ),
        )
        // Export path re-serializes identically (field names are the contract).
        val json = gson.toJson(root)
        assertTrue(json.contains("\"dueEpochDay\""))
        assertTrue(json.contains("\"dailyNewLimit\""))
        val back = parseVocabSection(JsonParser.parseString(json).asJsonObject, gson)
        assertEquals(listOf(deck(2)), back.decks)
        assertEquals(1, back.cards.size)
        assertEquals("apple", back.cards.single().front)
        assertEquals(4, back.logs.single().rating)
    }

    @Test fun `v5 file without vocab keys yields empty vocab`() {
        val root = JsonParser.parseString("""{"version":5,"courses":[]}""").asJsonObject
        val back = parseVocabSection(root, gson)
        assertTrue(back.decks.isEmpty())
        assertTrue(back.cards.isEmpty())
        assertTrue(back.logs.isEmpty())
    }

    @Test fun `corrupt vocab section throws per-key Persian error`() {
        val root = JsonParser.parseString("""{"vocab_decks":{"nope":true}}""").asJsonObject
        try {
            parseVocabSection(root, gson)
            throw AssertionError("must throw")
        } catch (e: IllegalArgumentException) {
            assertEquals("بخش «vocab_decks» در فایل خراب است", e.message)
        }
    }

    @Test fun `gold v6 file parses to its 2 decks`() {
        val gold = File("../recovery/backup/hamdars-backup-2026-09-25.json")
        assumeTrue("gold backup present (local recovery)", gold.exists())
        val root = JsonParser.parseString(gold.readText()).asJsonObject
        assertEquals(6, root.get("version").asInt)
        val back = parseVocabSection(root, gson)
        assertEquals(2, back.decks.size)
        back.decks.forEach {
            assertEquals("انگلیسی", it.name)
            assertEquals(10, it.dailyNewLimit)
            assertEquals(200, it.dailyReviewLimit)
            assertNull(it.courseId) // gold omits null keys — must stay null
            assertNull(it.habitId)
        }
        assertEquals(setOf(2L, 3L), back.decks.map { it.id }.toSet())
        assertTrue(back.cards.isEmpty())
        assertTrue(back.logs.isEmpty())
        // Gold settings carry the lost build's reminder column.
        val settings = gson.fromJson(root.get("settings"), Settings::class.java)
        assertEquals(1290, normalizeSettingsImport(settings).vocabReminderTime)
    }

    @Test fun `v5 settings without reminder normalize to 21_30`() {
        assertEquals(1290, normalizeSettingsImport(Settings()).vocabReminderTime)
        assertEquals(1290, normalizeSettingsImport(Settings(vocabReminderTime = 0)).vocabReminderTime)
        assertEquals(1200, normalizeSettingsImport(Settings(vocabReminderTime = 1200)).vocabReminderTime)
        assertEquals(1290, normalizeSettingsImport(null).vocabReminderTime) // default row path
    }
}
