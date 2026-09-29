package com.hamdars.app.service

import android.os.SystemClock
import android.content.Context
import com.hamdars.app.core.model.StudySource
import com.hamdars.app.core.AppVisibility
import com.hamdars.app.core.pomodoro.PomodoroEngine
import com.hamdars.app.core.pomodoro.PomodoroStudyLogDiagnostics
import com.hamdars.app.core.pomodoro.StudyLogOutcome
import com.hamdars.app.core.pomodoro.decideStudyLog
import com.hamdars.app.core.pomodoro.studyLogSuppressedWarning
import com.hamdars.app.data.db.StudyLog
import com.hamdars.app.data.db.StudyLogDao
import com.hamdars.app.data.db.TaskDao
import com.hamdars.app.data.repo.SettingsRepository
import com.hamdars.app.core.time.AppClock
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Pomodoro phase orchestration (§4.5). Pure phase math lives in
 * [PomodoroEngine]; this object handles persistence, foreground
 * notification, and StudyLog writes on completed work sessions.
 */
object PomodoroController {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps {
        fun studyLogDao(): StudyLogDao
        fun taskDao(): TaskDao
        fun settingsRepo(): SettingsRepository
        fun clock(): AppClock
    }

    private fun deps(ctx: Context): Deps =
        EntryPointAccessors.fromApplication(ctx.applicationContext, Deps::class.java)

    private fun startFg(ctx: Context, snap: PomodoroState.Snapshot) {
        val phase = snap.phase ?: return
        val remaining = if (snap.running) {
            (snap.endAtMillis - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        } else {
            snap.remainingMs
        }
        val notif = PomodoroNotifications.build(ctx, phase, remaining, snap.totalMs, snap.running)
        (ctx as? android.app.Service)?.let {
            try {
                if (android.os.Build.VERSION.SDK_INT >= 29) {
                    it.startForeground(
                        PomodoroService.NOTIF_ID, notif,
                        android.content.pm.ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                    )
                } else {
                    it.startForeground(PomodoroService.NOTIF_ID, notif)
                }
            } catch (e: Exception) {
                PomodoroNotifications.notifyManager(ctx).notify(PomodoroService.NOTIF_ID, notif)
            }
        }
    }

    /** Duration source: debug second-override if present, else settings minutes. */
    private fun phaseMs(
        ctx: Context,
        phase: PomodoroEngine.Phase,
        workMin: Int,
        shortMin: Int,
        longMin: Int,
    ): Long {
        val dbg = PomodoroDebugOverrides.get(ctx)
        if (dbg != null) {
            val sec = when (phase) {
                PomodoroEngine.Phase.WORK -> dbg.workSec
                PomodoroEngine.Phase.SHORT_BREAK -> dbg.shortSec
                PomodoroEngine.Phase.LONG_BREAK -> dbg.longSec
            }
            return sec * 1000L
        }
        val min = when (phase) {
            PomodoroEngine.Phase.WORK -> workMin
            PomodoroEngine.Phase.SHORT_BREAK -> shortMin
            PomodoroEngine.Phase.LONG_BREAK -> longMin
        }
        return min * 60_000L
    }

    /** Start a fresh work phase (freshCycle resets the 4-session counter). */
    suspend fun start(
        ctx: Context,
        scope: kotlinx.coroutines.CoroutineScope,
        schedule: (Long) -> Unit,
        taskId: Long?,
        freshCycle: Boolean,
    ) {
        // Never clobber a running cycle: the UI routes to the live timer when
        // a phase is active (TaskDetailDialog), but guard here too so a stray
        // START intent can't wipe progress + its task link.
        val live = PomodoroState.value
        if (live.phase != null && live.running) {
            startFg(ctx, live)
            schedule(live.endAtMillis)
            return
        }
        val d = deps(ctx)
        val settings = withContext(Dispatchers.IO) { d.settingsRepo().get() }
        val workMs = phaseMs(
            ctx, PomodoroEngine.Phase.WORK,
            settings.pomodoroWork, settings.shortBreak, settings.longBreak,
        )
        val snap = PomodoroState.Snapshot(
            phase = PomodoroEngine.Phase.WORK,
            endAtMillis = SystemClock.elapsedRealtime() + workMs,
            remainingMs = workMs,
            totalMs = workMs,
            taskId = taskId,
            completedWork = if (freshCycle) 0 else PomodoroState.value.completedWork,
            running = true,
        )
        PomodoroState.save(ctx, snap)
        startFg(ctx, snap)
        schedule(snap.endAtMillis)
    }

    /** Pause: snapshot remaining wall-clock time. */
    fun pause(ctx: Context) {
        val cur = PomodoroState.value
        if (cur.phase == null || !cur.running) return
        val remaining = (cur.endAtMillis - SystemClock.elapsedRealtime()).coerceAtLeast(0L)
        val snap = cur.copy(running = false, remainingMs = remaining)
        PomodoroState.save(ctx, snap)
        startFg(ctx, snap)
    }

    /** Resume from a paused snapshot. */
    fun resume(ctx: Context, scope: kotlinx.coroutines.CoroutineScope, schedule: (Long) -> Unit) {
        val cur = PomodoroState.value
        if (cur.phase == null || cur.running) return
        val snap = cur.copy(
            running = true,
            endAtMillis = SystemClock.elapsedRealtime() + cur.remainingMs,
        )
        PomodoroState.save(ctx, snap)
        startFg(ctx, snap)
        schedule(snap.endAtMillis)
    }

    /**
     * Re-arm the foreground notification + ticker after a process restart
     * (§4.5: survives app kill). The persisted snapshot already carries the
     * wall-clock endAt, so remaining time kept counting while we were dead.
     */
    fun rearmAfterRestart(ctx: Context, scope: kotlinx.coroutines.CoroutineScope, schedule: (Long) -> Unit) {
        val cur = PomodoroState.value
        if (cur.phase == null || !cur.running) return
        startFg(ctx, cur)
        schedule(cur.endAtMillis)
    }

    /** Skip the current phase and advance (§4.5: no StudyLog for skipped work). */
    suspend fun skip(
        ctx: Context,
        scope: kotlinx.coroutines.CoroutineScope,
        schedule: (Long) -> Unit,
    ) = withContext(Dispatchers.IO) {
        advance(ctx, scope, schedule, completedWorkSession = false)
    }

    /** Reset everything to idle. */
    fun reset(ctx: Context) {
        PomodoroState.clear(ctx)
    }

    /** Called when the current phase's wall-clock deadline passes. */
    suspend fun finishPhase(
        ctx: Context,
        scope: kotlinx.coroutines.CoroutineScope,
        schedule: (Long) -> Unit,
    ) = withContext(Dispatchers.IO) {
        val cur = PomodoroState.value
        if (cur.phase == null) return@withContext
        advance(ctx, scope, schedule, completedWorkSession = cur.phase == PomodoroEngine.Phase.WORK)
    }

    /**
     * Advance the cycle. A completed WORK phase writes a StudyLog
     * (minutes = pomodoroWork) linked to task & course (§4.5).
     */
    private suspend fun advance(
        ctx: Context,
        scope: kotlinx.coroutines.CoroutineScope,
        schedule: (Long) -> Unit,
        completedWorkSession: Boolean,
    ) {
        // A reset writes Snapshot(phase = null). Guard here as well as in
        // finishPhase, so that a tick already in flight when the user (or a
        // test) discards the cycle still cannot reach the study_logs write.
        // Cheap, and it makes "reset never logs" a property of advance rather
        // than of every caller's discipline.
        if (PomodoroState.value.phase == null) return
        val d = deps(ctx)
        val settings = d.settingsRepo().get()
        val cur = PomodoroState.value
        var completed = cur.completedWork
        if (PomodoroEngine.shouldLogCompletedWork(cur.phase, completedWorkSession)) {
            completed += 1
            val taskId = cur.taskId
            val task = taskId?.let { d.taskDao().byId(it) }
            // Duration source must mirror phaseMs() above: debug builds shrink
            // phases to seconds, so the log records the ACTUAL elapsed work
            // (totalMs), not the settings minutes. Otherwise on-device tests (and
            // users) get 25 phantom minutes for a 45-second debug session.
            val minutes = (cur.totalMs / 60_000L).toInt().coerceAtLeast(1)

            // THE GUARD. Debug builds only: an unattended completion is refused and
            // announced, so an automated session can no longer write rows into the
            // owner's real study log. Release behaviour is unchanged, because a
            // background pomodoro completing is exactly what a real user wants.
            val outcome = decideStudyLog(
                debugBuild = com.hamdars.app.BuildConfig.DEBUG,
                inForeground = AppVisibility.isInForeground,
                minutes = minutes,
                phaseId = cur.completedWork,
            )
            if (outcome == StudyLogOutcome.SUPPRESS_UNATTENDED &&
                !PomodoroStudyLogDiagnostics.armed
            ) {
                PomodoroStudyLogDiagnostics.recordSuppression(cur.completedWork, minutes)
                android.util.Log.w(
                    "HamDarsStudyLog",
                    studyLogSuppressedWarning(minutes, cur.completedWork),
                )
            } else {
                d.studyLogDao().insert(
                    StudyLog(
                        date = d.clock().today().toString(),
                        courseId = task?.courseId,
                        taskId = taskId,
                        minutes = minutes,
                        source = StudySource.POMODORO.name,
                    ),
                )
                PomodoroStudyLogDiagnostics.recordWrite(
                    cur.completedWork, minutes, SystemClock.elapsedRealtime(),
                )
            }
        }
        val next: PomodoroEngine.Phase = when (cur.phase) {
            PomodoroEngine.Phase.WORK ->
                PomodoroEngine.nextPhase(completed)
            else -> PomodoroEngine.Phase.WORK
        }
        val totalMs = phaseMs(
            ctx, next,
            settings.pomodoroWork, settings.shortBreak, settings.longBreak,
        )
        val snap = PomodoroState.Snapshot(
            phase = next,
            endAtMillis = SystemClock.elapsedRealtime() + totalMs,
            remainingMs = totalMs,
            totalMs = totalMs,
            taskId = cur.taskId,
            completedWork = completed,
            running = true,
        )
        PomodoroState.save(ctx, snap)
        startFg(ctx, snap)
        schedule(snap.endAtMillis)
    }
}
