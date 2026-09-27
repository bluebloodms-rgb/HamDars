package com.hamdars.app.core.pomodoro

/**
 * Pure Pomodoro state machine (§4.5). No Android dependencies — unit-testable.
 * Cycle: work → short break → work … → long break after every 4th work session.
 */
object PomodoroEngine {

    /**
     * Whether finishing the current phase must write a `study_logs` row.
     *
     * This is the single decision that can create user-visible study data, so it
     * lives here as a pure function rather than inline in the controller: the
     * guarantee that a **reset can never log** is only worth something if it is
     * testable, and `PomodoroEngine` has no Android dependencies so a plain JVM
     * test can pin it.
     *
     * A reset writes `Snapshot(phase = null)`, and a null phase is never a
     * completed WORK session — so discarding a cycle cannot invent study time.
     * That is the property `PomodoroDebugReceiver`'s RESET action relies on,
     * and the reason a reset is safe to use as test cleanup.
     */
    fun shouldLogCompletedWork(phase: Phase?, completedWorkSession: Boolean): Boolean =
        phase == Phase.WORK && completedWorkSession


    enum class Phase { WORK, SHORT_BREAK, LONG_BREAK }

    data class Config(val workMin: Int, val shortMin: Int, val longMin: Int)

    /** Phase after finishing [completedWork] work sessions. */
    fun nextPhase(completedWork: Int): Phase =
        if (completedWork > 0 && completedWork % 4 == 0) Phase.LONG_BREAK else Phase.SHORT_BREAK

    /** Duration in minutes for a phase under the given config. */
    fun durationMin(phase: Phase, config: Config): Int = when (phase) {
        Phase.WORK -> config.workMin
        Phase.SHORT_BREAK -> config.shortMin
        Phase.LONG_BREAK -> config.longMin
    }

    /** mm:ss for a remaining-seconds counter. */
    fun format(remainingSec: Long): String {
        val s = remainingSec.coerceAtLeast(0)
        return "%02d:%02d".format(s / 60, s % 60)
    }
}
