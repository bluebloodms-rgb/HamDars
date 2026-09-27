package com.hamdars.app.core.time

/**
 * Standard jalaali-js algorithm (Jalali <-> Gregorian conversion).
 * Day of week conventions in this app: 0 = Saturday .. 6 = Friday (Iranian week).
 */
object JalaliDate {

    data class Jalali(val jy: Int, val jm: Int, val jd: Int) {
        /** Persian month names, 1..12. */
        val monthName: String
            get() = MONTHS[jm - 1]
    }

    /**
     * The year range this algorithm is valid for (jalaali-js's own documented
     * range, and the span its `BREAKS` table was fitted over). Outside it the
     * arithmetic still returns a number, but a wrong one — so it is refused
     * rather than trusted.
     */
    const val MIN_JY = 1178
    const val MAX_JY = 1633

    /** The one error every entry point raises. Carries the field for the message. */
    class InvalidJalaliDate(
        val field: String,
        val value: Int,
        val detail: String,
    ) : IllegalArgumentException("JalaliDate.$field = $value is not a real date ($detail)")

    // ---- validation --------------------------------------------------------
    //
    // CHANGED 2026-09-27. These used to NORMALISE: `fromGregorian(2026, 13, 45)`
    // returned a plausible «۲۵ بهمن ۱۴۰۵» and `toGregorian(1404, 6, 31)` returned
    // 1 Mehr. That is the worst possible failure for a date: a confidently wrong
    // value that looks correct, and which a user reads back as their own input.
    // It was caught in `AiActionConfirmPresenter.jalaliFa`, which was relying on a
    // pre-check to stop garbage reaching the converter — an inherited safety the
    // presenter did not have itself. Out-of-range input is now refused at the
    // boundary, so every call site is protected by the same rule.

    /** Throws [InvalidJalaliDate] unless `jy`/`jm`/`jd` name a real Jalali date. */
    fun requireValidJalali(jy: Int, jm: Int, jd: Int) {
        if (jy !in MIN_JY..MAX_JY) {
            throw InvalidJalaliDate("jy", jy, "year must be $MIN_JY..$MAX_JY")
        }
        if (jm !in 1..12) {
            throw InvalidJalaliDate("jm", jm, "month must be 1..12")
        }
        if (jd < 1 || jd > daysInMonth(jy, jm)) {
            throw InvalidJalaliDate("jd", jd, "month $jm of $jy has ${daysInMonth(jy, jm)} days")
        }
    }

    /** Throws [InvalidJalaliDate] unless `gy`/`gm`/`gd` name a real Gregorian date. */
    fun requireValidGregorian(gy: Int, gm: Int, gd: Int) {
        if (gm !in 1..12) {
            throw InvalidJalaliDate("gm", gm, "Gregorian month must be 1..12")
        }
        // java.time is the authority on Gregorian month lengths, leap years
        // included; asking it avoids a second, subtly wrong table here.
        val length = runCatching {
            java.time.YearMonth.of(gy, gm).lengthOfMonth()
        }.getOrElse {
            throw InvalidJalaliDate("gy", gy, "Gregorian year out of range")
        }
        if (gd < 1 || gd > length) {
            throw InvalidJalaliDate("gd", gd, "Gregorian month $gm of $gy has $length days")
        }
    }

    /**
     * Days in a Jalali month (Esfand 29/30 by leap rule). Throws for a month
     * outside 1..12 rather than answering for month 0 or 99.
     */
    fun daysInMonth(jy: Int, jm: Int): Int {
        if (jm !in 1..12) {
            throw InvalidJalaliDate("jm", jm, "month must be 1..12")
        }
        if (jy !in MIN_JY..MAX_JY) {
            throw InvalidJalaliDate("jy", jy, "year must be $MIN_JY..$MAX_JY")
        }
        return when {
            jm <= 6 -> 31
            jm <= 11 -> 30
            else -> if (isLeapJalaliYear(jy)) 30 else 29
        }
    }

    val MONTHS = listOf(
        "فروردین", "اردیبهشت", "خرداد", "تیر", "مرداد", "شهریور",
        "مهر", "آبان", "آذر", "دی", "بهمن", "اسفند",
    )

    private val BREAKS = intArrayOf(
        -61, 9, 38, 199, 426, 686, 756, 818, 1111, 1181, 1210,
        1635, 2060, 2097, 2192, 2262, 2324, 2394, 2456, 3178,
    )

    /** Gregorian LocalDate -> Jalali. */
    fun fromGregorian(gy: Int, gm: Int, gd: Int): Jalali {
        requireValidGregorian(gy, gm, gd)
        val jdn = g2d(gy, gm, gd)
        val j = d2j(jdn)
        return Jalali(j.jy, j.jm, j.jd)
    }

    fun fromGregorian(date: java.time.LocalDate): Jalali =
        fromGregorian(date.year, date.monthValue, date.dayOfMonth)

    /** Jalali -> Gregorian LocalDate. Throws [InvalidJalaliDate] if not a real date. */
    fun toGregorian(jy: Int, jm: Int, jd: Int): java.time.LocalDate {
        requireValidJalali(jy, jm, jd)
        val jdn = j2d(jy, jm, jd)
        val g = d2g(jdn)
        return java.time.LocalDate.of(g[0], g[1], g[2])
    }

    /** Iranian day-of-week index: 0=Saturday .. 6=Friday. */
    fun iranDayOfWeek(date: java.time.LocalDate): Int =
        (date.dayOfWeek.value + 1) % 7 // java: Mon=1..Sun=7; Sat(6)->0, Fri(5)->6

    /** Persian weekday names indexed by iranDayOfWeek. */
    val WEEKDAYS = listOf("شنبه", "یک‌شنبه", "دو‌شنبه", "سه‌شنبه", "چهار‌شنبه", "پنج‌شنبه", "جمعه")

    // ---- internal algorithm (jalaali-js port) ----

    private fun div(a: Int, b: Int) = a / b

    private fun jalCal(jyIn: Int): Triple<Int, Int, Int> {
        var jy = jyIn
        val bl = BREAKS.size
        val gy = jy + 621
        var leapJ = -14
        var jp = BREAKS[0]
        var jump = 0
        for (i in 1 until bl) {
            val jm = BREAKS[i]
            jump = jm - jp
            if (jy < jm) break
            leapJ += div(jump, 33) * 8 + div(jump % 33, 4)
            jp = jm
        }
        var n = jy - jp
        leapJ += div(n, 33) * 8 + div(n % 33 + 3, 4)
        if (jump % 33 == 4 && jump - n == 4) leapJ += 1
        val leapG = div(gy, 4) - div(div(gy, 100) + 1, 4) * 3 - 150
        val march = 20 + leapJ - leapG
        if (jump - n < 6) n = n - jump + div(jump + 4, 33) * 33
        var leap = (((n + 1) % 33) - 1).mod(4)
        if (leap == -1) leap = 4
        return Triple(leap, gy, march)
    }

    private fun g2d(gy: Int, gm: Int, gd: Int): Int {
        var d = div((gy + div(gm - 8, 6) + 100100) * 1461, 4) +
            div(153 * ((gm + 9) % 12) + 2, 5) + gd - 34840408
        d = d - div(div(gy + 100100 + div(gm - 8, 6), 100) * 3, 4) + 752
        return d
    }

    private fun d2g(jdn: Int): IntArray {
        var j = 4 * jdn + 139361631
        j = j + div(div(4 * jdn + 183187720, 146097) * 3, 4) * 4 - 3908
        val i = div(j % 1461, 4) * 5 + 308
        val gd = div(i % 153, 5) + 1
        val gm = (div(i, 153) % 12) + 1
        val gy = div(j, 1461) - 100100 + div(8 - gm, 6)
        return intArrayOf(gy, gm, gd)
    }

    private fun d2j(jdn: Int): Jalali {
        val gy = d2g(jdn)[0]
        var jy = gy - 621
        val r = jalCal(jy)
        val jdn1f = g2d(gy, 3, r.third)
        var k = jdn - jdn1f
        if (k >= 0) {
            if (k <= 185) return Jalali(jy, 1 + div(k, 31), (k % 31) + 1)
            k -= 186
        } else {
            jy -= 1
            k += 179
            if (r.first == 1) k += 1
        }
        return Jalali(jy, 7 + div(k, 30), (k % 30) + 1)
    }

    private fun j2d(jy: Int, jm: Int, jd: Int): Int {
        val (leap, gy, march) = jalCal(jy)
        return g2d(gy, 3, march) + (jm - 1) * 31 - div(jm, 7) * (jm - 7) + jd - 1
    }

    fun isLeapJalaliYear(jy: Int): Boolean = jalCal(jy).first == 0
}
