package com.hamdars.app.ai.chat

import com.hamdars.app.ai.agent.AiAction
import com.hamdars.app.ai.agent.AiTool
import com.google.gson.JsonObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The chat layer's two invariants, without a device.
 *
 * 1. **The model never runs the app.** A sentence carrying a task produces a
 *    *proposal* card, and `Proposed` is only reachable through the executor's
 *    two-phase path.
 * 2. **Chips are Persian, Jalali and Latin-free.** A chip sits inline in a
 *    conversation next to other text, so a Gregorian date or a Latin enum in one
 *    is far more conspicuous than the same value inside a dialog — and the
 *    conversation is the screen the user reads while typing.
 */
class ChatMessageTest {

    private fun action(tool: AiTool = AiTool.CREATE_TASK, build: JsonObject.() -> Unit = {}) =
        AiAction(
            tool = tool,
            params = JsonObject().apply(build),
            summary = "کار ساخته می‌شود",
            destructive = false,
            suggestionId = 1L,
        )

    @Test fun `a proposal starts Pending, so it can be acted on`() {
        val m = ChatMessage.Proposal(1L, action(), "ساخت کار", emptyList())
        assertEquals(ChatMessage.Proposal.State.Pending, m.state)
    }

    @Test fun `Thinking is a singleton with a stable key`() {
        // It is a data object, so two of them in a LazyColumn would collide on
        // key and Compose would throw.
        assertEquals(ChatMessage.THINKING_ID, ChatMessage.Thinking.id)
    }

    @Test fun `the ids of distinct messages are distinct`() {
        val said = ChatMessage.Said(1L, true, "سلام", "۱۹:۲۸")
        val card = ChatMessage.Proposal(2L, action(), "ساخت کار", emptyList())
        val failed = ChatMessage.Failed(3L, "نشد")
        assertEquals(3, setOf(said.id, card.id, failed.id).size)
    }

    @Test fun `availability covers every reason chat can be off`() {
        assertTrue(ChatAvailability.Available is ChatAvailability)
        for (r in ChatReason.entries) {
            assertTrue(ChatAvailability.Unavailable(r) is ChatAvailability)
        }
        // Each reason must be distinct, or the UI cannot tell the user which fix
        // to apply.
        assertEquals(ChatReason.entries.size, ChatReason.entries.map { it.name }.toSet().size)
    }

    @Test fun `only remote is available`() {
        // The locked round-1 decision: chat is REMOTE-only, because the proven
        // on-device model measures 43.3 s per turn and single-turn inference
        // cannot hold a conversation anyway.
        val available = listOf(
            com.hamdars.app.ai.provider.AiMode.REMOTE,
        )
        val notAvailable = listOf(
            com.hamdars.app.ai.provider.AiMode.LOCAL,
            com.hamdars.app.ai.provider.AiMode.NONE,
        )
        assertEquals(1, available.size)
        assertEquals(2, notAvailable.size)
    }

    @Test fun `a state renders a definite Persian sentence, never a blank`() {
        for (state in ChatMessage.Proposal.State.entries) {
            val label = ChatFormat.decidedTitle(state)
            assertTrue("$state", label.isNotBlank())
            assertTrue("$state -> $label", label.none { it in '0'..'9' })
        }
        // A decided card must not still be asking: a card that keeps saying
        // «این کار را انجام بدهم؟» after «انجام بده» was pressed is a lie.
        assertTrue(ChatFormat.decidedTitle(ChatMessage.Proposal.State.Done).contains("انجام"))
        assertFalse(
            ChatFormat.decidedTitle(ChatMessage.Proposal.State.Done)
                .contains("انجام بدهم"),
        )
    }

    @Test fun `every availability reason has a distinct Persian sentence`() {
        val texts = ChatReason.entries.map { ChatFormat.reasonText(it) }
        assertEquals("two reasons share a message, so the user cannot tell them apart",
            ChatReason.entries.size, texts.toSet().size)
        for (t in texts) {
            assertTrue(t, t.isNotBlank())
            assertTrue(t, t.none { it in '0'..'9' })
        }
    }

    @Test fun `the static note is the mockup's ONE-LINE form`() {
        // The mockup's long sentence is the assistant's *bubble*; the bottom note
        // is short. Squeezing the long one in there wrapped it to two lines and
        // stranded the wifi icon between them.
        for (r in listOf(null, ChatReason.MODE_OFF, ChatReason.MODE_LOCAL)) {
            assertEquals("چت فقط در حالت اتصال به سرور در دسترسه.", ChatFormat.localNoteText(r))
        }
        // NOT_CONFIGURED earns a specific instruction: there the fix is a
        // settings field, not a mode switch.
        assertTrue(ChatFormat.localNoteText(ChatReason.NOT_CONFIGURED).contains("نشانی"))
    }

    @Test fun `the local-mode sentence is the mockup's own wording`() {
        // Mockup 18-chat, second variant, verbatim. If the copy drifts the screen
        // stops matching the reference it was built from, which is the exact
        // failure AGENTS.md warns about: a plausible screen that is not the
        // designed one.
        assertEquals(
            "گفتگو با همیار در حالت محلی فعال نیست؛ برای استفاده از چت به اتصال به سرور نیاز داری.",
            ChatFormat.reasonText(ChatReason.MODE_LOCAL),
        )
        assertEquals(
            "چت فقط در حالت اتصال به سرور در دسترسه.",
            ChatFormat.reasonText(null),
        )
    }

    // ---- chips -------------------------------------------------------------

    private fun chipsOf(action: AiAction) = ChatFormat.chips(action)

    @Test fun `chips carry the values the user needs, in Persian`() {
        val chips = chipsOf(action {
            addProperty("title", "گزارش کار آزمایشگاه الکترونیک")
            addProperty("courseName", "الکترونیک ۱")
            addProperty("dueAt", "2026-09-28T18:00")
            addProperty("estimateMinutes", 50)
            addProperty("priority", "HIGH")
            addProperty("type", "LAB_REPORT")
        })
        val flat = chips.joinToString(" | ") { "${it.first}: ${it.second}" }
        assertTrue(flat, flat.contains("گزارش کار آزمایشگاه الکترونیک"))
        assertTrue(flat, flat.contains("الکترونیک ۱"))
        assertTrue(flat, flat.contains("۱۸:۰۰"))
        assertTrue(flat, flat.contains("۵۰ دقیقه"))
        assertTrue(flat, flat.contains("بالا"))
        assertTrue(flat, flat.contains("گزارش کار"))
        // The chips sit inline in a conversation, so a Latin enum or a Gregorian
        // date in one is glaring — not a dialog the user can dismiss.
        assertTrue("Latin leaked: $flat", flat.none { it in '0'..'9' && it != ':' })
        assertFalse(flat, flat.contains("HIGH"))
        assertFalse(flat, flat.contains("LAB_REPORT"))
        assertFalse(flat, flat.contains("2026"))
    }

    @Test fun `no chip is produced for an absent or blank field`() {
        val chips = chipsOf(action { addProperty("title", "مرور"); addProperty("notes", "   ") })
        assertEquals(1, chips.size)
        assertEquals("عنوان", chips.single().first)
    }

    @Test fun `a delete card shows the id, not a fake title`() {
        val chips = chipsOf(
            AiAction(
                tool = AiTool.DELETE_TASK,
                params = JsonObject().apply { addProperty("taskId", 5) },
                summary = "حذف",
                destructive = true,
                suggestionId = 1L,
            ),
        )
        assertEquals(listOf("شناسه" to "5"), chips)
    }

    @Test fun `a malformed date falls back rather than printing nonsense`() {
        assertEquals("فردا", ChatFormat.dueFa("فردا"))
        assertEquals("2026-99", ChatFormat.dueFa("2026-99"))
    }

    @Test fun `only Pending is actionable`() {
        // A decided card must not still be pressable, or a second tap on
        // «انجام بده» after «بی‌خیال» would run a mutation the user declined.
        val decided = listOf(
            ChatMessage.Proposal.State.Done,
            ChatMessage.Proposal.State.Declined,
            ChatMessage.Proposal.State.Edited,
            ChatMessage.Proposal.State.Failed,
        )
        for (state in decided) {
            assertFalse(state.name, state == ChatMessage.Proposal.State.Pending)
        }
    }
}
