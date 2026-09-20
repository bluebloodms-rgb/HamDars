package com.hamdars.app.webremote

import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Intent
import android.os.Build
import android.os.IBinder
import androidx.core.app.NotificationCompat
import com.hamdars.app.HamdarsApp
import com.hamdars.app.MainActivity
import com.hamdars.app.R
import com.hamdars.app.core.format.PersianDigits
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * Foreground wrapper that keeps the web-remote server alive in the
 * background. The notification shows the port, the auto-stop countdown
 * (Part A; refreshed at most once per minute via the controller status flow)
 * and offers a one-tap خاموش (stop) action that also burns the access token.
 */
@AndroidEntryPoint
class WebRemoteService : Service() {

    @Inject lateinit var controller: WebRemoteController

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var collector: Job? = null

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                collector?.cancel()
                collector = null
                controller.stop()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                startForeground(NOTIF_ID, buildNotification(remainingLine(controller.status.value)))
                collector?.cancel()
                collector = serviceScope.launch {
                    controller.status
                        .map { remainingLine(it) }
                        .distinctUntilChanged()
                        .collect { line ->
                            val st = controller.status.value
                            if (st.running) {
                                val nm = getSystemService(NotificationManager::class.java)
                                nm?.notify(NOTIF_ID, buildNotification(line))
                            }
                        }
                }
                return START_STICKY
            }
        }
    }

    override fun onDestroy() {
        collector?.cancel()
        collector = null
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun remainingLine(st: WebRemoteController.Status): String {
        if (!st.running) return ""
        if (!st.autoStopEnabled) return "خاموشی خودکار: خاموش"
        val minutes = ((st.remainingMs ?: InactivityTracker.AUTO_STOP_MS) / 60_000L).toInt()
        return "خاموشی خودکار تا ${PersianDigits.num(minutes)} دقیقه دیگر"
    }

    private fun buildNotification(extraLine: String): android.app.Notification {
        val open = PendingIntent.getActivity(
            this, 0,
            Intent(this, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val stop = PendingIntent.getService(
            this, 1,
            Intent(this, WebRemoteService::class.java).setAction(ACTION_STOP),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
        val content = if (extraLine.isBlank()) {
            "مرورگر: localhost:${WebServer.DEFAULT_PORT}"
        } else {
            "مرورگر: localhost:${WebServer.DEFAULT_PORT} • $extraLine"
        }
        return NotificationCompat.Builder(this, HamdarsApp.CHANNEL_WEBREMOTE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("کار با مرورگر رایانه روشن است")
            .setContentText(content)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setContentIntent(open)
            .addAction(0, "خاموش", stop)
            .build()
    }

    companion object {
        const val NOTIF_ID = 3002
        const val ACTION_START = "com.hamdars.app.WEBREMOTE_START"
        const val ACTION_STOP = "com.hamdars.app.WEBREMOTE_STOP"

        fun createChannel(ctx: android.content.Context) {
            val nm = ctx.getSystemService(NotificationManager::class.java) ?: return
            nm.createNotificationChannel(
                android.app.NotificationChannel(
                    HamdarsApp.CHANNEL_WEBREMOTE,
                    "کار با مرورگر",
                    NotificationManager.IMPORTANCE_LOW,
                ).apply { description = "روشن بودن دسترسی مرورگر رایانه" },
            )
        }
    }
}
