package com.hamdars.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.hamdars.app.ai.AiAssistant
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * DEBUG-BUILDS-ONLY end-to-end AI probe (AI doc §12):
 *
 *   adb shell am broadcast -n com.hamdars.app/.debug.AiSelfTestReceiver \
 *     -a com.hamdars.app.AI_SELF_TEST --es text "فردا ساعت ۱۴ آزمون مدار دارم"
 *
 * Runs the full rule-based + AI-refine ladder and logs the outcome (never
 * saves anything). Release builds never include this receiver.
 */
@AndroidEntryPoint
class AiSelfTestReceiver : BroadcastReceiver() {

    @Inject lateinit var assistant: AiAssistant

    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != ACTION_SELF_TEST) return
        val text = intent.getStringExtra("text").orEmpty()
        if (text.isBlank()) {
            Log.w(TAG, "AI_SELF_TEST ignored: empty text")
            return
        }
        val pending = goAsync()
        CoroutineScope(Dispatchers.Default).launch {
            try {
                val rule = assistant.ruleBasedParse(text)
                val bundle = try {
                    assistant.refineWithAi(text, emptyList())
                } catch (e: Exception) {
                    Log.i(TAG, "refine threw ${e::class.simpleName}: ${e.message}")
                    null
                }
                Log.i(
                    TAG,
                    "SELF_TEST rule=$rule aiRefined=${bundle?.aiRefined} aiError=${bundle?.aiError}",
                )
            } catch (e: Exception) {
                Log.i(TAG, "SELF_TEST failed: ${e::class.simpleName} ${e.message}")
            } finally {
                pending.finish()
            }
        }
    }

    companion object {
        const val ACTION_SELF_TEST = "com.hamdars.app.AI_SELF_TEST"
        private const val TAG = "HamdarsAi"
    }
}
