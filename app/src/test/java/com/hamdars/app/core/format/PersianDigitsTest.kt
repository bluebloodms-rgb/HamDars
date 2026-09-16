package com.hamdars.app.core.format

import org.junit.Assert.assertEquals
import org.junit.Test

/** Regression tests for [String.toLatinDigits] — Persian/Arabic digit normalization for numeric input. */
class PersianDigitsTest {

    @Test
    fun `persian digits become latin`() {
        assertEquals("123", "۱۲۳".toLatinDigits())
    }

    @Test
    fun `arabic-indic digits become latin`() {
        assertEquals("45", "٤٥".toLatinDigits())
    }

    @Test
    fun `mixed text keeps non-digits intact`() {
        assertEquals("ساعت 14:30", "ساعت ۱۴:۳۰".toLatinDigits())
    }

    @Test
    fun `latin digits pass through`() {
        assertEquals("07:05", "07:05".toLatinDigits())
    }

    @Test
    fun `empty string is safe`() {
        assertEquals("", "".toLatinDigits())
    }
}
