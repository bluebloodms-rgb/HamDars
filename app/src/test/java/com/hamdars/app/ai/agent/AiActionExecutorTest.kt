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
import com.hamdars.app.core.model.TaskType as TaskTypeEnum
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
 * The agent's core invariant: **a mutation never happens without the user's
 * confirmation, and a confirmation can only happen once.**
 *
 * The executors are tested against fakes rather than a real database, so the
 * assertions are about the two-phase contract itself rather than about Room.
 */
class AiActionExecutorTest {

    // ---- fakes -------------------------------------------------------------

    /** Records every service call so a test can assert the service was used. */
    private class FakeTaskService : TaskWriter {
        val created = mutableListOf<TaskDraft>()
        val updated = mutableListOf<Task>()
        val deleted = mutableListOf<Task>()
        val statusChanges = mutableListOf<Pair<Task, Boolean>>()
        var createResult = 42L
        var createThrows: String? = null

        override suspend fun createTask(draft: TaskDraft): Long {
            createThrows?.let { throw IllegalArgumentException(it) }
            created += draft
            return createResult
        }

        override suspend fun updateTask(task: Task) {
            updated += task
        }

        override suspend fun deleteTask(task: Task) {
            deleted += task
        }

        override suspend fun setStatus(task: Task, done: Boolean) {
            statusChanges += task to done
        }
    }

    private class FakeChellehService(var checkInError: String? = null) : HabitChecker {
        val calls = mutableListOf<Triple<Long, LocalDate, BiteKind>>()
        override suspend fun checkIn(habitId: Long, date: LocalDate, kind: BiteKind): String? {
            calls += Triple(habitId, date, kind)
            return checkInError
        }
    }

    private class FakeTaskDao(initial: List<Task> = emptyList()) : TaskDao {
        val rows = initial.toMutableList()
        var nextId = 100L
        val inserted = mutableListOf<Task>()
        val deletedIds = mutableListOf<Long>()

        override fun observeAll(): Flow<List<Task>> = MutableStateFlow(rows.toList())
        override fun observeByDomain(domain: String?): Flow<List<Task>> = MutableStateFlow(
            rows.filter { it.domain == domain }.toList()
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
        override suspend fun all(): List<Task> = rows.toList()
        override suspend fun insert(task: Task): Long {
            inserted += task
            rows += task
            return nextId++
        }

        override suspend fun insertAllAtomic(tasks: List<Task>): List<Long> {
            val out = mutableListOf<Long>()
            for (t in tasks) out += insert(t)
            return out
        }

        override suspend fun deleteByIds(ids: List<Long>) {
            for (id in ids) delete(id)
        }

        override suspend fun update(task: Task) {
            val i = rows.indexOfFirst { it.id == task.id }
            if (i >= 0) rows[i] = task
        }

        override suspend fun delete(id: Long) {
            deletedIds += id
            rows.removeAll { it.id == id }
        }

        override suspend fun setStatus(id: Long, status: String, completedAt: String?) {
            val i = rows.indexOfFirst { it.id == id }
            if (i >= 0) rows[i] = rows[i].copy(status = status, completedAt = completedAt)
        }

        override suspend fun clearAll() = rows.clear()
    }

    private class FakeCourseDao(private val courses: List<Course> = emptyList()) : CourseDao {
        override fun observeAll(): Flow<List<Course>> = MutableStateFlow(courses)
        override suspend fun allOrdered(): List<Course> = courses
        override suspend fun byId(id: Long): Course? = courses.firstOrNull { it.id == id }
        override suspend fun insert(course: Course): Long = 1
        override suspend fun update(course: Course) = Unit
        override suspend fun delete(id: Long) = Unit
        override suspend fun clearAll() = Unit
    }

    private class FakeAiDao : AiDao {
        val suggestions = mutableListOf<AiSuggestionRow>()
        var nextSuggestionId = 1L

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
            val id = nextSuggestionId++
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

    private val clock = object : AppClock {
        override fun now(): LocalDateTime = LocalDateTime.of(2026, 9, 27, 10, 0)
        override fun today(): LocalDate = LocalDate.of(2026, 9, 27)
    }

    private fun task(
        id: Long = 1,
        title: String = "گزارش کار",
        status: String = TaskStatus.TODO.name,
        priority: String = "MEDIUM",
        dueAt: String = "2026-10-01T23:59",
    ) = Task(
        id = id,
        title = title,
        type = "LAB_REPORT",
        courseId = null,
        dueAt = dueAt,
        priority = priority,
        estimateMinutes = 60,
        status = status,
        notes = null,
        createdAt = "2026-09-20T09:00",
        completedAt = null,
    )

    private fun course(id: Long = 7, name: String = "مدارهای الکتریکی") = Course(
        id = id, name = name, color = "#4C6B5A", importance = 4, difficulty = 3, volumePages = 0,
    )

    private class Harness(
        val taskDao: FakeTaskDao = FakeTaskDao(),
        val courseDao: FakeCourseDao = FakeCourseDao(),
        val taskService: FakeTaskService = FakeTaskService(),
        val chelleh: FakeChellehService = FakeChellehService(),
        val aiDao: FakeAiDao = FakeAiDao(),
        val clock: AppClock = object : AppClock {
            override fun now(): LocalDateTime = LocalDateTime.of(2026, 9, 27, 10, 0)
            override fun today(): LocalDate = LocalDate.of(2026, 9, 27)
        },
    ) {
        val history = AiHistoryRepository(aiDao, clock)
        val executor: AiActionExecutor by lazy {
            AiActionExecutor(
                taskService = taskService,
                chellehService = chelleh,
                taskDao = taskDao,
                courseDao = courseDao,
                history = history,
                clock = clock,
            )
        }
    }

    private fun json(build: JsonObject.() -> Unit): JsonObject = JsonObject().apply(build)

    // ---- the invariant -----------------------------------------------------

    @Test fun `propose performs nothing`() = runTest {
        val h = Harness()
        val r = h.executor.propose(
            AiTool.CREATE_TASK,
            json { addProperty("title", "گزارش کار آزمایشگاه"); addProperty("dueAt", "2026-10-05T23:59") },
        )
        assertTrue(r is ActionResult.RequiresConfirmation)
        // Nothing reached the service, and nothing reached the DAO.
        assertTrue(h.taskService.created.isEmpty())
        assertTrue(h.taskDao.inserted.isEmpty())
    }

    @Test fun `confirm is what performs, and only once`() = runTest {
        val h = Harness()
        val proposed = h.executor.propose(
            AiTool.CREATE_TASK,
            json { addProperty("title", "گزارش کار آزمایشگاه"); addProperty("dueAt", "2026-10-05T23:59") },
        )
        val action = (proposed as ActionResult.RequiresConfirmation).action

        val first = h.executor.confirm(action)
        assertTrue(first is ActionResult.Success)
        assertEquals(1, h.taskService.created.size)

        // A second tap on the confirm button must do nothing.
        val second = h.executor.confirm(action)
        assertTrue(second is ActionResult.Error)
        assertEquals(1, h.taskService.created.size)
        // And exactly one ACCEPTED row.
        assertEquals(1, h.aiDao.suggestions.count { it.status == "ACCEPTED" })
    }

    @Test fun `decline performs nothing and marks REJECTED`() = runTest {
        val h = Harness(taskDao = FakeTaskDao(listOf(task(id = 1))))
        val action = (h.executor.propose(
            AiTool.DELETE_TASK,
            json { addProperty("taskId", 1) },
        ) as ActionResult.RequiresConfirmation).action

        h.executor.decline(action)
        assertTrue(h.taskService.deleted.isEmpty())
        assertEquals("REJECTED", h.aiDao.suggestions.single().status)

        // A declined action cannot be committed afterwards.
        val after = h.executor.confirm(action)
        assertTrue(after is ActionResult.Error)
        assertTrue(h.taskService.deleted.isEmpty())
    }

    @Test fun `a read-only tool is refused by propose`() = runTest {
        val h = Harness()
        val r = h.executor.propose(AiTool.GET_TODAY, json { })
        assertTrue(r is ActionResult.Error)
        assertEquals(ErrorKind.REJECTED, (r as ActionResult.Error).kind)
    }

    // ---- CREATE_TASK -------------------------------------------------------

    @Test fun `create task goes through the service with a full draft`() = runTest {
        val h = Harness(courseDao = FakeCourseDao(listOf(course(7))))
        val action = (h.executor.propose(
            AiTool.CREATE_TASK,
            json {
                addProperty("title", "گزارش کار آزمایشگاه")
                addProperty("type", "LAB_REPORT")
                addProperty("courseId", 7)
                addProperty("dueAt", "2026-10-05T14:00")
                addProperty("priority", "HIGH")
                addProperty("estimateMinutes", 90)
            },
        ) as ActionResult.RequiresConfirmation).action

        h.executor.confirm(action)
        val draft = h.taskService.created.single()
        assertEquals("گزارش کار آزمایشگاه", draft.title)
        assertEquals(TaskTypeEnum.LAB_REPORT, draft.type)
        assertEquals(7L, draft.courseId)
        assertEquals(LocalDateTime.of(2026, 10, 5, 14, 0), draft.dueAt)
        assertEquals(com.hamdars.app.core.model.TaskPriority.HIGH, draft.priority)
        assertEquals(90, draft.estimateMinutes)
    }

    @Test fun `create task applies sane defaults`() = runTest {
        val h = Harness()
        val action = (h.executor.propose(
            AiTool.CREATE_TASK,
            json { addProperty("title", "مرور"); addProperty("dueAt", "2026-10-05") },
        ) as ActionResult.RequiresConfirmation).action
        h.executor.confirm(action)
        val draft = h.taskService.created.single()
        assertEquals(TaskTypeEnum.OTHER, draft.type)
        assertEquals(com.hamdars.app.core.model.TaskPriority.MEDIUM, draft.priority)
        assertEquals(60, draft.estimateMinutes)
        // A bare date means end of day.
        assertEquals(LocalDateTime.of(2026, 10, 5, 23, 59), draft.dueAt)
    }

    @Test fun `a missing title is refused before anything is recorded`() = runTest {
        val h = Harness()
        val r = h.executor.propose(AiTool.CREATE_TASK, json { addProperty("dueAt", "2026-10-05T23:59") })
        assertTrue(r is ActionResult.Error)
        assertEquals(ErrorKind.BAD_PARAMS, (r as ActionResult.Error).kind)
        assertTrue("no suggestion row should exist", h.aiDao.suggestions.isEmpty())
    }

    @Test fun `a bad date is refused by name`() = runTest {
        val h = Harness()
        val r = h.executor.propose(
            AiTool.CREATE_TASK,
            json { addProperty("title", "x"); addProperty("dueAt", "فردا") },
        )
        assertTrue(r is ActionResult.Error)
        assertTrue((r as ActionResult.Error).message.contains("dueAt"))
    }

    @Test fun `an unknown enum value is refused rather than defaulted`() = runTest {
        // Silently filing as OTHER is how a task ends up miscategorised and the
        // user never finds out.
        val h = Harness()
        val r = h.executor.propose(
            AiTool.CREATE_TASK,
            json {
                addProperty("title", "x")
                addProperty("dueAt", "2026-10-05T23:59")
                addProperty("type", "NOT_A_TYPE")
            },
        )
        assertTrue(r is ActionResult.Error)
        assertTrue((r as ActionResult.Error).message.contains("type"))
    }

    @Test fun `an unknown course is NOT_FOUND`() = runTest {
        val h = Harness(courseDao = FakeCourseDao(listOf(course(7))))
        val r = h.executor.propose(
            AiTool.CREATE_TASK,
            json {
                addProperty("title", "x")
                addProperty("dueAt", "2026-10-05T23:59")
                addProperty("courseId", 999)
            },
        )
        assertTrue(r is ActionResult.Error)
        assertEquals(ErrorKind.NOT_FOUND, (r as ActionResult.Error).kind)
    }

    @Test fun `a service rejection is surfaced in Persian, not swallowed`() = runTest {
        val h = Harness()
        h.taskService.createThrows = "زمان تخمینی باید بیشتر از صفر باشه"
        val action = (h.executor.propose(
            AiTool.CREATE_TASK,
            json { addProperty("title", "x"); addProperty("dueAt", "2026-10-05T23:59") },
        ) as ActionResult.RequiresConfirmation).action
        val r = h.executor.confirm(action)
        assertTrue(r is ActionResult.Error)
        assertEquals(ErrorKind.REJECTED, (r as ActionResult.Error).kind)
        assertEquals("زمان تخمینی باید بیشتر از صفر باشه", r.message)
        // A failed commit is recorded, so the row cannot be retried by accident.
        assertEquals("REJECTED", h.aiDao.suggestions.single().status)
    }

    // ---- UPDATE_TASK -------------------------------------------------------

    @Test fun `update resolves the row then goes through the service`() = runTest {
        val h = Harness(taskDao = FakeTaskDao(listOf(task(id = 5, title = "گزارش"))))
        val action = (h.executor.propose(
            AiTool.UPDATE_TASK,
            json { addProperty("taskId", 5); addProperty("title", "گزارش نهایی"); addProperty("priority", "HIGH") },
        ) as ActionResult.RequiresConfirmation).action
        h.executor.confirm(action)
        val updated = h.taskService.updated.single()
        assertEquals("گزارش نهایی", updated.title)
        assertEquals("HIGH", updated.priority)
    }

    @Test fun `a status change goes through setStatus, not updateTask`() = runTest {
        // setStatus owns completedAt and cancels the alarms; updateTask would
        // leave a DONE task with live deadline reminders.
        val h = Harness(taskDao = FakeTaskDao(listOf(task(id = 5))))
        val action = (h.executor.propose(
            AiTool.UPDATE_TASK,
            json { addProperty("taskId", 5); addProperty("status", "DONE") },
        ) as ActionResult.RequiresConfirmation).action
        h.executor.confirm(action)
        assertEquals(1, h.taskService.statusChanges.size)
        assertTrue(h.taskService.statusChanges.single().second)
        assertTrue("updateTask must not also run", h.taskService.updated.isEmpty())
    }

    @Test fun `an update with no changes is refused`() = runTest {
        val h = Harness(taskDao = FakeTaskDao(listOf(task(id = 5))))
        val r = h.executor.propose(AiTool.UPDATE_TASK, json { addProperty("taskId", 5) })
        assertTrue(r is ActionResult.Error)
    }

    @Test fun `a missing row is NOT_FOUND, not bad input`() = runTest {
        // The two need different replies: "that input is wrong" versus "which
        // task did you mean?". Collapsing them leaves nothing for the user to do.
        val h = Harness()
        for (tool in listOf(AiTool.UPDATE_TASK, AiTool.DELETE_TASK)) {
            val r = h.executor.propose(tool, json { addProperty("taskId", 404) })
            assertTrue("$tool: $r", r is ActionResult.Error)
            assertEquals("$tool", ErrorKind.NOT_FOUND, (r as ActionResult.Error).kind)
        }
    }

    // ---- DELETE_TASK -------------------------------------------------------

    @Test fun `delete is marked destructive and goes through the service`() = runTest {
        val h = Harness(taskDao = FakeTaskDao(listOf(task(id = 5, title = "پاک کن"))))
        val r = h.executor.propose(AiTool.DELETE_TASK, json { addProperty("taskId", 5) })
        val action = (r as ActionResult.RequiresConfirmation).action
        assertTrue("DELETE must be flagged destructive for the UI", action.destructive)
        assertTrue(action.summary.contains("برای همیشه"))
        h.executor.confirm(action)
        assertEquals(5L, h.taskService.deleted.single().id)
    }

    @Test fun `a non-destructive tool is not flagged destructive`() = runTest {
        val h = Harness()
        val action = (h.executor.propose(
            AiTool.CREATE_TASK,
            json { addProperty("title", "x"); addProperty("dueAt", "2026-10-05T23:59") },
        ) as ActionResult.RequiresConfirmation).action
        assertFalse(action.destructive)
    }

    // ---- ADD_HABIT_CHECK ---------------------------------------------------

    @Test fun `an impossible habit check is refused at propose time`() = runTest {
        // checkIn is the validator for habit state, so calling it during propose
        // means the user is never asked to confirm something that cannot happen.
        val h = Harness()
        h.chelleh.checkInError = "عادت پیدا نشد"
        val r = h.executor.propose(AiTool.ADD_HABIT_CHECK, json { addProperty("habitId", 3) })
        assertTrue(r is ActionResult.Error)
        assertEquals("عادت پیدا نشد", (r as ActionResult.Error).message)
    }

    @Test fun `a valid habit check is proposed then performed`() = runTest {
        val h = Harness()
        val action = (h.executor.propose(
            AiTool.ADD_HABIT_CHECK,
            json { addProperty("habitId", 3); addProperty("kind", "SPECIAL") },
        ) as ActionResult.RequiresConfirmation).action
        // Proposed: validated once, not yet recorded.
        assertEquals(1, h.chelleh.calls.size)
        assertEquals(BiteKind.SPECIAL, h.chelleh.calls.single().third)
        h.executor.confirm(action)
        assertEquals(2, h.chelleh.calls.size)
    }

    // ---- the registry ------------------------------------------------------

    @Test fun `every enum constant has exactly one spec`() {
        for (tool in AiTool.entries) {
            assertTrue("$tool has no spec", ToolRegistry.isRegistered(tool))
            assertEquals(tool, ToolRegistry.spec(tool).tool)
        }
        assertEquals(AiTool.entries.size, ToolRegistry.all().size)
    }

    @Test fun `every spec has a Persian title, description and no empty required field`() {
        for (spec in ToolRegistry.all()) {
            assertTrue("${spec.tool} title", spec.title.isNotBlank())
            assertTrue("${spec.tool} description", spec.description.length > 10)
            for (f in spec.requiredFields) {
                assertTrue("${spec.tool}.${f.name} label", f.label.isNotBlank())
            }
        }
    }

    @Test fun `the mutating set is exactly the destructive-or-writing set`() {
        val mutating = ToolRegistry.mutating().map { it.tool }.toSet()
        assertEquals(
            setOf(AiTool.CREATE_TASK, AiTool.UPDATE_TASK, AiTool.DELETE_TASK, AiTool.ADD_HABIT_CHECK),
            mutating,
        )
        for (t in mutating) assertTrue("$t must be marked mutating", t.mutates)
        for (t in AiTool.entries - mutating) assertFalse("$t must not be mutating", t.mutates)
    }

    @Test fun `only delete is destructive`() {
        val destructive = ToolRegistry.all().filter { it.destructive }.map { it.tool }
        assertEquals(listOf(AiTool.DELETE_TASK), destructive)
    }

    @Test fun `every enum option in the registry is a real app enum`() {
        for (spec in ToolRegistry.all()) {
            for (f in spec.fields.filter { it.type == FieldType.ENUM }) {
                val allowed = when (f.name) {
                    "type" -> TaskTypeEnum.entries.map { it.name }
                    "priority" -> com.hamdars.app.core.model.TaskPriority.entries.map { it.name }
                    "status" -> TaskStatus.entries.map { it.name }
                    "kind" -> BiteKind.entries.map { it.name }
                    else -> null
                } ?: continue
                assertEquals(
                    "${spec.tool}.${f.name} options drifted from the app enum",
                    allowed.toSet(),
                    f.options.toSet(),
                )
            }
        }
    }

    // ---- ToolArgs ----------------------------------------------------------

    @Test fun `ToolArgs reads types and reports the field on a mismatch`() {
        val args = ToolArgs(json {
            addProperty("s", " متن ")
            addProperty("i", "42")
            addProperty("l", 7L)
            addProperty("b", "بله")
        })
        assertEquals("متن", args.optionalString("s"))
        assertEquals(42, args.optionalInt("i"))
        assertEquals(7L, args.requiredLong("l"))
        assertTrue(args.optionalBoolean("b"))
        assertNull(args.optionalString("missing"))
        assertNull(args.optionalInt("missing"))
    }

    @Test fun `ToolArgs throws a named error, never a ClassCastException`() {
        val args = ToolArgs(json { addProperty("i", "not-a-number") })
        val e = runCatching { args.optionalInt("i") }.exceptionOrNull()
        assertTrue(e is ToolArgError)
        assertEquals("i", (e as ToolArgError).field)
    }

    @Test fun `ToolArgs boolean is lenient and never throws`() {
        for (v in listOf("true", "1", "yes", "بله", "آره")) {
            assertTrue(ToolArgs(json { addProperty("b", v) }).optionalBoolean("b"))
        }
        for (v in listOf("false", "0", "no", "خیر", "garbage", "")) {
            assertFalse(ToolArgs(json { addProperty("b", v) }).optionalBoolean("b"))
        }
    }

    @Test fun `an explicit null is treated as absent`() {
        val args = ToolArgs(json { add("s", com.google.gson.JsonNull.INSTANCE) })
        assertNull(args.optionalString("s"))
    }
}
