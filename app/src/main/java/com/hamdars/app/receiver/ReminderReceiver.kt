package com.hamdars.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.core.time.JalaliDate
import com.hamdars.app.HamdarsApp
import com.hamdars.app.R
import com.hamdars.app.core.model.TaskStatus
import com.hamdars.app.data.db.CourseDao
import com.hamdars.app.data.db.SessionDao
import com.hamdars.app.data.db.TaskDao
import com.hamdars.app.service.ReminderScheduler
import androidx.core.app.NotificationCompat
import android.app.NotificationManager
import android.os.Build
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject

/**
 * Fires Persian notifications for deadlines / classes / daily summary
 * (§7). Deliveries must never crash: every DB lookup is null-safe.
 */
@AndroidEntryPoint
class ReminderReceiver : BroadcastReceiver() {

    private companion object {
        /** Cap the deck list in the notification body; it is a nudge, not a report. */
        const val MAX_DECKS_IN_NOTIFICATION = 3
    }

    @Inject lateinit var taskDao: TaskDao
    @Inject lateinit var sessionDao: SessionDao
    @Inject lateinit var courseDao: CourseDao
    @Inject lateinit var scheduler: ReminderScheduler
    @Inject lateinit var chellehDao: com.hamdars.app.data.db.ChellehDao
    @Inject lateinit var chellehService: com.hamdars.app.service.ChellehService
    @Inject lateinit var vocabDao: com.hamdars.app.data.db.VocabDao
    @Inject lateinit var clock: AppClock

    override fun onReceive(context: Context, intent: Intent) {
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                handle(context, intent)
            } catch (e: Exception) {
                // Never crash on bad input (§2).
                Log.e("HamdarsRemind", "receiver error", e)
            } finally {
                pending.finish()
            }
        }
    }

    private suspend fun handle(context: Context, intent: Intent) {
        when (intent.action) {
            ReminderScheduler.ACTION_FIRE_DEADLINE -> fireDeadline(context, intent)
            ReminderScheduler.ACTION_FIRE_CLASS -> fireClass(context, intent)
            ReminderScheduler.ACTION_FIRE_SUMMARY -> fireSummary(context, intent)
            ReminderScheduler.ACTION_FIRE_CHELLEH -> fireChelleh(context, intent)
            ReminderScheduler.ACTION_FIRE_VOCAB -> fireVocab(context)
            ReminderScheduler.ACTION_RESCHEDULE -> scheduler.scheduleAll()
        }
    }
    private suspend fun fireDeadline(context: Context, intent: Intent) {
        val taskId = intent.getLongExtra(ReminderScheduler.EXTRA_TASK_ID, -1)
        val hours = intent.getIntExtra(ReminderScheduler.EXTRA_OFFSET_HOURS, 24)
        val reqCode = intent.getIntExtra(ReminderScheduler.EXTRA_REQ_CODE, taskId.toInt())
        val task = taskDao.byId(taskId) ?: return // deleted before firing
        if (task.status == TaskStatus.DONE.name) return
        val hoursText = if (hours == 1) "۱ ساعت" else "${'$'}{PersianDigits.num(hours)} ساعت"
        notify(
            context,
            channel = HamdarsApp.CHANNEL_DEADLINES,
            id = reqCode,
            title = "ددلاین تسک",
            body = "«${task.title}» تا $hoursText دیگه باید تحویل بشه",
        )
    }

    private suspend fun fireClass(context: Context, intent: Intent) {
        val sessionId = intent.getLongExtra(ReminderScheduler.EXTRA_SESSION_ID, -1)
        val lead = intent.getIntExtra(ReminderScheduler.EXTRA_LEAD_MINUTES, 30)
        val reqCode = intent.getIntExtra(ReminderScheduler.EXTRA_REQ_CODE, sessionId.toInt())
        val session = sessionDao.byId(sessionId) ?: return // session deleted
        val course = courseDao.byId(session.courseId) ?: return
        val time = PersianDigits.time(session.startMinute)
        val type = when (session.type) {
            "LAB" -> "آزمایشگاه"
            "TUTORIAL" -> "تمرین"
            else -> "نظری"
        }
        notify(
            context,
            channel = HamdarsApp.CHANNEL_CLASSES,
            id = reqCode,
            title = "کلاس ${course.name}",
            body = "$type ساعت $time — تا ${PersianDigits.num(lead)} دقیقه دیگه شروع میشه",
        )
    }
    private suspend fun fireSummary(context: Context, intent: Intent) {
        val reqCode = intent.getIntExtra(ReminderScheduler.EXTRA_REQ_CODE, ReminderScheduler.BASE_SUMMARY)
        val today = clock.today()
        val dow = JalaliDate.iranDayOfWeek(today)
        val classes = sessionDao.byDay(dow)
        val fromIso = today.atStartOfDay().toString()
        val toIso = today.atTime(23, 59, 59).toString()
        val dueTasks = taskDao.openTasks().filter { it.dueAt >= fromIso && it.dueAt <= toIso }
        val body = buildString {
            append("کلاس‌ها: ${PersianDigits.num(classes.size)}")
            classes.forEach { s ->
                val c = courseDao.byId(s.courseId)
                append("\n• ${c?.name ?: "؟"} — ${PersianDigits.time(s.startMinute)}")
            }
            append("\nتسک‌های امروز: ${PersianDigits.num(dueTasks.size)}")
            dueTasks.forEach { t -> append("\n• ${t.title}") }
        }
        notify(
            context,
            channel = HamdarsApp.CHANNEL_SUMMARY,
            id = reqCode,
            title = "خلاصه امروز",
            body = body,
        )
        // Self-reschedule for tomorrow (single daily code).
        scheduler.scheduleSummary()
    }

    /** R5 (§17.4f): evening nudge listing growth habits without today's bite. */
    private suspend fun fireChelleh(context: Context, intent: Intent) {
        // BUG-005: the evening nudge is the daily persist point for rollover
        // evaluation (cold start no longer writes). Evaluating FIRST also means
        // a chelleh that failed yesterday is not nudged as if it were alive.
        runCatching { chellehService.evaluateAll() }
        val today = clock.today().toString()
        val pending = chellehDao.activeHabits().mapNotNull { habit ->
            val chelleh = chellehDao.activeChelleh(habit.id) ?: return@mapNotNull null
            if (chellehDao.biteForDate(habit.id, today) != null) return@mapNotNull null
            habit.name
        }
        // Self-reschedule first so tomorrow's nudge survives process death.
        scheduler.scheduleChellehNudge()
        if (pending.isEmpty()) return // nothing owed today
        val body = buildString {
            append("امروز لقمه‌ی این عادت‌ها ثبت نشده:")
            pending.forEach { append("\n• $it") }
            append("\nهمین الان یک لقمه کوچک بزن!")
        }
        notify(
            context,
            channel = HamdarsApp.CHANNEL_CHELLEH,
            id = ReminderScheduler.BASE_CHELLEH,
            title = "لقمه چله",
            body = body,
        )
    }

    /**
     * G3 (SPEC A V3): nightly vocabulary nudge. Silent unless BOTH hold —
     * something is due today, and nothing has been reviewed today yet.
     *
     * Re-schedules for tomorrow FIRST (like the chelleh nudge) so a suppressed
     * night still leaves tomorrow's alarm armed, and so a bad read can never
     * silently kill the recurring reminder.
     */
    private suspend fun fireVocab(context: Context) {
        scheduler.scheduleVocabReminder()

        val today = clock.today()
        val dayStart = today.atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli()
        if (vocabDao.logsCountSince(dayStart) > 0) return // already reviewed today
        val due = vocabDao.anyDueCount(today.toEpochDay())
        if (due <= 0) return // nothing due: the module is caught up

        val decks = vocabDao.allDecks()
        val body = buildString {
            append("${PersianDigits.num(due)} کارت آماده مرور")
            decks.take(MAX_DECKS_IN_NOTIFICATION).forEach { deck ->
                val n = vocabDao.dueCount(deck.id, today.toEpochDay())
                if (n > 0) append("\n• ${deck.name}: ${PersianDigits.num(n)}")
            }
            if (decks.size > MAX_DECKS_IN_NOTIFICATION) append("\nو بقیه دسته‌ها")
        }
        notify(
            context,
            channel = HamdarsApp.CHANNEL_VOCAB,
            id = ReminderScheduler.BASE_VOCAB,
            title = "مرور لغت",
            body = body,
        )
    }

    private fun notify(context: Context, channel: String, id: Int, title: String, body: String) {        val nm = context.getSystemService(NotificationManager::class.java)
        if (Build.VERSION.SDK_INT >= 33 && nm?.areNotificationsEnabled() != true) {
            Log.w("HamdarsRemind", "notifications disabled; skipping")
            return
        }
        val notification = NotificationCompat.Builder(context, channel)
            .setSmallIcon(R.drawable.ic_notification)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setAutoCancel(true)
            .build()
        nm?.notify(id, notification)
        Log.d("HamdarsRemind", "notified id=$id title=$title")
    }
}


