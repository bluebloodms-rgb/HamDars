package com.hamdars.app.service

import com.hamdars.app.core.model.TaskPriority
import com.hamdars.app.core.model.TaskStatus
import com.hamdars.app.core.model.TaskType
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.Course
import com.hamdars.app.data.db.CourseDao
import com.hamdars.app.data.db.FixedBlock
import com.hamdars.app.data.db.FixedBlockDao
import com.hamdars.app.data.db.PlanChunk
import com.hamdars.app.data.db.PlanDao
import com.hamdars.app.data.db.Session
import com.hamdars.app.data.db.SessionDao
import com.hamdars.app.data.db.Settings
import com.hamdars.app.data.db.SettingsDao
import com.hamdars.app.data.db.Task
import com.hamdars.app.data.db.TaskDao
import com.hamdars.app.data.repo.SettingsRepository
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BUG-001 regression — `generateWeekly()` must never touch the past.
 *
 * The bug (reproduced on device 2026-10-06, `OBSERVED_BUGS.md`): the window
 * was `sat … sat+6`, so on a Wednesday the delete range started the PREVIOUS
 * Saturday — today's AUTO chunks were deleted and replacements were placed on
 * a date three days in the past, while the UI reported success.
 *
 * These tests pin the corrected contract at the service level, where the
 * destructive `deleteAutoChunksBetween` actually happens:
 *  1. the delete range starts TODAY, not the week's Saturday;
 *  2. no inserted chunk is ever dated before today;
 *  3. pre-existing past chunks (AUTO and MANUAL) are untouched;
 *  4. on a Saturday — the only day the old code got right — the full week is
 *     still planned, so the fix does not shrink the normal case.
 */
class PlanServiceWeeklyTest {

    // 2026-10-07 is a Wednesday (Iranian dow = 4); its week ran Sat 10-03 … Fri 10-09.
    private val wednesdayNoon: LocalDateTime = LocalDateTime.of(2026, 10, 7, 15, 0)
    private val saturdayMorning: LocalDateTime = LocalDateTime.of(2026, 10, 3, 9, 0)

    private fun openTask(id: Long) = Task(
        id = id,
        title = "گزارش کار",
        type = TaskType.ASSIGNMENT.name,
        dueAt = "2026-10-09T23:00",
        priority = TaskPriority.MEDIUM.name,
        estimateMinutes = 120,
        status = TaskStatus.TODO.name,
        createdAt = "2026-10-01T10:00",
    )

    private fun chunk(id: Long, date: String, source: String = "AUTO", pinned: Boolean = false) = PlanChunk(
        id = id,
        date = date,
        startMinute = 8 * 60,
        durationMinutes = 50,
        taskId = 1L,
        source = source,
        pinned = pinned,
        status = "PLANNED",
    )

    private fun service(clockNow: LocalDateTime, planDao: FakePlanDao) = PlanService(
        clock = FakeClock(clockNow),
        sessionDao = FakeSessionDao(),
        courseDao = FakeCourseDao(),
        fixedBlockDao = FakeFixedBlockDao(),
        planDao = planDao,
        taskDao = FakeTaskDao(listOf(openTask(1L))),
        settingsRepo = SettingsRepository(FakeSettingsDao()),
    )

    @Test
    fun `weekly tap on Wednesday deletes from today, never from the past Saturday`() =
        runBlocking {
            val planDao = FakePlanDao(
                listOf(
                    chunk(10, "2026-10-05"), // Monday AUTO — the destroyed-plan class
                    chunk(11, "2026-10-05", source = "MANUAL"), // Monday MANUAL
                    chunk(12, "2026-10-07"), // today AUTO — may be regenerated
                    chunk(13, "2026-10-09"), // Friday AUTO — in range, regenerated
                ),
            )
            val result = service(wednesdayNoon, planDao).generateWeekly()

            assertEquals(
                "delete range must start TODAY (Wed 10-07), not the week's Sat 10-03",
                listOf("2026-10-07" to "2026-10-09"),
                planDao.deleteCalls,
            )
            assertTrue("the planner should still place work for the remaining days", result.placed > 0)

            val insertedDates = planDao.inserted.map { it.date }.toSet()
            assertTrue(
                "no inserted chunk may be dated before today, got $insertedDates",
                planDao.inserted.none { it.date < "2026-10-07" },
            )
            assertTrue(
                "today must be planned after a Wednesday tap",
                planDao.inserted.any { it.date == "2026-10-07" },
            )

            val monAuto = planDao.rows.find { it.id == 10L }
            val monManual = planDao.rows.find { it.id == 11L }
            assertTrue("the past AUTO chunk must survive the regeneration", monAuto != null)
            assertTrue("the past MANUAL chunk must survive the regeneration", monManual != null)
        }

    @Test
    fun `weekly tap on Saturday still plans the whole week`() = runBlocking {
        val planDao = FakePlanDao(listOf(chunk(20, "2026-10-05"))) // past day
        val result = service(saturdayMorning, planDao).generateWeekly()

        assertEquals(
            "on Saturday the window is the full week Sat 10-03 … Fri 10-09",
            listOf("2026-10-03" to "2026-10-09"),
            planDao.deleteCalls,
        )
        assertTrue(result.placed > 0)
        assertTrue(planDao.inserted.all { it.date >= "2026-10-03" && it.date <= "2026-10-09" })
        // The Monday row is outside the Saturday window only in these tests'
        // dates: Monday 10-05 IS inside Sat..Fri, so it is legitimately
        // regenerated here. What matters is the range itself, asserted above.
    }

    @Test
    fun `a Friday-dated past window can never be produced by generateWeekly`() =
        runBlocking {
            // Belt and braces: whatever the seed rows, after any weekly tap the
            // table holds no AUTO row dated before the tap's today.
            val planDao = FakePlanDao(
                listOf(
                    chunk(30, "2026-09-28"),
                    chunk(31, "2026-10-01"),
                    chunk(32, "2026-10-06"),
                ),
            )
            service(wednesdayNoon, planDao).generateWeekly()
            assertTrue(
                "past AUTO rows older than the delete range must be untouched",
                planDao.rows.first { it.id == 30L }.date == "2026-09-28",
            )
            assertTrue(planDao.rows.first { it.id == 31L }.date == "2026-10-01")
            assertTrue(planDao.inserted.none { it.date < "2026-10-07" })
        }

    // ---- fakes: real interface shapes, in-memory bodies ----

    private class FakeClock(private val at: LocalDateTime) : AppClock {
        override fun now(): LocalDateTime = at
    }

    private class FakePlanDao(initial: List<PlanChunk>) : PlanDao {
        val rows: MutableList<PlanChunk> = initial.toMutableList()
        val deleteCalls = mutableListOf<Pair<String, String>>()
        val inserted = mutableListOf<PlanChunk>()

        override fun observeForDate(date: String): Flow<List<PlanChunk>> =
            flowOf(rows.filter { it.date == date })

        override suspend fun forDate(date: String): List<PlanChunk> = rows.filter { it.date == date }

        override suspend fun between(fromIso: String, toIso: String): List<PlanChunk> =
            rows.filter { it.date >= fromIso && it.date <= toIso }

        override suspend fun all(): List<PlanChunk> = rows.toList()

        override suspend fun insertAll(chunks: List<PlanChunk>) {
            rows += chunks
            inserted += chunks
        }

        override suspend fun insert(chunk: PlanChunk): Long {
            rows += chunk
            return chunk.id
        }

        override suspend fun update(chunk: PlanChunk) {
            rows.removeAll { it.id == chunk.id }
            rows += chunk
        }

        override suspend fun delete(id: Long) {
            rows.removeAll { it.id == id }
        }

        override suspend fun clearAll() {
            rows.clear()
        }

        // Mirrors the real @Query: source = 'AUTO' AND pinned = 0 AND date BETWEEN.
        override suspend fun deleteAutoChunksBetween(fromIso: String, toIso: String) {
            deleteCalls += fromIso to toIso
            rows.removeAll {
                it.source == "AUTO" && !it.pinned && it.date >= fromIso && it.date <= toIso
            }
        }
    }

    private class FakeTaskDao(private val tasks: List<Task>) : TaskDao {
        override fun observeAll(): Flow<List<Task>> = flowOf(tasks)
        override fun observeByDomain(domain: String?): Flow<List<Task>> = flowOf(
            tasks.filter { it.domain == domain }
        )
        override fun observeByProject(projectId: Long): Flow<List<Task>> = flowOf(
            tasks.filter { it.projectId == projectId }
        )
        override fun observeOpenCountForProject(projectId: Long): Flow<Int> = flowOf(
            tasks.count { it.projectId == projectId && it.status != "DONE" }
        )
        override suspend fun byId(id: Long): Task? = tasks.find { it.id == id }
        override suspend fun openTasks(): List<Task> = tasks.filter { it.status != "DONE" }
        override fun observeOverdueCount(nowIso: String): Flow<Int> = flowOf(0)
        override suspend fun all(): List<Task> = tasks
        override suspend fun insert(task: Task): Long = task.id
        override suspend fun insertAllAtomic(tasks: List<Task>): List<Long> = tasks.map { it.id }
        override suspend fun deleteByIds(ids: List<Long>) {}
        override suspend fun update(task: Task) {}
        override suspend fun delete(id: Long) {}
        override suspend fun setStatus(id: Long, status: String, completedAt: String?) {}
        override suspend fun clearAll() {}
    }

    private class FakeSessionDao : SessionDao {
        override fun observeAll(): Flow<List<Session>> = flowOf(emptyList())
        override suspend fun byDay(day: Int): List<Session> = emptyList()
        override suspend fun all(): List<Session> = emptyList()
        override suspend fun byId(id: Long): Session? = null
        override suspend fun insert(session: Session): Long = session.id
        override suspend fun update(session: Session) {}
        override suspend fun delete(id: Long) {}
        override suspend fun clearAll() {}
    }

    private class FakeCourseDao : CourseDao {
        override fun observeAll(): Flow<List<Course>> = flowOf(emptyList())
        override suspend fun allOrdered(): List<Course> = emptyList()
        override suspend fun byId(id: Long): Course? = null
        override suspend fun insert(course: Course): Long = course.id
        override suspend fun update(course: Course) {}
        override suspend fun delete(id: Long) {}
        override suspend fun clearAll() {}
    }

    private class FakeFixedBlockDao : FixedBlockDao {
        override fun observeAll(): Flow<List<FixedBlock>> = flowOf(emptyList())
        override suspend fun all(): List<FixedBlock> = emptyList()
        override suspend fun insert(block: FixedBlock): Long = block.id
        override suspend fun update(block: FixedBlock) {}
        override suspend fun delete(id: Long) {}
        override suspend fun clearAll() {}
    }

    private class FakeSettingsDao : SettingsDao {
        override fun observe(): Flow<Settings?> = flowOf(Settings())
        override suspend fun get(): Settings? = Settings()
        override suspend fun insert(settings: Settings) {}
        override suspend fun update(settings: Settings) {}
        override suspend fun clear() {}
    }
}
