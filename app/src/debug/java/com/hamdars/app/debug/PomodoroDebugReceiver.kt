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
 *
 * A reset is no longer the only protection: a DEBUG build also REFUSES to write a
 * `study_logs` row for a work phase that completes while the app is in the
 * background, and warns loudly. See `core/pomodoro/StudyLogGate.kt`. Two actions
 * make that state observable in one command:
 *
 *   adb shell am broadcast -n com.hamdars.app/.debug.PomodoroDebugReceiver \
 *     -a com.hamdars.app.STUDYLOG_COUNT
 *   adb shell am broadcast -n com.hamdars.app/.debug.PomodoroDebugReceiver \
 *     -a com.hamdars.app.ARM_STUDYLOG --ez on true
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
            // One command answers "did this session write anything?", which is the
            // question the 2026-09-28 leak could only be answered to by pulling the
            // database and diffing against a lucky baseline.
            "com.hamdars.app.STUDYLOG_COUNT" -> {
                val line = com.hamdars.app.core.pomodoro.PomodoroStudyLogDiagnostics
                    .reportLine(com.hamdars.app.core.AppVisibility.isInForeground)
                android.util.Log.i("HamDarsStudyLog", line)
                // Also written to a file, because a logcat read is one command but
                // an unreadable scrollback is not evidence anyone kept.
                runCatching {
                    java.io.File(
                        context.filesDir, "studylog-count.txt",
                    ).writeText(line + "\n")
                }
                // A result code so `am broadcast` itself shows the run happened.
                setResultCode(0)
            }

            // Escape hatch for a developer who genuinely wants to test the write
            // path unattended. Off by default and process-lifetime, so a test that
            // arms it must arm it again after every restart.
            "com.hamdars.app.ARM_STUDYLOG" -> {
                val on = intent.getBooleanExtra("on", true)
                com.hamdars.app.core.pomodoro.PomodoroStudyLogDiagnostics.armed = on
                android.util.Log.i(
                    "HamDarsStudyLog",
                    "armed=$on (unattended completions will now write study_logs)",
                )
            }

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
