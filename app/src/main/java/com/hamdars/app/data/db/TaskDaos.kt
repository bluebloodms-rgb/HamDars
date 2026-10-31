package com.hamdars.app.data.db

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import com.hamdars.app.core.model.ChellehStatus
import kotlinx.coroutines.flow.Flow

@Dao
interface TaskDao {
    /** Default sort done in SQL: not-done first, then due date ascending. */
    @Query("SELECT * FROM tasks ORDER BY status != 'DONE' DESC, dueAt ASC, id DESC")
    fun observeAll(): Flow<List<Task>>

    /** Observe tasks filtered by domain (study/work/personal). Null domain = all. */
    @Query("SELECT * FROM tasks WHERE (:domain IS NULL OR domain = :domain) ORDER BY status != 'DONE' DESC, dueAt ASC, id DESC")
    fun observeByDomain(domain: String?): Flow<List<Task>>

    /** Tasks linked to a work project (Work domain), for the project detail tab. */
    @Query("SELECT * FROM tasks WHERE projectId = :projectId ORDER BY status != 'DONE' DESC, dueAt ASC, id DESC")
    fun observeByProject(projectId: Long): Flow<List<Task>>

    @Query("SELECT COUNT(*) FROM tasks WHERE projectId = :projectId AND status != 'DONE'")
    fun observeOpenCountForProject(projectId: Long): Flow<Int>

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

    /**
     * Inserts a batch atomically: either every row lands or none does.
     *
     * `@Transaction` on an `@Insert` of a list is what makes the quick-add
     * multi-clause confirm all-or-nothing at the database level. A plain loop of
     * [insert] calls is NOT atomic, so a failure on the third draft of four would
     * leave three tasks in the user's list with no way to tell that the batch was
     * half-applied.
     *
     * The return value is the generated ids, in the order the tasks were given.
     */
    @Transaction
    @Insert
    suspend fun insertAllAtomic(tasks: List<Task>): List<Long>

    /**
     * Deletes a set of rows in one statement, so a failed batch is undone in a
     * single round trip. Ids that are already gone are simply not matched — which
     * is what makes the rollback safe to run twice.
     */
    @Query("DELETE FROM tasks WHERE id IN (:ids)")
    suspend fun deleteByIds(ids: List<Long>)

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
interface WorkProjectDao {
    @Query("SELECT * FROM work_projects ORDER BY domain, name")
    fun observeAll(): Flow<List<WorkProject>>

    /** Lifecycle-aware ordering: ACTIVE first, then COMPLETED, then ARCHIVED. */
    @Query(
        "SELECT * FROM work_projects ORDER BY " +
            "CASE status WHEN 'ACTIVE' THEN 0 WHEN 'COMPLETED' THEN 1 ELSE 2 END, name"
    )
    fun observeAllByLifecycle(): Flow<List<WorkProject>>

    @Query("SELECT * FROM work_projects WHERE domain = :domain ORDER BY name")
    fun observeByDomain(domain: String): Flow<List<WorkProject>>

    /** Null status = all statuses (the list screen's «همه» chip). */
    @Query(
        "SELECT * FROM work_projects WHERE (:status IS NULL OR status = :status) ORDER BY " +
            "CASE status WHEN 'ACTIVE' THEN 0 WHEN 'COMPLETED' THEN 1 ELSE 2 END, name"
    )
    fun observeByStatus(status: String?): Flow<List<WorkProject>>

    @Query("SELECT * FROM work_projects WHERE id = :id")
    suspend fun byId(id: Long): WorkProject?

    @Query("SELECT * FROM work_projects ORDER BY id")
    suspend fun all(): List<WorkProject>

    @Query("UPDATE work_projects SET status = :status WHERE id = :id")
    suspend fun setStatus(id: Long, status: String)

    @Insert
    suspend fun insert(project: WorkProject): Long

    @Transaction
    @Insert
    suspend fun insertAll(projects: List<WorkProject>)

    @Update
    suspend fun update(project: WorkProject)

    @Query("DELETE FROM work_projects WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM work_projects")
    suspend fun clearAll()
}

@Dao
interface MilestoneDao {
    @Query("SELECT * FROM milestones WHERE projectId = :projectId ORDER BY targetDate")
    fun observeByProject(projectId: Long): Flow<List<Milestone>>

    @Query("SELECT * FROM milestones ORDER BY projectId, targetDate")
    suspend fun all(): List<Milestone>

    @Query("SELECT * FROM milestones WHERE projectId = :projectId AND status = 'ACTIVE' ORDER BY targetDate")
    fun observeActiveByProject(projectId: Long): Flow<List<Milestone>>

    @Query("SELECT * FROM milestones WHERE id = :id")
    suspend fun byId(id: Long): Milestone?

    @Insert
    suspend fun insert(milestone: Milestone): Long

    @Transaction
    @Insert
    suspend fun insertAll(milestones: List<Milestone>)

    @Update
    suspend fun update(milestone: Milestone)

    @Query("DELETE FROM milestones WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM milestones WHERE projectId = :projectId")
    suspend fun deleteByProject(projectId: Long)

    @Query("DELETE FROM milestones")
    suspend fun clearAll()
}

@Dao
interface MeetingNoteDao {
    @Query("SELECT * FROM meeting_notes WHERE projectId = :projectId ORDER BY createdAt DESC")
    fun observeByProject(projectId: Long): Flow<List<MeetingNote>>

    @Query("SELECT * FROM meeting_notes ORDER BY projectId, createdAt")
    suspend fun all(): List<MeetingNote>

    @Query("SELECT * FROM meeting_notes WHERE projectId = :projectId AND milestoneId = :milestoneId ORDER BY createdAt DESC")
    fun observeByMilestone(projectId: Long, milestoneId: Long): Flow<List<MeetingNote>>

    @Query("SELECT * FROM meeting_notes WHERE projectId = :projectId AND isPrivate = 0 ORDER BY createdAt DESC")
    fun observeSharedByProject(projectId: Long): Flow<List<MeetingNote>>

    @Query("SELECT * FROM meeting_notes WHERE id = :id")
    suspend fun byId(id: Long): MeetingNote?

    @Insert
    suspend fun insert(note: MeetingNote): Long

    @Transaction
    @Insert
    suspend fun insertAll(notes: List<MeetingNote>)

    @Update
    suspend fun update(note: MeetingNote)

    @Query("DELETE FROM meeting_notes WHERE id = :id")
    suspend fun delete(id: Long)

    @Query("DELETE FROM meeting_notes WHERE projectId = :projectId")
    suspend fun deleteByProject(projectId: Long)

    @Query("DELETE FROM meeting_notes")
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
interface ChellehDao {
    // ---- Growth habits ----
    @Query("SELECT * FROM growth_habits WHERE status != 'ARCHIVED' ORDER BY id")
    fun observeHabits(): Flow<List<GrowthHabit>>

    @Query("SELECT * FROM growth_habits ORDER BY id")
    suspend fun allHabits(): List<GrowthHabit>

    @Query("SELECT * FROM growth_habits WHERE id = :id")
    suspend fun habitById(id: Long): GrowthHabit?

    @Query("SELECT * FROM growth_habits WHERE status = 'ACTIVE'")
    suspend fun activeHabits(): List<GrowthHabit>

    @Insert
    suspend fun insertHabit(habit: GrowthHabit): Long

    @Update
    suspend fun updateHabit(habit: GrowthHabit)

    @Query("UPDATE growth_habits SET status = :status WHERE id = :habitId")
    suspend fun setHabitStatus(habitId: Long, status: String)

    @Query("DELETE FROM growth_habits WHERE id = :id")
    suspend fun deleteHabit(id: Long)

    // ---- Chellehs ----
    @Query("SELECT * FROM chellehs WHERE habitId = :habitId AND status = 'ACTIVE' LIMIT 1")
    suspend fun activeChelleh(habitId: Long): Chelleh?

    @Query("SELECT * FROM chellehs WHERE habitId = :habitId ORDER BY attempt, number")
    suspend fun chellehsFor(habitId: Long): List<Chelleh>

    @Query("SELECT * FROM chellehs ORDER BY id")
    suspend fun allChellehs(): List<Chelleh>

    @Insert
    suspend fun insertChelleh(chelleh: Chelleh): Long

    @Update
    suspend fun updateChelleh(chelleh: Chelleh)

    // ---- Daily bites ----
    @Query("SELECT * FROM daily_bites WHERE habitId = :habitId AND date = :date LIMIT 1")
    suspend fun biteForDate(habitId: Long, date: String): DailyBite?

    @Query("SELECT * FROM daily_bites WHERE habitId = :habitId AND date = :date LIMIT 1")
    fun observeBiteForDate(habitId: Long, date: String): Flow<DailyBite?>

    @Query("SELECT * FROM daily_bites WHERE chellehId = :chellehId ORDER BY date")
    suspend fun bitesForChelleh(chellehId: Long): List<DailyBite>

    @Query("SELECT * FROM daily_bites WHERE habitId = :habitId ORDER BY date")
    suspend fun bitesForHabit(habitId: Long): List<DailyBite>

    @Query("SELECT * FROM daily_bites WHERE date BETWEEN :fromIso AND :toIso ORDER BY date")
    suspend fun bitesBetween(fromIso: String, toIso: String): List<DailyBite>

    @Query("SELECT * FROM daily_bites ORDER BY date")
    suspend fun allBites(): List<DailyBite>

    @Insert
    suspend fun insertBite(bite: DailyBite): Long

    @Update
    suspend fun updateBite(bite: DailyBite)

    @Query("DELETE FROM daily_bites WHERE habitId = :habitId AND date = :date")
    suspend fun deleteBite(habitId: Long, date: String)

    // ---- Backup helpers ----
    @Query("DELETE FROM daily_bites")
    suspend fun clearBites()

    @Query("DELETE FROM chellehs")
    suspend fun clearChellehs()

    @Query("DELETE FROM growth_habits")
    suspend fun clearGrowthHabits()

    // ---- UI progress join ----

    /** Habit + its chellehs summarized for list rows (all chellehs, service picks ACTIVE). */
    data class GrowthWithProgress(
        @Embedded val habit: GrowthHabit,
        @Relation(parentColumn = "id", entityColumn = "habitId", entity = Chelleh::class)
        val chellehs: List<Chelleh>,
    ) {
        /** The ACTIVE chelleh (at most one; null right after completion/reset races). */
        val active: Chelleh? get() = chellehs.firstOrNull { it.status == ChellehStatus.ACTIVE.name }
    }

    @Transaction
    @Query("SELECT * FROM growth_habits WHERE status != 'ARCHIVED' ORDER BY id")
    fun observeGrowthWithProgress(): Flow<List<GrowthWithProgress>>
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
