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
    @Inject lateinit var agent: com.hamdars.app.ai.agent.AiAgentExecutor
    @Inject lateinit var history: com.hamdars.app.ai.history.AiHistoryRepository

    override fun onReceive(context: Context, intent: Intent) {
        // Clears agent proposals the user never acted on. Debug-only, and scoped
        // by capability so the user's own quick-add history is untouched.
        if (intent.action == ACTION_CLEAR_AGENT) {
            val pendingResult = goAsync()
            CoroutineScope(Dispatchers.Default).launch {
                val n = history.clearPendingForCapability("CREATE_TASK")
                Log.i(TAG, "AGENT cleared PENDING CREATE_TASK proposals")
                pendingResult.finish()
            }
            return
        }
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
                // The agent: interpret, map to a tool, and PROPOSE only. Propose
                // performs nothing, so this is safe to run against real data --
                // which is the whole point of pinning it on device.
                val agentOut = runCatching {
                    val parsed = agent.interpret(text)
                    parsed.actions.mapNotNull { a ->
                        val call = agent.toResolvedToolCall(a)
                        if (call == null) {
                            "no-tool(intent=${a.intent})"
                        } else {
                            val proposed = agent.propose(call.tool, call.params)
                            "tool=${call.tool} -> $proposed".take(300)
                        }
                    }
                }.getOrElse { listOf("agent failed: ${it::class.simpleName}") }
                Log.i(TAG, "AGENT " + agentOut.joinToString(" ;; "))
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
        const val ACTION_CLEAR_AGENT = "com.hamdars.app.AI_CLEAR_AGENT"
        private const val TAG = "HamdarsAi"
    }
}
