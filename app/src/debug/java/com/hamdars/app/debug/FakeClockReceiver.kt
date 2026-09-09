package com.hamdars.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hamdars.app.core.time.DefaultAppClock

/**
 * DEBUG-BUILDS-ONLY receiver (merged from src/debug manifest) for overriding
 * the app's clock — required for on-device testing of time-dependent logic.
 *
 * Usage:
 *   adb shell am broadcast -a com.hamdars.app.SET_FAKE_NOW --es iso "2025-09-21T08:00"
 *   adb shell am broadcast -a com.hamdars.app.CLEAR_FAKE_NOW
 */
class FakeClockReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = context.getSharedPreferences(DefaultAppClock.PREFS, Context.MODE_PRIVATE)
        when (intent.action) {
            "com.hamdars.app.SET_FAKE_NOW" -> {
                val iso = intent.getStringExtra("iso") ?: return
                prefs.edit().putString(DefaultAppClock.KEY_FAKE_NOW, iso).apply()
            }
            "com.hamdars.app.CLEAR_FAKE_NOW" ->
                prefs.edit().remove(DefaultAppClock.KEY_FAKE_NOW).apply()
        }
    }
}
