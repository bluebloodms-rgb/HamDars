package com.hamdars.app.ui.screens.ai

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.hilt.navigation.compose.hiltViewModel
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.ai.AiAssistant
import com.hamdars.app.ai.TaskDraftResultBundle
import com.hamdars.app.ai.parse.TaskDraftResult
import com.hamdars.app.ai.provider.AiMode
import com.hamdars.app.ai.settings.AiSettingsRepository
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.CourseDao
import com.hamdars.app.ui.kit.InlineError
import com.hamdars.app.ui.screens.tasks.priorityLabel
import com.hamdars.app.ui.screens.tasks.taskTypeLabel
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import javax.inject.Inject

/**
 * Smart quick-add bar ViewModel (AI execution doc §7).
 * Always-on rule-based parse (PRD §8) → instant editable draft;
 * optional AI refine behind the AI mode switch, cancellable.
 * NOTHING is saved until the user confirms in the Task form.
 */
@HiltViewModel
class QuickAddViewModel @Inject constructor(
    private val assistant: AiAssistant,
    private val settings: AiSettingsRepository,
    private val courseDao: CourseDao,
    private val clock: AppClock,
    private val history: com.hamdars.app.ai.history.AiHistoryRepository,
    private val taskService: com.hamdars.app.service.TaskService,
    private val courseDaoForLookup: CourseDao = courseDao,
) : ViewModel() {

    data class Ui(
        val aiOn: Boolean = false,
        val busy: Boolean = false,
        /** The first draft, kept for the single-clause case and the refine path. */
        val parsed: TaskDraftResult.Parsed? = null,
        /** Every draft the sentence described, with the user's ticks (Phase 2). */
        val stack: StackedDrafts = StackedDrafts(),
        val aiError: String? = null,
        /** Persian message for a failed batch; null when the last one succeeded. */
        val batchError: String? = null,
        val creating: Boolean = false,
        /** Row ids created by the last successful confirm. */
        val createdIds: List<Long> = emptyList(),
    )

    private val _parsed = kotlinx.coroutines.flow.MutableStateFlow<TaskDraftResult.Parsed?>(null)
    private val _stack = kotlinx.coroutines.flow.MutableStateFlow(StackedDrafts())
    private val _batchError = kotlinx.coroutines.flow.MutableStateFlow<String?>(null)
    private val _creating = kotlinx.coroutines.flow.MutableStateFlow(false)
    private val _createdIds = kotlinx.coroutines.flow.MutableStateFlow<List<Long>>(emptyList())
    private val _busy = kotlinx.coroutines.flow.MutableStateFlow(false)
    private val _aiError =
        kotlinx.coroutines.flow.MutableStateFlow<com.hamdars.app.ai.provider.AiError?>(null)

    val ui = combine(
        settings.observeMode(), _parsed, _busy, _aiError, _stack, _batchError, _creating,
        _createdIds,
    ) { values ->
        @Suppress("UNCHECKED_CAST")
        val a = values[0] as AiMode
        val parsed = values[1] as TaskDraftResult.Parsed?
        val busy = values[2] as Boolean
        val err = values[3] as com.hamdars.app.ai.provider.AiError?
        val stack = values[4] as StackedDrafts
        val batchError = values[5] as String?
        val creating = values[6] as Boolean
        val created = values[7] as List<Long>
        Ui(
            aiOn = a != AiMode.NONE,
            busy = busy,
            parsed = parsed,
            stack = stack,
            aiError = err?.let { com.hamdars.app.ui.screens.ai.errorFa(it) },
            batchError = batchError,
            creating = creating,
            createdIds = created,
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Ui())

    private var job: Job? = null
    private val _suggestionId = kotlinx.coroutines.flow.MutableStateFlow<Long?>(null)

    /** The PENDING suggestion backing the visible preview (null once decided). */
    val suggestionId: kotlinx.coroutines.flow.StateFlow<Long?> = _suggestionId

    /**
     * Instant rule-based parse, filling the whole stack.
     *
     * The stack is rebuilt from scratch every time, which is also what re-checks
     * every row: a fresh parse means a fresh sentence, and carrying ticks across
     * two different sentences would silently apply an old selection to new text.
     */
    fun parseNow(sentence: String) {
        _aiError.value = null
        _batchError.value = null
        _createdIds.value = emptyList()
        val first = assistant.ruleBasedParse(sentence)
        _parsed.value = first
        // The course list only refines which draft gets a course dot, so a failed
        // read must not block the card; the sentence still parses.
        viewModelScope.launch {
            val courses = runCatching { courseDao.allOrdered().map { it.name } }
                .getOrDefault(emptyList())
            val all = assistant.ruleBasedParseAll(sentence, courses)
            if (_parsed.value == first) {
                _stack.value = StackedDrafts.of(all)
            }
        }
        trackSuggestion(first, "RULE")
    }

    /** Ticking or unticking one stacked row. */
    fun toggleDraft(index: Int) {
        _stack.value = _stack.value.toggle(index)
    }

    /** Optional AI refine pass (cancellable, timeout-bound in the router). */
    fun refine(sentence: String) {
        job?.cancel()
        _busy.value = true
        _aiError.value = null
        job = viewModelScope.launch {
            try {
                val courses = courseDao.allOrdered().map { it.name }
                val bundle: TaskDraftResultBundle = assistant.refineWithAi(sentence, courses)
                val refined = bundle.aiRefined ?: bundle.ruleBased
                _parsed.value = refined
                // The AI refine returns a single refined draft, so the stack keeps
                // one row rather than pretending the other clauses were refined.
                _stack.value = StackedDrafts.of(listOfNotNull(refined))
                _aiError.value = bundle.aiError
                if (bundle.aiRefined != null) trackSuggestion(refined, "AI")
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: Exception) {
                _parsed.value = assistant.ruleBasedParse(sentence)
            } finally {
                _busy.value = false
            }
        }
    }

    fun cancel() {
        job?.cancel()
        _busy.value = false
    }

    fun clear() {
        job?.cancel()
        _busy.value = false
        _parsed.value = null
        _aiError.value = null
        _stack.value = StackedDrafts()
        _batchError.value = null
        _creating.value = false
        _createdIds.value = emptyList()
        _suggestionId.value = null
    }

    /**
     * Applies every **ticked** draft in ONE transaction.
     *
     * All-or-the-checked is [TaskService.createTasks]'s job, not this function's:
     * it either returns the ids of every selected draft or it has written nothing
     * and thrown. This method's own job is to turn that into something the user can
     * read — a Persian message and, on success, a log entry per created task so the
     * `ai_suggestions` trail stays truthful about what happened to the batch.
     *
     * Nothing is applied when no row is ticked, and that is reported as its own
     * case rather than as a silent no-op.
     */
    fun confirmStacked() {
        if (_creating.value) return
        val stack = _stack.value
        val selected = stack.selected
        if (selected.isEmpty()) {
            _batchError.value = when (stack.checked.isEmpty() && stack.isAllChecked) {
                true -> "هیچ موردی انتخاب نشده"
                else -> "همهٔ موارد از انتخاب خارج شدند؛ دست‌کم یکی را انتخاب کن"
            }
            return
        }
        _creating.value = true
        _batchError.value = null
        val pending = _suggestionId.value
        viewModelScope.launch {
            try {
                val courseIds = runCatching { courseDaoForLookup.allOrdered().associateBy { it.name } }
                    .getOrDefault(emptyMap())
                val drafts = selected.map { p ->
                    com.hamdars.app.service.TaskDraft(
                        title = p.title,
                        type = p.type ?: com.hamdars.app.core.model.TaskType.OTHER,
                        courseId = p.courseName?.let { courseIds[it]?.id },
                        dueAt = p.dueAt ?: clock.now(),
                        priority = p.priority ?: com.hamdars.app.core.model.TaskPriority.MEDIUM,
                        estimateMinutes = p.estimateMinutes ?: 60,
                    )
                }
                val ids = taskService.createTasks(drafts)
                _createdIds.value = ids
                // The suggestion becomes ACCEPTED with the FIRST created id: the log
                // column holds one id, and the batch is one user decision.
                pending?.let { sid ->
                    if (history.suggestionStatus(sid) == "PENDING") {
                        history.markAccepted(sid, ids.first())
                    }
                }
                _suggestionId.value = null
                _parsed.value = null
                _stack.value = StackedDrafts()
            } catch (e: kotlinx.coroutines.CancellationException) {
                throw e
            } catch (e: IllegalArgumentException) {
                // The service refused the batch and wrote nothing.
                _batchError.value = e.message ?: "این موارد ذخیره نشد"
            } catch (e: Exception) {
                // Already rolled back by createTasks, so the user is told the truth
                // rather than left with a half-applied batch.
                _batchError.value = "ذخیره نشد؛ هیچ‌کدام ثبت نشد"
            } finally {
                _creating.value = false
            }
        }
    }

    /**
     * Every shown draft is logged as a PENDING ai_suggestion (§7/§9). A superseded
     * preview is DISMISSED so the log stays truthful. Decisions (ACCEPTED with the
     * created task id, REJECTED, DISMISSED) land in [formSaved], [userRejected] and
     * [formDismissed] — never silently.
     */
    private fun trackSuggestion(parsed: TaskDraftResult.Parsed?, source: String) {
        viewModelScope.launch {
            _suggestionId.value?.let { prev ->
                if (history.suggestionStatus(prev) == "PENDING") history.markDismissed(prev)
            }
            _suggestionId.value = parsed?.let {
                history.addSuggestion("NL_TASK_PARSE", suggestionPayload(it, source))
            }
        }
    }

    /** «بی‌خیال» on the preview: the suggestion is REJECTED, nothing is saved. */
    fun userRejected() {
        viewModelScope.launch {
            _suggestionId.value?.let {
                if (history.suggestionStatus(it) == "PENDING") history.markRejected(it)
            }
            clear()
        }
    }

    /** Prefilled form saved: ACCEPTED with the created task id (PENDING only). */
    fun formSaved(suggestionId: Long?, taskId: Long) {
        if (suggestionId == null) return
        viewModelScope.launch {
            if (history.suggestionStatus(suggestionId) == "PENDING") {
                history.markAccepted(suggestionId, taskId)
            }
            if (_suggestionId.value == suggestionId) _suggestionId.value = null
        }
    }

    /** Prefilled form dismissed without saving: DISMISSED (PENDING only). */
    fun formDismissed(suggestionId: Long?) {
        if (suggestionId == null) return
        viewModelScope.launch {
            if (history.suggestionStatus(suggestionId) == "PENDING") {
                history.markDismissed(suggestionId)
            }
            if (_suggestionId.value == suggestionId) _suggestionId.value = null
        }
    }

    companion object {
        /** Minimal stable payload: editable draft fields only, no raw prompt text. */
        fun suggestionPayload(p: TaskDraftResult.Parsed, source: String): String =
            com.google.gson.Gson().toJson(
                mapOf(
                    "source" to source,
                    "title" to p.title,
                    "type" to p.type?.name,
                    "dueAt" to p.dueAt?.toString(),
                    "priority" to p.priority?.name,
                    "estimateMinutes" to p.estimateMinutes,
                    "courseName" to p.courseName,
                ),
            )
    }
}
