package com.hamdars.app.core.chelleh

import com.hamdars.app.core.chelleh.ChellehEngine.BiteState
import com.hamdars.app.core.chelleh.ChellehEngine.CheckInDecision
import com.hamdars.app.core.chelleh.ChellehEngine.ChellehState
import com.hamdars.app.core.model.BiteKind
import com.hamdars.app.core.model.ChellehMetric
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate

/**
 * §17.5 mandatory engine tests (pure, fake clock via parameters).
 */
class ChellehEngineTest {

    private val start = LocalDate.of(2026, 9, 1) // chelleh 1, day 1

    private fun chelleh(
        attempt: Int = 1,
        number: Int = 1,
        small: Double = 5.0,
        special: Double = 2.5,
        emergency: Double = 1.0,
        status: String = "ACTIVE",
    ) = ChellehState(
        id = 1, attempt = attempt, number = number,
        smallValue = small, specialValue = special, emergencyValue = emergency,
        startDate = start, status = status,
    )

    private fun bites(vararg kinds: BiteKind): List<BiteState> =
        kinds.mapIndexed { i, k -> BiteState(start.plusDays(i.toLong()), k.name) }

    // ------------------------------------------------------------- day math --

    @Test
    fun `dayNumber is date minus start plus one`() {
        assertEquals(1, ChellehEngine.dayNumber(chelleh(), start))
        assertEquals(17, ChellehEngine.dayNumber(chelleh(), start.plusDays(16)))
        assertEquals(40, ChellehEngine.dayNumber(chelleh(), start.plusDays(39)))
    }

    // -------------------------------------------------------------- quotas --

    @Test
    fun `eighth SPECIAL is blocked - R3`() {
        val c = chelleh()
        val used = bites(
            BiteKind.SPECIAL, BiteKind.SPECIAL, BiteKind.SPECIAL, BiteKind.SPECIAL,
            BiteKind.SPECIAL, BiteKind.SPECIAL, BiteKind.SPECIAL,
        )
        assertEquals(7, ChellehEngine.quotaUsed(c, used, BiteKind.SPECIAL))
        assertEquals(0, ChellehEngine.quotaRemaining(c, used, BiteKind.SPECIAL))

        val decision = ChellehEngine.checkIn(
            chelleh = c, date = start.plusDays(7), today = start.plusDays(7),
            nowHour = 10, kind = BiteKind.SPECIAL,
            existingBites = used, biteForDate = null, graceEnabled = true,
        )
        assertTrue(decision is CheckInDecision.Rejected)
        assertEquals(
            CheckInDecision.Reason.QUOTA_EXHAUSTED,
            (decision as CheckInDecision.Rejected).reason,
        )
    }

    @Test
    fun `second EMERGENCY is blocked - R3`() {
        val c = chelleh()
        val used = bites(BiteKind.EMERGENCY, BiteKind.SMALL)
        val decision = ChellehEngine.checkIn(
            chelleh = c, date = start.plusDays(2), today = start.plusDays(2),
            nowHour = 10, kind = BiteKind.EMERGENCY,
            existingBites = used, biteForDate = null, graceEnabled = true,
        )
        assertTrue(decision is CheckInDecision.Rejected)
    }

    // -------------------------------------------------------------- grace R5 --

    @Test
    fun `grace backfill at 11_59 is allowed as SMALL only`() {
        val c = chelleh()
        val today = start.plusDays(5)
        val yesterday = today.minusDays(1)
        val decision = ChellehEngine.checkIn(
            chelleh = c, date = yesterday, today = today, nowHour = 11,
            kind = BiteKind.SMALL, existingBites = emptyList(),
            biteForDate = null, graceEnabled = true,
        )
        assertTrue(decision is CheckInDecision.Ok)

        val special = ChellehEngine.checkIn(
            chelleh = c, date = yesterday, today = today, nowHour = 11,
            kind = BiteKind.SPECIAL, existingBites = emptyList(),
            biteForDate = null, graceEnabled = true,
        )
        assertTrue(special is CheckInDecision.Rejected)
    }

    @Test
    fun `grace after 12_00 is rejected - R5`() {
        val c = chelleh()
        val today = start.plusDays(5)
        val decision = ChellehEngine.checkIn(
            chelleh = c, date = today.minusDays(1), today = today, nowHour = 12,
            kind = BiteKind.SMALL, existingBites = emptyList(),
            biteForDate = null, graceEnabled = true,
        )
        assertTrue(decision is CheckInDecision.Rejected)
        assertEquals(
            CheckInDecision.Reason.PAST_DAY_IMMUTABLE,
            (decision as CheckInDecision.Rejected).reason,
        )
    }

    @Test
    fun `grace disabled rejects yesterday even before noon`() {
        val c = chelleh()
        val today = start.plusDays(5)
        val decision = ChellehEngine.checkIn(
            chelleh = c, date = today.minusDays(1), today = today, nowHour = 9,
            kind = BiteKind.SMALL, existingBites = emptyList(),
            biteForDate = null, graceEnabled = false,
        )
        assertTrue(decision is CheckInDecision.Rejected)
    }

    // ------------------------------------------------------------ rollover R1 --

    @Test
    fun `39 checked days stays Healthy`() {
        val c = chelleh()
        val result = ChellehEngine.evaluate(
            chelleh = c, bites = bites(*Array(39) { BiteKind.SMALL }),
            today = start.plusDays(39), nowHour = 10, graceEnabled = true,
        )
        assertTrue(result is ChellehEngine.RolloverResult.Healthy)
    }

    @Test
    fun `missed day in chelleh 3 fails with first missed date - R4`() {
        // Chelleh 3 starts 80 days after the very first attempt's start.
        val c3Start = start.plusDays(80)
        val c = chelleh(attempt = 1, number = 3, small = 15.0).copy(startDate = c3Start)
        // Days 1..19 of chelleh 3 checked, day 15 skipped, day 20+ unchecked.
        val checked = (0 until 20).filter { it != 15 }.map {
            BiteState(c3Start.plusDays(it.toLong()), BiteKind.SMALL.name)
        }
        val result = ChellehEngine.evaluate(
            chelleh = c, bites = checked,
            today = c3Start.plusDays(25), nowHour = 14, graceEnabled = false,
        )
        assertTrue(result is ChellehEngine.RolloverResult.Failed)
        assertEquals(
            c3Start.plusDays(15),
            (result as ChellehEngine.RolloverResult.Failed).firstMissedDate,
        )
    }

    // ------------------------------------------------------------ rollover R1 --

    @Test
    fun `grace open - yesterday unchecked is NOT yet a failure`() {
        val c = chelleh()
        val today = start.plusDays(5)
        val checked = (0 until 4).map { BiteState(start.plusDays(it.toLong()), BiteKind.SMALL.name) }
        val result = ChellehEngine.evaluate(
            chelleh = c, bites = checked, today = today, nowHour = 10, graceEnabled = true,
        )
        assertTrue(result is ChellehEngine.RolloverResult.Healthy)

        val afterNoon = ChellehEngine.evaluate(
            chelleh = c, bites = checked, today = today, nowHour = 13, graceEnabled = true,
        )
        assertTrue(afterNoon is ChellehEngine.RolloverResult.Failed)
    }

    // -------------------------------------------------- completion & graduation --

    @Test
    fun `40 checked days completes with correct next-chelleh prefill - R6`() {
        val c = chelleh(small = 5.0, special = 2.5, emergency = 1.0)
        val result = ChellehEngine.evaluate(
            chelleh = c, bites = bites(*Array(40) { BiteKind.SMALL }),
            today = start.plusDays(40), nowHour = 10, graceEnabled = true,
        )
        assertTrue(result is ChellehEngine.RolloverResult.Completed)
        val spec = (result as ChellehEngine.RolloverResult.Completed).nextChelleh
        assertEquals(2, spec.number)
        assertEquals(start.plusDays(40), spec.startDate)
        assertFalse(spec.cappedAtFinal)

        // TIME metric prefill: small +5, special = small/2, emergency carried over.
        val next = ChellehEngine.nextChellehSpec(c, finalValue = 60.0, metric = ChellehMetric.TIME)
        assertEquals(10.0, next.smallValue, 0.001)
        assertEquals(5.0, next.specialValue, 0.001)
        assertEquals(1.0, next.emergencyValue, 0.001)
    }

    @Test
    fun `graduation capping - small 55 final 60 caps next at 60 - R7`() {
        val c = chelleh(small = 55.0, special = 27.5, emergency = 10.0)
        val next = ChellehEngine.nextChellehSpec(c, finalValue = 60.0, metric = ChellehMetric.TIME)
        assertTrue(next.cappedAtFinal)
        assertEquals(60.0, next.smallValue, 0.001)
        // Small == final + this chelleh completes ⇒ service marks GRADUATED.
    }

    @Test
    fun `fractional values round-trip through roundHalf`() {
        assertEquals(2.5, ChellehEngine.roundHalf(2.5), 0.0001)
        assertEquals(2.5, ChellehEngine.roundHalf(2.25), 0.0001)
        assertEquals(2.0, ChellehEngine.roundHalf(2.2), 0.0001)

        val c = chelleh(small = 2.5, special = 1.5, emergency = 0.5)
        val next = ChellehEngine.nextChellehSpec(c, finalValue = 60.0, metric = ChellehMetric.QUANTITY)
        // QUANTITY growth = 25% of small, 0.5-rounded: 2.5 + roundHalf(0.625→0.5) = 3.0
        assertEquals(3.0, next.smallValue, 0.001)
        assertEquals(1.5, next.specialValue, 0.001)
    }

    // ---------------------------------------------------------- validation R9 --

    @Test
    fun `wizard rejects non-positive values`() {
        val err = ChellehEngine.validateWizard(60.0, 5.0, 2.5, 0.0, start, start)
        assertNotNull(err)
    }

    @Test
    fun `wizard rejects wrong ordering`() {
        // small must be < final; special < small; emergency < special.
        assertNotNull(ChellehEngine.validateWizard(60.0, 65.0, 2.5, 1.0, start, start))
        assertNotNull(ChellehEngine.validateWizard(60.0, 5.0, 10.0, 1.0, start, start))
        assertNotNull(ChellehEngine.validateWizard(60.0, 5.0, 2.5, 4.0, start, start))
    }

    @Test
    fun `wizard rejects future start date`() {
        assertNotNull(
            ChellehEngine.validateWizard(60.0, 5.0, 2.5, 1.0, start.plusDays(1), start)
        )
    }

    @Test
    fun `wizard accepts a valid past-dated form`() {
        assertNull(
            ChellehEngine.validateWizard(60.0, 5.0, 2.5, 1.0, start.minusDays(3), start)
        )
    }

    @Test
    fun `future check-in is always rejected - R2`() {
        val c = chelleh()
        val decision = ChellehEngine.checkIn(
            chelleh = c, date = start.plusDays(41), today = start.plusDays(5),
            nowHour = 10, kind = BiteKind.SMALL, existingBites = emptyList(),
            biteForDate = null, graceEnabled = true,
        )
        assertTrue(decision is CheckInDecision.Rejected)
        assertEquals(
            CheckInDecision.Reason.PAST_DAY_IMMUTABLE,
            (decision as CheckInDecision.Rejected).reason,
        )
    }
}
