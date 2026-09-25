package com.hamdars.app.vocab

import kotlin.math.max
import kotlin.math.round

/** Anki-flavored q ratings (the q2..q5 of the SM-2 literature). */
enum class Rating(val q: Int) {
    AGAIN(2),
    HARD(3),
    GOOD(4),
    EASY(5),
    ;

    companion object {
        fun fromQ(q: Int): Rating = entries.firstOrNull { it.q == q }
            ?: throw IllegalArgumentException("رتبه نامعتبر است")
    }
}

/** Pure scheduling state of one card (a projection of VocabCard). */
data class SrsState(
    val ease: Double,
    val intervalDays: Int,
    val reps: Int,
    val lapses: Int,
)

/**
 * Day-granularity scheduler behind an interface (future FSRS drop-in).
 * todayEpochDay is carried for the interface contract; SM-2 does not use it.
 */
interface SrsScheduler {
    fun grade(state: SrsState, rating: Rating, todayEpochDay: Long): SrsState
}

/**
 * SM-2, Anki-flavored, no fuzz (SPEC A locked formulas).
 * ease init 2.5; interval cap 365 days; ease floor 1.3; leech at 8 lapses
 * (see VocabService.NEEDS_REWRITE_LAPSES).
 */
object Sm2Scheduler : SrsScheduler {
    const val INITIAL_EASE = 2.5
    const val MIN_EASE = 1.3
    const val MAX_INTERVAL = 365

    override fun grade(state: SrsState, rating: Rating, todayEpochDay: Long): SrsState {
        if (rating == Rating.AGAIN) {
            // Lapse: re-queued today (interval 0), ease penalized.
            return state.copy(
                lapses = state.lapses + 1,
                reps = 0,
                intervalDays = 0,
                ease = max(MIN_EASE, state.ease - 0.20),
            )
        }
        val ease = easeAfter(state.ease, rating)
        val interval = when (rating) {
            Rating.HARD -> max(1, round(state.intervalDays * 1.2).toInt())
            Rating.GOOD -> when (state.reps) {
                0 -> 1
                1 -> 6
                else -> round(state.intervalDays * ease).toInt()
            }
            Rating.EASY -> when (state.reps) {
                0 -> 3
                else -> round(state.intervalDays * ease * 1.3).toInt()
            }
            else -> error("unreachable")
        }
        return state.copy(
            ease = ease,
            intervalDays = interval.coerceAtMost(MAX_INTERVAL),
            reps = state.reps + 1,
        )
    }

    /** SM-2 ease update for q >= 3 (Anki order: ease first, then interval). */
    internal fun easeAfter(ease: Double, rating: Rating): Double {
        val q = rating.q
        return max(MIN_EASE, ease + 0.1 - (5 - q) * (0.08 + (5 - q) * 0.02))
    }
}
