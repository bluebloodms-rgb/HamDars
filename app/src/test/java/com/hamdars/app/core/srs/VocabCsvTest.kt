package com.hamdars.app.core.srs

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * V4.3 CSV codec. The round-trip is the contract: whatever the encoder writes,
 * the decoder must read back as the same words, and a Persian file must open in
 * Excel, so the BOM is part of the format and is asserted.
 */
class VocabCsvTest {

    private val rows = listOf(
        VocabCsv.Row("apple", "سیب"),
        VocabCsv.Row("book", "کتاب", "I read a book, not a novel"),
        VocabCsv.Row("simple", "ساده"),
    )

    @Test fun `round trip preserves every field`() {
        val parsed = VocabCsv.decode(VocabCsv.encode(rows))
        assertEquals(rows.size, parsed.rows.size)
        assertEquals(rows, parsed.rows)
        assertTrue("no invalid lines", parsed.invalidLines.isEmpty())
    }

    @Test fun `bytes start with a UTF-8 BOM so Excel reads Persian`() {
        val bytes = VocabCsv.encodeBytes(rows)
        assertEquals(0xEF.toByte(), bytes[0])
        assertEquals(0xBB.toByte(), bytes[1])
        assertEquals(0xBF.toByte(), bytes[2])
        // decoding must transparently drop it
        assertEquals(rows, VocabCsv.decodeBytes(bytes).rows)
    }

    @Test fun `commas quotes and newlines inside a field survive`() {
        val tricky = listOf(
            VocabCsv.Row("a,b", "x,y"),
            VocabCsv.Row("he said \"hi\"", "با \"کوتیشن\""),
            VocabCsv.Row("line1\nline2", "چند\nخطی"),
            VocabCsv.Row("carriage\r\nreturn", "سیستم ویندوز"),
        )
        val parsed = VocabCsv.decodeBytes(VocabCsv.encodeBytes(tricky))
        assertEquals(tricky, parsed.rows)
        assertTrue(parsed.invalidLines.isEmpty())
    }

    @Test fun `header is skipped and CRLF is used`() {
        val body = VocabCsv.encode(rows)
        assertTrue("header first", body.startsWith(VocabCsv.HEADER.joinToString(",")))
        assertTrue("CRLF line endings", body.contains("\r\n"))
        assertEquals(rows, VocabCsv.decode(body).rows)
    }

    @Test fun `a file without a header still imports as data`() {
        val body = "apple,سیب\r\nbook,کتاب\r\n"
        val parsed = VocabCsv.decode(body)
        assertEquals(2, parsed.rows.size)
        assertEquals("apple", parsed.rows[0].front)
    }

    @Test fun `empty back is reported by line number and not imported`() {
        val body = VocabCsv.HEADER.joinToString(",") + "\r\n" +
            "apple,سیب\r\n" + // line 2 ok
            "orphan,\r\n" + // line 3: no back
            "book,کتاب\r\n" // line 4 ok
        val parsed = VocabCsv.decode(body)
        assertEquals(listOf("apple", "book"), parsed.rows.map { it.front })
        assertEquals(setOf(3), parsed.invalidLines.keys)
    }

    @Test fun `header row shifts reported line numbers correctly`() {
        val body = VocabCsv.HEADER.joinToString(",") + "\r\n" +
            "ok,خوب\r\n" + // line 2
            "bad,\r\n" // line 3: no back
        val parsed = VocabCsv.decode(body)
        assertEquals(setOf(3), parsed.invalidLines.keys)
    }

    @Test fun `more than three columns is rejected, not silently truncated`() {
        val body = "a,ب,م,اضافه\r\nx,ی,ز\r\n"
        val parsed = VocabCsv.decode(body)
        assertEquals(listOf("x"), parsed.rows.map { it.front })
        assertEquals(setOf(1), parsed.invalidLines.keys)
    }

    @Test fun `a multi-line quoted field does not corrupt later line numbers`() {
        // the example contains a CRLF, so the physical line count runs ahead
        val body = "a,الف,\"first\r\nsecond\"\r\nbad,\r\n"
        val parsed = VocabCsv.decode(body)
        assertEquals(1, parsed.rows.size)
        assertEquals("first\r\nsecond", parsed.rows[0].example)
        assertEquals("the bad row is physical line 3", setOf(3), parsed.invalidLines.keys)
    }

    @Test fun `empty body decodes to nothing without throwing`() {
        assertTrue(VocabCsv.decode("").rows.isEmpty())
        assertTrue(VocabCsv.decodeBytes(byteArrayOf()).rows.isEmpty())
    }

    @Test fun `trailing newline does not create a phantom row`() {
        val parsed = VocabCsv.decode("apple,سیب\r\nbook,کتاب\r\n")
        assertEquals(2, parsed.rows.size)
    }
}
