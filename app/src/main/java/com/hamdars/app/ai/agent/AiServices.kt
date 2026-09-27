package com.hamdars.app.ai.agent

import com.hamdars.app.core.model.BiteKind
import com.hamdars.app.data.db.Task
import com.hamdars.app.service.ChellehService
import com.hamdars.app.service.TaskDraft
import com.hamdars.app.service.TaskService
import com.hamdars.app.service.VocabService
import java.time.LocalDate

/**
 * Narrow seams over the services the agent writes through.
 *
 * `TaskService` and `ChellehService` are concrete classes, so injecting them
 * directly would force this test to build a whole object graph (real DAOs plus a
 * real `ReminderScheduler`, which owns AlarmManager). These interfaces declare
 * only what the agent needs; the real services satisfy them structurally, so
 * nothing in `service/` changes and the existing DI binds them in `ai/di`.
 *
 * This is the same seam style as `webremote/WebRemotePolicy.AuthValidator`.
 *
 * The methods are the *validation and side-effect* entry points on purpose: the
 * agent never gets a DAO write, which is the rule that keeps alarms consistent.
 */
interface TaskWriter {
    suspend fun createTask(draft: TaskDraft): Long

    suspend fun updateTask(task: Task)

    suspend fun deleteTask(task: Task)

    suspend fun setStatus(task: Task, done: Boolean)
}

/** `ChellehService.checkIn` returns a Persian error string, or null on success. */
interface HabitChecker {
    suspend fun checkIn(habitId: Long, date: LocalDate, kind: BiteKind): String?
}

/**
 * Adapters, rather than `class TaskService : TaskWriter`.
 *
 * Kotlin has no structural typing, so conformance must be declared — and it is
 * declared HERE, on the AI side, so that `service/` never imports from `ai/` and
 * the layering the rest of the codebase maintains (the agent sits above the
 * services; the services know nothing about it) stays intact. The alternative,
 * `: TaskWriter` on the service, would invert that for the sake of 15 lines.
 */
class TaskServiceWriter(private val service: TaskService) : TaskWriter {
    override suspend fun createTask(draft: TaskDraft): Long = service.createTask(draft)
    override suspend fun updateTask(task: Task) = service.updateTask(task)
    override suspend fun deleteTask(task: Task) = service.deleteTask(task)
    override suspend fun setStatus(task: Task, done: Boolean) = service.setStatus(task, done)
}

class ChellehServiceChecker(private val service: ChellehService) : HabitChecker {
    override suspend fun checkIn(habitId: Long, date: LocalDate, kind: BiteKind): String? =
        service.checkIn(habitId, date, kind)
}

/** The one read-only VocabService call the agent needs. */
interface VocabQueries {
    suspend fun deckSummaries(): List<VocabService.DeckSummary>
}

class VocabServiceQueries(private val service: VocabService) : VocabQueries {
    override suspend fun deckSummaries(): List<VocabService.DeckSummary> = service.deckSummaries()
}
