package com.hamdars.app.core.srs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BulkParserTest {

    @Test fun `comma delimiter`() {
        val r = BulkParser.parse("apple,سیب")
        assertEquals(1, r.valid.size)
        assertEquals("apple", r.valid[0].front)
        assertEquals("سیب", r.valid[0].back)
        assertTrue(r.invalid.isEmpty())
    }

    @Test fun `equals delimiter`() {
        val r = BulkParser.parse("apple = سیب")
        assertEquals("apple", r.valid[0].front)
        assertEquals("سیب", r.valid[0].back)
    }

    @Test fun `spaced hyphen delimiter`() {
        val r = BulkParser.parse("apple - سیب")
        assertEquals("apple", r.valid[0].front)
        assertEquals("سیب", r.valid[0].back)
    }

    @Test fun `tab delimiter`() {
        val r = BulkParser.parse("apple\tسیب")
        assertEquals("apple", r.valid[0].front)
        assertEquals("سیب", r.valid[0].back)
    }

    @Test fun `semicolon and colon delimiters`() {
        assertEquals("سیب", BulkParser.parse("apple;سیب").valid[0].back)
        assertEquals("سیب", BulkParser.parse("apple:سیب").valid[0].back)
    }

    @Test fun `word-internal hyphen never splits`() {
        val r = BulkParser.parse("well-known")
        assertTrue(r.valid.isEmpty())
        assertEquals(1, r.invalid.size)
        assertTrue(r.invalid.containsKey(1))
    }

    @Test fun `split on first occurrence only`() {
        val r = BulkParser.parse("a=b=c")
        assertEquals("a", r.valid[0].front)
        assertEquals("b=c", r.valid[0].back)
    }

    @Test fun `invalid lines reported with numbers, valid still parsed`() {
        val r = BulkParser.parse("apple,سیب\nno-delimiter here\nbanana = موز\n,empty-front\n\ncherry - گیلاس")
        assertEquals(3, r.valid.size)
        assertEquals("apple", r.valid[0].front)
        assertEquals("banana", r.valid[1].front)
        assertEquals("cherry", r.valid[2].front)
        assertEquals(setOf(2, 4), r.invalid.keys)
    }

    @Test fun `blank lines skipped silently`() {
        val r = BulkParser.parse("\n  \napple,سیب\n")
        assertEquals(1, r.valid.size)
        assertTrue(r.invalid.isEmpty())
    }
}
