package com.hamdars.app.core.srs

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BidiTest {

    @Test fun `persian is rtl`() {
        assertTrue(Bidi.isRtl("سیب"))
        assertTrue(Bidi.isRtl("کتاب زبان"))
    }

    @Test fun `english is ltr`() {
        assertFalse(Bidi.isRtl("apple"))
    }

    @Test fun `empty and digits-only are not rtl`() {
        assertFalse(Bidi.isRtl(""))
        assertFalse(Bidi.isRtl("123"))
    }

    @Test fun `first strong char wins`() {
        assertFalse(Bidi.isRtl("apple سیب"))
        assertTrue(Bidi.isRtl("سیب apple"))
    }
}
