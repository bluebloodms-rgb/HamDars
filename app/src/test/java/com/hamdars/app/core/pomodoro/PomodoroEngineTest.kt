package com.hamdars.app.core.pomodoro

import com.hamdars.app.core.pomodoro.PomodoroEngine.Phase
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Pins the guarantee the debug RESET action depends on: **discarding a pomodoro
 * cycle can never write a `study_logs` row.**
 *
 * On 2026-09-27 this guarantee did not exist as anything testable, and two rows
 * were written to the owner's real data while a running timer was used as
 * screenshot evidence. `PomodoroDebugReceiver`'s RESET is only a safe cleanup
 * tool because a cleared snapshot cannot reach the log write — so that is
 * asserted here rather than assumed in a comment.
 */
class PomodoroEngineTest {

    @Test
    fun `a reset cycle has no phase, so it can never log work`() {
        // PomodoroState.clear writes Snapshot(phase = null). Whatever the caller
        // believes about completion, a null phase must not produce study data.
        Phase.entries.forEach { _ ->
            assertFalse(
                "a discarded cycle logged study time",
                PomodoroEngine.shouldLogCompletedWork(phase = null, completedWorkSession = true),
            )
        }
        assertFalse(PomodoroEngine.shouldLogCompletedWork(null, false))
    }

    @Test
    fun `a completed work phase does log`() {
        assertTrue(
            PomodoroEngine.shouldLogCompletedWork(
                phase = Phase.WORK,
                completedWorkSession = true,
            ),
        )
    }

    @Test
    fun `breaks never log, even when the caller says the session completed`() {
        // This is the skip path: skipping a break advances the cycle, and the
        // owner must not be credited with study minutes for it.
        listOf(Phase.SHORT_BREAK, Phase.LONG_BREAK).forEach { phase ->
            assertFalse(
                "$phase logged study time",
                PomodoroEngine.shouldLogCompletedWork(phase, completedWorkSession = true),
            )
        }
    }

    @Test
    fun `a work phase that did not complete does not log`() {
        assertFalse(
            PomodoroEngine.shouldLogCompletedWork(Phase.WORK, completedWorkSession = false),
        )
    }
}
