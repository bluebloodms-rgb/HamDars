package com.hamdars.app.service

import com.hamdars.app.core.chelleh.ChellehEngine
import com.hamdars.app.core.model.BiteKind
import com.hamdars.app.core.model.ChellehMetric
import com.hamdars.app.core.model.ChellehStatus
import com.hamdars.app.core.model.GrowthStatus
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.Chelleh
import com.hamdars.app.data.db.ChellehDao
import com.hamdars.app.data.db.DailyBite
import com.hamdars.app.data.db.GrowthHabit
import java.time.LocalDate
import javax.inject.Inject
import javax.inject.Singleton

/**
 * DB orchestration for the Chelleh engine (§17). All rule *decisions* live in
 * the pure [ChellehEngine]; this service only maps entities ↔ engine state,
 * persists results, and owns the injected [AppClock].
 */
@Singleton
class ChellehService @Inject constructor(
    private val dao: ChellehDao,
    private val clock: AppClock,
    private val settingsStore: ChellehSettingsStore,
) {
    // ------------------------------------------------------------- mapping --

    private fun Chelleh.toState() = ChellehEngine.ChellehState(
        id = id, attempt = attempt, number = number,
        smallValue = smallValue, specialValue = specialValue,
        emergencyValue = emergencyValue,
        startDate = LocalDate.parse(startDate), status = status,
    )

    private fun List<DailyBite>.toStates() = map {
        ChellehEngine.BiteState(LocalDate.parse(it.date), it.bite)
    }

    private fun GrowthHabit.toState(
        firstAttemptSmall: Double? = null,
        firstAttemptEmergency: Double? = null,
    ) = ChellehEngine.HabitState(
        id = id,
        metric = ChellehMetric.valueOf(metric),
        finalValue = finalValue,
        firstAttemptSmall = firstAttemptSmall,
        firstAttemptEmergency = firstAttemptEmergency,
    )

    private fun specToEntity(habitId: Long, spec: ChellehEngine.ChellehSpec) = Chelleh(
        habitId = habitId,
        attempt = spec.attempt,
        number = spec.number,
        smallValue = spec.smallValue,
        specialValue = spec.specialValue,
        emergencyValue = spec.emergencyValue,
        startDate = spec.startDate.toString(),
        status = ChellehStatus.ACTIVE.name,
    )

    // ---------------------------------------------------------- create (UI) --

    /** Wizard result → GrowthHabit + chelleh 1. Returns the new habit id. */
    suspend fun createHabit(
        name: String,
        emoji: String,
        metric: ChellehMetric,
        unit: String?,
        finalValue: Double,
        smallValue: Double,
        specialValue: Double,
        emergencyValue: Double,
        startDate: LocalDate,
    ): Long {
        val habitId = dao.insertHabit(
            GrowthHabit(
                name = name, emoji = emoji, metric = metric.name, unit = unit,
                finalValue = finalValue, startDate = startDate.toString(),
                status = GrowthStatus.ACTIVE.name, createdAt = clock.now().toString(),
            )
        )
        dao.insertChelleh(
            Chelleh(
                habitId = habitId, attempt = 1, number = 1,
                smallValue = smallValue, specialValue = specialValue,
                emergencyValue = emergencyValue,
                startDate = startDate.toString(),
                status = ChellehStatus.ACTIVE.name,
            )
        )
        return habitId
    }

    /** Chelleh-1 bite values of the FIRST attempt (source for R8 reset prefill). */
    suspend fun firstAttemptValues(habitId: Long): Pair<Double?, Double?> {
        val first = dao.chellehsFor(habitId).firstOrNull { it.attempt == 1 && it.number == 1 }
        return Pair(first?.smallValue, first?.emergencyValue)
    }

    // ------------------------------------------------------------ check-in --

    /** Record/edit today's (or a grace-backfilled) bite. Returns a Persian error or null. */
    suspend fun checkIn(habitId: Long, date: LocalDate, kind: BiteKind): String? {
        val now = clock.now()
        val today = now.toLocalDate()
        val habit = dao.habitById(habitId) ?: return "عادت پیدا نشد"
        val chelleh = dao.activeChelleh(habitId) ?: return "چله فعالی وجود ندارد"
        val bites = dao.bitesForChelleh(chelleh.id)
        val existing = dao.biteForDate(habitId, date.toString())

        val decision = ChellehEngine.checkIn(
            chelleh = chelleh.toState(),
            date = date, today = today, nowHour = now.hour,
            kind = kind,
            existingBites = bites.toStates(),
            biteForDate = existing?.let {
                ChellehEngine.BiteState(LocalDate.parse(it.date), it.bite)
            },
            graceEnabled = graceEnabled(),
        )
        return when (decision) {
            is ChellehEngine.CheckInDecision.Rejected -> when (decision.reason) {
                ChellehEngine.CheckInDecision.Reason.PAST_DAY_IMMUTABLE -> "روزهای گذشته قابل ثبت نیستن"
                ChellehEngine.CheckInDecision.Reason.QUOTA_EXHAUSTED -> "سهمیه این نوع لقمه تموم شده"
                ChellehEngine.CheckInDecision.Reason.INVALID_STATE -> "وضعیت چله نامعتبره"
            }
            is ChellehEngine.CheckInDecision.Ok -> {
                if (existing != null) {
                    dao.updateBite(existing.copy(bite = kind.name, recordedAt = now.toString()))
                } else {
                    dao.insertBite(
                        DailyBite(
                            habitId = habitId, chellehId = chelleh.id,
                            date = date.toString(), bite = kind.name,
                            recordedAt = now.toString(),
                        )
                    )
                }
                if (decision.chellehCompleted) completeChelleh(habitId)
                null
            }
        }
    }

    /**
     * Un-check a bite (allowed until local midnight, R2; same-day only). Returns a
     * Persian error if the day is immutable, else null on success.
     */
    suspend fun uncheck(habitId: Long, date: LocalDate): String? {
        if (date != clock.today()) return "فقط امروز می‌تونی ویرایش کنی"
        dao.deleteBite(habitId, date.toString())
        return null
    }

    /** R5: backfill yesterday as SMALL within the grace window. Persian error or null. */
    suspend fun graceBackfill(habitId: Long): String? {
        val yesterday = clock.today().minusDays(1)
        return checkIn(habitId, yesterday, BiteKind.SMALL)
    }

    /**
     * BUG-005 / PD-007: pure, read-only projection of one habit's rollover
     * state — the UI can show the truth («چله ناتمام مونده») WITHOUT a DB write.
     * Returns null when the habit has no active chelleh. Persistence happens
     * only on the explicit paths: [checkIn], [graceBackfill], [evaluateAll]
     * (manual refresh / detail open / evening nudge alarm).
     */
    suspend fun computeEvaluation(habitId: Long): ChellehEngine.RolloverResult? {
        val now = clock.now()
        val chelleh = dao.activeChelleh(habitId) ?: return null
        val bites = dao.bitesForChelleh(chelleh.id)
        return ChellehEngine.evaluate(
            chelleh = chelleh.toState(),
            bites = bites.toStates(),
            today = now.toLocalDate(), nowHour = now.hour,
            graceEnabled = graceEnabled(),
        )
    }

    // -------------------------------------------------------- rollover (R1) --

    /**
     * Evaluate every ACTIVE habit; persist COMPLETED/FAILED transitions.
     *
     * BUG-005: NOT called at app launch anymore — cold start is strictly
     * read-only. Callers: Chelleh detail open (persist-on-view), the evening
     * chelleh nudge alarm, and any future manual refresh affordance. The UI's
     * launch-time projection uses [computeEvaluation] instead.
     */
    suspend fun evaluateAll() {
        val now = clock.now()
        val today = now.toLocalDate()
        for (habit in dao.activeHabits()) {
            val chelleh = dao.activeChelleh(habit.id) ?: continue
            val bites = dao.bitesForChelleh(chelleh.id)
            val result = ChellehEngine.evaluate(
                chelleh = chelleh.toState(),
                bites = bites.toStates(),
                today = today, nowHour = now.hour,
                graceEnabled = graceEnabled(),
            )
            when (result) {
                is ChellehEngine.RolloverResult.Failed -> failHabit(habit.id, chelleh)
                is ChellehEngine.RolloverResult.Completed -> completeChelleh(habit.id)
                ChellehEngine.RolloverResult.Healthy -> Unit
            }
        }
    }

    /** R6: mark chelleh COMPLETED and open the next one (graduation per R7). */
    suspend fun completeChelleh(habitId: Long) {
        val habit = dao.habitById(habitId) ?: return
        val chelleh = dao.activeChelleh(habitId) ?: return
        val endDate = LocalDate.parse(chelleh.startDate).plusDays((ChellehEngine.CHELLEH_DAYS - 1).toLong())

        dao.updateChelleh(
            chelleh.copy(status = ChellehStatus.COMPLETED.name, endDate = endDate.toString())
        )
        val spec = ChellehEngine.nextChellehSpec(
            previous = chelleh.toState(),
            finalValue = habit.finalValue,
            metric = ChellehMetric.valueOf(habit.metric),
        )
        if (spec.cappedAtFinal && chelleh.smallValue >= habit.finalValue) {
            // R7: small bite reached finalValue and that chelleh completed ⇒ graduated.
            dao.setHabitStatus(habitId, GrowthStatus.GRADUATED.name)
            return
        }
        dao.insertChelleh(specToEntity(habitId, spec))
    }

    /** R4: chelleh FAILED → new attempt at chelleh 1 (R8 prefill), history intact. */
    suspend fun failHabit(habitId: Long, chelleh: Chelleh) {
        val habit = dao.habitById(habitId) ?: return
        val now = clock.now()
        dao.updateChelleh(
            chelleh.copy(status = ChellehStatus.FAILED.name, endDate = now.toLocalDate().toString())
        )
        val (firstSmall, firstEmergency) = firstAttemptValues(habitId)
        val maxAttempt = dao.chellehsFor(habitId).maxOf { it.attempt }
        val spec = ChellehEngine.resetSpec(
            habit.toState(firstAttemptSmall = firstSmall, firstAttemptEmergency = firstEmergency),
            newAttempt = maxAttempt + 1,
            startDate = now.toLocalDate(),
        )
        dao.insertChelleh(specToEntity(habitId, spec))
    }

    // --------------------------------------------------------- grace (R5) --

    /** Grace setting lives on the single Settings row via [ChellehSettingsStore]. */
    suspend fun graceEnabled(): Boolean = settingsStore.graceEnabled()

    /** Evening-nudge time (minutes from midnight) from the Chelleh settings group. */
    suspend fun nudgeTime(): Int = settingsStore.nudgeTime()
}

/**
 * Persistence bridge for the §17.4-g settings (grace toggle, nudge time).
 * Reads/writes the single Settings row; defaults when absent.
 */
@Singleton
class DefaultChellehSettingsStore @Inject constructor(
    private val settingsRepo: com.hamdars.app.data.repo.SettingsRepository,
) : ChellehSettingsStore {
    override suspend fun graceEnabled(): Boolean = settingsRepo.get().chellehGraceEnabled
    override suspend fun nudgeTime(): Int = settingsRepo.get().chellehNudgeTime
}

/** Persistence bridge for the §17.4-g settings (grace toggle, nudge time). */
interface ChellehSettingsStore {
    suspend fun graceEnabled(): Boolean
    suspend fun nudgeTime(): Int
}
