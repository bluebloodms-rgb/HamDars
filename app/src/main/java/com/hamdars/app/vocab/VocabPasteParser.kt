package com.hamdars.app.vocab

/**
 * Bulk-paste parser (SPEC A): one card per line, delimiter auto-detected
 * PER LINE with fixed priority: TAB, " = ", " - " (spaced dash only, so
 * hyphenated words survive), then first comma. Blank lines are skipped
 * silently; lines with no delimiter or an empty side are reported by
 * 1-based line number. Pure — never touches the DB.
 */
object VocabPasteParser {

    data class ParsedLine(val front: String, val back: String)

    data class ParseResult(
        val valid: List<ParsedLine>,
        /** 1-based numbers of the skipped/invalid source lines. */
        val invalidLines: List<Int>,
    )

    fun parse(text: String): ParseResult {
        val valid = mutableListOf<ParsedLine>()
        val invalid = mutableListOf<Int>()
        text.lines().forEachIndexed { index, raw ->
            val line = raw.trim()
            if (line.isEmpty()) return@forEachIndexed
            val pair = splitLine(line)
            if (pair == null) invalid.add(index + 1)
            else valid.add(pair)
        }
        return ParseResult(valid, invalid)
    }

    private fun splitLine(line: String): ParsedLine? {
        val tab = line.indexOf('\t')
        if (tab >= 0) return parts(line.substring(0, tab), line.substring(tab + 1))
        val eq = line.indexOf(" = ")
        if (eq >= 0) return parts(line.substring(0, eq), line.substring(eq + 3))
        val dash = line.indexOf(" - ")
        if (dash >= 0) return parts(line.substring(0, dash), line.substring(dash + 3))
        val comma = line.indexOf(',')
        if (comma >= 0) return parts(line.substring(0, comma), line.substring(comma + 1))
        return null
    }

    private fun parts(front: String, back: String): ParsedLine? {
        val f = front.trim()
        val b = back.trim()
        if (f.isEmpty() || b.isEmpty()) return null
        return ParsedLine(f, b)
    }
}
