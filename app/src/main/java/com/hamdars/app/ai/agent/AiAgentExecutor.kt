package com.hamdars.app.ai.agent

import com.google.gson.JsonObject
import com.hamdars.app.ai.parse.EnhancedPersianParser
import com.hamdars.app.ai.parse.ParsedAction
import com.hamdars.app.ai.parse.ParsedCommand
import com.hamdars.app.ai.parse.ParsedIntent
import com.hamdars.app.data.db.CourseDao
import com.hamdars.app.core.time.AppClock
import javax.inject.Inject
import javax.inject.Singleton

/**
 * The agent's single front door, mirroring how `AiAssistant` is the AI module's
 * only entry point.
 *
 * It takes a Persian sentence and returns what should happen, without ever
 * deciding to happen it: mutations come back as [ActionResult.RequiresConfirmation]
 * and stay there until the UI calls [confirm]. Reads come back answered.
 *
 * Parsing is [EnhancedPersianParser], which is pure and needs no provider — so
 * this whole class works with the AI off, which is the point of the round's
 * ordering.
 */
@Singleton
class AiAgentExecutor @Inject constructor(
    private val queries: AiQueryExecutor,
    private val actions: AiActionExecutor,
    private val courseDao: CourseDao,
    private val clock: AppClock,
) {

    /** Parses [text] and returns the actions it implies, unexecuted. */
    suspend fun interpret(text: String): ParsedCommand {
        val courseNames = runCatching { courseDao.allOrdered() }.getOrDefault(emptyList()).map { it.name }
        return EnhancedPersianParser.parseComplexCommand(text, clock.today(), courseNames)
    }

    /** Runs a read-only tool. Never mutates, so it never needs confirmation. */
    suspend fun runQuery(tool: AiTool, params: JsonObject): ActionResult = queries.run(tool, params)

    /**
     * Prepares a mutating tool. Performs nothing — see [AiActionExecutor.propose].
     * The returned [ActionResult.RequiresConfirmation] must be handed to
     * [confirm] by the UI to take effect.
     */
    suspend fun propose(tool: AiTool, params: JsonObject): ActionResult = actions.propose(tool, params)

    /** Performs a proposal the user has accepted. Exactly-once. */
    suspend fun confirm(action: AiAction): ActionResult = actions.confirm(action)

    /** Records that the user declined. Nothing was performed. */
    suspend fun decline(action: AiAction) = actions.decline(action)

    /**
     * Maps one parsed clause onto a tool + parameters, or null when the clause
     * is not something the agent can service.
     *
     * The mapping is explicit rather than clever: an agent that guesses which
     * tool a sentence means will eventually run the wrong one, and every tool
     * here except the reads mutates something.
     *
     * Pure, so it carries the course as a NAME. Use [toResolvedToolCall] before
     * proposing — see the note there.
     */
    fun toToolCall(parsed: ParsedAction): ToolCall? {
        val draft = parsed.draft ?: return null
        if (parsed.intent != ParsedIntent.CREATE_TASK) return null
        if (draft.title.isBlank()) return null
        val params = JsonObject().apply {
            addProperty("title", draft.title)
            draft.type?.let { addProperty("type", it.name) }
            // A course NAME is not a course ID. Resolving one into the other
            // needs the database, which this pure function does not have, so the
            // name travels in its own field rather than being faked as an id.
            draft.courseName?.let { addProperty("courseName", it) }
            draft.dueAt?.let { addProperty("dueAt", it.format(java.time.format.DateTimeFormatter.ISO_LOCAL_DATE_TIME)) }
            draft.priority?.let { addProperty("priority", it.name) }
            draft.estimateMinutes?.let { addProperty("estimateMinutes", it) }
        }
        return ToolCall(AiTool.CREATE_TASK, params)
    }

    /**
     * [toToolCall] plus the name→id resolution, which is what a caller must
     * actually propose.
     *
     * Without this the action commits with no course at all: the executor reads
     * `courseId`, the parser produces `courseName`, and a task silently lands
     * uncategorised — a data-quality bug the user would only notice weeks later.
     * An unresolvable name is dropped rather than guessed, leaving the task
     * uncategorised but visible in the confirmation dialog, which the user can
     * fix in one tap.
     */
    suspend fun toResolvedToolCall(parsed: ParsedAction): ToolCall? {
        val call = toToolCall(parsed) ?: return null
        val name = call.params.get("courseName")?.takeIf { !it.isJsonNull }?.asString ?: return call
        val id = runCatching {
            courseDao.allOrdered().firstOrNull { it.name == name }?.id
        }.getOrNull()
        call.params.remove("courseName")
        if (id != null) call.params.addProperty("courseId", id)
        return call
    }
}

/** A tool plus the parameters to run it with. */
data class ToolCall(val tool: AiTool, val params: JsonObject)
