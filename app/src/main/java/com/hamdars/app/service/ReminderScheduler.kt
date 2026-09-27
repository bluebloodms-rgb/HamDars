package com.hamdars.app.service

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.core.time.JalaliDate
import com.hamdars.app.data.db.CourseDao
import com.hamdars.app.data.db.Session
import com.hamdars.app.data.db.SessionDao
import com.hamdars.app.data.db.Settings
import com.hamdars.app.data.db.Task
import com.hamdars.app.data.db.TaskDao
import com.hamdars.app.data.repo.SettingsRepository
import com.hamdars.app.receiver.ReminderReceiver
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.first
import java.time.LocalDateTime
import java.time.ZoneId
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Schedules all reminders as exact alarms (with graceful inexact fallback,
 * §7). Everything is computed from the injected [AppClock] so the debug
 * fake-now participates in "which triggers are still in the future".
 *
 * Deterministic request codes allow later cancellation:
 *   deadline: BASE_DEADLINE + taskId*10 + offsetIndex
 *   class:    BASE_CLASS + sessionId
 *   summary:  BASE_SUMMARY (single daily code, self-rescheduling)
 */
/**
 * The two reminder operations [TaskService] performs, as a seam.
 *
 * `ReminderScheduler` is a concrete class that reaches for a real
 * `AlarmManager` through a `Context`, so it cannot be constructed in a JVM unit
 * test. That made the batch transaction's most important behaviour untestable: the
 * compensation path, where a reminder failure has to cancel the alarms that *were*
 * set and delete the rows that *were* written. Getting that wrong leaves the user
 * with tasks that can never remind them and no error to explain it — precisely the
 * "silent partial success" the owner ruled out.
 *
 * Same shape as the `AuthValidator` seam the WebRemote token check already uses:
 * the production type implements the interface, and DI binds it.
 */
interface TaskReminderSink {
    /** Schedules the configured deadline offsets for [task]. */
    suspend fun scheduleDeadlineReminders(task: Task)

    /** Cancels every alarm belonging to [taskId]. Must tolerate an unknown id. */
    fun cancelDeadlineReminders(taskId: Long)
}

@Singleton
class ReminderScheduler @Inject constructor(
    @ApplicationContext private val context: Context,
    private val taskDao: TaskDao,
    private val sessionDao: SessionDao,
    private val courseDao: CourseDao,
    private val settingsRepo: SettingsRepository,
    private val chellehDao: com.hamdars.app.data.db.ChellehDao,
    private val vocabDao: com.hamdars.app.data.db.VocabDao,
    private val clock: AppClock,
) : TaskReminderSink {
    companion object {
        const val TAG = "HamdarsSched"
        const val ACTION_FIRE_DEADLINE = "com.hamdars.app.FIRE_DEADLINE"
        const val ACTION_FIRE_CLASS = "com.hamdars.app.FIRE_CLASS"
        const val ACTION_FIRE_SUMMARY = "com.hamdars.app.FIRE_SUMMARY"
        const val ACTION_FIRE_CHELLEH = "com.hamdars.app.FIRE_CHELLEH"
        const val ACTION_FIRE_VOCAB = "com.hamdars.app.FIRE_VOCAB"
        const val ACTION_RESCHEDULE = "com.hamdars.app.RESCHEDULE"
        const val EXTRA_TASK_ID = "taskId"
        const val EXTRA_OFFSET_HOURS = "offsetHours"
        const val EXTRA_SESSION_ID = "sessionId"
        const val EXTRA_REQ_CODE = "reqCode"
        const val EXTRA_LEAD_MINUTES = "leadMinutes"

        const val BASE_DEADLINE = 100_000
        const val BASE_CLASS = 200_000
        const val BASE_SUMMARY = 300_000
        const val BASE_CHELLEH = 400_000
        const val BASE_VOCAB = 500_000
        const val REQ_DAILY_REFRESH = 310_000

        /** Max offsets stored per task (cancellation safety). */
        const val MAX_OFFSETS = 8
    }

    private val alarmManager: AlarmManager
        get() = context.getSystemService(Context.ALARM_SERVICE) as AlarmManager

    private fun pendingIntent(requestCode: Int, intent: Intent): PendingIntent =
        PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE,
        )

    private fun millisAt(dt: LocalDateTime): Long =
        dt.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

    private fun scheduleExact(requestCode: Int, intent: Intent, triggerAtMillis: Long) {
        val canExact = Build.VERSION.SDK_INT < 31 || alarmManager.canScheduleExactAlarms()
        val pi = pendingIntent(requestCode, intent)
        if (canExact) {
            alarmManager.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMillis, pi)
        } else {
            // Graceful fallback (§7): inexact window, user informed in Settings (M6).
            alarmManager.setWindow(AlarmManager.RTC_WAKEUP, triggerAtMillis, 10 * 60_000L, pi)
        }
        Log.d(TAG, "scheduled req=$requestCode at=$triggerAtMillis exact=$canExact")
    }

    private fun cancel(requestCode: Int, intent: Intent) {
        val pi = PendingIntent.getBroadcast(
            context, requestCode, intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE,
        )
        if (pi != null) {
            alarmManager.cancel(pi)
            pi.cancel()
            Log.d(TAG, "cancelled req=$requestCode")
        }
    }

    private fun deadlineIntent(taskId: Long, offsetHours: Int, reqCode: Int): Intent =
        Intent(context, ReminderReceiver::class.java)
            .setAction(ACTION_FIRE_DEADLINE)
            .putExtra(EXTRA_TASK_ID, taskId)
            .putExtra(EXTRA_OFFSET_HOURS, offsetHours)
            .putExtra(EXTRA_REQ_CODE, reqCode)

    private fun classIntent(sessionId: Long, leadMinutes: Int, reqCode: Int): Intent =
        Intent(context, ReminderReceiver::class.java)
            .setAction(ACTION_FIRE_CLASS)
            .putExtra(EXTRA_SESSION_ID, sessionId)
            .putExtra(EXTRA_LEAD_MINUTES, leadMinutes)
            .putExtra(EXTRA_REQ_CODE, reqCode)

    private fun summaryIntent(reqCode: Int): Intent =
        Intent(context, ReminderReceiver::class.java)
            .setAction(ACTION_FIRE_SUMMARY)
            .putExtra(EXTRA_REQ_CODE, reqCode)

    private fun Settings.offsetHours(): List<Int> =
        deadlineReminderOffsetsHours.split(',')
            .mapNotNull { it.trim().toIntOrNull() }
            .ifEmpty { listOf(24, 1) }

    /** Schedules deadline reminders for one task at each configured offset. */
    override suspend fun scheduleDeadlineReminders(task: Task) {
        val settings = settingsRepo.get()
        val due = try {
            LocalDateTime.parse(task.dueAt)
        } catch (e: Exception) {
            Log.w(TAG, "bad dueAt for task ${task.id}"); return
        }
        val now = clock.now()
        settings.offsetHours().forEachIndexed { i, h ->
            val trigger = due.minusHours(h.toLong())
            if (trigger.isAfter(now)) {
                val req = BASE_DEADLINE + (task.id * MAX_OFFSETS).toInt() + i
                scheduleExact(req, deadlineIntent(task.id, h, req), millisAt(trigger))
            }
        }
    }

    /** Cancels all deadline reminders of a task (used when done/deleted). */
    override fun cancelDeadlineReminders(taskId: Long) {
        for (i in 0 until MAX_OFFSETS) {
            cancel(BASE_DEADLINE + (taskId * MAX_OFFSETS).toInt() + i, deadlineIntent(taskId, 0, 0))
        }
    }

    /**
     * Schedules class reminders for the next occurrence of each session within
     * a 7-day window (weekly recurrence; the daily refresh re-schedules, so
     * one occurrence per session is enough).
     */
    suspend fun scheduleClassReminders() {
        val settings = settingsRepo.get()
        if (!settings.classRemindersEnabled) return
        val lead = settings.classReminderLeadMinutes
        val now = clock.now()
        val courses = courseDao.observeAll().first().associateBy { it.id }
        for (d in 0..6) {
            val date = now.toLocalDate().plusDays(d.toLong())
            val dow = JalaliDate.iranDayOfWeek(date)
            sessionDao.byDay(dow).forEach { s ->
                val course = courses[s.courseId]
                if (course == null) return@forEach // course deleted; skip (cascade race)
                scheduleClassReminder(s, lead, now)
            }
        }
    }

    /** Schedules the next-occurrence reminder for one session (on save/edit). */
    suspend fun scheduleClassReminder(session: Session, leadMinutes: Int? = null, nowIn: LocalDateTime? = null) {
        val settings = settingsRepo.get()
        if (!settings.classRemindersEnabled) return
        val lead = leadMinutes ?: settings.classReminderLeadMinutes
        val now = nowIn ?: clock.now()
        val courses = courseDao.observeAll().first().associateBy { it.id }
        if (courses[session.courseId] == null) return
        for (d in 0..6) {
            val date = now.toLocalDate().plusDays(d.toLong())
            if (JalaliDate.iranDayOfWeek(date) != session.dayOfWeek) continue
            val trigger = date.atTime(session.startMinute / 60, session.startMinute % 60)
                .minusMinutes(lead.toLong())
            if (trigger.isAfter(now)) {
                val req = BASE_CLASS + session.id.toInt()
                scheduleExact(req, classIntent(session.id, lead, req), millisAt(trigger))
            }
            break // first matching day in window is the next occurrence
        }
    }

    fun cancelClassReminder(sessionId: Long) {
        cancel(BASE_CLASS + sessionId.toInt(), classIntent(sessionId, 0, 0))
    }

    /**
     * R5 (§17.4f): evening nudge for growth habits whose today's bite is not
     * logged yet. Single daily code, self-rescheduling after firing.
     */
    suspend fun scheduleChellehNudge() {
        val now = clock.now()
        val active = chellehDao.activeHabits().any { chellehDao.activeChelleh(it.id) != null }
        if (!active) return
        val nudge = settingsRepo.get().chellehNudgeTime
        val trigger = now.toLocalDate().atTime(nudge / 60, nudge % 60)
        val next = if (trigger.isAfter(now)) trigger else trigger.plusDays(1)
        scheduleExact(
            BASE_CHELLEH,
            Intent(context, ReminderReceiver::class.java).setAction(ACTION_FIRE_CHELLEH),
            millisAt(next),
        )
    }

    /**
     * G3 (SPEC A V3): nightly vocabulary review nudge at the user's configured
     * time (default 21:30), single self-rescheduling daily code like the chelleh
     * nudge.
     *
     * Only the coarse precondition is checked HERE (at least one deck exists),
     * so the alarm survives boot and app restarts via [scheduleAll]. Whether
     * anything is actually due is deliberately NOT decided at schedule time: a
     * user who pastes words at 22:00 must still be nudged that same evening.
     * The real gate ("due > 0 and nothing reviewed today") runs in the receiver
     * at fire time, where the state is fresh.
     */
    suspend fun scheduleVocabReminder() {
        if (vocabDao.allDecks().isEmpty()) return // feature unused: never nag
        val time = settingsRepo.get().vocabReminderTime
        val now = clock.now()
        val trigger = now.toLocalDate().atTime(time / 60, time % 60)
        val next = if (trigger.isAfter(now)) trigger else trigger.plusDays(1)
        scheduleExact(
            BASE_VOCAB,
            Intent(context, ReminderReceiver::class.java).setAction(ACTION_FIRE_VOCAB),
            millisAt(next),
        )
    }

    /** Daily summary at 08:00 (toggleable, §7). Fires → receiver re-schedules next day. */
    suspend fun scheduleSummary() {
        val settings = settingsRepo.get()
        if (!settings.dailySummaryEnabled) return
        val now = clock.now()
        var trigger = now.toLocalDate().atTime(8, 0)
        if (!trigger.isAfter(now)) trigger = trigger.plusDays(1)
        scheduleExact(BASE_SUMMARY, summaryIntent(BASE_SUMMARY), millisAt(trigger))
    }

    /**
     * Self-healing daily refresh at 00:05: re-schedules everything so alarms
     * drift never accumulates and new days' class reminders get created.
     */
    suspend fun scheduleDailyRefresh() {
        val now = clock.now()
        var trigger = now.toLocalDate().atTime(0, 5)
        if (!trigger.isAfter(now)) trigger = trigger.plusDays(1)
        scheduleExact(
            REQ_DAILY_REFRESH,
            Intent(context, ReminderReceiver::class.java).setAction(ACTION_RESCHEDULE),
            millisAt(trigger),
        )
    }

    /** Re-schedules everything (app open, boot, daily refresh). */
    suspend fun scheduleAll() {
        val now = clock.now()
        taskDao.openTasks().forEach { scheduleDeadlineReminders(it) }
        scheduleClassReminders()
        scheduleSummary()
        scheduleChellehNudge()
        scheduleVocabReminder()
        scheduleDailyRefresh()
        Log.d(TAG, "scheduleAll done at $now")
    }
}


