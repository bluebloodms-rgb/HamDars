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
}
