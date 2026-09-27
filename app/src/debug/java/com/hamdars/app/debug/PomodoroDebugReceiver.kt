package com.hamdars.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hamdars.app.service.PomodoroService
import com.hamdars.app.service.PomodoroState

/**
 * DEBUG-BUILDS-ONLY receiver for pomodoro test control (§12.4). Registered in
 * the src/debug manifest.
 *
 * ## Why RESET exists
 *
 * On 2026-09-27 two `study_logs` rows were written to the owner's real data
 * because a running pomodoro was used as screenshot evidence and then "stopped"
 * with `am force-stop` and a *skip*. Neither of those is a cancel: the
 * foreground service survives a force-stop and resumes from the persisted
 * snapshot, and skipping a break advances into a fresh WORK phase that then
 * completed unattended. Both rows had to be deleted from the owner's database
 * by hand.
 *
 * Care is not a strategy when the correct action does not exist, so this
 * receiver provides it. A reset **discards** the cycle: it stops the service
 * (killing the ticker and its coroutine) and clears the persisted snapshot. It
 * never writes a `study_logs` row, because a cleared snapshot has a null phase
 * and `PomodoroEngine.shouldLogCompletedWork` is false for null — a property
 * pinned by `PomodoroEngineTest`.
 *
 * The service is stopped *before* the state is cleared, so a tick cannot fire in
 * between and observe a half-discarded cycle.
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
            "com.hamdars.app.RESET_POMO" -> {
                // Stop first: this kills the CountDownTimer and the service
                // scope, so nothing can call advance() behind our back.
                context.stopService(Intent(context, PomodoroService::class.java))
                // Then discard. PomodoroState.clear writes Snapshot(null):
                // phase null, running false.
                PomodoroState.clear(context)
                // Defensive second clear, in case a tick landed between the two
                // calls and re-published a snapshot on its way out.
                PomodoroState.clear(context)
            }
        }
    }

    companion object {
        const val PREFS = "hamdars_pomodoro_debug"
    }
}
