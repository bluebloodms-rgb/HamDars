package com.hamdars.app.debug

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.hamdars.app.ai.AiAssistant
import com.hamdars.app.ai.parse.EnhancedPersianParser
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.CourseDao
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
 *
 * Also logs the complex-sentence parse under the ENHANCED tag, which needs no
 * provider and so reports even with the AI off.
 */
@AndroidEntryPoint
class AiSelfTestReceiver : BroadcastReceiver() {

    @Inject lateinit var assistant: AiAssistant
    @Inject lateinit var courseDao: CourseDao
    @Inject lateinit var clock: AppClock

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
                // The complex-sentence parser is pure and needs no provider, so
                // it is reported even when the AI is off -- that is the whole
                // point of it. Course names come from the DB so the on-device
                // output shows real fuzzy matching.
                val courses = runCatching { courseDao.allOrdered() }
                    .getOrDefault(emptyList())
                    .map { it.name }
                val enhanced = runCatching {
                    EnhancedPersianParser.parseComplexCommand(text, clock.today(), courses)
                }.getOrNull()
                Log.i(
                    TAG,
                    "ENHANCED actions=${enhanced?.actions?.size} question=${enhanced?.question} " +
                        "detail=${enhanced?.actions?.joinToString(" | ") { a ->
                            "[${a.intent} conf=${a.confident} course=${a.courseName} " +
                                "title=${a.draft?.title} due=${a.draft?.dueAt} " +
                                "pri=${a.draft?.priority} est=${a.draft?.estimateMinutes} " +
                                "type=${a.draft?.type}]"
                        }}",
                )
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
