package com.hamdars.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

/**
 * DAO for the `notes` table (private encrypted notes, DATA_MODEL §3 / PD-010).
 * The payload is AES-256-GCM ciphertext produced by the crypto layer in
 * `NoteRepository`; this DAO only moves rows, never interprets them.
 */
@Dao
interface NoteDao {

    @Query("SELECT * FROM notes ORDER BY id")
    suspend fun all(): List<Note>

    @Query("SELECT * FROM notes ORDER BY updatedAt DESC")
    fun observeAll(): Flow<List<Note>>

    @Query("SELECT * FROM notes WHERE domain = :domain ORDER BY updatedAt DESC")
    fun observeByDomain(domain: String): Flow<List<Note>>

    @Query(
        "SELECT * FROM notes WHERE ownerEntity = :ownerEntity AND ownerId = :ownerId " +
            "ORDER BY updatedAt DESC"
    )
    fun observeForOwner(ownerEntity: String, ownerId: Long): Flow<List<Note>>

    @Query("SELECT * FROM notes WHERE id = :id")
    suspend fun byId(id: Long): Note?

    @Insert
    suspend fun insert(note: Note): Long

    @Update
    suspend fun update(note: Note)

    @Query("DELETE FROM notes WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM notes")
    suspend fun clearAll()

    @Query("SELECT COUNT(*) FROM notes")
    suspend fun count(): Int

    /** Bulk restore path (BackupService); REPLACE = idempotent re-import. */
    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insertAll(notes: List<Note>)
}
