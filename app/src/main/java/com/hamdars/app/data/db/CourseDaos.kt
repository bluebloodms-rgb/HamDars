package com.hamdars.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface CourseDao {
    @Query("SELECT * FROM courses ORDER BY name")
    fun observeAll(): Flow<List<Course>>

    @Query("SELECT * FROM courses ORDER BY id")
    suspend fun allOrdered(): List<Course>

    @Query("SELECT * FROM courses WHERE id = :id")
    suspend fun byId(id: Long): Course?

    @Insert
    suspend fun insert(course: Course): Long

    @Update
    suspend fun update(course: Course)

    @Query("DELETE FROM courses WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM courses")
    suspend fun clearAll()
}

@Dao
interface SessionDao {
    @Query("SELECT * FROM sessions ORDER BY dayOfWeek, startMinute")
    fun observeAll(): Flow<List<Session>>

    @Query("SELECT * FROM sessions WHERE dayOfWeek = :day ORDER BY startMinute")
    suspend fun byDay(day: Int): List<Session>

    @Query("SELECT * FROM sessions")
    suspend fun all(): List<Session>

    @Query("SELECT * FROM sessions WHERE id = :id")
    suspend fun byId(id: Long): Session?

    @Insert
    suspend fun insert(session: Session): Long

    @Update
    suspend fun update(session: Session)

    @Query("DELETE FROM sessions WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM sessions")
    suspend fun clearAll()
}

@Dao
interface FixedBlockDao {
    @Query("SELECT * FROM fixed_blocks ORDER BY startMinute")
    fun observeAll(): Flow<List<FixedBlock>>

    @Query("SELECT * FROM fixed_blocks")
    suspend fun all(): List<FixedBlock>

    @Insert
    suspend fun insert(block: FixedBlock): Long

    @Update
    suspend fun update(block: FixedBlock)

    @Query("DELETE FROM fixed_blocks WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM fixed_blocks")
    suspend fun clearAll()
}
