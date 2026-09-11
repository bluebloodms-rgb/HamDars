package com.hamdars.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent

/**
 * DEBUG-BUILDS-ONLY receiver for shrinking pomodoro phases to seconds
 * during on-device testing (§12.4). Registered in the src/debug manifest.
 */
class PomodoroDebugReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val prefs = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        when (intent.action) {
            "com.hamdars.app.SET_POMO_DEBUG" -> {
                prefs.edit()
                    .putInt("work_sec", intent.getIntExtra("work_sec", 0))
                    .putInt("short_sec", intent.getIntExtra("short_sec", 0))
                    .putInt("long_sec", intent.getIntExtra("long_sec", 0))
                    .apply()
            }
            "com.hamdars.app.CLEAR_POMO_DEBUG" -> prefs.edit().clear().apply()
        }
    }

    companion object {
        const val PREFS = "hamdars_pomodoro_debug"
    }
}
