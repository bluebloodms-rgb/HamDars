package com.hamdars.app.vocab

import org.junit.Assert.assertEquals
import org.junit.Test

/** SPEC A bulk-paste: delimiter auto-detect + invalid line numbers. */
class VocabPasteParserTest {

    @Test fun `tab separated`() {
        val r = VocabPasteParser.parse("apple\tسیب")
        assertEquals(listOf(VocabPasteParser.ParsedLine("apple", "سیب")), r.valid)
        assertEquals(emptyList<Int>(), r.invalidLines)
    }

    @Test fun `equals separated`() {
        val r = VocabPasteParser.parse("apple = سیب")
        assertEquals("apple", r.valid.single().front)
        assertEquals("سیب", r.valid.single().back)
    }

    @Test fun `spaced dash separated, hyphenated words survive`() {
        val r = VocabPasteParser.parse("well-known - مشهور\nmother-in-law - مادرشوهر")
        assertEquals(2, r.valid.size)
        assertEquals("well-known", r.valid[0].front)
        assertEquals("مادرشوهر", r.valid[1].back)
    }

    @Test fun `comma splits on first comma`() {
        val r = VocabPasteParser.parse("hi, سلام، درود")
        assertEquals("hi", r.valid.single().front)
        assertEquals("سلام، درود", r.valid.single().back)
    }

    @Test fun `mixed delimiters per line`() {
        val r = VocabPasteParser.parse("a\t۱\nb = ۲\nc - ۳\nd, ۴")
        assertEquals(4, r.valid.size)
    }

    @Test fun `invalid lines reported by number, blanks skipped silently`() {
        val r = VocabPasteParser.parse("ok\tباشه\n\nno-delimiter-here\n = empty-front\nempty-back = \nlast\tآخری")
        assertEquals(2, r.valid.size)
        assertEquals(listOf(3, 4, 5), r.invalidLines)
    }

    @Test fun `whitespace trimmed`() {
        val r = VocabPasteParser.parse("  apple  \t  سیب  ")
        assertEquals("apple", r.valid.single().front)
        assertEquals("سیب", r.valid.single().back)
    }
}
