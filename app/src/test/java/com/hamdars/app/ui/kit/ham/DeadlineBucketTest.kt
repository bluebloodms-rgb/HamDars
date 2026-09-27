package com.hamdars.app.ui.kit.ham

import com.hamdars.app.ui.theme.HamPalettes
import com.hamdars.app.ui.theme.HamUrgency
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

/**
 * The deadline chip promises that urgency is never signalled by colour alone —
 * the ramp alone is not the contract, the pairing of bucket → (glyph, Persian
 * word) is. These tests pin the parts that are pure logic; the glyphs are
 * pinned by construction in `HamDeadlineChip`'s `when`.
 */
class DeadlineBucketTest {
    @Test
    fun `wire values round-trip`() {
        DeadlineBucket.entries.forEach { bucket ->
            assertEquals(bucket, DeadlineBucket.fromWire(bucket.wire))
        }
    }

    @Test
    fun `unknown and missing buckets fall back to normal, never urgent`() {
        // An unparsed deadline is not evidence of an urgent one: defaulting
        // upward would cry wolf on every legacy row the day the app ships.
        assertEquals(DeadlineBucket.Normal, DeadlineBucket.fromWire(null))
        assertEquals(DeadlineBucket.Normal, DeadlineBucket.fromWire(""))
        assertEquals(DeadlineBucket.Normal, DeadlineBucket.fromWire("overdue"))
        assertEquals(DeadlineBucket.Normal, DeadlineBucket.fromWire("URGENT"))
    }

    @Test
    fun `every bucket carries a distinct Persian word`() {
        val labels = DeadlineBucket.entries.map { it.wire }.toSet()
        val words = DeadlineBucket.entries.map {
            HamPalettes.urgency(dark = false, bucket = it.wire).label
        }
        assertEquals(
            "urgency must stay legible with colour removed entirely",
            labels.size,
            words.toSet().size,
        )
        words.forEach { word ->
            assertNotEquals("", word)
        }
    }

    @Test
    fun `the three buckets use three different containers in each theme`() {
        listOf(true, false).forEach { dark ->
            val containers = DeadlineBucket.entries.map {
                HamPalettes.urgency(dark = dark, bucket = it.wire).container
            }
            assertEquals(
                "theme dark=$dark collapsed two urgency buckets",
                3,
                containers.toSet().size,
            )
        }
    }

    @Test
    fun `the light ramp is the documented one`() {
        // Guards against a well-meaning edit that "harmonises" the ramp back to
        // a single terracotta and loses the amber "soon" tier.
        assertEquals(
            HamUrgency.NormalLight.container,
            HamPalettes.urgency(dark = false, bucket = "normal").container,
        )
        assertEquals(
            HamUrgency.SoonLight.container,
            HamPalettes.urgency(dark = false, bucket = "soon").container,
        )
        assertEquals(
            HamUrgency.UrgentLight.container,
            HamPalettes.urgency(dark = false, bucket = "urgent").container,
        )
    }
}

/**
 * The cross-screen guarantee: one countdown, one bucket, whatever tab you are
 * on. Tasks and Today were rendering the same `Countdown.Info` differently —
 * due-today was amber on Today and terracotta on Tasks — so the derivation
 * lives in exactly one function and is pinned here.
 */
class CountdownBucketTest {
    @Test
    fun `overdue is urgent whatever the text says`() {
        assertEquals(DeadlineBucket.Urgent, countdownBucket(overdue = true, text = "دیروز"))
        assertEquals(DeadlineBucket.Urgent, countdownBucket(overdue = true, text = "امروز!"))
    }

    @Test
    fun `due today is soon`() {
        assertEquals(DeadlineBucket.Soon, countdownBucket(overdue = false, text = "امروز!"))
    }

    @Test
    fun `everything further out is normal`() {
        listOf("۳ روز مانده", "۱۰ روز مانده", "۱۸ شهریور", "").forEach { text ->
            assertEquals(
                "unexpected bucket for '$text'",
                DeadlineBucket.Normal,
                countdownBucket(overdue = false, text = text),
            )
        }
    }

    @Test
    fun `overdue outranks the due-today text`() {
        // Guards the ordering: a row can be both overdue and carry the "امروز!"
        // string, and the worse state must win.
        assertEquals(DeadlineBucket.Urgent, countdownBucket(overdue = true, text = "امروز!"))
    }
}
