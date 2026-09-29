package com.hamdars.app.ai.provider

/**
 * AI layer contracts (AI Phase — execution doc §3).
 *
 * Ground rules (non-negotiable):
 * - AI suggests; the user decides. Nothing is saved without explicit user action.
 * - Providers receive strings and return strings — they can NEVER inject Room,
 *   AppClock, or any repository. Context (course names, today's Jalali date) is
 *   baked into the prompt as plain text by AiAssistant/PromptBuilder.
 * - Default mode is NONE (fully offline behavior, AI hidden in the UI).
 */

/** Where inference happens. */
enum class AiMode { NONE, LOCAL, REMOTE }

/** Registered AI features (AI Phase MVP registers only NL_TASK_PARSE). */
enum class AiCapability { NL_TASK_PARSE, TASK_BREAKDOWN, PLAN_SUGGEST, WEEKLY_INSIGHT, STUDY_ADVISOR, CHAT }

/** One inference request. Pure data — no Android types. */
data class AiRequest(
    val capability: AiCapability,
    val systemPrompt: String,
    val userPrompt: String,
    val maxTokens: Int = 512,
    val temperature: Double = 0.2,
    val timeoutMs: Long = 60_000,
)

/** All failure kinds mapped to Persian messages in the UI (AI doc §5.3). */
sealed class AiError {
    object NotConfigured : AiError()
    object ModelNotLoaded : AiError()
    object Oom : AiError()
    object Timeout : AiError()
    object Network : AiError()
    /**
     * A TLS/certificate failure. Split from [Network] on 2026-09-29: "the
     * certificate did not check out" and "your network is down" send the user to
     * completely different places, and collapsing them costs an hour of debugging a
     * router that was never the problem.
     */
    object Tls : AiError()
    object BadEndpoint : AiError()

    /**
     * The endpoint answered with a 3xx. Redirects are deliberately NOT
     * followed (the Authorization header must never reach another host), so
     * this is a distinct, actionable error: the user typed an address that
     * moved and must enter the final one.
     */
    object Redirected : AiError()

    object Auth : AiError()
    object RateLimited : AiError()
    object Server : AiError()
    /**
     * The configured proxy could not be reached or refused the request. Distinct
     * from [Network] because the fix is different: the endpoint may be perfect
     * and the user is looking at the wrong box.
     */
    object Proxy : AiError()

    object MalformedResponse : AiError()
    object BlockedByPolicy : AiError()
    object Cancelled : AiError()
}

sealed class AiOutcome {
    data class Success(val text: String, val elapsedMs: Long) : AiOutcome()
    data class Failure(val error: AiError) : AiOutcome()
}
