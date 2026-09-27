package com.hamdars.app.ai.agent

import com.google.gson.JsonObject

/**
 * The outcome of a tool call.
 *
 * Note what is *absent*: there is no free-floating `RequiresConfirmation` on a
 * result the UI might choose to ignore. A mutating tool ALWAYS returns
 * [RequiresConfirmation] from [AiAgentExecutor.propose] and cannot be committed
 * any other way — the two phases are separate calls, so "did the user agree?"
 * is a fact about which method ran, not a boolean a caller can forget to check.
 */
sealed class ActionResult {
    /** A read succeeded. [data] is flat text pairs, already Persian-formatted. */
    data class Success(val message: String, val data: List<Pair<String, String>> = emptyList()) : ActionResult()

    /** A mutation was prepared and is waiting for the user. Nothing has changed. */
    data class RequiresConfirmation(val action: AiAction) : ActionResult()

    /** The call could not proceed. [kind] is what the UI needs, not just prose. */
    data class Error(val message: String, val kind: ErrorKind) : ActionResult()
}

/** Why a call failed, so the UI can react rather than just print. */
enum class ErrorKind {
    /** A required parameter was missing or unparseable. */
    BAD_PARAMS,

    /** The referenced row does not exist. */
    NOT_FOUND,

    /** The service refused it — this is the Persian error the service returned. */
    REJECTED,

    /** Anything unexpected. The message is safe to show; the cause is not. */
    UNEXPECTED,
}

/**
 * A prepared-but-not-performed mutation.
 *
 * [params] is kept verbatim so the confirmation UI can show the user exactly
 * what was proposed, and so [AiAgentExecutor.confirm] acts on the same values
 * the user saw rather than re-deriving them.
 */
data class AiAction(
    val tool: AiTool,
    val params: JsonObject,
    /** One Persian line: «کار «گزارش کار» ساخته می‌شود». Shown in the dialog. */
    val summary: String,
    /** Mirrors [ToolSpec.destructive] — the UI must make this visually distinct. */
    val destructive: Boolean,
    /** The `ai_suggestions` row, so ACCEPTED/REJECTED can be recorded exactly once. */
    val suggestionId: Long,
)
