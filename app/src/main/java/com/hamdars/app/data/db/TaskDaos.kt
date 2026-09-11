package com.hamdars.app.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    /** Default sort done in SQL: not-done first, then due date ascending. */
    @Query("SELECT * FROM tasks ORDER BY status != 'DONE' DESC, dueAt ASC, id DESC")
    fun observeAll(): Flow<List<Task>>

    @Query("SELECT * FROM tasks WHERE id = :id")
    suspend fun byId(id: Long): Task?

    @Query("SELECT * FROM tasks WHERE status != 'DONE' ORDER BY dueAt ASC")
    suspend fun openTasks(): List<Task>

    @Query("SELECT COUNT(*) FROM tasks WHERE status != 'DONE' AND dueAt <= :nowIso")
    fun observeOverdueCount(nowIso: String): Flow<Int>

    @Query("SELECT * FROM tasks ORDER BY id")
    suspend fun all(): List<Task>

    @Insert
    suspend fun insert(task: Task): Long

    @Update
    suspend fun update(task: Task)

    @Query("DELETE FROM tasks WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("UPDATE tasks SET status = :status, completedAt = :completedAt WHERE id = :id")
    suspend fun setStatus(id: Long, status: String, completedAt: String?)

    @Query("DELETE FROM tasks")
    suspend fun clearAll()
}

@Dao
interface HabitDao {
    @Query("SELECT * FROM habits")
    fun observeAll(): Flow<List<Habit>>

    @Query("SELECT * FROM habits ORDER BY id")
    suspend fun all(): List<Habit>

    @Query("SELECT * FROM habit_checks ORDER BY id")
    suspend fun allChecks(): List<HabitCheck>

    @Insert
    suspend fun insert(habit: Habit): Long

    @Update
    suspend fun update(habit: Habit)

    @Query("DELETE FROM habits WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("SELECT * FROM habit_checks WHERE date = :date")
    suspend fun checksForDate(date: String): List<HabitCheck>

    @Query("SELECT * FROM habit_checks WHERE date = :date")
    fun observeChecksForDate(date: String): Flow<List<HabitCheck>>

    @Query("SELECT * FROM habit_checks WHERE date BETWEEN :fromIso AND :toIso")
    suspend fun checksBetween(fromIso: String, toIso: String): List<HabitCheck>

    @Query("SELECT * FROM habit_checks WHERE date BETWEEN :fromIso AND :toIso")
    fun observeChecksBetween(fromIso: String, toIso: String): Flow<List<HabitCheck>>

    @Query("SELECT * FROM habit_checks WHERE habitId = :habitId AND date = :date")
    suspend fun check(habitId: Long, date: String): HabitCheck?

    @Insert
    suspend fun insertCheck(check: HabitCheck): Long

    @Query("DELETE FROM habit_checks WHERE habitId = :habitId AND date = :date")
    suspend fun deleteCheck(habitId: Long, date: String)

    @Query("DELETE FROM habits")
    suspend fun clearHabits()

    @Query("DELETE FROM habit_checks")
    suspend fun clearChecks()

    suspend fun clearAll() {
        clearChecks()
        clearHabits()
    }
}

@Dao
interface PlanDao {
    @Query("SELECT * FROM plan_chunks WHERE date = :date ORDER BY startMinute")
    fun observeForDate(date: String): Flow<List<PlanChunk>>

    @Query("SELECT * FROM plan_chunks WHERE date = :date ORDER BY startMinute")
    suspend fun forDate(date: String): List<PlanChunk>

    @Query("SELECT * FROM plan_chunks WHERE date BETWEEN :fromIso AND :toIso ORDER BY date, startMinute")
    suspend fun between(fromIso: String, toIso: String): List<PlanChunk>

    @Query("SELECT * FROM plan_chunks ORDER BY date, startMinute")
    suspend fun all(): List<PlanChunk>

    @Insert
    suspend fun insertAll(chunks: List<PlanChunk>)

    @Insert
    suspend fun insert(chunk: PlanChunk): Long

    @Update
    suspend fun update(chunk: PlanChunk)

    @Query("DELETE FROM plan_chunks WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM plan_chunks")
    suspend fun clearAll()

    /** Regeneration: delete non-pinned AUTO chunks in the given date range. */
    @Query(
        "DELETE FROM plan_chunks WHERE source = 'AUTO' AND pinned = 0 " +
            "AND date >= :fromIso AND date <= :toIso"
    )
    suspend fun deleteAutoChunksBetween(fromIso: String, toIso: String)
}

@Dao
interface StudyLogDao {
    @Query("SELECT * FROM study_logs WHERE date BETWEEN :fromIso AND :toIso")
    suspend fun between(fromIso: String, toIso: String): List<StudyLog>

    @Query("SELECT * FROM study_logs WHERE date BETWEEN :fromIso AND :toIso")
    fun observeBetween(fromIso: String, toIso: String): Flow<List<StudyLog>>

    @Insert
    suspend fun insert(log: StudyLog): Long

    @Query("SELECT * FROM study_logs ORDER BY date, id")
    suspend fun all(): List<StudyLog>

    @Query("DELETE FROM study_logs")
    suspend fun clearAll()
}

@Dao
interface SettingsDao {
    @Query("SELECT * FROM settings WHERE id = 1")
    fun observe(): Flow<Settings?>

    @Query("SELECT * FROM settings WHERE id = 1")
    suspend fun get(): Settings?

    @Insert
    suspend fun insert(settings: Settings)

    @Update
    suspend fun update(settings: Settings)

    /** Get-or-create the single settings row. */
    suspend fun getOrCreate(): Settings = get() ?: Settings().also { insert(it) }

    @Query("DELETE FROM settings")
    suspend fun clear()
}
