package com.hamdars.app.service

import android.app.Notification
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.core.app.NotificationCompat
import com.hamdars.app.HamdarsApp
import com.hamdars.app.R
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.pomodoro.PomodoroEngine

/**
 * Ongoing Pomodoro notification (§4.5) showing remaining time with
 * pause/resume/skip/reset actions. Channel is created in HamdarsApp.
 */
object PomodoroNotifications {
    /** Idempotent channel creation for the foreground service entry point. */
    fun createChannel(context: Context) {
        val nm = context.getSystemService(NotificationManager::class.java) ?: return
        nm.createNotificationChannel(
            android.app.NotificationChannel(
                HamdarsApp.CHANNEL_POMODORO,
                "تایمر پومودورو",
                NotificationManager.IMPORTANCE_LOW,
            ).apply { description = "نمایش زمان باقی‌مانده پومودورو" },
        )
    }


    fun build(
        context: Context,
        phase: PomodoroEngine.Phase,
        remainingMs: Long,
        totalMs: Long,
        running: Boolean,
        persian: Boolean = true,
    ): Notification {
        val title = when (phase) {
            PomodoroEngine.Phase.WORK -> "پومودورو · تمرکز"
            PomodoroEngine.Phase.SHORT_BREAK -> "استراحت کوتاه"
            PomodoroEngine.Phase.LONG_BREAK -> "استراحت طولانی"
        }
        val mmss = PomodoroEngine.format(remainingMs / 1000)
        val body = if (persian) PersianDigits.toPersian(mmss) else mmss
        val builder = NotificationCompat.Builder(context, HamdarsApp.CHANNEL_POMODORO)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setOngoing(true)
            .setOnlyAlertOnce(true)
            .setProgress(
                totalMs.toInt().coerceAtLeast(1),
                (totalMs - remainingMs).toInt().coerceIn(0, totalMs.toInt().coerceAtLeast(1)),
                false,
            )
            .setContentIntent(contentIntent(context))
        if (running) {
            builder.addAction(0, "توقف", action(context, PomodoroService.ACTION_PAUSE))
        } else {
            builder.addAction(0, "ادامه", action(context, PomodoroService.ACTION_RESUME))
        }
        builder.addAction(0, "رد شدن", action(context, PomodoroService.ACTION_SKIP))
        builder.addAction(0, "بازنشانی", action(context, PomodoroService.ACTION_RESET))
        return builder.build()
    }

    fun notifyManager(context: Context): NotificationManager =
        context.getSystemService(NotificationManager::class.java)

    private fun contentIntent(context: Context): PendingIntent {
        val launch = context.packageManager.getLaunchIntentForPackage(context.packageName)
            ?: Intent(context, Class.forName("com.hamdars.app.MainActivity"))
        return PendingIntent.getActivity(
            context, 4001, launch,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
    }

    private fun action(context: Context, action: String): PendingIntent =
        PendingIntent.getService(
            context, action.hashCode(),
            Intent(context, PomodoroService::class.java).setAction(action),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )
}
