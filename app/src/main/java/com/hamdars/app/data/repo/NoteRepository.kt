package com.hamdars.app.data.repo

import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.Note
import com.hamdars.app.data.db.NoteDao
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.Flow

/** Valid `notes.domain` values (TaskDomain enum names, DATA_MODEL §3). */
object NoteDomain {
    const val STUDY = "STUDY"
    const val WORK = "WORK"
    const val PERSONAL = "PERSONAL"
    val ALL = setOf(STUDY, WORK, PERSONAL)
}

/** A note with its payload decrypted for display (title is stored plaintext). */
data class DecryptedNote(
    val note: Note,
    val payload: String,
)

/**
 * Private-notes repository (Slice 5, PD-010): the single door for the `notes`
 * table. Payloads are AES-256-GCM encrypted through [NoteCrypto] at every
 * write and decrypted on read — the DAO only ever sees ciphertext.
 *
 * Fail-closed contract: an undecryptable payload (tampered blob, rotated
 * Keystore key) throws with a Persian error; it never surfaces as an empty
 * note, because that would silently hide data loss.
 */
@Singleton
class NoteRepository @Inject constructor(
    private val noteDao: NoteDao,
    private val noteCrypto: NoteCrypto,
    private val clock: AppClock,
) {

    fun observeNotes(domain: String?): Flow<List<Note>> =
        if (domain == null) noteDao.observeAll() else noteDao.observeByDomain(domain)

    fun observeNotesForOwner(ownerEntity: String, ownerId: Long): Flow<List<Note>> =
        noteDao.observeForOwner(ownerEntity, ownerId)

    suspend fun getNote(id: Long): Note? = noteDao.byId(id)

    /** Decrypts one note for display/edit; Persian error on any crypto failure. */
    suspend fun decryptNote(note: Note): DecryptedNote = try {
        DecryptedNote(note, noteCrypto.decrypt(note.nonce, note.payloadEncrypted))
    } catch (e: IllegalArgumentException) {
        throw e
    } catch (e: Exception) {
        throw IllegalArgumentException("باز کردن این یادداشت ممکن نشد")
    }

    suspend fun createNote(
        domain: String,
        title: String,
        payload: String,
        isPrivate: Boolean = true,
        ownerEntity: String? = null,
        ownerId: Long? = null,
    ): Long {
        validate(domain, title, payload)
        val now = clock.now().toString()
        val sealed = noteCrypto.encrypt(payload.trim())
        return noteDao.insert(
            Note(
                domain = domain,
                ownerEntity = ownerEntity,
                ownerId = ownerId,
                title = title.trim(),
                payloadEncrypted = sealed.ciphertext,
                nonce = sealed.nonce,
                isPrivate = isPrivate,
                createdAt = now,
                updatedAt = now,
            ),
        )
    }

    /**
     * Updates title/visibility and re-seals the payload when it changed.
     * Passing `payload = null` keeps the existing ciphertext untouched (the
     * edit sheet may be opened and saved without touching the body).
     */
    suspend fun updateNote(
        id: Long,
        title: String,
        payload: String?,
        isPrivate: Boolean,
    ) {
        val existing = noteDao.byId(id) ?: throw IllegalArgumentException("یادداشت پیدا نشد")
        if (title.isBlank()) throw IllegalArgumentException("عنوان یادداشت نمی‌تونه خالی باشه")
        val updated = if (payload != null) {
            if (payload.isBlank()) throw IllegalArgumentException("متن یادداشت نمی‌تونه خالی باشه")
            val sealed = noteCrypto.encrypt(payload.trim())
            existing.copy(payloadEncrypted = sealed.ciphertext, nonce = sealed.nonce)
        } else {
            existing
        }
        noteDao.update(
            updated.copy(
                title = title.trim(),
                isPrivate = isPrivate,
                updatedAt = clock.now().toString(),
            ),
        )
    }

    suspend fun deleteNote(id: Long) {
        noteDao.delete(id)
    }

    private fun validate(domain: String, title: String, payload: String) {
        require(domain in NoteDomain.ALL) { "دامنه یادداشت نامعتبر است" }
        require(title.isNotBlank()) { "عنوان یادداشت نمی‌تونه خالی باشه" }
        require(payload.isNotBlank()) { "متن یادداشت نمی‌تونه خالی باشه" }
    }
}
