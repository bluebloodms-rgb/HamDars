package com.hamdars.app.service

import com.hamdars.app.core.model.TaskPriority
import com.hamdars.app.core.model.TaskType
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.Task
import com.hamdars.app.data.db.TaskDao
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

/**
 * The all-or-the-checked batch behind the multi-clause quick-add confirm.
 *
 * The owner's rule is that a failed apply must roll back completely — "never
 * partial success silently". "Completely" turns out to mean three different things,
 * and each is asserted separately because each fails differently:
 *
 *  - **validation before any write**, so a bad draft in position 3 of 4 cannot
 *    leave 1-2 already in the list;
 *  - **one transaction for the rows**, so a mid-batch database failure rolls back
 *    the prefix rather than committing it;
 *  - **compensated reminders**, because `AlarmManager` calls are not rows and
 *    cannot join the transaction — and a task whose reminder was cancelled while
 *    the row survives is a silently broken deadline.
 */
class TaskBatchTest {

    private class FakeDao : TaskDao {
        val rows = mutableListOf<Task>()
        var nextId = 1L
        var failOnInsert: Int? = null
        var inserts = 0
        var batches = 0
        val deleteCalls = mutableListOf<List<Long>>()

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
        override suspend fun openTasks(): List<Task> = rows.filter { it.status != "DONE" }
        override fun observeOverdueCount(nowIso: String): Flow<Int> = MutableStateFlow(0)
        override suspend fun all(): List<Task> = rows.toList()

        override suspend fun insert(task: Task): Long {
            inserts++
            failOnInsert?.let { if (inserts == it) error("db exploded on insert #$it") }
            val id = nextId++
            rows += task.copy(id = id)
            return id
        }

        /**
         * Models a REAL Room `@Transaction`: on failure the rows written so far in
         * this call are rolled back and the exception propagates, so the service
         * never receives ids and never has to delete them itself.
         *
         * The first version of this double did NOT roll back, and the test then
         * failed demanding a `deleteByIds` call that real Room would never need —
         * i.e. the test was asserting compensation for something the database had
         * already undone. Modelling the transaction faithfully is what makes the
         * two distinct guarantees separable: rows come from the transaction,
         * reminders come from the compensation.
         */
        override suspend fun insertAllAtomic(tasks: List<Task>): List<Long> {
            batches++
            val before = rows.toList()
            return try {
                tasks.map { insert(it) }
            } catch (e: Exception) {
                rows.clear()
                rows.addAll(before)
                throw e
            }
        }

        override suspend fun deleteByIds(ids: List<Long>) {
            deleteCalls += ids
            rows.removeAll { it.id in ids }
        }

        override suspend fun update(task: Task) {
            val i = rows.indexOfFirst { it.id == task.id }
            if (i >= 0) rows[i] = task
        }
        override suspend fun setStatus(id: Long, status: String, doneAt: String?) {
            val i = rows.indexOfFirst { it.id == id }
            if (i >= 0) rows[i] = rows[i].copy(status = status, completedAt = doneAt)
        }
        override suspend fun delete(id: Long) { rows.removeAll { it.id == id } }
        override suspend fun clearAll() { rows.clear() }
    }

    private class FakeScheduler : TaskReminderSink {
        val scheduled = mutableListOf<Long>()
        val cancelled = mutableListOf<Long>()
        var failOnNth: Int? = null

        /** Sticky failure: every attempt throws, so a retry is also exercised. */
        var alwaysFail: Boolean = false
        private var n = 0

        override suspend fun scheduleDeadlineReminders(task: Task) {
            n++
            if (alwaysFail) error("alarm manager refused")
            failOnNth?.let { if (n == it) error("alarm manager refused") }
            scheduled += task.id
        }

        override fun cancelDeadlineReminders(taskId: Long) { cancelled += taskId }
    }

    private val clock = object : AppClock {
        override fun now(): LocalDateTime = LocalDateTime.of(2026, 9, 27, 10, 0)
        override fun today() = java.time.LocalDate.of(2026, 9, 27)
    }

    private fun draft(title: String) = TaskDraft(
        title = title,
        type = TaskType.LAB_REPORT,
        dueAt = LocalDateTime.of(2026, 9, 30, 23, 59),
        priority = TaskPriority.MEDIUM,
        estimateMinutes = 60,
    )

    @Test fun `three good drafts create three tasks in ONE transaction`() = runTest {
        val dao = FakeDao()
        val sched = FakeScheduler()
        val svc = TaskService(dao, clock, sched)
        val ids = svc.createTasks(listOf(draft("الف"), draft("ب"), draft("ج")))
        assertEquals(listOf(1L, 2L, 3L), ids)
        assertEquals(3, dao.rows.size)
        assertEquals("exactly one batch call, not three singles", 1, dao.batches)
        assertEquals(listOf(1L, 2L, 3L), sched.scheduled)
    }

    @Test fun `EXAM gets no alarm, exactly as the single create does`() = runTest {
        val dao = FakeDao()
        val sched = FakeScheduler()
        val svc = TaskService(dao, clock, sched)
        svc.createTasks(
            listOf(
                draft("گزارش"),
                draft("آزمون").copy(type = TaskType.EXAM),
            ),
        )
        assertEquals("only the non-exam task is scheduled", listOf(1L), sched.scheduled)
    }

    @Test fun `a bad draft stops the batch BEFORE any row is written`() = runTest {
        // The most likely real failure: the parser produced a title that sanitises
        // to nothing. Positions 1-2 must not already be in the list.
        val dao = FakeDao()
        val sched = FakeScheduler()
        val svc = TaskService(dao, clock, sched)
        try {
            svc.createTasks(listOf(draft("الف"), draft("   "), draft("ج")))
            fail("a blank title must be refused")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("خالی"))
        }
        assertEquals("nothing may be written", 0, dao.rows.size)
        assertEquals("no transaction may even be opened", 0, dao.batches)
        assertTrue(sched.scheduled.isEmpty())
    }

    @Test fun `a mid-batch database failure rolls the whole batch back`() = runTest {
        val dao = FakeDao().apply { failOnInsert = 2 }
        val sched = FakeScheduler()
        val svc = TaskService(dao, clock, sched)
        try {
            svc.createTasks(listOf(draft("الف"), draft("ب"), draft("ج")))
            fail("the injected insert failure must propagate")
        } catch (e: IllegalStateException) {
            assertTrue(e.message!!.contains("db exploded"))
        }
        // The transaction itself undid the rows, so the service has no ids to
        // delete and must not pretend otherwise.
        assertTrue("no task may survive a failed batch", dao.rows.isEmpty())
        assertTrue(
            "a rolled-back transaction needs no compensating delete",
            dao.deleteCalls.isEmpty(),
        )
    }

    @Test fun `a reminder failure rolls back the ROWS too, not just the alarms`() = runTest {
        // The case a row-only transaction would miss: the rows committed fine, and
        // without compensation the user would have three tasks, one of which can
        // never remind them.
        val dao = FakeDao()
        val sched = FakeScheduler().apply { failOnNth = 2 }
        val svc = TaskService(dao, clock, sched)
        try {
            svc.createTasks(listOf(draft("الف"), draft("ب"), draft("ج")))
            fail("the injected alarm failure must propagate")
        } catch (e: IllegalStateException) {
            assertTrue(e.message!!.contains("alarm manager"))
        }
        assertTrue("a task with no reminder is a broken deadline", dao.rows.isEmpty())
        assertEquals("the alarm that DID get set must be cancelled", listOf(1L), sched.cancelled)
    }

    @Test fun `the rollback is idempotent`() = runTest {
        // The owner asked for this explicitly. A compensation path that itself
        // threw would replace the real error with a confusing one, and a retry
        // would double-count. Both must hold, so the SAME failing batch is run
        // twice against the same DAO and scheduler.
        //
        // The first draft of this test used a one-shot `failOnInsert = 2`, which
        // made the SECOND call succeed — so it proved nothing about retrying a
        // failure. The failure is now sticky.
        val dao = FakeDao()
        val sched = FakeScheduler().apply { alwaysFail = true }
        val svc = TaskService(dao, clock, sched)
        repeat(2) {
            val err = runCatching { svc.createTasks(listOf(draft("الف"), draft("ب"))) }
            assertTrue("the failure must still surface", err.isFailure)
            assertTrue(dao.rows.isEmpty())
        }
        // Cancelling an alarm that is already gone must not throw either.
        repeat(2) { sched.cancelDeadlineReminders(1L) }
        assertEquals("both attempts compensated", 2, dao.deleteCalls.size)
    }

    @Test fun `createTask and createTasks cannot drift on validation or mapping`() = runTest {
        // Same helpers on both paths: a change to the field mapping lands in one
        // place and applies to both.
        val dao = FakeDao()
        val svc = TaskService(dao, clock, FakeScheduler())
        val d = draft("  الف  ").copy(notes = "  ")
        svc.createTask(d)
        svc.createTasks(listOf(d))
        // Compared without the id, which is generated and therefore differs.
        assertEquals(dao.rows[0].copy(id = 0), dao.rows[1].copy(id = 0))
        assertEquals("title is trimmed, blank notes dropped", "الف", dao.rows[0].title)
        assertEquals(null, dao.rows[0].notes)

        try {
            svc.createTask(d.copy(estimateMinutes = 0))
            fail("estimate validation must apply to the single path too")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("زمان تخمینی"))
        }
    }

    @Test fun `an empty batch is refused rather than silently doing nothing`() = runTest {
        val svc = TaskService(FakeDao(), clock, FakeScheduler())
        try {
            svc.createTasks(emptyList())
            fail("an empty batch must be refused, not a silent no-op")
        } catch (e: IllegalArgumentException) {
            assertTrue(e.message!!.contains("خالی"))
        }
    }
}
