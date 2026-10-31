package com.hamdars.app.ai.agent

import com.google.gson.JsonObject
import com.hamdars.app.ai.data.AiDao
import com.hamdars.app.ai.data.AiHistoryRow
import com.hamdars.app.ai.data.AiLocalModel
import com.hamdars.app.ai.data.AiRemoteConfig
import com.hamdars.app.ai.data.AiSettings
import com.hamdars.app.ai.data.AiSuggestionRow
import com.hamdars.app.ai.history.AiHistoryRepository
import com.hamdars.app.core.model.BiteKind
import com.hamdars.app.core.model.TaskStatus
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.Course
import com.hamdars.app.data.db.CourseDao
import com.hamdars.app.data.db.Task
import com.hamdars.app.data.db.TaskDao
import com.hamdars.app.service.TaskDraft
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The front door: a Persian sentence in, a *non-executed* action out.
 *
 * This is the end-to-end shape the rest of the round builds on — A2's parser
 * feeding A1's tools — and the property under test is the one that matters
 * most: interpreting a sentence must not change anything.
 */
class AiAgentExecutorTest {

    private val today = LocalDate.of(2026, 9, 27)
    private val clock = object : AppClock {
        override fun now(): LocalDateTime = LocalDateTime.of(2026, 9, 27, 10, 0)
        override fun today(): LocalDate = today
    }

    private class FakeTaskDao(private val rows: List<Task> = emptyList()) : TaskDao {
        val inserted = mutableListOf<Task>()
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
        override suspend fun openTasks(): List<Task> = rows.filter { it.status != TaskStatus.DONE.name }
        override fun observeOverdueCount(nowIso: String): Flow<Int> = MutableStateFlow(0)
        override suspend fun all(): List<Task> = rows
        override suspend fun insert(task: Task): Long { inserted += task; return 7L }

        override suspend fun insertAllAtomic(tasks: List<Task>): List<Long> {
            val out = mutableListOf<Long>()
            for (t in tasks) out += insert(t)
            return out
        }

        override suspend fun deleteByIds(ids: List<Long>) {
            for (id in ids) delete(id)
        }
        override suspend fun update(task: Task) = Unit
        override suspend fun delete(id: Long) = Unit
        override suspend fun setStatus(id: Long, status: String, completedAt: String?) = Unit
        override suspend fun clearAll() = Unit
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

    private class FakeWriter : TaskWriter {
        val created = mutableListOf<TaskDraft>()
        override suspend fun createTask(draft: TaskDraft): Long { created += draft; return 11L }
        override suspend fun updateTask(task: Task) = Unit
        override suspend fun deleteTask(task: Task) = Unit
        override suspend fun setStatus(task: Task, done: Boolean) = Unit
    }

    private class FakeChecker : HabitChecker {
        var error: String? = null
        override suspend fun checkIn(habitId: Long, date: LocalDate, kind: BiteKind): String? = error
    }

    private class FakeVocab : VocabQueries {
        override suspend fun deckSummaries(): List<com.hamdars.app.service.VocabService.DeckSummary> = emptyList()
    }

    private class FakeAiDao : AiDao {
        val suggestions = mutableListOf<AiSuggestionRow>()
        private var nextId = 1L
        override fun observeSettings(): Flow<AiSettings?> = MutableStateFlow(null)
        override suspend fun settings(): AiSettings? = null
        override suspend fun upsertSettings(value: AiSettings) = Unit
        override fun observeRemoteConfig(): Flow<AiRemoteConfig?> = MutableStateFlow(null)
        override suspend fun remoteConfig(): AiRemoteConfig? = null
        override suspend fun upsertRemoteConfig(value: AiRemoteConfig) = Unit
        override fun observeLocalModel(): Flow<AiLocalModel?> = MutableStateFlow(null)
        override suspend fun localModel(): AiLocalModel? = null
        override suspend fun upsertLocalModel(value: AiLocalModel) = Unit
        override suspend fun insertHistory(row: AiHistoryRow): Long = 1
        override suspend fun recentHistory(limit: Int): List<AiHistoryRow> = emptyList()
        override suspend fun historyCount(): Int = 0
        override suspend fun pruneHistory(keep: Int) = Unit
        override suspend fun clearHistory() = Unit
        override suspend fun insertSuggestion(row: AiSuggestionRow): Long {
            val id = nextId++
            suggestions += row.copy(id = id)
            return id
        }

        override suspend fun suggestion(id: Long): AiSuggestionRow? = suggestions.firstOrNull { it.id == id }
        override suspend fun allSuggestions(): List<AiSuggestionRow> = suggestions.toList()
        override suspend fun decideSuggestion(id: Long, status: String, targetId: Long?, decidedAt: Long) {
            val i = suggestions.indexOfFirst { it.id == id }
            if (i >= 0) suggestions[i] = suggestions[i].copy(status = status, targetId = targetId)
        }

        override suspend fun clearSuggestions() = suggestions.clear()
        override suspend fun pruneSuggestions(keep: Int) = Unit

        override suspend fun clearPendingForCapability(capability: String) = Unit
    }

    private val courses = listOf(
        Course(1, "مدارهای الکتریکی", color = "#4C6B5A", importance = 4),
        Course(2, "زبان انگلیسی", color = "#7A5C8E", importance = 3),
    )

    private class Harness(
        val taskDao: FakeTaskDao = FakeTaskDao(),
        val writer: FakeWriter = FakeWriter(),
        val checker: FakeChecker = FakeChecker(),
        val aiDao: FakeAiDao = FakeAiDao(),
        val clock: AppClock = object : AppClock {
            override fun now(): LocalDateTime = LocalDateTime.of(2026, 9, 27, 10, 0)
            override fun today(): LocalDate = LocalDate.of(2026, 9, 27)
        },
    ) {
        val history = AiHistoryRepository(aiDao, clock)
        private val actions = AiActionExecutor(writer, checker, taskDao, FakeCourseDao(COURSES), history, clock)
        val agent = AiAgentExecutor(
            queries = AiQueryExecutor(
                taskDao = taskDao,
                courseDao = FakeCourseDao(COURSES),
                sessionDao = object : com.hamdars.app.data.db.SessionDao {
                    override fun observeAll() = MutableStateFlow(emptyList<com.hamdars.app.data.db.Session>())
                    override suspend fun byDay(day: Int) = emptyList<com.hamdars.app.data.db.Session>()
                    override suspend fun all() = emptyList<com.hamdars.app.data.db.Session>()
                    override suspend fun byId(id: Long) = null
                    override suspend fun insert(session: com.hamdars.app.data.db.Session) = 1L
                    override suspend fun update(session: com.hamdars.app.data.db.Session) = Unit
                    override suspend fun delete(id: Long) = Unit
                    override suspend fun clearAll() = Unit
                },
                studyLogDao = object : com.hamdars.app.data.db.StudyLogDao {
                    override suspend fun between(fromIso: String, toIso: String) = emptyList<com.hamdars.app.data.db.StudyLog>()
                    override fun observeBetween(fromIso: String, toIso: String) =
                        MutableStateFlow(emptyList<com.hamdars.app.data.db.StudyLog>())
                    override suspend fun insert(log: com.hamdars.app.data.db.StudyLog) = 1L
                    override suspend fun all() = emptyList<com.hamdars.app.data.db.StudyLog>()
                    override suspend fun clearAll() = Unit
                },
                habitDao = object : com.hamdars.app.data.db.HabitDao {
                    override fun observeAll() = MutableStateFlow(emptyList<com.hamdars.app.data.db.Habit>())
                    override suspend fun all() = emptyList<com.hamdars.app.data.db.Habit>()
                    override suspend fun allChecks() = emptyList<com.hamdars.app.data.db.HabitCheck>()
                    override suspend fun insert(habit: com.hamdars.app.data.db.Habit) = 1L
                    override suspend fun update(habit: com.hamdars.app.data.db.Habit) = Unit
                    override suspend fun delete(id: Long) = Unit
                    override suspend fun checksForDate(date: String) = emptyList<com.hamdars.app.data.db.HabitCheck>()
                    override fun observeChecksForDate(date: String) =
                        MutableStateFlow(emptyList<com.hamdars.app.data.db.HabitCheck>())
                    override suspend fun checksBetween(fromIso: String, toIso: String) =
                        emptyList<com.hamdars.app.data.db.HabitCheck>()
                    override fun observeChecksBetween(fromIso: String, toIso: String) =
                        MutableStateFlow(emptyList<com.hamdars.app.data.db.HabitCheck>())
                    override suspend fun check(habitId: Long, date: String) = null
                    override suspend fun insertCheck(check: com.hamdars.app.data.db.HabitCheck) = 1L
                    override suspend fun deleteCheck(habitId: Long, date: String) = Unit
                    override suspend fun clearHabits() = Unit
                    override suspend fun clearChecks() = Unit
                },
                vocabQueries = FakeVocab(),
                clock = clock,
            ),
            actions = actions,
            courseDao = FakeCourseDao(COURSES),
            clock = clock,
        )

        companion object {
            val COURSES = listOf(
                Course(1, "مدارهای الکتریکی", color = "#4C6B5A", importance = 4),
                Course(2, "زبان انگلیسی", color = "#7A5C8E", importance = 3),
            )
        }
    }

    // ---- interpret is inert -------------------------------------------------

    @Test fun `interpret changes nothing`() = runTest {
        val h = Harness()
        val cmd = h.agent.interpret("فردا آزمون مدار دارم و گزارش کار را ننوشتم")
        assertEquals(2, cmd.actions.size)
        assertTrue("interpret must not write", h.writer.created.isEmpty())
        assertTrue("interpret must not even record a suggestion", h.aiDao.suggestions.isEmpty())
    }

    @Test fun `interpret resolves a real course name`() = runTest {
        val h = Harness()
        val cmd = h.agent.interpret("برای هفته بعد ۳ جلسه مطالعه مدارهای الکتریکی بچین")
        val a = cmd.actions.single()
        assertEquals("مدارهای الکتریکی", a.courseName)
        assertEquals(150, a.draft?.estimateMinutes)
    }

    @Test fun `interpret returns a question for a question`() = runTest {
        val h = Harness()
        assertTrue(h.agent.interpret("فردا چند تا کار دارم؟").isQuestion)
    }

    // ---- the sentence-to-tool path ----------------------------------------

    @Test fun `a parsed clause maps onto CREATE_TASK, unexecuted`() = runTest {
        val h = Harness()
        val parsed = h.agent.interpret("فردا ساعت ۱۴ آزمون مدار").actions.single()
        val call = h.agent.toToolCall(parsed)
        assertNotNull(call)
        assertEquals(AiTool.CREATE_TASK, call!!.tool)
        // Still nothing done: toToolCall only maps.
        assertTrue(h.writer.created.isEmpty())
    }

    @Test fun `the mapped params survive propose then confirm`() = runTest {
        val h = Harness()
        val parsed = h.agent.interpret("فردا ساعت ۱۴ آزمون مدار").actions.single()
        val call = h.agent.toResolvedToolCall(parsed)!!

        val proposed = h.agent.propose(call.tool, call.params)
        assertTrue(proposed is ActionResult.RequiresConfirmation)
        assertTrue("still nothing done", h.writer.created.isEmpty())

        val action = (proposed as ActionResult.RequiresConfirmation).action
        val done = h.agent.confirm(action)
        assertTrue(done is ActionResult.Success)

        val draft = h.writer.created.single()
        assertEquals("مدار", draft.title)
        assertEquals(LocalDateTime.of(2026, 9, 28, 14, 0), draft.dueAt)
    }

    @Test fun `the pure mapping carries a course NAME, never a faked id`() = runTest {
        // The parser produces a name; only the DB can turn it into an id. Putting
        // a name where an id belongs would be rejected by the executor, so the
        // name travels in its own field and is resolved by the caller.
        val h = Harness()
        val parsed = h.agent.interpret("گزارش کار مدارهای الکتریکی").actions.single()
        val call = h.agent.toToolCall(parsed)!!
        assertFalse(call.params.has("courseId"))
        assertEquals("مدارهای الکتریکی", call.params.get("courseName").asString)
    }

    @Test fun `resolution turns the name into a real id`() = runTest {
        // Without this the action commits with NO course: the executor reads
        // courseId, the parser emits courseName, and the task lands uncategorised
        // — a bug the user would only notice weeks later.
        val h = Harness()
        val parsed = h.agent.interpret("گزارش کار مدارهای الکتریکی فردا").actions.single()
        val call = h.agent.toResolvedToolCall(parsed)!!
        assertFalse(call.params.has("courseName"))
        assertEquals(1L, call.params.get("courseId").asLong)
    }

    @Test fun `an unresolvable course name is dropped, not guessed`() = runTest {
        val h = Harness()
        val parsed = h.agent.interpret("گزارش کار فیزیکی فردا").actions.single()
        val call = h.agent.toResolvedToolCall(parsed)!!
        assertFalse(call.params.has("courseName"))
        assertFalse("an unresolvable name must not become an id", call.params.has("courseId"))
    }

    @Test fun `a resolved course survives propose and reaches the service`() = runTest {
        val h = Harness()
        val parsed = h.agent.interpret("فردا گزارش کار مدارهای الکتریکی").actions.single()
        val call = h.agent.toResolvedToolCall(parsed)!!
        val action = (h.agent.propose(call.tool, call.params) as ActionResult.RequiresConfirmation).action
        h.agent.confirm(action)
        assertEquals(1L, h.writer.created.single().courseId)
    }

    @Test fun `a non-task intent maps to no tool at all`() = runTest {
        val h = Harness()
        for (sentence in listOf(
            "عادت مطالعه روزانه رو یادم نره",
            "چله بعدی رو برای زبان انگلیسی تنظیم کن",
            "فردا چند تا کار دارم؟",
        )) {
            val cmd = h.agent.interpret(sentence)
            for (a in cmd.actions) {
                assertNull("$sentence -> $a", h.agent.toToolCall(a))
            }
        }
    }

    // ---- the exactly-once property across the front door -------------------

    @Test fun `a double confirm through the front door creates one task`() = runTest {
        val h = Harness()
        val parsed = h.agent.interpret("فردا آزمون مدار").actions.single()
        val call = h.agent.toResolvedToolCall(parsed)!!
        val action = (h.agent.propose(call.tool, call.params) as ActionResult.RequiresConfirmation).action

        h.agent.confirm(action)
        h.agent.confirm(action)
        h.agent.confirm(action)
        assertEquals(1, h.writer.created.size)
        assertEquals(1, h.aiDao.suggestions.count { it.status == "ACCEPTED" })
    }

    @Test fun `decline through the front door creates nothing`() = runTest {
        val h = Harness()
        val parsed = h.agent.interpret("فردا آزمون مدار").actions.single()
        val call = h.agent.toResolvedToolCall(parsed)!!
        val action = (h.agent.propose(call.tool, call.params) as ActionResult.RequiresConfirmation).action
        h.agent.decline(action)
        assertTrue(h.writer.created.isEmpty())
        assertEquals("REJECTED", h.aiDao.suggestions.single().status)
    }

    @Test fun `a read through the front door needs no confirmation`() = runTest {
        val h = Harness()
        val r = h.agent.runQuery(AiTool.GET_TODAY, JsonObject())
        assertTrue(r is ActionResult.Success)
        assertTrue(h.aiDao.suggestions.isEmpty())
    }
}
