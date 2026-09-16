package com.hamdars.app.core.time

import java.time.LocalDate
import org.junit.Assert.assertEquals
import org.junit.Test

class JalaliDateTest {

    @Test
    fun `known conversion - 15 Shahrivar 1404 is 6 September 2025`() {
        val j = JalaliDate.fromGregorian(LocalDate.of(2025, 9, 6))
        assertEquals(1404, j.jy)
        assertEquals(6, j.jm)
        assertEquals(15, j.jd)
    }

    @Test
    fun `known conversion - 1 Farvardin 1404 is 21 March 2025`() {
        val j = JalaliDate.fromGregorian(LocalDate.of(2025, 3, 21))
        assertEquals(1404, j.jy)
        assertEquals(1, j.jm)
        assertEquals(1, j.jd)
    }

    @Test
    fun `round trip over a year preserves the date`() {
        // Every day of a Gregorian year, converted back and forth.
        var d = LocalDate.of(2025, 1, 1)
        repeat(365) {
            val j = JalaliDate.fromGregorian(d)
            assertEquals(d, JalaliDate.toGregorian(j.jy, j.jm, j.jd))
            d = d.plusDays(1)
        }
    }

    @Test
    fun `iranian day of week - Saturday is 0 and Friday is 6`() {
        assertEquals(0, JalaliDate.iranDayOfWeek(LocalDate.of(2025, 9, 6)))  // Saturday
        assertEquals(6, JalaliDate.iranDayOfWeek(LocalDate.of(2025, 9, 5)))  // Friday
        assertEquals(1, JalaliDate.iranDayOfWeek(LocalDate.of(2025, 9, 7)))  // Sunday
    }

    @Test
    fun `leap year 1403 has 30 Esfand`() {
        // 1403 IS a Jalali leap year: Esfand 30 must exist and round-trip.
        val j = JalaliDate.toGregorian(1403, 12, 30)
        assertEquals(1403, JalaliDate.fromGregorian(j).jy)
        assertEquals(12, JalaliDate.fromGregorian(j).jm)
        assertEquals(30, JalaliDate.fromGregorian(j).jd)
        // 1403-12-30 == 2025-03-20 (the day before Nowruz 1404).
        assertEquals(LocalDate.of(2025, 3, 20), j)
    }

    @Test
    fun `non-leap 1404 - invalid Esfand 30 never crashes the converter`() {
        // 1404 is NOT leap, so (1404, 12, 30) is out of range. The converter must not
        // throw; it returns a well-formed (garbage-in/garbage-out) date. UI pickers
        // never produce such a day; this pins the "graceful, no crash" contract.
        val j = JalaliDate.toGregorian(1404, 12, 30)
        // Round-trip through a REAL date the converter produced is stable:
        val back = JalaliDate.fromGregorian(j)
        assertEquals(j, JalaliDate.toGregorian(back.jy, back.jm, back.jd))
    }

    @Test
    fun `1404-01-01 is 21 March 2025 and follows leap day 1403-12-30`() {
        val nowruz = JalaliDate.toGregorian(1404, 1, 1)
        assertEquals(LocalDate.of(2025, 3, 21), nowruz)
        val lastLeapDay = JalaliDate.toGregorian(1403, 12, 30)
        assertEquals(LocalDate.of(2025, 3, 20), lastLeapDay)
        assertEquals(1, java.time.temporal.ChronoUnit.DAYS.between(lastLeapDay, nowruz))
    }

    @Test
    fun `31 Shahrivar rolls to 1 Mehr`() {
        val mehr = JalaliDate.toGregorian(1404, 7, 1)
        val shahrivarEnd = JalaliDate.toGregorian(1404, 6, 31)
        assertEquals(LocalDate.of(2025, 9, 23), mehr)
        assertEquals(LocalDate.of(2025, 9, 22), shahrivarEnd)
        assertEquals(1, java.time.temporal.ChronoUnit.DAYS.between(shahrivarEnd, mehr))
    }
}
