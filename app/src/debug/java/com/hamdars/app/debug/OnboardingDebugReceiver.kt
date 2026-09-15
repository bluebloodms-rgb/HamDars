package com.hamdars.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.hamdars.app.data.onboarding.OnboardingStore

/**
 * DEBUG-BUILDS-ONLY receiver that re-arms the one-shot onboarding gates (§16)
 * so they can be verified repeatedly on-device without wiping user data
 * (a `pm clear` would also delete the DB, which breaks the §16.3 upgrade path).
 *
 *   adb shell am broadcast -n com.hamdars.app/.debug.OnboardingDebugReceiver \
 *     -a com.hamdars.app.RESET_CHANGELOG      # «تازه‌ها» sheet will show again
 *   adb shell am broadcast -n com.hamdars.app/.debug.OnboardingDebugReceiver \
 *     -a com.hamdars.app.RESET_CAROUSEL       # welcome carousel (empty DB only)
 *   adb shell am broadcast -n com.hamdars.app/.debug.OnboardingDebugReceiver \
 *     -a com.hamdars.app.RESET_COACH          # every screen tour
 *   adb shell am broadcast -n com.hamdars.app/.debug.OnboardingDebugReceiver \
 *     -a com.hamdars.app.RESET_ONBOARDING     # all of the above
 *
 * Force-stop and relaunch the app afterwards. Release builds never include this.
 */
class OnboardingDebugReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        // Same prefs file the app uses; the receiver runs in the app process, so
        // the in-memory SharedPreferences cache stays consistent.
        val store = OnboardingStore(context)
        when (intent.action) {
            ACTION_RESET_ALL -> store.resetAll()
            ACTION_RESET_CHANGELOG -> store.resetChangelog()
            ACTION_RESET_CAROUSEL -> store.resetCarousel()
            ACTION_RESET_COACH -> store.resetCoach()
            else -> return
        }
        Log.i("HamdarsOnboarding", "reset via debug broadcast: ${intent.action}")
    }

    private companion object {
        const val ACTION_RESET_ALL = "com.hamdars.app.RESET_ONBOARDING"
        const val ACTION_RESET_CHANGELOG = "com.hamdars.app.RESET_CHANGELOG"
        const val ACTION_RESET_CAROUSEL = "com.hamdars.app.RESET_CAROUSEL"
        const val ACTION_RESET_COACH = "com.hamdars.app.RESET_COACH"
    }
}
