package com.hamdars.app.ai.parse

/**
 * Minimal lenient JSON reader (pure Kotlin, no dependencies). Enough for the
 * small flat objects AI models are asked to return. Never throws on malformed
 * input: callers get null / empty results so the app can fall back gracefully.
 */
object JsonLite {

    /** Finds the first balanced {...} block in [text], skipping strings. */
    fun firstObject(text: String): String? {
        val start = text.indexOf('{')
        if (start < 0) return null
        var depth = 0
        var inString = false
        var escaped = false
        for (i in start until text.length) {
            val c = text[i]
            when {
                escaped -> escaped = false
                c == '\\' && inString -> escaped = true
                c == '"' -> inString = !inString
                inString -> Unit
                c == '{' -> depth++
                c == '}' -> {
                    depth--
                    if (depth == 0) return text.substring(start, i + 1)
                }
            }
        }
        return null // unbalanced
    }

    /** Parses a flat JSON object into a map of top-level key → raw value. */
    fun flatObject(obj: String): Map<String, String> {
        val out = mutableMapOf<String, String>()
        var i = 0
        val n = obj.length
        while (i < n) {
            if (obj[i] != '"') { i++; continue }
            val keyStart = ++i
            while (i < n && (obj[i] != '"' || obj[i - 1] == '\\')) i++
            if (i >= n) break
            val key = unescape(obj.substring(keyStart, i))
            i++ // closing quote
            while (i < n && obj[i] in " :\n\r\t") i++
            if (i >= n) break
            val value: String = when {
                obj[i] == '"' -> {
                    val vStart = ++i
                    while (i < n && (obj[i] != '"' || obj[i - 1] == '\\')) i++
                    if (i >= n) break
                    val v = unescape(obj.substring(vStart, i))
                    i++ // closing quote
                    v
                }
                obj.startsWith("null", i) -> { i += 4; "" }
                else -> {
                    val vStart = i
                    while (i < n && obj[i] !in ",}\n\r") i++
                    obj.substring(vStart, i).trim()
                }
            }
            if (key.isNotEmpty()) out[key] = value
        }
        return out
    }

    private fun unescape(s: String): String = buildString {
        var i = 0
        while (i < s.length) {
            val c = s[i]
            if (c == '\\' && i + 1 < s.length) {
                when (val nx = s[i + 1]) {
                    'n' -> append('\n')
                    't' -> append('\t')
                    'r' -> append('\r')
                    '"' -> append('"')
                    '\\' -> append('\\')
                    '/' -> append('/')
                    'u' -> if (i + 5 < s.length) {
                        s.substring(i + 2, i + 6).toIntOrNull(16)?.let { append(it.toChar()) }
                        i += 4
                    }
                    else -> append(nx)
                }
                i += 2
            } else {
                append(c); i++
            }
        }
    }
}
