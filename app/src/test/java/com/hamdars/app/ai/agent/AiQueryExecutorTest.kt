package com.hamdars.app.ai.agent

import com.google.gson.JsonObject
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.Course
import com.hamdars.app.data.db.CourseDao
import com.hamdars.app.data.db.Habit
import com.hamdars.app.data.db.HabitCheck
import com.hamdars.app.data.db.HabitDao
import com.hamdars.app.data.db.Session
import com.hamdars.app.data.db.SessionDao
import com.hamdars.app.data.db.StudyLog
import com.hamdars.app.data.db.StudyLogDao
import com.hamdars.app.core.model.StudySource
import com.hamdars.app.data.db.Task
import com.hamdars.app.data.db.TaskDao
import com.hamdars.app.core.model.TaskStatus
import com.hamdars.app.data.db.VocabDeck
import com.hamdars.app.service.VocabService
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Read-only tools: the properties that matter are that they never mutate, never
 * throw, always answer in Persian with Persian digits, and never return an
 * unbounded list.
 */
class AiQueryExecutorTest {

    private val today = LocalDate.of(2026, 9, 27) // a Sunday
    private val clock = object : AppClock {
        override fun now(): LocalDateTime = LocalDateTime.of(2026, 9, 27, 10, 0)
        override fun today(): LocalDate = today
    }

    private fun task(
        id: Long,
        title: String,
        dueAt: String,
        status: String = TaskStatus.TODO.name,
        priority: String = "MEDIUM",
        courseId: Long? = null,
    ) = Task(
        id = id, title = title, type = "OTHER", courseId = courseId, dueAt = dueAt,
        priority = priority, estimateMinutes = 60, status = status, notes = null,
        createdAt = "2026-09-20T09:00", completedAt = null,
    )

    private class FakeTaskDao(private val rows: List<Task>) : TaskDao {
        var writes = 0
        override fun observeAll(): Flow<List<Task>> = MutableStateFlow(rows)
        override fun observeByDomain(domain: String?): Flow<List<Task>> = MutableStateFlow(
            rows.filter { it.domain == domain }
        )
        override fun observeByProject(projectId: Long): Flow<List<Task>> = MutableStateFlow(
            rows.filter { it.projectId == projectId }.toList()
        )
        override fun observeOpenCountForProject(projectId: Long): Flow<Int> = MutableStateFlow(
            rows.count { it.projectId == projectId && it.status != "DONE" }
        )
        override suspend fun byId(id: Long): Task? = rows.firstOrNull { it.id == id }
        override suspend fun openTasks(): List<Task> =
            rows.filter { it.status != TaskStatus.DONE.name }.sortedBy { it.dueAt }
        override fun observeOverdueCount(nowIso: String): Flow<Int> = MutableStateFlow(0)
        override suspend fun all(): List<Task> = rows
        override suspend fun insert(task: Task): Long { writes++; return 1 }

        override suspend fun insertAllAtomic(tasks: List<Task>): List<Long> {
            val out = mutableListOf<Long>()
            for (t in tasks) out += insert(t)
            return out
        }

        override suspend fun deleteByIds(ids: List<Long>) {
            for (id in ids) delete(id)
        }
        override suspend fun update(task: Task) { writes++ }
        override suspend fun delete(id: Long) { writes++ }
        override suspend fun setStatus(id: Long, status: String, completedAt: String?) { writes++ }
        override suspend fun clearAll() { writes++ }
    }

    private class FakeCourseDao(private val rows: List<Course>) : CourseDao {
        override fun observeAll(): Flow<List<Course>> = MutableStateFlow(rows)
        override suspend fun allOrdered(): List<Course> = rows
        override suspend fun byId(id: Long): Course? = rows.firstOrNull { it.id == id }
        override suspend fun insert(course: Course): Long = 1
        override suspend fun update(course: Course) = Unit
        override suspend fun delete(id: Long) = Unit
        override suspend fun clearAll() = Unit
    }

    private class FakeSessionDao(private val rows: List<Session>) : SessionDao {
        override fun observeAll(): Flow<List<Session>> = MutableStateFlow(rows)
        override suspend fun byDay(day: Int): List<Session> = rows.filter { it.dayOfWeek == day }
        override suspend fun all(): List<Session> = rows
        override suspend fun byId(id: Long): Session? = rows.firstOrNull { it.id == id }
        override suspend fun insert(session: Session): Long = 1
        override suspend fun update(session: Session) = Unit
        override suspend fun delete(id: Long) = Unit
        override suspend fun clearAll() = Unit
    }

    private class FakeStudyLogDao(private val rows: List<StudyLog>) : StudyLogDao {
        override suspend fun between(fromIso: String, toIso: String): List<StudyLog> =
            rows.filter { it.date >= fromIso && it.date <= toIso }
        override fun observeBetween(fromIso: String, toIso: String): Flow<List<StudyLog>> =
            MutableStateFlow(rows)
        override suspend fun insert(log: StudyLog): Long = 1
        override suspend fun all(): List<StudyLog> = rows
        override suspend fun clearAll() = Unit
    }

    private class FakeHabitDao(
        private val habits: List<Habit> = emptyList(),
        private val checks: List<HabitCheck> = emptyList(),
    ) : HabitDao {
        override suspend fun all(): List<Habit> = habits
        override suspend fun allChecks(): List<HabitCheck> = checks
        // The rest of HabitDao is not reachable from a read-only tool; throwing
        // rather than returning a plausible default means a future query tool that
        // starts writing fails here loudly instead of silently.
        override fun observeAll(): Flow<List<Habit>> = MutableStateFlow(habits)
        override suspend fun insert(habit: Habit): Long = throw UnsupportedOperationException("read-only")
        override suspend fun update(habit: Habit) = throw UnsupportedOperationException("read-only")
        override suspend fun delete(id: Long) = throw UnsupportedOperationException("read-only")
        override suspend fun checksForDate(date: String): List<HabitCheck> =
            checks.filter { it.date == date }
        override fun observeChecksForDate(date: String): Flow<List<HabitCheck>> =
            MutableStateFlow(checks.filter { it.date == date })
        override suspend fun checksBetween(fromIso: String, toIso: String): List<HabitCheck> =
            checks.filter { it.date >= fromIso && it.date <= toIso }
        override fun observeChecksBetween(fromIso: String, toIso: String): Flow<List<HabitCheck>> =
            MutableStateFlow(checks.filter { it.date >= fromIso && it.date <= toIso })
        override suspend fun check(habitId: Long, date: String): HabitCheck? =
            checks.firstOrNull { it.habitId == habitId && it.date == date }
        override suspend fun insertCheck(check: HabitCheck): Long = throw UnsupportedOperationException("read-only")
        override suspend fun deleteCheck(habitId: Long, date: String) = throw UnsupportedOperationException("read-only")
        override suspend fun clearHabits() = throw UnsupportedOperationException("read-only")
        override suspend fun clearChecks() = throw UnsupportedOperationException("read-only")
    }

    private fun deck(id: Long, name: String) = VocabDeck(id = id, name = name)

    private fun summariesOf(vararg pairs: Triple<Long, String, Pair<Int, Int>>) =
        pairs.map { (id, name, counts) ->
            VocabService.DeckSummary(
                deck = deck(id, name),
                dueCount = counts.first,
                newCount = counts.second,
                totalCards = counts.first + counts.second,
                reviewedToday = 0,
            )
        }

    private fun executor(
        tasks: List<Task> = emptyList(),
        courses: List<Course> = emptyList(),
        sessions: List<Session> = emptyList(),
        logs: List<StudyLog> = emptyList(),
        vocab: List<VocabService.DeckSummary> = emptyList(),
    ): Pair<AiQueryExecutor, FakeTaskDao> {
        val taskDao = FakeTaskDao(tasks)
        // VocabService is a concrete class; only deckSummaries() is reachable from
        // a read-only tool, so the fake supplies just that via a subclass-free
        // stand-in passed through the same field.
        val vocabService = object : VocabQueries {
            override suspend fun deckSummaries(): List<VocabService.DeckSummary> = vocab
        }
        return Pair(
            AiQueryExecutor(
                taskDao = taskDao,
                courseDao = FakeCourseDao(courses),
                sessionDao = FakeSessionDao(sessions),
                studyLogDao = FakeStudyLogDao(logs),
                habitDao = FakeHabitDao(),
                vocabQueries = vocabService,
                clock = clock,
            ),
            taskDao,
        )
    }

    private fun json(build: JsonObject.() -> Unit) = JsonObject().apply(build)

    // ---- the invariants ----------------------------------------------------

    @Test fun `no query tool writes`() = runTest {
        val (q, taskDao) = executor(
            tasks = listOf(task(1, "الف", "2026-09-27T23:59")),
            courses = listOf(Course(1, "مدار", color = "#4C6B5A")),
        )
        q.run(AiTool.GET_TODAY, json { })
        q.run(AiTool.LIST_TASKS, json { })
        q.run(AiTool.GET_WEEKLY_REPORT, json { })
        assertEquals("a read tool wrote to the DAO", 0, taskDao.writes)
    }

    @Test fun `a query executor refuses a mutating tool`() = runTest {
        val (q, _) = executor()
        val r = q.run(AiTool.DELETE_TASK, json { addProperty("taskId", 1) })
        assertTrue(r is ActionResult.Error)
        assertEquals(ErrorKind.REJECTED, (r as ActionResult.Error).kind)
    }

    @Test fun `a bad parameter is BAD_PARAMS and names the field`() = runTest {
        val (q, _) = executor()
        val r = q.run(AiTool.GET_COURSE_INFO, json { })
        assertTrue(r is ActionResult.Error)
        assertEquals(ErrorKind.BAD_PARAMS, (r as ActionResult.Error).kind)
        assertTrue((r as ActionResult.Error).message.contains("courseId"))
    }

    @Test fun `a missing row is NOT_FOUND`() = runTest {
        val (q, _) = executor(courses = listOf(Course(1, "مدار", color = "#4C6B5A")))
        val r = q.run(AiTool.GET_COURSE_INFO, json { addProperty("courseId", 404) })
        assertTrue(r is ActionResult.Error)
        assertEquals(ErrorKind.NOT_FOUND, (r as ActionResult.Error).kind)
    }

    // ---- content -----------------------------------------------------------

    @Test fun `today counts only what is due today`() = runTest {
        val (q, _) = executor(
            tasks = listOf(
                task(1, "امروزی", "2026-09-27T23:59"),
                task(2, "فردایی", "2026-09-28T23:59"),
                task(3, "تمام‌شده", "2026-09-27T10:00", status = TaskStatus.DONE.name),
            ),
        )
        val r = q.run(AiTool.GET_TODAY, json { }) as ActionResult.Success
        assertEquals(1, r.data.size)
        assertTrue(r.message.contains("۱"))
        // The message must be Persian-digit, never Latin.
        assertFalse(r.message.any { it in '0'..'9' })
    }

    @Test fun `onlyOverdue filters and defaults to false`() = runTest {
        val tasks = listOf(
            task(1, "عقب‌افتاده", "2026-09-01T23:59"),
            task(2, "آینده", "2026-10-01T23:59"),
        )
        val (q, _) = executor(tasks = tasks)
        val all = q.run(AiTool.LIST_TASKS, json { }) as ActionResult.Success
        assertEquals(2, all.data.size)
        val overdue = q.run(AiTool.LIST_TASKS, json { addProperty("onlyOverdue", "true") }) as ActionResult.Success
        assertEquals(1, overdue.data.size)
        assertEquals("عقب‌افتاده", overdue.data.single().first)
    }

    @Test fun `a boolean written in Persian is understood`() = runTest {
        val (q, _) = executor(tasks = listOf(task(1, "عقب", "2026-09-01T23:59"), task(2, "آینده", "2026-10-01T23:59")))
        val r = q.run(AiTool.LIST_TASKS, json { addProperty("onlyOverdue", "بله") }) as ActionResult.Success
        assertEquals(1, r.data.size)
    }

    @Test fun `an empty result says so rather than returning nothing`() = runTest {
        val (q, _) = executor()
        for (tool in listOf(AiTool.LIST_TASKS, AiTool.GET_VOCAB_PROGRESS)) {
            val r = q.run(tool, json { }) as ActionResult.Success
            assertTrue("$tool said nothing: ${r.message}", r.message.isNotBlank())
        }
    }

    @Test fun `rows are bounded so a chat line is not a table`() = runTest {
        val many = (1..80).map { task(it.toLong(), "کار $it", "2026-10-0${(it % 9) + 1}T23:59") }
        val (q, _) = executor(tasks = many)
        val r = q.run(AiTool.LIST_TASKS, json { }) as ActionResult.Success
        // maxRows (12) plus the overflow marker.
        assertEquals(13, r.data.size)
        assertEquals("…", r.data.last().first)
    }

    @Test fun `every number a query prints is a Persian digit`() = runTest {
        val (q, _) = executor(
            tasks = listOf(task(1, "الف", "2026-09-27T23:59", priority = "HIGH")),
            courses = listOf(Course(3, "مدار", color = "#4C6B5A", importance = 4)),
        )
        val results = listOf(
            q.run(AiTool.GET_TODAY, json { }),
            q.run(AiTool.LIST_TASKS, json { }),
            q.run(AiTool.GET_COURSE_INFO, json { addProperty("courseId", 3) }),
            q.run(AiTool.GET_WEEKLY_REPORT, json { }),
            q.run(AiTool.GET_VOCAB_PROGRESS, json { }),
        )
        for (r in results) {
            val s = (r as ActionResult.Success)
            val all = s.message + s.data.joinToString(" ") { "${it.first} ${it.second}" }
            val latin = all.filter { it in '0'..'9' }
            assertTrue("Latin digits leaked into: $all", latin.isEmpty())
        }
    }

    @Test fun `vocab progress sums what is ready and filters by deck`() = runTest {
        val (q, _) = executor(
            vocab = summariesOf(
                Triple(1L, "دستهٔ اول", 3 to 2),
                Triple(2L, "دستهٔ دوم", 0 to 5),
            ),
        )
        val all = q.run(AiTool.GET_VOCAB_PROGRESS, json { }) as ActionResult.Success
        assertEquals(2, all.data.size)
        assertTrue(all.message.contains("۱۰"))
        val one = q.run(AiTool.GET_VOCAB_PROGRESS, json { addProperty("deckId", 2) }) as ActionResult.Success
        assertEquals(1, one.data.size)
        assertTrue(one.data.single().second.contains("۵"))
    }

    @Test fun `a missing deck is NOT_FOUND`() = runTest {
        val (q, _) = executor(vocab = summariesOf(Triple(1L, "دستهٔ اول", 1 to 1)))
        val r = q.run(AiTool.GET_VOCAB_PROGRESS, json { addProperty("deckId", 99) })
        assertTrue(r is ActionResult.Error)
        assertEquals(ErrorKind.NOT_FOUND, (r as ActionResult.Error).kind)
    }

    @Test fun `weekly report sums study minutes in the Jalali week`() = runTest {
        // 2026-09-27 is a Sunday; the Jalali week runs Sat 09-26 .. Fri 10-02.
        val logs = listOf(
            StudyLog(date = "2026-09-26", minutes = 60, courseId = 1, source = StudySource.POMODORO.name, taskId = null),
            StudyLog(date = "2026-09-27", minutes = 30, courseId = 1, source = StudySource.POMODORO.name, taskId = null),
            StudyLog(date = "2026-09-20", minutes = 999, courseId = 1, source = StudySource.POMODORO.name, taskId = null),
        )
        val (q, _) = executor(logs = logs)
        val r = q.run(AiTool.GET_WEEKLY_REPORT, json { }) as ActionResult.Success
        // 90 in the week; the 999-minute row from the previous week is excluded.
        assertTrue(r.message, r.message.contains("۹۰"))
        assertFalse(r.message.contains("۱۰۸۹"))
    }

    @Test fun `priority is printed in Persian, not the enum name`() = runTest {
        val (q, _) = executor(tasks = listOf(task(1, "الف", "2026-10-01T23:59", priority = "HIGH")))
        val r = q.run(AiTool.LIST_TASKS, json { }) as ActionResult.Success
        val line = r.data.single().second
        assertTrue(line, line.contains("بالا"))
        assertFalse(line, line.contains("HIGH"))
    }

    @Test fun `garbage identifiers produce an error, not a crash`() = runTest {
        val (q, _) = executor()
        val samples = listOf(
            AiTool.GET_COURSE_INFO to json { addProperty("courseId", "abc") },
            AiTool.GET_COURSE_INFO to json { addProperty("courseId", -5) },
            AiTool.GET_COURSE_INFO to json { },
            AiTool.GET_VOCAB_PROGRESS to json { addProperty("deckId", "99999999999999999999") },
        )
        for ((tool, p) in samples) {
            val r = q.run(tool, p)
            assertNotNull(tool.toString(), r)
            assertTrue("$tool -> $r", r is ActionResult.Error)
        }
    }

    @Test fun `a garbage boolean is tolerated, not fatal`() = runTest {
        // A read that fails over an unreadable flag would be silly: treat it as
        // false and answer. Pinned because the alternative — throwing — is the
        // behaviour a stringly-typed layer tends to drift into.
        val (q, _) = executor(tasks = listOf(task(1, "عقب", "2026-09-01T23:59"), task(2, "آینده", "2026-10-01T23:59")))
        val r = q.run(AiTool.LIST_TASKS, json { addProperty("onlyOverdue", "شاید") })
        assertTrue(r is ActionResult.Success)
        assertEquals(2, (r as ActionResult.Success).data.size)
    }
}
