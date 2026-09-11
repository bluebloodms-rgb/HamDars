package com.hamdars.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.hamdars.app.service.BackupService
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.components.SingletonComponent
import java.io.File

/**
 * DEBUG-BUILDS-ONLY receiver for exercising the transactional restore (§6)
 * without driving the OS file-picker (which a locked device can't automate).
 *
 *   adb shell am broadcast -n com.hamdars.app/.debug.BackupDebugReceiver \
 *     -a com.hamdars.app.DEBUG_RESTORE --es path "/sdcard/Download/HamDars/hamdars-backup-...json"
 *
 * The path is resolved inside the app process, so it must be a path the app
 * can read (it wrote the export there itself). Release builds never include
 * this receiver.
 */
class BackupDebugReceiver : BroadcastReceiver() {

    @EntryPoint
    @InstallIn(SingletonComponent::class)
    interface Deps {
        fun backupService(): BackupService
    }

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != "com.hamdars.app.DEBUG_RESTORE") return
        val path = intent.getStringExtra("path") ?: return
        val deps = EntryPointAccessors.fromApplication(context.applicationContext, Deps::class.java)
        kotlinx.coroutines.runBlocking {
            val json = try {
                File(path).readText()
            } catch (e: Exception) {
                // Report failure through the default log so the test can assert.
                android.util.Log.e("HamdarsRestore", "read failed: ${e.message}")
                return@runBlocking
            }
            deps.backupService().importJson(json)
            android.util.Log.i("HamdarsRestore", "restore finished for $path")
        }
    }
}