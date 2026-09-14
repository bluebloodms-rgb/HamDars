package com.hamdars.app.core.chelleh

import com.hamdars.app.core.model.BiteKind
import com.hamdars.app.core.model.ChellehMetric
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/**
 * Pure Chelleh engine (§17.3) — no UI, no DB, no system time.
 * All rule decisions are made here from plain state so every rule is
 * unit-testable with a fake clock.
 *
 * Rules implemented (PRD §17.3):
 *  R2 exactly one bite per day; same-day edits allowed until midnight
 *  R3 quotas: SPECIAL ≤ 7, EMERGENCY ≤ 1 per chelleh; SMALL unlimited
 *  R4 missed day ⇒ chelleh FAILED, habit resets to chelleh 1 day 1
 *  R5 grace: yesterday backfillable as SMALL until 12:00 today (if enabled)
 *  R6 40th consecutive day ⇒ COMPLETED, next chelleh prefilled (small + growth step)
 *  R7 graduation: capped at finalValue; small == finalValue completion ⇒ GRADUATED
 *  R9 wizard validation: final > small > special > emergency > 0
 */
object ChellehEngine {

    const val CHELLEH_DAYS = 40
    const val SPECIAL_QUOTA = 7
    const val EMERGENCY_QUOTA = 1
    const val TIME_GROWTH_STEP = 5.0 // default +5 min per chelleh (§17.1)

    // ---------------------------------------------------------------- state --

    /** Minimal immutable snapshots the engine reasons about. */
    data class ChellehState(
        val id: Long,
        val attempt: Int,
        val number: Int,
        val smallValue: Double,
        val specialValue: Double,
        val emergencyValue: Double,
        val startDate: LocalDate,
        val status: String, // ChellehStatus.name
    )

    data class BiteState(
        val date: LocalDate,
        val bite: String, // BiteKind.name
    )

    data class HabitState(
        val id: Long,
        val metric: ChellehMetric,
        val finalValue: Double,
        val firstAttemptSmall: Double? = null, // chelleh-1 small value (R8 prefill)
        val firstAttemptEmergency: Double? = null,
    )

    // ------------------------------------------------------------- day math --

    /** Day number within a chelleh: date − startDate + 1 (§17.2 derived). */
    fun dayNumber(chelleh: ChellehState, date: LocalDate): Int =
        ChronoUnit.DAYS.between(chelleh.startDate, date).toInt() + 1

    fun quotaLimit(kind: BiteKind): Int = when (kind) {
        BiteKind.SPECIAL -> SPECIAL_QUOTA
        BiteKind.EMERGENCY -> EMERGENCY_QUOTA
        BiteKind.SMALL -> Int.MAX_VALUE
    }

    /** How many bites of [kind] were already used inside [chelleh]. */
    fun quotaUsed(chelleh: ChellehState, bites: List<BiteState>, kind: BiteKind): Int =
        bites.count { it.bite == kind.name && dayNumber(chelleh, it.date) in 1..CHELLEH_DAYS }

    fun quotaRemaining(chelleh: ChellehState, bites: List<BiteState>, kind: BiteKind): Int =
        (quotaLimit(kind) - quotaUsed(chelleh, bites, kind)).coerceAtLeast(0)

    // ------------------------------------------------------------ check-in --

    sealed class CheckInDecision {
        /** Persist/replace the bite for [date]. */
        data class Ok(val bite: BiteKind, val chellehCompleted: Boolean) : CheckInDecision()

        /** Rejected with a reason key for the UI. */
        data class Rejected(val reason: Reason) : CheckInDecision()

        enum class Reason {
            PAST_DAY_IMMUTABLE,   // R2: not today / yesterday(grace) anymore
            QUOTA_EXHAUSTED,      // R3
            INVALID_STATE,        // no active chelleh / bad state
        }
    }

    /**
     * Decide whether a bite of [kind] may be recorded for [date].
     * [existingBites] = all bites of the current chelleh; [biteForDate] = the
     * existing bite on [date], if any (same-day edit/uncheck allowed, R2).
     */
    fun checkIn(
        chelleh: ChellehState,
        date: LocalDate,
        today: LocalDate,
        nowHour: Int,
        kind: BiteKind,
        existingBites: List<BiteState>,
        biteForDate: BiteState?,
        graceEnabled: Boolean,
    ): CheckInDecision {
        if (chelleh.status != "ACTIVE") {
            return CheckInDecision.Rejected(CheckInDecision.Reason.INVALID_STATE)
        }

        // R2 — future days never allowed; past days immutable except grace.
        if (date.isAfter(today)) {
            return CheckInDecision.Rejected(CheckInDecision.Reason.PAST_DAY_IMMUTABLE)
        }
        if (date.isBefore(today)) {
            val isYesterday = date == today.minusDays(1)
            val graceWindowOpen = graceEnabled && isYesterday && nowHour < 12
            if (!graceWindowOpen) {
                return CheckInDecision.Rejected(CheckInDecision.Reason.PAST_DAY_IMMUTABLE)
            }
            // R5: grace backfill may only be a SMALL bite.
            if (kind != BiteKind.SMALL) {
                return CheckInDecision.Rejected(CheckInDecision.Reason.QUOTA_EXHAUSTED)
            }
        }

        val replacing = biteForDate != null
        if (!replacing && quotaRemaining(chelleh, existingBites, kind) <= 0) {
            return CheckInDecision.Rejected(CheckInDecision.Reason.QUOTA_EXHAUSTED)
        }

        val chellehCompleted = dayNumber(chelleh, date) >= CHELLEH_DAYS
        return CheckInDecision.Ok(kind, chellehCompleted)
    }

    // ------------------------------------------------------------- rollover --

    sealed class RolloverResult {
        /** Everything is consistent — no data change needed. */
        data object Healthy : RolloverResult()

        /** R4: a missed day exists ⇒ current chelleh FAILED, habit resets. */
        data class Failed(val firstMissedDate: LocalDate) : RolloverResult()

        /** R6: the previous chelleh reached day 40 with all days checked. */
        data class Completed(val nextChelleh: ChellehSpec, val graduated: Boolean) : RolloverResult()
    }

    /** Spec for a new chelleh the service should persist. */
    data class ChellehSpec(
        val attempt: Int,
        val number: Int,
        val smallValue: Double,
        val specialValue: Double,
        val emergencyValue: Double,
        val startDate: LocalDate,
        val cappedAtFinal: Boolean = false, // R7: small was capped at finalValue
    )

    /**
     * R1 evaluation on app open / Today render / midnight alarm.
     * [today] = today; [nowHour] feeds the grace window (R5).
     */
    fun evaluate(
        chelleh: ChellehState,
        bites: List<BiteState>,
        today: LocalDate,
        nowHour: Int,
        graceEnabled: Boolean,
    ): RolloverResult {
        if (chelleh.status != "ACTIVE") return RolloverResult.Healthy

        val checkedDates = bites.map { it.date }.toSet()

        // With the grace window open, yesterday can still be backfilled,
        // so it is not (yet) a failure day (R5).
        val lastEvaluatedDay = if (graceEnabled && nowHour < 12) today.minusDays(2) else today.minusDays(1)

        var d = chelleh.startDate
        while (!d.isAfter(lastEvaluatedDay)) {
            if (dayNumber(chelleh, d) > CHELLEH_DAYS) break
            if (d !in checkedDates) {
                return RolloverResult.Failed(firstMissedDate = d)
            }
            d = d.plusDays(1)
        }

        // R6: all 40 days of the current chelleh checked ⇒ completed.
        val allChecked = (0 until CHELLEH_DAYS).all {
            chelleh.startDate.plusDays(it.toLong()) in checkedDates
        }
        if (allChecked) {
            // Callers pass finalValue/metric via nextChellehSpec; here the
            // service recomputes — Completed carries the check result only.
            return RolloverResult.Completed(
                nextChelleh = ChellehSpec(
                    attempt = chelleh.attempt,
                    number = chelleh.number + 1,
                    smallValue = chelleh.smallValue, // service refines via nextChellehSpec
                    specialValue = chelleh.specialValue,
                    emergencyValue = chelleh.emergencyValue,
                    startDate = chelleh.startDate.plusDays(CHELLEH_DAYS.toLong()),
                ),
                graduated = false, // service decides via nextChellehSpec cap
            )
        }

        return RolloverResult.Healthy
    }

    /** R6 prefill for the next chelleh; R7 caps small at [finalValue]. */
    fun nextChellehSpec(
        previous: ChellehState,
        finalValue: Double,
        metric: ChellehMetric,
    ): ChellehSpec {
        val growthStep = when (metric) {
            ChellehMetric.TIME -> TIME_GROWTH_STEP
            ChellehMetric.QUANTITY -> roundHalf(previous.smallValue * 0.25)
        }
        val raw = previous.smallValue + growthStep
        val capped = raw >= finalValue
        val small = if (capped) finalValue else roundHalf(raw)
        return ChellehSpec(
            attempt = previous.attempt,
            number = previous.number + 1,
            smallValue = small,
            specialValue = roundHalf(small / 2),
            emergencyValue = previous.emergencyValue,
            startDate = previous.startDate.plusDays(CHELLEH_DAYS.toLong()),
            cappedAtFinal = capped,
        )
    }

    /** R8 reset defaults: chelleh 1 of a NEW attempt, prefilled from FIRST attempt. */
    fun resetSpec(habit: HabitState, newAttempt: Int, startDate: LocalDate): ChellehSpec {
        val small = habit.firstAttemptSmall ?: (habit.finalValue / 2)
        val emergency = habit.firstAttemptEmergency ?: (small / 4)
        return ChellehSpec(
            attempt = newAttempt,
            number = 1,
            smallValue = small,
            specialValue = roundHalf(small / 2),
            emergencyValue = emergency,
            startDate = startDate,
        )
    }

    /** Round to the nearest 0.5, ties UP (2.25 → 2.5), so values stay human-friendly. */
    fun roundHalf(v: Double): Double = kotlin.math.floor(v * 2 + 0.5) / 2

    // ---------------------------------------------------------- validation --

    /** R9 wizard validation — returns a Persian error or null if valid. */
    fun validateWizard(
        finalValue: Double,
        smallValue: Double,
        specialValue: Double,
        emergencyValue: Double,
        startDate: LocalDate,
        today: LocalDate,
    ): String? = when {
        finalValue <= 0 || smallValue <= 0 || specialValue <= 0 || emergencyValue <= 0 ->
            "مقادیر باید بزرگ‌تر از صفر باشند"
        !(finalValue > smallValue && smallValue > specialValue && specialValue > emergencyValue) ->
            "ترتیب لقمه‌ها باید باشد: نهایی > کوچک > ویژه > اضطراری"
        startDate.isAfter(today) -> "تاریخ شروع نمی‌تونه در آینده باشه"
        else -> null
    }
}
