package com.hamdars.app

import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import dagger.hilt.android.HiltAndroidApp
import com.hamdars.app.service.ChellehService
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Application entry point. Hilt generates the dependency graph. */
@HiltAndroidApp
class HamdarsApp : Application() {

    @Inject lateinit var chellehService: ChellehService

    @Inject lateinit var aiSettings: com.hamdars.app.ai.settings.AiSettingsRepository

    @Inject lateinit var localAi: com.hamdars.app.ai.provider.local.LocalAiProvider

    @Inject lateinit var proxyAuth: com.hamdars.app.ai.proxy.ProxyAuthenticator

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    companion object {
        // Separate channels per spec §7 (+ §17.4f chelleh).
        const val CHANNEL_DEADLINES = "deadlines"
        const val CHANNEL_CLASSES = "classes"
        const val CHANNEL_POMODORO = "pomodoro"
        const val CHANNEL_SUMMARY = "daily_summary"
        const val CHANNEL_CHELLEH = "chelleh"
        const val CHANNEL_WEBREMOTE = "webremote"
        const val CHANNEL_VOCAB = "vocab"
    }

    override fun onCreate() {
        // Zero-dependency foreground signal for the debug study-log guard.
        com.hamdars.app.core.AppVisibility.install(this)
        super.onCreate()
        createNotificationChannels()
        // Once per process: Android's Authenticator has no getDefault, so proxy
        // auth cannot be installed per request. See ProxyAuthenticator.
        runCatching { proxyAuth.install() }
        // BUG-005 / PD-007: cold start is strictly READ-ONLY. The chelleh
        // rollover evaluation that used to run here silently mutated
        // growth-habit rows on every launch (chellehs 8→10 with zero user
        // action, observed 2026-10-13). Evaluation now persists only on the
        // explicit paths — check-in / grace backfill / chelleh detail open /
        // the evening nudge alarm (ReminderReceiver.fireChelleh) — and the
        // launch-time UI projects the truth in memory via
        // ChellehService.computeEvaluation().
        // BUG-015/025: the ONE allowed startup write is the model-integrity
        // self-heal — a READY row whose file vanished transitions to MISSING
        // (a healthy model writes nothing; see verifyLocalModel).
        appScope.launch {
            runCatching { aiSettings.verifyLocalModel() }
        }
    }

    /** AI doc §4.3: drop the on-device model under memory pressure. */
    override fun onTrimMemory(level: Int) {
        super.onTrimMemory(level)
        runCatching { localAi.unloadOnTrim(level) }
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
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_VOCAB, "مرور لغت", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "یادآوری شبانه مرور کارت‌های واژگان" },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_CHELLEH, "عادت‌های چله‌ای", NotificationManager.IMPORTANCE_DEFAULT)
                .apply { description = "یادآوری لقمه چله و جبران دیروز (R5)" },
        )
        nm.createNotificationChannel(
            NotificationChannel(CHANNEL_WEBREMOTE, "کار با مرورگر", NotificationManager.IMPORTANCE_LOW)
                .apply { description = "روشن بودن دسترسی مرورگر رایانه" },
        )
    }
}
