package com.hamdars.app.webremote

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebRemotePolicyTest {

    @Test fun `validator accepts the current token`() {
        val v = TokenValidator { "tok123" }
        assertTrue(v.verify("Bearer tok123"))
    }

    @Test fun `validator rejects wrong, empty and missing bearers`() {
        val v = TokenValidator { "tok123" }
        assertFalse(v.verify("Bearer nope"))
        assertFalse(v.verify("Bearer "))
        assertFalse(v.verify(null))
    }

    @Test fun `validator rejects everything when the server is off`() {
        val v = TokenValidator { null }
        assertFalse(v.verify("Bearer tok123"))
    }

    @Test fun `counters accumulate 401s and reset`() {
        val c = AuthCounters()
        assertEquals(0, c.failed401())
        c.unauthorized.incrementAndGet()
        c.unauthorized.incrementAndGet()
        assertEquals(2, c.failed401())
        c.unauthorized.set(0)
        assertEquals(0, c.failed401())
    }

    @Test fun `tracker starts full and counts down`() {
        var now = 1_000L
        val t = InactivityTracker { now }
        assertEquals(InactivityTracker.AUTO_STOP_MS, t.remainingMs(InactivityTracker.AUTO_STOP_MS, true))
        now += 60_000L
        assertEquals(InactivityTracker.AUTO_STOP_MS - 60_000L, t.remainingMs(InactivityTracker.AUTO_STOP_MS, true))
        assertFalse(t.expired(InactivityTracker.AUTO_STOP_MS, true))
    }

    @Test fun `tracker expires at thirty minutes and clamps at zero`() {
        var now = 0L
        val t = InactivityTracker { now }
        now = InactivityTracker.AUTO_STOP_MS
        assertTrue(t.expired(InactivityTracker.AUTO_STOP_MS, true))
        assertEquals(0L, t.remainingMs(InactivityTracker.AUTO_STOP_MS, true))
        now += 60_000L
        assertEquals(0L, t.remainingMs(InactivityTracker.AUTO_STOP_MS, true))
    }

    @Test fun `successful auth resets the idle clock`() {
        var now = 0L
        val t = InactivityTracker { now }
        now = 29L * 60 * 1000
        t.markActive()
        now += 60_000L
        assertFalse(t.expired(InactivityTracker.AUTO_STOP_MS, true))
        assertEquals(InactivityTracker.AUTO_STOP_MS - 60_000L, t.remainingMs(InactivityTracker.AUTO_STOP_MS, true))
    }

    @Test fun `disabled tracker never expires and reports null`() {
        var now = 0L
        val t = InactivityTracker { now }
        now = 10L * InactivityTracker.AUTO_STOP_MS
        assertFalse(t.expired(InactivityTracker.AUTO_STOP_MS, false))
        assertNull(t.remainingMs(InactivityTracker.AUTO_STOP_MS, false))
    }
}
