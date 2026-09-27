package com.hamdars.app.ai

import com.hamdars.app.ai.advisor.StudyAdvisor
import com.hamdars.app.ai.history.AiHistoryRepository
import com.hamdars.app.ai.parse.TaskDraftParser
import com.hamdars.app.ai.parse.TaskDraftResult
import com.hamdars.app.ai.prompt.PromptTemplates
import com.hamdars.app.ai.provider.AiCapability
import com.hamdars.app.ai.provider.AiError
import com.hamdars.app.ai.provider.AiOutcome
import com.hamdars.app.ai.provider.AiProvider
import com.hamdars.app.ai.safety.AiSafetyPolicy
import com.hamdars.app.core.time.AppClock
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException

/** Result the UI renders (AI doc §7): the model draft merged over the rule-based draft. */
data class TaskDraftResultBundle(
    val ruleBased: TaskDraftResult.Parsed?,
    val aiRefined: TaskDraftResult.Parsed?,
    val aiError: AiError?,
)

/**
 * The ONLY AI entry point ViewModels see (AI execution doc §3.2). Handles the
 * fallback ladder: rule-based parse first (always available, instant), then —
 * if enabled — the AI refine pass. AI never touches Room or the scheduler.
 */
@Singleton
class AiAssistant @Inject constructor(
    private val provider: AiProvider,
    private val safety: AiSafetyPolicy,
    private val history: AiHistoryRepository,
    private val clock: AppClock,
) {

    /** Step 1: instant rule-based parse (PRD §8). Never fails hard. */
    fun ruleBasedParse(sentence: String): TaskDraftResult.Parsed? =
        com.hamdars.app.ai.parse.QuickAddParser.parse(sentence, clock.today())

    /**
     * Every task the sentence describes, in order.
     *
     * [ruleBasedParse] returns ONE draft, which silently dropped the rest: a
     * four-clause sentence produced four intents from the parser and the quick-add
     * bar showed only the first, so confirming created one task out of four and the
     * user had no way to see the other three were gone. This is the list the
     * stacked-drafts card renders.
     *
     * Built on the same `EnhancedPersianParser`, so the two paths cannot disagree
     * about what a sentence means: for a single clause this returns exactly what
     * [ruleBasedParse] returns, which is the regression the owner asked for.
     */
    fun ruleBasedParseAll(
        sentence: String,
        courseNames: List<String> = emptyList(),
    ): List<TaskDraftResult.Parsed> {
        val all = com.hamdars.app.ai.parse.EnhancedPersianParser
            .parseComplexCommand(sentence, clock.today(), courseNames)
            .actions
            .mapNotNull { it.draft }
        if (all.isNotEmpty()) return all
        // The complex parser found nothing usable; fall back to the quick-add
        // parser so behaviour for a plain sentence is unchanged.
        return listOfNotNull(ruleBasedParse(sentence))
    }

    /**
     * Step 2: optional AI refine. Cancellable (caller scope), timeout-bound,
     * logged to ai_history, and the payload is policy-audited before send.
     */
    suspend fun refineWithAi(
        sentence: String,
        courseNames: List<String>,
    ): TaskDraftResultBundle {
        val rule = ruleBasedParse(sentence)
        val trimmed = safety.sanitizeInput(sentence)
            ?: return TaskDraftResultBundle(rule, null, AiError.BlockedByPolicy)

        // Privacy toggle, read from storage: course names leave the device only
        // when the user allowed it (consent dialog, REBUILD §5.3).
        val allowedNames = safety.outgoingCourseNames(courseNames)
        val systemPrompt = PromptTemplates.nlTaskParse(clock.today())
        val userPrompt = PromptTemplates.nlTaskParseUser(trimmed, allowedNames)
        val request = com.hamdars.app.ai.provider.AiRequest(
            capability = AiCapability.NL_TASK_PARSE,
            systemPrompt = systemPrompt,
            userPrompt = userPrompt,
            maxTokens = 512,
            temperature = 0.2,
            timeoutMs = 60_000,
        )
        val started = nowMs()
        val outcome = try {
            provider.complete(request)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AiOutcome.Failure(AiError.Network)
        }
        val elapsed = nowMs() - started
        // The injected provider is the router, whose .mode throws by design —
        // resolve the active mode for the telemetry label instead.
        val modeName = (provider as? com.hamdars.app.ai.provider.AiRouter)?.activeMode()?.name
            ?: provider.mode.name
        when (outcome) {
            is AiOutcome.Success -> {
                history.record("NL_TASK_PARSE", modeName, userPrompt, true, null, elapsed)
                val refined = TaskDraftParser.parse(outcome.text, clock.today())
                val merged = merge(rule, refined as? TaskDraftResult.Parsed)
                return TaskDraftResultBundle(rule, merged, null)
            }
            is AiOutcome.Failure -> {
                history.record("NL_TASK_PARSE", modeName, userPrompt, false, outcome.error::class.simpleName, elapsed)
                return TaskDraftResultBundle(rule, null, outcome.error)
            }
        }
    }

    /**
     * Study advisor: free-text progress analysis over the course schedule.
     *
     * The caller hands over structured snapshots and this method owns the
     * outgoing payload, because the payload IS the privacy boundary: a
     * prebuilt context string would let any caller bypass the
     * `sendCourseNames` toggle, which is exactly the hole that let course
     * names go out unconditionally until 2026-09-27. With the toggle off we
     * return [AiError.BlockedByPolicy] *without calling the provider at
     * all* — the caller answers with [StudyAdvisor.fallbackSummary], which
     * never leaves the device.
     *
     * Returns (text, error); text is null on failure and the caller falls
     * back to the rule summary. Nothing is saved.
     */
    suspend fun adviseStudy(
        courses: List<StudyAdvisor.CourseSnapshot>,
        totalMinutes7d: Int,
        todayFa: String,
    ): Pair<String?, AiError?> {
        if (!safety.courseNamesAllowed()) return null to AiError.BlockedByPolicy
        val context = StudyAdvisor.buildContext(
            courses = courses,
            totalMinutes7d = totalMinutes7d,
            todayFa = todayFa,
            includeCourseNames = true,
        )
        return sendStudyContext(context)
    }

    /** The actual send path: sanitize, build the request, record, map the outcome. */
    private suspend fun sendStudyContext(context: String): Pair<String?, AiError?> {
        val trimmed = safety.sanitizeInput(context, maxChars = 4000)
            ?: return null to AiError.BlockedByPolicy
        val request = com.hamdars.app.ai.provider.AiRequest(
            capability = AiCapability.STUDY_ADVISOR,
            systemPrompt = PromptTemplates.studyAdvisor(),
            userPrompt = trimmed,
            maxTokens = 1024,
            temperature = 0.7,
            timeoutMs = 90_000,
        )
        val started = nowMs()
        val outcome = try {
            provider.complete(request)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AiOutcome.Failure(AiError.Network)
        }
        val elapsed = nowMs() - started
        val modeName = (provider as? com.hamdars.app.ai.provider.AiRouter)?.activeMode()?.name
            ?: provider.mode.name
        return when (outcome) {
            is AiOutcome.Success -> {
                history.record("STUDY_ADVISOR", modeName, trimmed, true, null, elapsed)
                val text = outcome.text.trim().takeIf { it.isNotEmpty() }
                if (text != null) text to null
                else null to AiError.MalformedResponse
            }
            is AiOutcome.Failure -> {
                history.record("STUDY_ADVISOR", modeName, trimmed, false, outcome.error::class.simpleName, elapsed)
                null to outcome.error
            }
        }
    }

    /** AI fills what the rule-based pass missed; rule-based values are the floor. */
    internal fun merge(
        rule: TaskDraftResult.Parsed?,
        ai: TaskDraftResult.Parsed?,
    ): TaskDraftResult.Parsed? = mergeDrafts(rule, ai)

    companion object {
        /**
         * Pure merge (unit-testable without an instance). Rule-based values
         * are the floor — including dueAt: on-device runs proved small models
         * hallucinate dates (2025, 2647) while the rule parser nails them.
         */
        internal fun mergeDrafts(
            rule: TaskDraftResult.Parsed?,
            ai: TaskDraftResult.Parsed?,
        ): TaskDraftResult.Parsed? {
            if (ai == null) return null
            if (rule == null) return ai
            return ai.copy(
                title = rule.title.ifBlank { ai.title },
                type = rule.type ?: ai.type,
                dueAt = rule.dueAt ?: ai.dueAt,
                priority = rule.priority ?: ai.priority,
                estimateMinutes = rule.estimateMinutes ?: ai.estimateMinutes,
            )
        }
    }
}

/** Monotonic elapsed clock (JVM-compatible; satisfies the B1 no-wall-clock policy). */
private fun nowMs(): Long = System.nanoTime() / 1_000_000
