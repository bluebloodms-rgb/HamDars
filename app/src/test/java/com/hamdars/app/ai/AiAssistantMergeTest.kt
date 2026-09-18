package com.hamdars.app.ai

import com.hamdars.app.ai.parse.TaskDraftResult
import com.hamdars.app.core.model.TaskPriority
import com.hamdars.app.core.model.TaskType
import java.time.LocalDateTime
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/**
 * Overnight P5: on-device runs showed a 1.5B model hallucinating dates
 * (2025-12-11, 2647-12-08) while the rule parser nailed them. The merge
 * must treat the rule dueAt as the floor — AI only fills a missing one.
 * Pure companion function, no collaborators needed.
 */
class AiAssistantMergeTest {

    private fun parsed(
        title: String = "t",
        dueAt: LocalDateTime? = null,
    ) = TaskDraftResult.Parsed(
        title = title,
        type = TaskType.ASSIGNMENT,
        dueAt = dueAt,
        priority = TaskPriority.MEDIUM,
        estimateMinutes = 60,
        courseName = null,
        notes = null,
    )

    @Test fun `rule dueAt beats hallucinated ai dueAt`() {
        val rule = parsed(dueAt = LocalDateTime.of(2026, 9, 19, 8, 0))
        val ai = parsed(dueAt = LocalDateTime.of(2025, 12, 11, 14, 0))
        assertEquals(
            LocalDateTime.of(2026, 9, 19, 8, 0),
            AiAssistant.mergeDrafts(rule, ai)?.dueAt,
        )
    }

    @Test fun `ai dueAt fills missing rule dueAt`() {
        val aiDue = LocalDateTime.of(2026, 9, 21, 10, 0)
        assertEquals(
            aiDue,
            AiAssistant.mergeDrafts(parsed(dueAt = null), parsed(dueAt = aiDue))?.dueAt,
        )
    }

    @Test fun `rule floor preserved for other fields`() {
        val rule = parsed(title = "rule-title", dueAt = null)
        val ai = parsed(title = "", dueAt = LocalDateTime.of(2026, 9, 21, 10, 0))
        val out = AiAssistant.mergeDrafts(rule, ai)!!
        assertEquals("rule-title", out.title)
        assertEquals(TaskType.ASSIGNMENT, out.type)
        assertEquals(LocalDateTime.of(2026, 9, 21, 10, 0), out.dueAt)
    }

    @Test fun `null ai returns null, null rule returns ai`() {
        val ai = parsed(dueAt = LocalDateTime.of(2026, 9, 21, 10, 0))
        assertNull(AiAssistant.mergeDrafts(parsed(), null))
        assertEquals(ai, AiAssistant.mergeDrafts(null, ai))
    }
}
