package com.hamdars.app.debug

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.hamdars.app.ai.agent.AiAction
import com.hamdars.app.ai.chat.ChatAvailability
import com.hamdars.app.ai.chat.ChatFormat
import com.hamdars.app.ai.chat.ChatMessage
import com.hamdars.app.ai.chat.ChatReason
import com.hamdars.app.ui.screens.chat.ChatContent
import com.hamdars.app.ui.theme.HamdarsTheme
import com.hamdars.app.ui.theme.Spacing
import com.google.gson.JsonObject

/**
 * DEBUG-BUILDS-ONLY host for the chat screen, with seeded messages.
 *
 *   adb shell am start -n com.hamdars.app/.debug.ChatPreviewActivity \
 *     --es state remote|local
 *
 * Exists because the real screen's REMOTE state requires accepting
 * «رضایت استفاده از راه دور» on the owner's behalf — a privacy decision that is
 * theirs (STATUS_FOR_REVIEW.md §4). The reference render of the bubbles and the
 * action card is the whole point of the mockup, and it cannot be obtained by
 * flipping a consent switch. Nothing here writes state: the buttons are inert.
 */
class ChatPreviewActivity : ComponentActivity() {

    private var remote by mutableStateOf(true)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        remote = intent?.getStringExtra("state") != "local"
        setContent {
            HamdarsTheme {
                Box(Modifier.fillMaxSize().padding(Spacing.S3)) {
                    ChatContent(
                        messages = if (remote) remoteThread() else localThread(),
                        availability = if (remote) {
                            ChatAvailability.Available
                        } else {
                            ChatAvailability.Unavailable(ChatReason.MODE_LOCAL)
                        },
                        busy = false,
                        onSend = { },
                        onAccept = { },
                        onEdit = { },
                        onDecline = { },
                        onBack = { finish() },
                        onOpenAiSettings = { finish() },
                    )
                }
            }
        }
    }

    /**
     * The mockup's own example, verbatim, plus a second decided card so the
     * terminal state is visible next to the pending one.
     */
    private fun remoteThread(): List<ChatMessage> {
        val asked = AiAction(
            tool = com.hamdars.app.ai.agent.AiTool.CREATE_TASK,
            params = JsonObject().apply {
                addProperty("title", "گزارش کار آزمایشگاه الکترونیک")
                addProperty("courseName", "الکترونیک ۱")
                addProperty("dueAt", "2026-09-28T18:00")
                addProperty("estimateMinutes", 50)
                addProperty("type", "LAB_REPORT")
            },
            summary = "کار ساخته می‌شود",
            destructive = false,
            suggestionId = 1L,
        )
        return listOf(
            ChatMessage.Said(
                id = 1,
                fromUser = true,
                text = "برای فردا ساعت ۱۸، پنجاه دقیقه برای خوندن گزارش کار آزمایشگاه الکترونیک برام زمان مطالعه بذار.",
                stamp = "۱۹:۲۸",
            ),
            ChatMessage.Said(
                id = 2,
                fromUser = false,
                text = "متوجه شدم. می‌خوام یک زمان مطالعه برای گزارش کار آزمایشگاه الکترونیک بسازم.",
                stamp = "۱۹:۲۸",
            ),
            ChatMessage.Proposal(
                id = 3,
                action = asked,
                what = "ساخت کار",
                chips = ChatFormat.chips(asked),
            ),
            ChatMessage.Said(
                id = 4,
                fromUser = true,
                text = "انجام بده.",
                stamp = "۱۹:۲۹",
            ),
            ChatMessage.Proposal(
                id = 5,
                action = asked.copy(suggestionId = 2L),
                what = "ساخت کار",
                chips = ChatFormat.chips(asked),
                state = ChatMessage.Proposal.State.Done,
            ),
            ChatMessage.Thinking,
        )
    }

    /**
     * Empty on purpose. In LOCAL mode there is no input, so there is no way the
     * user could have sent anything — bubbles here would be fiction, and the
     * mockup's own LOCAL variant has exactly this shape: header, note, no thread.
     */
    private fun localThread(): List<ChatMessage> = emptyList()
}
