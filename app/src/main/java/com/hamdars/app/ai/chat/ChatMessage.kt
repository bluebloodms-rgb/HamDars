package com.hamdars.app.ai.chat

import com.hamdars.app.ai.agent.AiAction

/**
 * One turn in the conversation.
 *
 * Deliberately **not** a Room entity. The app's `ai_history` invariant is that
 * only a SHA-256 digest of a prompt is ever stored, never its text
 * (`AiHistoryRetentionTest`), and persisting a whole conversation would break
 * that. It would also mean a migration and a `BACKUP_VERSION` bump while the
 * owner's gold backup v6 is still pending restore. So a chat lives for as long as
 * the process does, and re-opening the app starts a fresh one. If history is
 * wanted later it needs its own consent decision, not a side effect of a UI
 * screen.
 */
sealed class ChatMessage {
    /** Stable identity for list keys and for finding the card a button refers to. */
    abstract val id: Long

    data class Said(
        override val id: Long,
        val fromUser: Boolean,
        val text: String,
        /** Persian wall-clock, «۱۹:۲۸». */
        val stamp: String,
    ) : ChatMessage()

    /**
     * The agent's proposal, rendered inline in the conversation (mockup
     * `18-chat.html` → `.action-card`).
     *
     * Inline rather than in a dialog because the proposal is *part of the
     * conversation*: the user needs to see what they said, what came back, and
     * what is about to happen, together. A dialog covers all three.
     */
    data class Proposal(
        override val id: Long,
        val action: AiAction,
        /** «ایجاد زمان مطالعه» — the tool's Persian title. */
        val what: String,
        /** The parsed values as short chips, mockup `.parsed`. */
        val chips: List<Pair<String, String>>,
        /** Terminal states, so a decided card can no longer be acted on. */
        val state: State = State.Pending,
    ) : ChatMessage() {
        enum class State { Pending, Done, Declined, Edited, Failed }
    }

    /** «در حال پاسخ‌گویی…» with the mockup's three-dot animation. */
    data object Thinking : ChatMessage() {
        override val id: Long get() = THINKING_ID
    }

    /** A failure worth saying out loud, e.g. the endpoint is down. */
    data class Failed(override val id: Long, val text: String) : ChatMessage()

    companion object {
        /** Thinking is a singleton, so it needs no instance identity. */
        const val THINKING_ID = -1L
    }
}

/** Everything the chat screen needs to know about availability. */
sealed class ChatAvailability {
    /** Remote AI is on and an endpoint + key are configured. */
    data object Available : ChatAvailability()

    /**
     * Chat needs a server. The local model is single-shot task parsing, and the
     * round's locked decision is that chat is REMOTE-only: the proven on-device
     * model measures 43.3 s per turn at 2.07 GB resident, so the brief's
     * "chat < 3s local" is unreachable, and single-turn inference cannot hold a
     * conversation anyway.
     */
    data class Unavailable(val reason: ChatReason) : ChatAvailability()
}

enum class ChatReason {
    /** AI is off entirely. */
    MODE_OFF,

    /** On-device model only. */
    MODE_LOCAL,

    /** Remote selected but no endpoint or model configured yet. */
    NOT_CONFIGURED,
}
