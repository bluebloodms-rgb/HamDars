package com.hamdars.app.service

import android.content.Context
import com.hamdars.app.core.pomodoro.PomodoroEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Persisted Pomodoro timer state (§4.5: survives app kill).
 * Stored in SharedPreferences as primitives; remaining time is derived
 * from wall-clock endAt so the timer keeps counting in the background.
 */
object PomodoroState {

    private const val PREFS = "hamdars_pomodoro"
    private const val KEY_PHASE = "phase"
    private const val KEY_END_AT = "end_at"
    private const val KEY_REMAINING = "remaining_ms"
    private const val KEY_TOTAL = "total_ms"
    private const val KEY_TASK_ID = "task_id"
    private const val KEY_CYCLE = "completed_work"
    private const val KEY_RUNNING = "running"

    data class Snapshot(
        val phase: PomodoroEngine.Phase?,
        val endAtMillis: Long = 0L,
        val remainingMs: Long = 0L,
        val totalMs: Long = 0L,
        val taskId: Long? = null,
        val completedWork: Int = 0,
        val running: Boolean = false,
    )

    @Volatile var value: Snapshot = Snapshot(null)
        private set

    private val flow = MutableStateFlow(value)

    /** Observable snapshot for the UI (timer ring, buttons). */
    fun observe(): StateFlow<Snapshot> = flow.asStateFlow()

    private fun publish(snap: Snapshot) {
        value = snap
        flow.value = snap
    }

    fun restore(context: Context) {
        val p = context.getSharedPreferences(PREFS, Context.MODE_PRIVATE)
        val phase = p.getString(KEY_PHASE, null)?.let {
            runCatching { PomodoroEngine.Phase.valueOf(it) }.getOrNull()
        }
        val snap = Snapshot(
            phase = phase,
            endAtMillis = p.getLong(KEY_END_AT, 0L),
            remainingMs = p.getLong(KEY_REMAINING, 0L),
            totalMs = p.getLong(KEY_TOTAL, 0L),
            taskId = p.getLong(KEY_TASK_ID, -1L).takeIf { it > 0 },
            completedWork = p.getInt(KEY_CYCLE, 0),
            running = p.getBoolean(KEY_RUNNING, false),
        )
        publish(snap)
    }

    fun save(context: Context, snap: Snapshot) {
        publish(snap)
        context.getSharedPreferences(PREFS, Context.MODE_PRIVATE).edit()
            .putString(KEY_PHASE, snap.phase?.name)
            .putLong(KEY_END_AT, snap.endAtMillis)
            .putLong(KEY_REMAINING, snap.remainingMs)
            .putLong(KEY_TOTAL, snap.totalMs)
            .putLong(KEY_TASK_ID, snap.taskId ?: -1L)
            .putInt(KEY_CYCLE, snap.completedWork)
            .putBoolean(KEY_RUNNING, snap.running)
            .apply()
    }

    fun clear(context: Context) = save(context, Snapshot(null))
}
