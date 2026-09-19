package com.hamdars.app.ui.onboarding

import com.hamdars.app.data.onboarding.CoachScreens
import com.hamdars.app.data.onboarding.OnboardingStore
import com.hamdars.app.data.onboarding.WhatsNew

/**
 * One-shot gate for a screen's coach tour (§16.2) + the first-launch gate
 * (§16.1 vs §16.3). Kept as pure, unit-testable logic (no Compose here so
 * the JVM test source set can cover it).
 */

/** First-launch gate: carousel for empty installs, changelog for upgrades. */
enum class LaunchGate { NONE, CAROUSEL, WHATS_NEW }

object LaunchGateDecider {
    fun decide(store: OnboardingStore, dbHasData: Boolean): LaunchGate {
        // Existing installs (DB present) skip the carousel → changelog once.
        if (dbHasData) {
            return if (store.changelogSeenVersion() < WhatsNew.CURRENT) LaunchGate.WHATS_NEW
            else LaunchGate.NONE
        }
        // Fresh installs (incl. post-wipe): carousel once.
        return if (!store.carouselSeen()) LaunchGate.CAROUSEL else LaunchGate.NONE
    }
}

/**
 * Coach screen key for a navigation route. Covers the bottom tabs plus
 * the Habits screen (reached from More → «عادت‌ها», not a tab) so its tour can
 * fire on first visit too (§16.2).
 */
fun coachKeyForTab(route: String?): String = when (route) {
    "today" -> CoachScreens.TODAY
    "timetable" -> CoachScreens.TIMETABLE
    "tasks" -> CoachScreens.TASKS
    "calendar" -> CoachScreens.CALENDAR
    "more" -> CoachScreens.MORE
    "habits" -> CoachScreens.HABITS
    else -> ""
}

/** Marker for static checks: every tour key must resolve to non-empty tips. */
fun tourIsComplete(): Boolean =
    CoachScreens.all.all {
        com.hamdars.app.data.onboarding.CoachTours.forScreen(it).size >= 2
    }
