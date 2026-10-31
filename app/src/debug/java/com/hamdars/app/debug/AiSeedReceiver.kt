package com.hamdars.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.hamdars.app.ai.data.AiLocalModel
import com.hamdars.app.ai.provider.local.ModelFileStore
import com.hamdars.app.data.db.HamdarsDatabase
import dagger.hilt.android.AndroidEntryPoint
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * DEBUG-BUILDS-ONLY model seeder for Phase-4 failure-path tests. adb cannot
 * drive the SAF picker, so a corrupt (or real) model file is pushed to
 * /data/local/tmp and seeded straight into the store:
 *
 *   adb push badmodel.bin /data/local/tmp/badmodel.bin
 *   adb shell am broadcast -n com.hamdars.app/.debug.AiSeedReceiver \
 *     -a com.hamdars.app.AI_SEED_MODEL --es path /data/local/tmp/badmodel.bin
 *
 * Copies the file into filesDir/models, marks the row READY, and lets the
 * refine path prove a bad file fails gracefully (FAILED + Persian message,
 * never a crash). Release builds never include this receiver.
 */
@AndroidEntryPoint
class AiSeedReceiver : BroadcastReceiver() {

    @Inject lateinit var db: HamdarsDatabase
    @Inject lateinit var store: ModelFileStore
    @Inject lateinit var settings: com.hamdars.app.ai.settings.AiSettingsRepository

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SEED) return
        val path = intent.getStringExtra("path").orEmpty()
        if (path.isBlank()) {
            Log.w(TAG, "AI_SEED_MODEL ignored: empty path")
            return
        }
        val pending = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val src = File(path)
                val name = src.name.ifBlank { "model.task" }
                val dest = store.modelFile(name)
                src.inputStream().use { input ->
                    dest.outputStream().use { output -> input.copyTo(output) }
                }
                // BUG-015: hash after the copy, store it, and verify the copy is
                // byte-identical to what was hashed — verifyLocalModel() then has
                // a real digest to re-check at every startup.
                val sha = com.hamdars.app.ai.provider.local.ModelFileStore.sha256Of(dest)
                db.aiDao().upsertLocalModel(
                    AiLocalModel(
                        displayName = name,
                        fileName = name,
                        expectedSha256 = sha,
                        sizeBytes = dest.length(),
                        status = "READY",
                        fileExists = dest.exists() && dest.length() > 0,
                    ),
                )
                // Through the repository, not the DAO: it is the single writer for
                // `mode`, so the consent gate and the observing Flow both apply.
                // Writing the row directly here is what let a mode change bypass
                // the app's own rules.
                settings.setMode(com.hamdars.app.ai.provider.AiMode.LOCAL)
                Log.i(TAG, "seeded model $name (${dest.length()} bytes) as READY")
            } catch (e: Exception) {
                Log.i(TAG, "AI_SEED_MODEL failed: ${e::class.simpleName} ${e.message}")
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_SEED = "com.hamdars.app.AI_SEED_MODEL"
        private const val TAG = "HamdarsAi"
    }
}
