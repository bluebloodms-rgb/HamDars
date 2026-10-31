package com.hamdars.app.data.repo

import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.Note
import com.hamdars.app.data.db.NoteDao
import java.time.LocalDateTime
import javax.crypto.KeyGenerator
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * Slice 5 unit tests: the private-notes repository over a fake DAO.
 *
 * The crypto primitive itself is pinned by WorkServicesTest (round-trip,
 * tamper, wrong key); what is pinned HERE is the repository contract:
 * payloads are sealed on create, kept sealed when unchanged, re-sealed when
 * edited, never stored as plaintext, and a tampered row fails closed with a
 * Persian error instead of an empty note.
 */
class NoteRepositoryTest {

    private val fixedNow = LocalDateTime.of(2026, 10, 31, 13, 0)

    private val clock = object : AppClock {
        override fun now(): LocalDateTime = fixedNow
    }

    private fun crypto(): NoteCrypto {
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        return NoteCrypto { key }
    }

    @Test
    fun `create seals the payload and stamps clock times`() = runTest {
        val dao = FakeNoteDao()
        val repo = NoteRepository(dao, crypto(), clock)

        val id = repo.createNote(
            domain = NoteDomain.PERSONAL,
            title = "گذرواژه وای‌فای خونه",
            payload = "این متن محرمانه است",
            isPrivate = true,
        )

        val stored = dao.byId(id)!!
        assertEquals("PERSONAL", stored.domain)
        assertEquals("گذرواژه وای‌فای خونه", stored.title)
        assertEquals("2026-10-31T13:00", stored.createdAt)
        assertEquals(stored.createdAt, stored.updatedAt)
        // Sealed, not plaintext: the payload bytes never contain the secret.
        assertFalse(
            String(stored.payloadEncrypted, Charsets.ISO_8859_1).contains("محرمانه"),
        )
        assertEquals(12, stored.nonce.size)
        // And the repository can read its own seal back.
        assertEquals("این متن محرمانه است", repo.decryptNote(stored).payload)
    }

    @Test
    fun `update with null payload keeps the sealed ciphertext`() = runTest {
        val dao = FakeNoteDao()
        val repo = NoteRepository(dao, crypto(), clock)
        val id = repo.createNote("WORK", "عنوان", "متن اولیه", true)
        val before = dao.byId(id)!!

        repo.updateNote(id, "عنوان جدید", payload = null, isPrivate = false)

        val after = dao.byId(id)!!
        assertEquals("عنوان جدید", after.title)
        assertFalse(after.isPrivate)
        // Same ciphertext and nonce — an untouched payload is not re-encrypted.
        assertTrue(after.payloadEncrypted.contentEquals(before.payloadEncrypted))
        assertTrue(after.nonce.contentEquals(before.nonce))
        // updatedAt moved (edit stamp), createdAt did not.
        assertEquals(before.createdAt, after.createdAt)
    }

    @Test
    fun `update with a changed payload re-seals it`() = runTest {
        val dao = FakeNoteDao()
        val repo = NoteRepository(dao, crypto(), clock)
        val id = repo.createNote("STUDY", "عنوان", "متن اولیه", true)
        val before = dao.byId(id)!!

        repo.updateNote(id, "عنوان", "متن کاملاً جدید", true)

        val after = dao.byId(id)!!
        assertFalse(after.payloadEncrypted.contentEquals(before.payloadEncrypted))
        assertEquals("متن کاملاً جدید", repo.decryptNote(after).payload)
    }

    @Test
    fun `validation rejects blank fields and bad domains with Persian errors`() = runTest {
        val repo = NoteRepository(FakeNoteDao(), crypto(), clock)
        try {
            repo.createNote("PERSONAL", "  ", "متن", true)
            fail("blank title must be rejected")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("عنوان"))
        }
        try {
            repo.createNote("PERSONAL", "عنوان", "  ", true)
            fail("blank payload must be rejected")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("متن"))
        }
        try {
            repo.createNote("HOBBY", "عنوان", "متن", true)
            fail("unknown domain must be rejected")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("دامنه"))
        }
    }

    @Test
    fun `tampered stored row fails closed, never degrades to empty`() = runTest {
        val dao = FakeNoteDao()
        val repo = NoteRepository(dao, crypto(), clock)
        val id = repo.createNote("PERSONAL", "عنوان", "محرمانه", true)
        dao.corruptPayload(id)
        try {
            repo.decryptNote(dao.byId(id)!!)
            fail("tampered payload must fail closed")
        } catch (e: IllegalArgumentException) {
            assertEquals("باز کردن این یادداشت ممکن نشد", e.message)
        }
    }

    @Test
    fun `update on a missing note fails with the Persian error`() = runTest {
        val repo = NoteRepository(FakeNoteDao(), crypto(), clock)
        try {
            repo.updateNote(99L, "عنوان", null, true)
            fail("unknown id must fail")
        } catch (e: IllegalArgumentException) {
            assertEquals("یادداشت پیدا نشد", e.message)
        }
    }

    /** In-memory DAO with a one-shot payload corruption probe. */
    private class FakeNoteDao : NoteDao {
        val rows = mutableListOf<Note>()
        private var nextId = 1L

        fun corruptPayload(id: Long) {
            val i = rows.indexOfFirst { it.id == id }
            if (i >= 0) {
                val p = rows[i].payloadEncrypted.copyOf()
                p[p.size / 2] = (p[p.size / 2].toInt() xor 0x7F).toByte()
                rows[i] = rows[i].copy(payloadEncrypted = p)
            }
        }

        override suspend fun all(): List<Note> = rows.toList()
        override fun observeAll(): Flow<List<Note>> =
            MutableStateFlow(rows.sortedByDescending { it.updatedAt })
        override fun observeByDomain(domain: String): Flow<List<Note>> =
            MutableStateFlow(rows.filter { it.domain == domain })
        override fun observeForOwner(ownerEntity: String, ownerId: Long): Flow<List<Note>> =
            MutableStateFlow(rows.filter { it.ownerEntity == ownerEntity && it.ownerId == ownerId })
        override suspend fun byId(id: Long): Note? = rows.find { it.id == id }
        override suspend fun insert(note: Note): Long {
            val id = nextId++
            rows += note.copy(id = id)
            return id
        }
        override suspend fun update(note: Note) {
            val i = rows.indexOfFirst { it.id == note.id }
            if (i >= 0) rows[i] = note
        }
        override suspend fun delete(id: Long) {
            rows.removeAll { it.id == id }
        }
        override suspend fun clearAll() {
            rows.clear()
        }
        override suspend fun count(): Int = rows.size
        override suspend fun insertAll(notes: List<Note>) {
            notes.forEach { insert(it) }
        }
    }
}
