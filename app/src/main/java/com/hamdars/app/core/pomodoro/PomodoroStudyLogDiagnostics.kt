package com.hamdars.app.core.pomodoro

import java.util.concurrent.atomic.AtomicInteger
import java.util.concurrent.atomic.AtomicLong

/**
 * A process-lifetime count of pomodoro `study_logs` writes and guard suppressions.
 *
 * ## Why this exists
 *
 * The 2026-09-28 leak was found only by pulling the database and diffing row counts
 * against a baseline — expensive, destructive-adjacent, and only possible because a
 * lucky baseline happened to exist. The lesson was not "check more often"; it was that
 * **the truth should be readable in one command**, from any session, at any moment.
 *
 * So every pomodoro study-log decision now increments a counter here, and a debug
 * receiver action prints the running totals. A test session can therefore ask
 *
 * ```bash
 * adb shell am broadcast -n com.hamdars.app/.debug.PomodoroDebugReceiver \
 *   -a com.hamdars.app.STUDYLOG_COUNT
 * ```
 *
 * and read what happened instead of reconstructing it afterwards.
 *
 * Deliberately a process-lifetime counter and not a database count: the question is
 * "did *this* run write anything?", and a DB count cannot distinguish a row this
 * process wrote from one that was already there.
 *
 * The last-write timestamp is a **monotonic** value from the injected clock, not wall
 * time, per the AppClock rule — except for the human-readable line, which is rendered
 * by the caller from `AppClock` at print time.
 */
object PomodoroStudyLogDiagnostics {

    private val written = AtomicInteger(0)
    private val suppressed = AtomicInteger(0)
    private val lastWriteElapsedMs = AtomicLong(0L)
    private val lastPhaseId = AtomicInteger(-1)
    private val lastSuppressedMinutes = AtomicInteger(0)

    /** Debug-build escape hatch: let an unattended completion write anyway. */
    @Volatile
    var armed: Boolean = false

    fun recordWrite(phaseId: Int, minutes: Int, nowElapsedMs: Long) {
        written.incrementAndGet()
        lastPhaseId.set(phaseId)
        lastWriteElapsedMs.set(nowElapsedMs)
        lastSuppressedMinutes.set(minutes)
    }

    fun recordSuppression(phaseId: Int, minutes: Int) {
        suppressed.incrementAndGet()
        lastPhaseId.set(phaseId)
        lastSuppressedMinutes.set(minutes)
    }

    /**
     * The one line the debug broadcast prints, and the line the test greps for.
     * Field order is stable so it can be parsed.
     */
    fun reportLine(foreground: Boolean): String =
        "HamDarsStudyLog: written=$written suppressed=$suppressed armed=$armed " +
            "foreground=$foreground lastPhase=${lastPhaseId.get()} " +
            "lastMinutes=${lastSuppressedMinutes.get()} " +
            "lastWriteElapsedMs=${lastWriteElapsedMs.get()}"

    /** Reset for a fresh test session; the broadcast does not call this. */
    fun reset() {
        written.set(0); suppressed.set(0)
        lastWriteElapsedMs.set(0L); lastPhaseId.set(-1); lastSuppressedMinutes.set(0)
    }
}
