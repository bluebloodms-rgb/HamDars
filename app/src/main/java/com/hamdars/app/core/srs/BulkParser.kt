package com.hamdars.app.core.srs

/**
 * Bulk-paste parser (vocab module): "front<delim>back" lines.
 * Pure Kotlin — never crashes, never touches the DB.
 *
 * Delimiters (per-line auto-detect, first occurrence wins, priority order):
 * TAB, `=`, `,`, `;`, `:`, spaced ` - ` (spaces required so word-internal
 * hyphens never split). Blank lines are skipped, not errors.
 */
object BulkParser {

    data class ParsedLine(val front: String, val back: String)

    data class ParsedBulk(
        val valid: List<ParsedLine>,
        /** 1-based line number → reason (Persian, for the preview table). */
        val invalid: Map<Int, String>,
    )

    private const val NO_DELIMITER = "جداکننده پیدا نشد"
    private const val EMPTY_SIDE = "یک طرف خالی است"

    fun parse(text: String): ParsedBulk {
        val valid = mutableListOf<ParsedLine>()
        val invalid = mutableMapOf<Int, String>()
        text.lines().forEachIndexed { index, raw ->
            val lineNo = index + 1
            if (raw.isBlank()) return@forEachIndexed
            val split = splitLine(raw)
            if (split == null) {
                invalid[lineNo] = NO_DELIMITER
                return@forEachIndexed
            }
            val (front, back) = split
            if (front.isBlank() || back.isBlank()) {
                invalid[lineNo] = EMPTY_SIDE
                return@forEachIndexed
            }
            valid.add(ParsedLine(front.trim(), back.trim()))
        }
        return ParsedBulk(valid, invalid)
    }

    /** Split on the first occurrence of the highest-priority delimiter present. */
    private fun splitLine(line: String): Pair<String, String>? {
        val tab = line.indexOf('\t')
        if (tab >= 0) return line.substring(0, tab) to line.substring(tab + 1)
        for (d in charArrayOf('=', ',', ';', ':')) {
            val i = line.indexOf(d)
            if (i >= 0) return line.substring(0, i) to line.substring(i + 1)
        }
        val spaced = " - "
        val h = line.indexOf(spaced)
        if (h >= 0) return line.substring(0, h) to line.substring(h + spaced.length)
        return null
    }
}
