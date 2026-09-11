package com.hamdars.app.service

import android.content.Context

/**
 * DEBUG-ONLY duration override for on-device pomodoro testing (§12.4):
 * waiting 25 real minutes per cycle is impractical, so debug builds can
 * shrink phases to seconds via broadcast:
 *   adb shell am broadcast -n com.hamdars.app/.debug.PomodoroDebugReceiver \
 *     -a com.hamdars.app.SET_POMO_DEBUG --ei work_sec 60 --ei short_sec 30 --ei long_sec 60
 *   adb shell am broadcast -n com.hamdars.app/.debug.PomodoroDebugReceiver \
 *     -a com.hamdars.app.CLEAR_POMO_DEBUG
 * Release builds never include the receiver, so the prefs file is never
 * written and this always returns null there.
 */
object PomodoroDebugOverrides {
    private const val PREFS = "hamdars_pomodoro_debug"

    data class Durations(val workSec: Long, val shortSec: Long, val longSec: Long)

    fun get(context: Context): Durations? {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        if (!p.contains("work_sec")) return null
        return Durations(
            workSec = p.getInt("work_sec", 0).toLong().takeIf { it > 0 } ?: return null,
            shortSec = p.getInt("short_sec", 0).toLong().takeIf { it > 0 } ?: return null,
            longSec = p.getInt("long_sec", 0).toLong().takeIf { it > 0 } ?: return null,
        )
    }
}
