package com.hamdars.app.service

import android.os.SystemClock
import android.app.Service
import android.content.Intent
import android.os.IBinder
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Foreground-service Pomodoro timer (§4.5). Keeps counting in the background
 * with an ongoing notification; state survives app kill via persisted prefs
 * (see PomodoroState + PomodoroNotifications helpers).
 */
@AndroidEntryPoint
class PomodoroService : Service() {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var ticker: android.os.CountDownTimer? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        PomodoroNotifications.createChannel(this)
        PomodoroState.restore(this)
        // App-kill survival (§4.5): the persisted snapshot may say "running"
        // but the CountDownTimer died with the process. Re-arm the ticker from
        // the wall-clock endAt so the cycle keeps advancing, or immediately
        // finish the phase if its deadline already passed while we were dead.
        val snap = PomodoroState.value
        if (snap.phase != null && snap.running) {
            if (snap.endAtMillis - SystemClock.elapsedRealtime() <= 0) {
                scope.launch { PomodoroController.finishPhase(this@PomodoroService, scope, ::scheduleTick) }
            } else {
                scope.launch { PomodoroController.rearmAfterRestart(this@PomodoroService, scope, ::scheduleTick) }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_START -> {
                val taskId = intent.getLongExtra(EXTRA_TASK_ID, -1L).takeIf { it > 0 }
                scope.launch { PomodoroController.start(this@PomodoroService, scope, ::scheduleTick, taskId, freshCycle = true) }
            }
            ACTION_PAUSE -> PomodoroController.pause(this)
            ACTION_RESUME -> PomodoroController.resume(this, scope, ::scheduleTick)
            ACTION_SKIP -> scope.launch { PomodoroController.skip(this@PomodoroService, scope, ::scheduleTick) }
            ACTION_RESET -> {
                ticker?.cancel()
                PomodoroController.reset(this)
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
            }
            ACTION_TICK_REFRESH -> {
                // Re-arm path (MainActivity.rearm after app kill): if a phase
                // is still running per the persisted snapshot, re-enter the
                // foreground + restart the ticker from the wall-clock endAt.
                val snap = PomodoroState.value
                if (snap.phase != null && snap.running) {
                    scope.launch { PomodoroController.rearmAfterRestart(this@PomodoroService, scope, ::scheduleTick) }
                } else {
                    refreshNotification()
                }
            }
        }
        return START_STICKY
    }

    override fun onDestroy() {
        ticker?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    private fun scheduleTick(endAt: Long) {
        // CountDownTimer must be created on a Looper thread (main). finishPhase
        // runs on Dispatchers.IO, so always hop to the main looper first.
        if (android.os.Looper.myLooper() != android.os.Looper.getMainLooper()) {
            android.os.Handler(android.os.Looper.getMainLooper()).post { scheduleTick(endAt) }
            return
        }
        ticker?.cancel()
        val remaining = endAt - SystemClock.elapsedRealtime()
        if (remaining <= 0) {
            scope.launch { PomodoroController.finishPhase(this@PomodoroService, scope, ::scheduleTick) }
            return
        }
        ticker = object : android.os.CountDownTimer(remaining, 1000) {
            override fun onTick(millisUntilFinished: Long) = refreshNotification()
            override fun onFinish() {
                scope.launch { PomodoroController.finishPhase(this@PomodoroService, scope, ::scheduleTick) }
            }
        }.start()
    }

    private fun refreshNotification() {
        val snap = PomodoroState.value
        val phase = snap.phase ?: return
        val remaining = if (snap.running) {
            (snap.endAtMillis - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        } else {
            snap.remainingMs
        }
        val mgr = getSystemService(android.app.NotificationManager::class.java)
        mgr.notify(NOTIF_ID, PomodoroNotifications.build(this, phase, remaining, snap.totalMs, snap.running))
    }

    companion object {
        const val NOTIF_ID = 3001

        const val ACTION_START = "com.hamdars.app.POMO_START"
        const val ACTION_PAUSE = "com.hamdars.app.POMO_PAUSE"
        const val ACTION_RESUME = "com.hamdars.app.POMO_RESUME"
        const val ACTION_SKIP = "com.hamdars.app.POMO_SKIP"
        const val ACTION_RESET = "com.hamdars.app.POMO_RESET"
        const val ACTION_TICK_REFRESH = "com.hamdars.app.POMO_TICK"
        const val EXTRA_TASK_ID = "task_id"

        /** Start a pomodoro, optionally linked to a task. */
        fun start(context: android.content.Context, taskId: Long? = null) {
            val intent = Intent(context, PomodoroService::class.java).setAction(ACTION_START)
            if (taskId != null) intent.putExtra(EXTRA_TASK_ID, taskId)
            startFg(context, intent)
        }

        fun pause(context: android.content.Context) = send(context, ACTION_PAUSE)
        fun resume(context: android.content.Context) = send(context, ACTION_RESUME)
        fun skip(context: android.content.Context) = send(context, ACTION_SKIP)
        fun reset(context: android.content.Context) = send(context, ACTION_RESET)

        /**
         * Re-arm after process death (§4.5): no-op if nothing was running.
         * Goes through startForegroundService so the FGS notification returns.
         */
        fun rearm(context: android.content.Context) = send(context, ACTION_TICK_REFRESH)

        private fun send(context: android.content.Context, action: String) {
            startFg(context, Intent(context, PomodoroService::class.java).setAction(action))
        }

        private fun startFg(context: android.content.Context, intent: Intent) {
            if (android.os.Build.VERSION.SDK_INT >= 26) context.startForegroundService(intent)
            else context.startService(intent)
        }
    }
}
