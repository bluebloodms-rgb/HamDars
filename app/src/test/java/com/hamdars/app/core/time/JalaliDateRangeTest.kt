package com.hamdars.app.core.time

import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The JalaliDate **range contract**, pinned as a golden set.
 *
 * ## Why this exists
 *
 * `JalaliDate` used to NORMALISE out-of-range input. `fromGregorian(2026, 13, 45)`
 * returned a plausible «۲۵ بهمن ۱۴۰۵»; `toGregorian(1404, 6, 31)` returned 1 Mehr.
 * That is the worst possible failure mode for a date — a confidently wrong value
 * that *looks* right and that a user reads back as their own input. It surfaced
 * in `AiActionConfirmPresenter.jalaliFa`, whose only protection was a pre-check
 * written because the author did not trust the converter; the presenter was
 * inheriting a safety it did not have itself.
 *
 * The contract is now: out-of-range input is **refused**, never normalised.
 */
class JalaliDateRangeTest {

    // ---- the four golden cases from the order ------------------------------

    @Test fun `1404-13-01 is rejected - month 13 does not exist`() {
        val e = assertThrows(JalaliDate.InvalidJalaliDate::class.java) {
            JalaliDate.toGregorian(1404, 13, 1)
        }
        assertEquals("jm", e.field)
        assertEquals(13, e.value)
    }

    @Test fun `1404-06-32 is rejected - Shahrivar has 31 days`() {
        val e = assertThrows(JalaliDate.InvalidJalaliDate::class.java) {
            JalaliDate.toGregorian(1404, 6, 32)
        }
        assertEquals("jd", e.field)
        assertEquals(32, e.value)
    }

    @Test fun `1403-12-30 is ACCEPTED - 1403 is a leap year so Esfand has 30 days`() {
        // The other half of the pair: the leap rule must still ACCEPT the extra
        // day. A test that only asserted rejection would pass with a converter
        // that refused every December.
        assertTrue("1403 must be a leap year", JalaliDate.isLeapJalaliYear(1403))
        assertEquals(30, JalaliDate.daysInMonth(1403, 12))
        val g = JalaliDate.toGregorian(1403, 12, 30)
        // And it round-trips, so the acceptance is real and not a clamp.
        val back = JalaliDate.fromGregorian(g)
        assertEquals(1403, back.jy)
        assertEquals(12, back.jm)
        assertEquals(30, back.jd)
    }

    @Test fun `1404-12-30 is rejected - 1404 is not leap so Esfand has 29 days`() {
        // The exact boundary the old contract got wrong: 1403-12-30 and
        // 1404-12-30 are the same day number, one valid and one not. Under
        // normalisation BOTH silently became 1404-01-01's neighbour and the user
        // could not tell which one they had picked.
        assertTrue("1404 must NOT be a leap year", !JalaliDate.isLeapJalaliYear(1404))
        assertEquals(29, JalaliDate.daysInMonth(1404, 12))
        val e = assertThrows(JalaliDate.InvalidJalaliDate::class.java) {
            JalaliDate.toGregorian(1404, 12, 30)
        }
        assertEquals("jd", e.field)
        assertEquals(30, e.value)
    }

    @Test fun `Esfand day 31 is invalid in EVERY year, leap or not`() {
        // The order asked for "1403-12-31 (leap)"; Esfand has at most 30 days in
        // any Jalali year, so day 31 is impossible in 1403 as well. The leap
        // boundary is 30-vs-29 (above), and this pins the rest of the ceiling so
        // nobody "fixes" the leap case by allowing 31.
        for (jy in 1395..1415) {
            assertTrue(
                "Esfand $jy must be at most 30 days",
                JalaliDate.daysInMonth(jy, 12) <= 30,
            )
            assertThrows("Esfand $jy day 31", JalaliDate.InvalidJalaliDate::class.java) {
                JalaliDate.toGregorian(jy, 12, 31)
            }
        }
    }

    // ---- the whole surface, not just the golden four -----------------------

    @Test fun `every impossible day in a real year is rejected`() {
        // Swept rather than sampled: a converter that refused only the cases
        // someone thought of is exactly what we are guarding against.
        var checked = 0
        for (jy in 1400..1410) {
            for (jm in 1..12) {
                val len = JalaliDate.daysInMonth(jy, jm)
                for (jd in 1..len) {
                    val g = JalaliDate.toGregorian(jy, jm, jd)
                    val back = JalaliDate.fromGregorian(g)
                    assertEquals("$jy-$jm-$jd", JalaliDate.Jalali(jy, jm, jd), back)
                    checked++
                }
                for (jd in len + 1..len + 3) {
                    assertThrows("$jy-$jm-$jd must be rejected", JalaliDate.InvalidJalaliDate::class.java) {
                        JalaliDate.toGregorian(jy, jm, jd)
                    }
                    checked++
                }
            }
        }
        assertTrue("swept too few cases to be meaningful: $checked", checked > 500)
    }

    @Test fun `month 0 and month 13 are both rejected`() {
        for (jm in listOf(0, 13, -1, 99)) {
            assertThrows("jm=$jm", JalaliDate.InvalidJalaliDate::class.java) {
                JalaliDate.toGregorian(1404, jm, 1)
            }
            assertThrows("daysInMonth(jm=$jm)", JalaliDate.InvalidJalaliDate::class.java) {
                JalaliDate.daysInMonth(1404, jm)
            }
        }
    }

    @Test fun `day 0 and negative days are rejected`() {
        for (jd in listOf(0, -1, -30)) {
            assertThrows("jd=$jd", JalaliDate.InvalidJalaliDate::class.java) {
                JalaliDate.toGregorian(1404, 1, jd)
            }
        }
    }

    @Test fun `a year outside the algorithm's range is rejected, not approximated`() {
        // Outside the fitted range the arithmetic returns a number, but a wrong
        // one — so it is refused rather than trusted.
        for (jy in listOf(JalaliDate.MIN_JY - 1, JalaliDate.MAX_JY + 1, 1000, 2500)) {
            assertThrows("jy=$jy", JalaliDate.InvalidJalaliDate::class.java) {
                JalaliDate.toGregorian(jy, 1, 1)
            }
            assertThrows("daysInMonth(jy=$jy)", JalaliDate.InvalidJalaliDate::class.java) {
                JalaliDate.daysInMonth(jy, 1)
            }
        }
        // The bounds themselves are still valid.
        JalaliDate.daysInMonth(JalaliDate.MIN_JY, 1)
        JalaliDate.daysInMonth(JalaliDate.MAX_JY, 1)
    }

    // ---- the Gregorian side, which had the same hole ------------------------

    @Test fun `out-of-range Gregorian input is rejected too`() {
        // The bug was reported against fromGregorian, and the same normalisation
        // was there: month 13 and day 45 both "worked".
        for ((gy, gm, gd) in listOf(
            Triple(2026, 13, 45),   // the exact case the bug report used
            Triple(2026, 0, 1),
            Triple(2026, 1, 0),
            Triple(2026, 1, 32),
            Triple(2026, 2, 30),    // February 2026 has 28 days
        )) {
            val e = assertThrows("$gy-$gm-$gd", JalaliDate.InvalidJalaliDate::class.java) {
                JalaliDate.fromGregorian(gy, gm, gd)
            }
            assertTrue("$gy-$gm-$gd -> ${e.field}", e.field in setOf("gm", "gd", "gy"))
        }
    }

    @Test fun `a valid Gregorian leap day is still accepted`() {
        // 2024 is a Gregorian leap year. Rejecting 29 February outright would be
        // the same class of bug in the other direction.
        val g = JalaliDate.fromGregorian(2024, 2, 29)
        assertTrue(g.jy in JalaliDate.MIN_JY..JalaliDate.MAX_JY)
        assertEquals(JalaliDate.Jalali(g.jy, g.jm, g.jd), g)
    }

    @Test fun `a LocalDate always converts, since it is already valid`() {
        // The LocalDate overloads cannot receive bad input, and they are used on
        // almost every screen. Asserted so the added validation cannot have
        // broken the common path.
        for (d in listOf(
            java.time.LocalDate.of(2026, 1, 1),
            java.time.LocalDate.of(2026, 12, 31),
            java.time.LocalDate.of(2024, 2, 29),
            java.time.LocalDate.of(2026, 3, 20),  // Nowruz 1405
        )) {
            val j = JalaliDate.fromGregorian(d)
            assertEquals(d, JalaliDate.toGregorian(j.jy, j.jm, j.jd))
        }
    }

    @Test fun `the error names the field and the reason, in a readable message`() {
        val e = assertThrows(JalaliDate.InvalidJalaliDate::class.java) {
            JalaliDate.toGregorian(1404, 12, 31)
        }
        // A message that says which argument and why is what makes this
        // debuggable at a call site; "Invalid date" would not be.
        assertTrue(e.message!!, e.message!!.contains("jd"))
        assertTrue(e.message!!, e.message!!.contains("31"))
        assertTrue(e.message!!, e.message!!.contains("29"))
    }
}
