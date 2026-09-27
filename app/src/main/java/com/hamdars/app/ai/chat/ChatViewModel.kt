package com.hamdars.app.ai.chat

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.hamdars.app.ai.agent.AiAction
import com.hamdars.app.ai.agent.AiAgentExecutor
import com.hamdars.app.ai.agent.AiTool
import com.hamdars.app.ai.agent.ActionResult
import com.hamdars.app.ai.agent.ToolRegistry
import com.hamdars.app.ai.parse.EnhancedPersianParser
import com.hamdars.app.ai.parse.ParsedIntent
import com.hamdars.app.ai.prompt.PromptTemplates
import com.hamdars.app.ai.provider.AiCapability
import com.hamdars.app.ai.provider.AiError
import com.hamdars.app.ai.provider.AiOutcome
import com.hamdars.app.ai.provider.AiProvider
import com.hamdars.app.ai.safety.AiSafetyPolicy
import com.hamdars.app.ai.settings.AiSettingsRepository
import com.hamdars.app.core.format.PersianDigits
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.CourseDao
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import java.time.format.DateTimeFormatter

/**
 * The chat screen's state.
 *
 * Two rules shape everything here:
 *
 *  1. **The model never runs the app.** A sentence is parsed by
 *     [EnhancedPersianParser] (pure, no provider), mapped to a tool, and
 *     `propose`d — which writes a PENDING suggestion and returns. The card in the
 *     conversation is a *proposal*; nothing is created until the user presses
 *     «انجام بده», and even then the exactly-once gate in `AiActionExecutor`
 *     applies.
 *  2. **The model is only asked to talk when there is nothing to do.** A sentence
 *     that yields a tool call never reaches the provider. So the app's structured
 *     parsing — which is rule-based, Persian, and offline — stays the authority on
 *     what will happen, and the model's only job is conversation.
 */
@HiltViewModel
class ChatViewModel @Inject constructor(
    private val agent: AiAgentExecutor,
    private val provider: AiProvider,
    private val safety: AiSafetyPolicy,
    private val settings: AiSettingsRepository,
    private val courseDao: CourseDao,
    private val clock: AppClock,
) : ViewModel() {

    private companion object {
        const val MAX_MESSAGES = 80
        val ISO: DateTimeFormatter = DateTimeFormatter.ISO_LOCAL_DATE_TIME
        val TIME: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")
    }

    private val _messages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val messages: StateFlow<List<ChatMessage>> = _messages.asStateFlow()

    private val _availability = MutableStateFlow<ChatAvailability>(ChatAvailability.Unavailable(ChatReason.MODE_OFF))
    val availability: StateFlow<ChatAvailability> = _availability.asStateFlow()

    private val _busy = MutableStateFlow(false)
    val busy: StateFlow<Boolean> = _busy.asStateFlow()

    private var nextId = 1L

    init {
        viewModelScope.launch { refreshAvailability() }
    }

    /**
     * Chat needs a server. Checked rather than assumed, because the AI mode can
     * change while the screen is open and a chat that silently stops working is
     * worse than one that says why.
     */
    suspend fun refreshAvailability() {
        _availability.value = when (settings.mode()) {
            com.hamdars.app.ai.provider.AiMode.REMOTE -> {
                val c = settings.remoteConfig()
                if (c.baseUrl.isBlank() || c.model.isBlank()) {
                    ChatAvailability.Unavailable(ChatReason.NOT_CONFIGURED)
                } else {
                    ChatAvailability.Available
                }
            }
            com.hamdars.app.ai.provider.AiMode.LOCAL ->
                ChatAvailability.Unavailable(ChatReason.MODE_LOCAL)
            else -> ChatAvailability.Unavailable(ChatReason.MODE_OFF)
        }
    }

    fun send(raw: String) {
        val text = raw.trim()
        if (text.isEmpty() || _busy.value) return
        if (_availability.value !is ChatAvailability.Available) return

        append(ChatMessage.Said(nextId++, fromUser = true, text = text, stamp = stamp()))
        _busy.value = true

        viewModelScope.launch {
            try {
                val sanitized = safety.sanitizeInput(text)
                if (sanitized == null) {
                    append(ChatMessage.Failed(nextId++, "پیام قابل ارسال نیست"))
                    return@launch
                }
                val proposals = proposeFrom(sanitized)
                if (proposals.isNotEmpty()) {
                    proposals.forEach { append(it) }
                    // A sentence that carries a task does not also need a chat
                    // reply: the card is the answer, and a second message saying
                    // "ok, I made a task" is noise.
                } else {
                    replyTo(sanitized)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                append(ChatMessage.Failed(nextId++, "نشد؛ دوباره بزن"))
            } finally {
                _busy.value = false
            }
        }
    }

    /** Parses, maps and proposes. Returns the cards, or empty for a plain question. */
    private suspend fun proposeFrom(text: String): List<ChatMessage> {
        val parsed = EnhancedPersianParser.parseComplexCommand(text, clock.today(), courseNames())
        val out = mutableListOf<ChatMessage>()
        for (action in parsed.actions) {
            if (action.intent == ParsedIntent.QUESTION) continue
            val call = agent.toResolvedToolCall(action) ?: continue
            when (val r = agent.propose(call.tool, call.params)) {
                is ActionResult.RequiresConfirmation -> out += card(call.tool, r.action)
                is ActionResult.Error -> out += ChatMessage.Failed(nextId++, r.message)
                is ActionResult.Success -> Unit
            }
        }
        return out
    }

    private fun card(tool: AiTool, action: AiAction): ChatMessage.Proposal =
        ChatMessage.Proposal(
            id = nextId++,
            action = action,
            what = ToolRegistry.spec(tool).title,
            chips = chipsFor(action),
        )

    /** Formatting lives in [ChatFormat] so it is testable without a DI graph. */
    internal fun chipsFor(action: AiAction): List<Pair<String, String>> = ChatFormat.chips(action)

    /** Asks the model to talk. Only reached when nothing could be proposed. */
    private suspend fun replyTo(text: String) {
        val history = _messages.value
            .filterIsInstance<ChatMessage.Said>()
            .takeLast(PromptTemplates.HISTORY_TURNS)
            .map { (if (it.fromUser) "user" else "assistant") to it.text }
        val request = com.hamdars.app.ai.provider.AiRequest(
            capability = AiCapability.CHAT,
            systemPrompt = PromptTemplates.chat(clock.today()),
            userPrompt = PromptTemplates.chatUser(text, history),
            maxTokens = 220,
            // A little freedom: a parser at 0.2 is right, a conversation is not.
            temperature = 0.6,
            timeoutMs = 45_000,
        )
        _messages.value = _messages.value + ChatMessage.Thinking
        val outcome = try {
            provider.complete(request)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            AiOutcome.Failure(AiError.Network)
        }
        _messages.value = _messages.value.filterNot { it is ChatMessage.Thinking }
        when (outcome) {
            is AiOutcome.Success -> {
                val said = outcome.text.trim().takeIf { it.isNotEmpty() }
                append(
                    ChatMessage.Said(
                        id = nextId++,
                        fromUser = false,
                        text = said ?: "نتوانستم جواب بدوم.",
                        stamp = stamp(),
                    ),
                )
            }
            is AiOutcome.Failure -> append(ChatMessage.Failed(nextId++, errorFa(outcome.error)))
        }
    }

    // ---- the three buttons on a card ---------------------------------------

    /** «انجام بده» — the only path that changes data, and still exactly once. */
    fun accept(message: ChatMessage.Proposal) {
        if (message.state != ChatMessage.Proposal.State.Pending) return
        _busy.value = true
        viewModelScope.launch {
            val r = agent.confirm(message.action)
            mark(message.id) {
                when (r) {
                    is ActionResult.Success -> it.copy(state = ChatMessage.Proposal.State.Done)
                    else -> it.copy(state = ChatMessage.Proposal.State.Failed)
                }
            }
            if (r is ActionResult.Error) append(ChatMessage.Failed(nextId++, r.message))
            _busy.value = false
        }
    }

    /** «بی‌خیال» — nothing was performed; the row is marked REJECTED. */
    fun decline(message: ChatMessage.Proposal) {
        if (message.state != ChatMessage.Proposal.State.Pending) return
        viewModelScope.launch {
            agent.decline(message.action)
            mark(message.id) { it.copy(state = ChatMessage.Proposal.State.Declined) }
        }
    }

    /**
     * «ویرایش» — hand the proposal to the existing task form, prefilled, and let
     * the form's own save path commit it. The card is marked Edited rather than
     * Done, because nothing has happened yet: the row is still PENDING and will
     * be decided by the form, exactly as a quick-add draft is.
     */
    fun edit(message: ChatMessage.Proposal) {
        if (message.state != ChatMessage.Proposal.State.Pending) return
        mark(message.id) { it.copy(state = ChatMessage.Proposal.State.Edited) }
        _editRequests.value = message
    }

    private val _editRequests = MutableStateFlow<ChatMessage.Proposal?>(null)
    val editRequests: StateFlow<ChatMessage.Proposal?> = _editRequests.asStateFlow()

    fun consumeEdit() {
        _editRequests.value = null
    }

    /**
     * The user's real course names, for the parser's fuzzy matching. A failure
     * here degrades to "no course matching", never to a crash: the task is still
     * created, just uncategorised and visible as such in the card.
     */
    private suspend fun courseNames(): List<String> = runCatching {
        courseDao.allOrdered().map { it.name }
    }.getOrDefault(emptyList())

    private fun append(message: ChatMessage) {
        _messages.value = (_messages.value + message).takeLast(MAX_MESSAGES)
    }

    private fun mark(id: Long, transform: (ChatMessage.Proposal) -> ChatMessage.Proposal) {
        _messages.value = _messages.value.map {
            if (it is ChatMessage.Proposal && it.id == id) transform(it) else it
        }
    }

    /** Persian wall clock from [AppClock] — never the system clock. */
    private fun stamp(): String = PersianDigits.toPersian(clock.now().format(TIME))

    private fun errorFa(e: AiError): String = when (e) {
        AiError.NotConfigured -> "تنظیم نشده"
        AiError.Timeout -> "مهلت تمام شد"
        AiError.Network -> "خطای شبکه"
        AiError.Proxy -> "پروکسی در دسترس نیست"
        AiError.Auth -> "کلید نامعتبر است"
        AiError.RateLimited -> "محدودیت نرخ"
        AiError.Server -> "خطای سرور"
        AiError.BadEndpoint -> "آدرس یا نام مدل درست نیست"
        AiError.Redirected -> "این آدرس منتقل می‌شود"
        AiError.MalformedResponse -> "پاسخ نامعتبر بود"
        AiError.BlockedByPolicy -> "توسط سیاست امنیتی رد شد"
        else -> "نشد؛ دوباره بزن"
    }
}
