package com.hamdars.app.core.format

import java.time.LocalDate
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CountdownTest {

    @Test
    fun `three days left`() {
        val now = LocalDateTime.of(2025, 9, 20, 10, 0)
        val due = LocalDateTime.of(2025, 9, 23, 18, 0)
        val info = Countdown.text(due, now, persianDigits = false)
        assertEquals("3 روز مونده", info.text)
        assertFalse(info.overdue)
    }

    @Test
    fun `today`() {
        val now = LocalDateTime.of(2025, 9, 20, 10, 0)
        val due = LocalDateTime.of(2025, 9, 20, 23, 0)
        val info = Countdown.text(due, now, persianDigits = false)
        assertEquals("امروز!", info.text)
        assertFalse(info.overdue)
    }

    @Test
    fun `tomorrow`() {
        val now = LocalDateTime.of(2025, 9, 20, 10, 0)
        val due = LocalDateTime.of(2025, 9, 21, 9, 0)
        val info = Countdown.text(due, now, persianDigits = false)
        assertEquals("فردا", info.text)
    }

    @Test
    fun `two days overdue is flagged`() {
        val now = LocalDateTime.of(2025, 9, 22, 10, 0)
        val due = LocalDateTime.of(2025, 9, 20, 18, 0)
        val info = Countdown.text(due, now, persianDigits = false)
        assertEquals("2 روز عقب افتاده", info.text)
        assertTrue(info.overdue)
    }

    @Test
    fun `same day overdue`() {
        val now = LocalDateTime.of(2025, 9, 20, 23, 30)
        val due = LocalDateTime.of(2025, 9, 20, 18, 0)
        val info = Countdown.text(due, now, persianDigits = false)
        assertEquals("عقب افتاده!", info.text)
        assertTrue(info.overdue)
    }

    @Test
    fun `persian digits are used by default`() {
        val now = LocalDateTime.of(2025, 9, 20, 10, 0)
        val due = LocalDateTime.of(2025, 9, 23, 18, 0)
        assertEquals("۳ روز مونده", Countdown.text(due, now).text)
    }
}
