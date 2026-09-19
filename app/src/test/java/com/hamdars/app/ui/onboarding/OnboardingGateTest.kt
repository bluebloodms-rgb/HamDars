package com.hamdars.app.ui.onboarding

import com.hamdars.app.data.onboarding.CoachScreens
import com.hamdars.app.data.onboarding.CoachTours
import com.hamdars.app.data.onboarding.WhatsNew
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Phase E (§16): gate + tour content rules, JVM-testable without Compose. */
class OnboardingGateTest {

    @Test fun `every tour has 2-4 tips`() {
        CoachScreens.all.forEach { key ->
            val n = CoachTours.forScreen(key).size
            assertTrue("tour $key has $n tips", n in 2..4)
        }
        assertTrue(tourIsComplete())
    }

    @Test fun `unknown screen resolves empty`() {
        assertEquals(0, CoachTours.forScreen("nope").size)
        assertEquals("", coachKeyForTab("chelleh/3"))
    }

    @Test fun `tab routes map to tours`() {
        assertEquals(CoachScreens.TODAY, coachKeyForTab("today"))
        assertEquals(CoachScreens.TIMETABLE, coachKeyForTab("timetable"))
        assertEquals(CoachScreens.TASKS, coachKeyForTab("tasks"))
        assertEquals(CoachScreens.CALENDAR, coachKeyForTab("calendar"))
        assertEquals(CoachScreens.MORE, coachKeyForTab("more"))
        // Habits is not a tab but still gets its own first-visit tour.
        assertEquals(CoachScreens.HABITS, coachKeyForTab("habits"))
    }

    @Test fun `every coach screen is reachable from some route`() {
        val reachable = CoachScreens.all.map { key ->
            // ai_quickadd has no tab of its own: it fires conditionally on the
            // tasks route after the first AI enablement (§7 coach mark).
            if (key == CoachScreens.AI_QUICKADD) "tasks"
            else listOf("today", "timetable", "tasks", "calendar", "more", "habits")
                .firstOrNull { coachKeyForTab(it) == key }
        }
        assertTrue("unreachable tours: $reachable", reachable.none { it == null })
    }

    @Test fun `carousel has exactly 5 slides with non-blank copy`() {
        assertEquals(5, OnboardingSlides.all.size)
        OnboardingSlides.all.forEach {
            assertTrue(it.title.isNotBlank())
            assertTrue(it.body.isNotBlank())
        }
    }

    @Test fun `changelog is short and versioned`() {
        assertTrue(WhatsNew.CURRENT >= 1)
        assertTrue(WhatsNew.notes.size in 1..5)
    }
}
