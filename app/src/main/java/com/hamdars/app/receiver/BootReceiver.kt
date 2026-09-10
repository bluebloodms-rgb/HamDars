package com.hamdars.app.receiver

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.hamdars.app.service.ReminderScheduler
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Re-schedules every alarm after device reboot (§7). Receivers are killed on
 * boot, so all exact alarms must be recreated here.
 */
@AndroidEntryPoint
class BootReceiver : BroadcastReceiver() {

    @Inject lateinit var scheduler: ReminderScheduler

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != Intent.ACTION_LOCKED_BOOT_COMPLETED
        ) return
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                scheduler.scheduleAll()
                Log.d("HamdarsSched", "boot receiver re-scheduled all alarms")
            } catch (e: Exception) {
                Log.e("HamdarsSched", "boot reschedule failed", e)
            } finally {
                pending.finish()
            }
        }
    }
}
