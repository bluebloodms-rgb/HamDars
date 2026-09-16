package com.hamdars.app.core.format

import javax.inject.Inject
import javax.inject.Singleton

/**
 * Persian/Latin digit conversion + number formatting helpers.
 * The Persian-digits toggle is applied everywhere through [toDisplayDigits].
 */
object PersianDigits {

    private val PERSIAN = charArrayOf('۰', '۱', '۲', '۳', '۴', '۵', '۶', '۷', '۸', '۹')

    /** Convert Latin digits in [text] to Persian digits. */
    fun toPersian(text: String): String = text.map { c ->
        if (c in '0'..'9') PERSIAN[c - '0'] else c
    }.joinToString("")

    /** Convert Persian/Arabic digits in [text] back to Latin (for parsing input). */
    fun toLatin(text: String): String = text.map { c ->
        (if (c in '۰'..'۹') '0' + (c - '۰') else c)
    }.joinToString("")

    /** Format [n] with digits chosen by [usePersian]. */
    fun num(n: Int, usePersian: Boolean = true): String =
        if (usePersian) toPersian(n.toString()) else n.toString()

    /** Format a pre-rendered Latin number string with digits chosen by [usePersian]. */
    fun num(text: String, usePersian: Boolean = true): String =
        if (usePersian) toPersian(text) else toLatin(text)

    /** Format minutes-from-midnight as HH:mm (24h). */
    fun time(minutes: Int, usePersian: Boolean = true): String {
        val m = minutes.coerceIn(0, 24 * 60)
        val s = String.format("%02d:%02d", m / 60, m % 60)
        return if (usePersian) toPersian(s) else s
    }
}

/** Normalizes Persian (۰-۹) and Arabic (٠-٩) digits to Latin so numeric parsing accepts both. */
fun String.toLatinDigits(): String = buildString {
    for (ch in this@toLatinDigits) {
        append(when (ch) {
            in '\u06F0'..'\u06F9' -> ('0' + (ch - '\u06F0'))
            in '\u0660'..'\u0669' -> ('0' + (ch - '\u0660'))
            else -> ch
        })
    }
}
