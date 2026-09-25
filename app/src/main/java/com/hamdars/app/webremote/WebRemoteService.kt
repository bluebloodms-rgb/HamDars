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
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch

/**
 * Foreground wrapper that keeps the web-remote server alive in the
 * background. The notification shows the port and offers a one-tap
 * خاموش (stop) action that also burns the access token.
 */
@AndroidEntryPoint
class WebRemoteService : Service() {

    @Inject lateinit var controller: WebRemoteController

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private var watcher: Job? = null
    private var lastMinuteShown: Long = Long.MIN_VALUE

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        when (intent?.action) {
            ACTION_STOP -> {
                controller.stop()
                stopForeground(STOP_FOREGROUND_REMOVE)
                stopSelf()
                return START_NOT_STICKY
            }
            else -> {
                startForeground(NOTIF_ID, buildNotification(null))
                watchRemaining()
                return START_STICKY
            }
        }
    }

    override fun onDestroy() {
        watcher?.cancel()
        scope.cancel()
        super.onDestroy()
    }

    /** Refresh the remaining-time line at most once per displayed minute. */
    private fun watchRemaining() {
        watcher?.cancel()
        lastMinuteShown = Long.MIN_VALUE
        watcher = scope.launch {
            controller.status.collect { st ->
                if (!st.running) return@collect
                val mins = st.autoStopRemainingMs?.let { (it + 59_999) / 60_000 }
                if (mins != lastMinuteShown) {
                    lastMinuteShown = mins ?: Long.MIN_VALUE
                    runCatching {
                        val nm = getSystemService(NotificationManager::class.java)
                        nm?.notify(NOTIF_ID, buildNotification(mins))
                    }
                }
            }
        }
    }

    private fun buildNotification(remainingMin: Long?): android.app.Notification {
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
        return NotificationCompat.Builder(this, HamdarsApp.CHANNEL_WEBREMOTE)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle("کار با مرورگر رایانه روشن است")
            .setContentText(
                "مرورگر: localhost:${WebServer.DEFAULT_PORT}" +
                    (remainingMin?.let { " • خاموشی خودکار تا $it دقیقه" } ?: ""),
            )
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
