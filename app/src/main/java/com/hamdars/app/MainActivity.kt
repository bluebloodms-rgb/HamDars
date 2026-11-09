package com.hamdars.app

import android.os.SystemClock
import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.hamdars.app.service.ReminderScheduler
import com.hamdars.app.ui.lazhvard.LazhvardNavApp
import com.hamdars.app.ui.lazhvard.theme.LazhvardTheme
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Single-activity Compose app. */
@AndroidEntryPoint
class MainActivity : ComponentActivity() {

    @Inject lateinit var scheduler: ReminderScheduler

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        requestNotificationPermissionIfNeeded()
        // Re-schedule all alarms on app open (self-healing; covers drift).
        lifecycleScope.launch { scheduler.scheduleAll() }
        // App-kill survival (§4.5): if a pomodoro was running when the process
        // died, the service died with it. Restart the foreground service so
        // onCreate() can re-arm the ticker + notification from the persisted
        // wall-clock endAt — but only if the phase hasn't expired while dead.
        val pomo = com.hamdars.app.service.PomodoroState
        pomo.restore(this)
        val snap = pomo.value
        if (snap.phase != null && snap.running &&
            snap.endAtMillis - SystemClock.elapsedRealtime() > 0
        ) {
            com.hamdars.app.service.PomodoroService.rearm(this)
        }
        setContent {
            LazhvardTheme {
                LazhvardNavApp()
            }
        }
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= 33 &&
            ContextCompat.checkSelfPermission(this, Manifest.permission.POST_NOTIFICATIONS) !=
            PackageManager.PERMISSION_GRANTED
        ) {
            requestPermissions(arrayOf(Manifest.permission.POST_NOTIFICATIONS), 1)
        }
    }
}

