package com.hamdars.app.core.srs

/**
 * Deck CSV codec (V4). Pure Kotlin — no Android, no DB, no clock — so the
 * round-trip is unit-testable and the same code serves export and import.
 *
 * Format: RFC 4180 with CRLF line endings, a header row, and a UTF-8 **BOM** so
 * Excel on Windows opens Persian text as UTF-8 instead of mojibake.
 *
 * A deck CSV is a WORD LIST, not a state dump: front / back / example only.
 * Importing creates fresh cards with reset SRS state (like Anki's text export),
 * so it can be merged into a deck or another app without pretending to restore
 * scheduling. Full state lives in the JSON backup.
 *
 * Fields are quoted only when they must be, and embedded quotes are doubled, so
 * a comma or a newline inside an example sentence survives the round trip. Data
 * is never rewritten to be "safe" (no formula-prefix mangling): this is the
 * user's own vocabulary, and a word list has to round-trip byte-exactly.
 */
object VocabCsv {

    /** UTF-8 BOM, prepended so Excel detects the encoding. */
    const val BOM = "﻿"

    /** Persian header, matching the field labels used in the add sheet. */
    val HEADER = listOf("روی کارت", "پشت کارت", "مثال")

    private const val CRLF = "\r\n"
    private const val QUOTE = '"'
    private val QUOTE_CHARS = setOf(',', '"', '\n', '\r')

    data class Row(val front: String, val back: String, val example: String? = null)

    /** Invalid rows are reported by their 1-based line number, Persian reason. */
    data class Parsed(val rows: List<Row>, val invalidLines: Map<Int, String>)

    private const val NO_BACK = "پشت کارت خالی است"
    private const val TOO_FIELDS = "بیش از سه ستون دارد"

    // ------------------------------------------------------------------ encode --

    fun encode(rows: List<Row>): String = buildString {
        append(HEADER.joinToString(","))
        append(CRLF)
        rows.forEach { row ->
            append(encodeField(row.front)).append(',')
            append(encodeField(row.back)).append(',')
            append(encodeField(row.example.orEmpty()))
            append(CRLF)
        }
    }

    /** BOM + body, UTF-8 bytes — what actually gets written to the file. */
    fun encodeBytes(rows: List<Row>): ByteArray = (BOM + encode(rows)).toByteArray(Charsets.UTF_8)

    private fun encodeField(value: String): String {
        val needsQuotes = value.any { it in QUOTE_CHARS }
        if (!needsQuotes) return value
        return buildString {
            append(QUOTE)
            // RFC 4180: an embedded quote is doubled, not backslash-escaped.
            value.forEach { if (it == QUOTE) append(QUOTE).append(QUOTE) else append(it) }
            append(QUOTE)
        }
    }

    // ------------------------------------------------------------------ decode --

    fun decodeBytes(bytes: ByteArray): Parsed {
        var text = String(bytes, Charsets.UTF_8)
        if (text.startsWith(BOM)) text = text.removePrefix(BOM)
        return decode(text)
    }

    fun decode(text: String): Parsed {
        val rows = mutableListOf<Row>()
        val invalid = mutableMapOf<Int, String>()

        // Physical line numbers, so an error points at what the user sees.
        var lineNo = 0
        splitRecords(text).forEachIndexed { index, record ->
            // Count the physical lines this record spans (a quoted field may hold CRLF).
            lineNo += 1 + record.count { it == '\n' }
            val fields = parseFields(record)
            if (fields.isEmpty() || (fields.size == 1 && fields[0].isBlank())) return@forEachIndexed
            if (index == 0 && fields.map { it.trim() } == HEADER) return@forEachIndexed

            val startLine = lineNo - record.count { it == '\n' }
            if (fields.size > HEADER.size) {
                invalid[startLine] = TOO_FIELDS
                return@forEachIndexed
            }
            val front = fields.getOrElse(0) { "" }.trim()
            val back = fields.getOrElse(1) { "" }.trim()
            val example = fields.getOrElse(2) { "" }.trim().takeIf { it.isNotBlank() }
            if (front.isEmpty() || back.isEmpty()) {
                invalid[startLine] = NO_BACK
            } else {
                rows.add(Row(front, back, example))
            }
        }
        return Parsed(rows, invalid)
    }

    /**
     * Split into records on CRLF/LF, but NOT inside a quoted field — an example
     * sentence may legitimately contain a line break. A trailing newline does not
     * produce an empty final record.
     */
    private fun splitRecords(text: String): List<String> {
        val out = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < text.length) {
            val c = text[i]
            when {
                c == QUOTE -> {
                    inQuotes = !inQuotes
                    cur.append(c)
                }
                !inQuotes && c == '\r' && i + 1 < text.length && text[i + 1] == '\n' -> {
                    out.add(cur.toString()); cur.clear(); i++
                }
                !inQuotes && c == '\n' -> {
                    out.add(cur.toString()); cur.clear()
                }
                else -> cur.append(c)
            }
            i++
        }
        if (cur.isNotEmpty()) out.add(cur.toString())
        return out
    }

    /** RFC 4180 field split with doubled-quote unescaping. */
    private fun parseFields(record: String): List<String> {
        val fields = mutableListOf<String>()
        val cur = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < record.length) {
            val c = record[i]
            when {
                c == QUOTE && inQuotes && i + 1 < record.length && record[i + 1] == QUOTE -> {
                    cur.append(QUOTE); i++
                }
                c == QUOTE -> inQuotes = !inQuotes
                c == ',' && !inQuotes -> {
                    fields.add(cur.toString()); cur.clear()
                }
                else -> cur.append(c)
            }
            i++
        }
        fields.add(cur.toString())
        return fields
    }
}
