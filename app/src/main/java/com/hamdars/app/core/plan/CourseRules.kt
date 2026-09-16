package com.hamdars.app.core.plan

/**
 * University course rules (Iranian week: 0=Saturday .. 6=Friday).
 *
 * At the owner's university a 3-credit course meets twice a week: the second
 * class is exactly two days after the first, at the same clock time. So the
 * user only enters the first day's class and the app creates its pair mate.
 *
 * Examples: Sat(0)->Mon(2), Sun(1)->Tue(3), Mon(2)->Wed(4), Tue(3)->Thu(5),
 * Wed(4)->Fri(6), Thu(5)->Sat(0, wrap), Fri(6)->Sun(1, wrap).
 */
object CourseRules {

    /** Credits value that triggers paired sessions. */
    const val PAIRED_CREDITS = 3

    /** True when a course with [credits] gets an auto-paired second class. */
    fun isPairedCourse(credits: Int?): Boolean = credits == PAIRED_CREDITS

    /** Pair day for a session day: +2 days with mod-7 wrap (Iranian week). */
    fun pairDay(dayOfWeek: Int): Int = (dayOfWeek + 2) % 7

    /**
     * Study-time weight from credits: 3-credit courses need more study time.
     * 1->1.0, 2->1.25, 3->1.5, 4+->1.75. Unknown/0 -> 1.0.
     */
    fun studyWeight(credits: Int): Double = when (credits.coerceAtLeast(0)) {
        0, 1 -> 1.0
        2 -> 1.25
        3 -> 1.5
        else -> 1.75
    }
}
