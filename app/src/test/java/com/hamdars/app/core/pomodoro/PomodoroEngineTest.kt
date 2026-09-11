package com.hamdars.app.core.pomodoro

import org.junit.Assert.assertEquals
import org.junit.Test

class PomodoroEngineTest {

    private val cfg = PomodoroEngine.Config(25, 5, 15)

    @Test fun cycle_goesLongAfterFourthWork() {
        assertEquals(PomodoroEngine.Phase.SHORT_BREAK, PomodoroEngine.nextPhase(1))
        assertEquals(PomodoroEngine.Phase.SHORT_BREAK, PomodoroEngine.nextPhase(3))
        assertEquals(PomodoroEngine.Phase.LONG_BREAK, PomodoroEngine.nextPhase(4))
        assertEquals(PomodoroEngine.Phase.LONG_BREAK, PomodoroEngine.nextPhase(8))
        assertEquals(PomodoroEngine.Phase.SHORT_BREAK, PomodoroEngine.nextPhase(5))
    }

    @Test fun durations_followConfig() {
        assertEquals(25, PomodoroEngine.durationMin(PomodoroEngine.Phase.WORK, cfg))
        assertEquals(5, PomodoroEngine.durationMin(PomodoroEngine.Phase.SHORT_BREAK, cfg))
        assertEquals(15, PomodoroEngine.durationMin(PomodoroEngine.Phase.LONG_BREAK, cfg))
    }

    @Test fun format_mmss() {
        assertEquals("25:00", PomodoroEngine.format(1500))
        assertEquals("04:09", PomodoroEngine.format(249))
        assertEquals("00:00", PomodoroEngine.format(0))
        assertEquals("00:00", PomodoroEngine.format(-5))
    }
}
