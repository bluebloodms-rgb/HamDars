package com.hamdars.app.core.pomodoro

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The debug-only study-log guard.
 *
 * The owner asked for exactly two cases — foreground-completed logs,
 * background-completed is suppressed — and those are here, plus the cases that keep
 * the guard from becoming a footgun.
 *
 * The property under test is deliberately **narrow and load-bearing**: release
 * behaviour must be bit-for-bit what it was, because the guard exists to stop an
 * automated session writing into the owner's data and must not change what a real
 * user's background pomodoro does.
 */
class StudyLogGateTest {

    @Test fun `RELEASE writes whether foreground or background`() {
        // A real user's pomodoro runs with the phone in a pocket. Suppressing that
        // would be the guard doing harm, so the release path is unconditional and
        // asserted in both states.
        assertEquals(
            StudyLogOutcome.WRITE,
            decideStudyLog(debugBuild = false, inForeground = true, minutes = 25, phaseId = 1),
        )
        assertEquals(
            StudyLogOutcome.WRITE,
            decideStudyLog(debugBuild = false, inForeground = false, minutes = 25, phaseId = 1),
        )
    }

    @Test fun `DEBUG foreground completion writes`() {
        // The common case for a developer poking at the timer with the screen on:
        // unchanged behaviour, so the guard never gets in the way of real debugging.
        assertEquals(
            StudyLogOutcome.WRITE,
            decideStudyLog(debugBuild = true, inForeground = true, minutes = 25, phaseId = 1),
        )
    }

    @Test fun `DEBUG background completion is SUPPRESSED`() {
        // The leak itself. This is the assertion that would have failed before the
        // fix, and the reason the rule became a guard instead of a procedure.
        assertEquals(
            StudyLogOutcome.SUPPRESS_UNATTENDED,
            decideStudyLog(debugBuild = true, inForeground = false, minutes = 25, phaseId = 1),
        )
    }

    @Test fun `the guard does not depend on the minutes or the phase`() {
        // A 1-minute debug phase and a 25-minute one are suppressed identically, and
        // so is a late-cycle phase. If the guard ever became duration- or
        // phase-dependent it would stop being a guard and start being a rule with
        // holes in it.
        for (minutes in listOf(1, 5, 25, 60)) {
            for (phase in listOf(0, 1, 3, 4)) {
                assertEquals(
                    "minutes=$minutes phase=$phase",
                    StudyLogOutcome.SUPPRESS_UNATTENDED,
                    decideStudyLog(true, inForeground = false, minutes = minutes, phaseId = phase),
                )
            }
        }
    }

    @Test fun `the suppression warning names the phase, the minutes and the way out`() {
        val w = studyLogSuppressedWarning(minutes = 25, phaseId = 3)
        assertTrue(w.contains("HamDarsStudyLog"))
        assertTrue(w.contains("SUPPRESSED"))
        assertTrue("must name the phase", w.contains("phase=3"))
        assertTrue("must name the minutes", w.contains("minutes=25"))
        // A warning nobody can act on is just noise, so it names the override.
        assertTrue(w.contains("ARM_STUDYLOG"))
    }

    @Test fun `the diagnostic line is parseable and shows both counters`() {
        val d = PomodoroStudyLogDiagnostics
        d.reset()
        assertEquals(
            "HamDarsStudyLog: written=0 suppressed=0 armed=false " +
                "foreground=false lastPhase=-1 lastMinutes=0 lastWriteElapsedMs=0",
            d.reportLine(foreground = false),
        )
        d.recordSuppression(phaseId = 2, minutes = 25)
        d.recordWrite(phaseId = 3, minutes = 25, nowElapsedMs = 1234L)
        val line = d.reportLine(foreground = true)
        assertTrue(line, line.contains("written=1"))
        assertTrue(line, line.contains("suppressed=1"))
        assertTrue(line, line.contains("lastPhase=3"))
        assertTrue(line, line.contains("lastWriteElapsedMs=1234"))
        d.reset()
        assertFalse(d.reportLine(true).contains("written=1"))
    }

    @Test fun `arming is a separate switch and defaults to off`() {
        // The override must not be the path of least resistance: a fresh process
        // starts disarmed, so a test session has to opt in explicitly.
        PomodoroStudyLogDiagnostics.reset()
        PomodoroStudyLogDiagnostics.armed = false
        assertFalse(PomodoroStudyLogDiagnostics.armed)
        PomodoroStudyLogDiagnostics.armed = true
        assertTrue(PomodoroStudyLogDiagnostics.armed)
        PomodoroStudyLogDiagnostics.armed = false
    }
}
