package com.hamdars.app.core.srs

import kotlin.math.roundToInt

/**
 * SRS scheduling seam (vocab module). SM-2 (Anki-flavored) is the MVP;
 * a future FSRS engine only needs to implement this interface —
 * [SrsState] is deliberately algorithm-agnostic (ease/interval/reps/lapses
 * cover SM-2; FSRS would carry stability/difficulty in a parallel state).
 */
interface SrsScheduler {
    fun grade(state: SrsState, rating: Rating, todayEpochDay: Long): SrsState
}

/** Again (q2) / Hard (q3) / Good (q4) / Easy (q5). */
enum class Rating(val q: Int) {
    AGAIN(2),
    HARD(3),
    GOOD(4),
    EASY(5),
}

/** Minimal immutable snapshot the scheduler reasons about. */
data class SrsState(
    val ease: Double = INITIAL_EASE,
    val intervalDays: Int = 0,
    val reps: Int = 0,
    val lapses: Int = 0,
) {
    companion object {
        const val INITIAL_EASE = 2.5
    }
}

/**
 * Anki-flavored SM-2 with day granularity. Pure Kotlin — no Android, no DB,
 * no clock. Deterministic (no fuzz in the MVP; a later phase adds ±5% fuzz
 * with a recorded seed).
 *
 * Locked rules:
 * - Again: lapses+1, reps=0, interval=0 (stays due today), ease=max(1.3, ease-0.20)
 * - Hard: SM-2 ease at q=3, interval=max(1, round(prev*1.2))
 * - Good: rep1→1, rep2→6, later→round(prev*ease)
 * - Easy: rep1→3, later→round(prev*ease*1.3)
 * - Ease (q≥3): max(1.3, ease+0.1-(5-q)*(0.08+(5-q)*0.02))
 * - Interval cap 365 days; ease floor 1.3; leech at lapses>=8.
 */
object Sm2Scheduler : SrsScheduler {

    const val MAX_INTERVAL_DAYS = 365
    const val MIN_EASE = 1.3
    const val LEECH_LAPSES = 8

    /** "Needs rewrite" badge predicate (V4 UI; stored implicitly via lapses). */
    fun isLeech(state: SrsState): Boolean = state.lapses >= LEECH_LAPSES

    override fun grade(state: SrsState, rating: Rating, todayEpochDay: Long): SrsState {
        if (rating == Rating.AGAIN) {
            return state.copy(
                lapses = state.lapses + 1,
                reps = 0,
                intervalDays = 0,
                ease = (state.ease - 0.20).coerceAtLeast(MIN_EASE),
            )
        }
        val reps = state.reps + 1
        val ease = updateEase(state.ease, rating.q)
        val interval = when (rating) {
            Rating.HARD -> (state.intervalDays * 1.2).roundToInt().coerceAtLeast(1)
            Rating.GOOD -> when (reps) {
                1 -> 1
                2 -> 6
                else -> (state.intervalDays * ease).roundToInt()
            }
            Rating.EASY -> when (reps) {
                1 -> 3
                else -> (state.intervalDays * ease * 1.3).roundToInt()
            }
            else -> error("unreachable")
        }.coerceAtMost(MAX_INTERVAL_DAYS)
        return state.copy(ease = ease, intervalDays = interval, reps = reps)
    }

    /** SM-2 ease update, q>=3 only. Callers route Again through the fixed -0.20. */
    fun updateEase(ease: Double, q: Int): Double {
        require(q >= 3) { "ease formula is q>=3 only" }
        return (ease + 0.1 - (5 - q) * (0.08 + (5 - q) * 0.02)).coerceAtLeast(MIN_EASE)
    }
}
