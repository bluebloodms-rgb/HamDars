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
) : ViewModel() {

    data class Ui(
        val aiOn: Boolean = false,
        val busy: Boolean = false,
        val parsed: TaskDraftResult.Parsed? = null,
        val aiError: String? = null,
    )

    private val _parsed = kotlinx.coroutines.flow.MutableStateFlow<TaskDraftResult.Parsed?>(null)
    private val _busy = kotlinx.coroutines.flow.MutableStateFlow(false)
    private val _aiError =
        kotlinx.coroutines.flow.MutableStateFlow<com.hamdars.app.ai.provider.AiError?>(null)

    val ui = combine(
        settings.observeMode(), _parsed, _busy, _aiError,
    ) { mode, parsed, busy, err ->
        Ui(aiOn = mode != AiMode.NONE, busy = busy, parsed = parsed, aiError = err?.let {
            com.hamdars.app.ui.screens.ai.errorFa(it)
        })
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), Ui())

    private var job: Job? = null
    private val _suggestionId = kotlinx.coroutines.flow.MutableStateFlow<Long?>(null)

    /** The PENDING suggestion backing the visible preview (null once decided). */
    val suggestionId: kotlinx.coroutines.flow.StateFlow<Long?> = _suggestionId

    /** Instant rule-based parse on every keystroke-safe submit. */
    fun parseNow(sentence: String) {
        _aiError.value = null
        val parsed = assistant.ruleBasedParse(sentence)
        _parsed.value = parsed
        trackSuggestion(parsed, "RULE")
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
        _suggestionId.value = null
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
