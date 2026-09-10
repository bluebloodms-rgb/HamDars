package com.hamdars.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import dagger.hilt.android.HiltAndroidApp

/** Application entry point. Hilt generates the dependency graph. */
@HiltAndroidApp
class HamdarsApp : Application() {

    companion object {
        // Separate channels per spec §7.
        const val CHANNEL_DEADLINES = "deadlines"
        const val CHANNEL_CLASSES = "classes"
        const val CHANNEL_POMODORO = "pomodoro"
        const val CHANNEL_SUMMARY = "daily_summary"
    }

    override fun onCreate() {
        super.onCreate()
        createNotificationChannels()
    }

    private fun createNotificationChannels() {
        val nm = getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_DEADLINES, "ددلاین تسک‌ها", NotificationManager.IMPORTANCE_HIGH)
                .apply { description = "یادآوری نزدیک شدن مهلت تسک‌ها" },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_CLASSES, "یادآوری کلاس‌ها", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "یادآوری کمی قبل از شروع کلاس" },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_POMODORO, "تایمر پومودورو", NotificationManager.IMPORTANCE_LOW)
                .apply { description = "نمایش زمان باقی‌مانده پومودورو" },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_SUMMARY, "خلاصه روزانه", NotificationManager.IMPORTANCE_LOW)
                .apply { description = "خلاصه کلاس‌ها و تسک‌های امروز" },
        )
    }
}
