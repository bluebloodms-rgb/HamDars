package com.hamdars.app.service

import com.hamdars.app.core.model.PlanSource
import com.hamdars.app.core.model.PlanStatus
import com.hamdars.app.core.plan.AutoPlanner
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.core.time.JalaliDate
import com.hamdars.app.data.db.CourseDao
import com.hamdars.app.data.db.FixedBlockDao
import com.hamdars.app.data.db.PlanChunk
import com.hamdars.app.data.db.PlanDao
import com.hamdars.app.data.db.SessionDao
import com.hamdars.app.data.db.TaskDao
import com.hamdars.app.data.repo.SettingsRepository
import java.time.LocalDate
import java.time.LocalDateTime
import javax.inject.Inject
import javax.inject.Singleton

/** Result of a plan generation, for user-facing messages (§5 edge cases). */
data class PlanResult(
    val placed: Int,
    val atRisk: Int,
    val emptyTasks: Boolean,
)

/**
 * Auto-planner service (§5): builds busy/kept day inputs from the DB,
 * runs the pure [AutoPlanner], and persists AUTO chunks transactionally.
 * Regeneration deletes non-pinned AUTO chunks in the horizon, keeping
 * MANUAL and pinned chunks untouched.
 */
@Singleton
class PlanService @Inject constructor(
    private val clock: AppClock,
    private val sessionDao: SessionDao,
    private val courseDao: CourseDao,
    private val fixedBlockDao: FixedBlockDao,
    private val planDao: PlanDao,
    private val taskDao: TaskDao,
    private val settingsRepo: SettingsRepository,
) {
    /** Plans today only. Returns a summary for the UI. */
    suspend fun generateDaily(): PlanResult =
        generateFor(listOf(clock.today()))

    /**
     * Plans the current Jalali week (Saturday..Friday), starting at TODAY.
     *
     * BUG-001: the old `sat … sat+6` window contained days already in the past
     * on any non-Saturday. `generateFor` then deleted AUTO chunks back to that
     * past Saturday (destroying today's plan) and `AutoPlanner` happily placed
     * replacements on past dates. Days before today are now excluded here —
     * neither planned nor deleted — and `AutoPlanner` independently refuses
     * to place on a past date (defence in depth).
     */
    suspend fun generateWeekly(): PlanResult {
        val today = clock.today()
        val dow = JalaliDate.iranDayOfWeek(today)
        val sat = today.minusDays(dow.toLong())
        val dates = (0..6)
            .map { sat.plusDays(it.toLong()) }
            .filter { !it.isBefore(today) }
        return generateFor(dates)
    }

    private suspend fun generateFor(dates: List<LocalDate>): PlanResult {
        val now = clock.now()
        val settings = settingsRepo.get()
        val tasks = taskDao.openTasks()
        if (tasks.isEmpty()) return PlanResult(0, 0, emptyTasks = true)
        val sessions = sessionDao.all()
        // Course attributes drive study weight/order (3-credit ⇒ more study
        // time; importance/difficulty set per course in the course form).
        val coursesById = try {
            courseDao.allOrdered().associateBy { it.id }
        } catch (e: Exception) {
            emptyMap()
        }
        val courseCredits = coursesById.mapValues { it.value.credits ?: 0 }
        val blocks = fixedBlockDao.all()

        val inputs = dates.associate { date ->
            val dow = JalaliDate.iranDayOfWeek(date)
            val busy = mutableListOf<AutoPlanner.Busy>()
            sessions.filter { it.dayOfWeek == dow }.forEach {
                busy += AutoPlanner.Busy(it.startMinute, it.endMinute)
            }
            blocks.filter { (it.dayMask shr dow) and 1 == 1 }.forEach {
                // Overnight blocks (end <= start) cover [start, 24h) today.
                busy += if (it.endMinute > it.startMinute) {
                    AutoPlanner.Busy(it.startMinute, it.endMinute)
                } else {
                    AutoPlanner.Busy(it.startMinute, 24 * 60)
                }
            }
            date.toString() to AutoPlanner.DayInput(busy = busy, kept = keptFor(date))
        }
        val taskInputs = tasks
            // EXAM rows are dated events, not work — the planner must not
            // schedule study chunks for them.
            .filter { it.type != com.hamdars.app.core.model.TaskType.EXAM.name }
            .map {
            AutoPlanner.TaskInput(
                id = it.id,
                dueAt = LocalDateTime.parse(it.dueAt),
                priorityRank = when (it.priority) {
                    "HIGH" -> 0; "LOW" -> 2; else -> 1
                },
                estimateMinutes = it.estimateMinutes,
                // 3-credit courses need more study time: heavier weight + earlier sort.
                courseCredits = courseCredits[it.courseId] ?: 0,
                // The course's own importance/difficulty steer order + minutes.
                courseImportance = coursesById[it.courseId]?.importance ?: 0,
                courseDifficulty = coursesById[it.courseId]?.difficulty ?: 0,
            )
        }
        val placements = AutoPlanner.plan(
            inputs, taskInputs, now, settings.dayStartMinute, settings.dayEndMinute,
        )
        val from = dates.min().toString()
        val to = dates.max().toString()
        planDao.deleteAutoChunksBetween(from, to)
        planDao.insertAll(placements.map {
            PlanChunk(
                date = it.date,
                startMinute = it.startMinute,
                durationMinutes = it.durationMinutes,
                taskId = it.taskId,
                source = PlanSource.AUTO.name,
                pinned = false,
                status = PlanStatus.PLANNED.name,
                atRisk = it.atRisk,
            )
        })
        return PlanResult(placements.size, placements.count { it.atRisk }, emptyTasks = false)
    }

    /** MANUAL + pinned chunks on a date: kept as busy, never regenerated. */
    private suspend fun keptFor(date: LocalDate): List<AutoPlanner.Kept> =
        planDao.forDate(date.toString())
            .filter { it.source == PlanSource.MANUAL.name || it.pinned }
            .map { AutoPlanner.Kept(it.startMinute, it.startMinute + it.durationMinutes) }

    /** Pin/unpin a chunk (§5: pinned survives regeneration). */
    suspend fun setPinned(chunk: PlanChunk, pinned: Boolean) {
        planDao.update(chunk.copy(pinned = pinned))
    }

    /** Move a chunk to a new start minute (same day). Becomes MANUAL. */
    suspend fun move(chunk: PlanChunk, newStartMinute: Int) {
        require(newStartMinute >= 0) { "ساعت شروع نامعتبر است" }
        planDao.update(
            chunk.copy(
                startMinute = newStartMinute,
                source = PlanSource.MANUAL.name,
            ),
        )
    }

    /** Resize a chunk. Becomes MANUAL. */
    suspend fun resize(chunk: PlanChunk, newDurationMinutes: Int) {
        require(newDurationMinutes > 0) { "مدت باید بیشتر از صفر باشد" }
        planDao.update(
            chunk.copy(
                durationMinutes = newDurationMinutes,
                source = PlanSource.MANUAL.name,
            ),
        )
    }

    /** Mark a chunk done/skipped (Today timeline action). */
    suspend fun setStatus(chunk: PlanChunk, status: PlanStatus) {
        planDao.update(chunk.copy(status = status.name))
    }

    suspend fun delete(chunk: PlanChunk) = planDao.delete(chunk.id)

    /** Open (non-DONE) tasks, for the planner button state. */
    suspend fun hasOpenTasks(): Boolean = taskDao.openTasks().isNotEmpty()
}
