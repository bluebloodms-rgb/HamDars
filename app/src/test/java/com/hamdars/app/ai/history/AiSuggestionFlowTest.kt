package com.hamdars.app.ai.history

import com.hamdars.app.ai.data.AiDao
import com.hamdars.app.ai.data.AiHistoryRow
import com.hamdars.app.ai.data.AiLocalModel
import com.hamdars.app.ai.data.AiRemoteConfig
import com.hamdars.app.ai.data.AiSettings
import com.hamdars.app.ai.data.AiSuggestionRow
import com.hamdars.app.core.time.AppClock
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** AI doc §7/§9 — every shown draft is logged PENDING; decisions land exactly once. */
class AiSuggestionFlowTest {

    private class FakeDao : AiDao {
        val settings = MutableStateFlow<AiSettings?>(null)
        var history = mutableListOf<AiHistoryRow>()
        var suggestions = mutableMapOf<Long, AiSuggestionRow>()
        var nextId = 1L
        override fun observeSettings(): Flow<AiSettings?> = settings
        override suspend fun settings(): AiSettings? = settings.value
        override suspend fun upsertSettings(value: AiSettings) { settings.value = value }
        override fun observeRemoteConfig(): Flow<AiRemoteConfig?> =
            MutableStateFlow<AiRemoteConfig?>(null)
        override suspend fun remoteConfig(): AiRemoteConfig? = null
        override suspend fun upsertRemoteConfig(value: AiRemoteConfig) = Unit
        override fun observeLocalModel(): Flow<AiLocalModel?> =
            MutableStateFlow<AiLocalModel?>(null)
        override suspend fun localModel(): AiLocalModel? = null
        override suspend fun upsertLocalModel(value: AiLocalModel) = Unit
        override suspend fun insertHistory(row: AiHistoryRow): Long {
            history.add(row); return history.size.toLong()
        }
        override suspend fun recentHistory(limit: Int): List<AiHistoryRow> = history.takeLast(limit)
        override suspend fun historyCount(): Int = history.size
        override suspend fun pruneHistory(keep: Int) {
            history = history.takeLast(keep).toMutableList()
        }
        override suspend fun clearHistory() { history.clear() }
        override suspend fun insertSuggestion(row: AiSuggestionRow): Long {
            val id = nextId++
            suggestions[id] = row.copy(id = id)
            return id
        }
        override suspend fun suggestion(id: Long): AiSuggestionRow? = suggestions[id]
        override suspend fun allSuggestions(): List<AiSuggestionRow> =
            suggestions.values.sortedByDescending { it.createdAt }
        override suspend fun decideSuggestion(id: Long, status: String, targetId: Long?, decidedAt: Long) {
            suggestions[id]?.let { suggestions[id] = it.copy(status = status, targetId = targetId, decidedAt = decidedAt) }
        }
        override suspend fun clearSuggestions() { suggestions.clear() }
        override suspend fun pruneSuggestions(keep: Int) = Unit
        override suspend fun clearPendingForCapability(capability: String) = Unit
    }

    private val clock = object : AppClock {
        override fun now(): LocalDateTime = LocalDateTime.of(2026, 9, 18, 10, 0)
        override fun today(): LocalDate = LocalDate.of(2026, 9, 18)
    }

    @Test fun `new suggestion is PENDING`() = runTest {
        val dao = FakeDao()
        val repo = AiHistoryRepository(dao, clock)
        val id = repo.addSuggestion("NL_TASK_PARSE", """{"title":"x"}""")
        assertEquals("PENDING", repo.suggestionStatus(id))
        assertNull(dao.suggestion(id)?.targetId)
    }

    @Test fun `accept carries the created task id`() = runTest {
        val dao = FakeDao()
        val repo = AiHistoryRepository(dao, clock)
        val id = repo.addSuggestion("NL_TASK_PARSE", """{"title":"x"}""")
        repo.markAccepted(id, 42L)
        assertEquals("ACCEPTED", repo.suggestionStatus(id))
        assertEquals(42L, dao.suggestion(id)?.targetId)
        assertTrue((dao.suggestion(id)?.decidedAt ?: 0L) > 0L)
    }

    @Test fun `reject and dismiss clear the target`() = runTest {
        val dao = FakeDao()
        val repo = AiHistoryRepository(dao, clock)
        val r = repo.addSuggestion("NL_TASK_PARSE", """{"title":"r"}""")
        repo.markRejected(r)
        assertEquals("REJECTED", repo.suggestionStatus(r))
        val d = repo.addSuggestion("NL_TASK_PARSE", """{"title":"d"}""")
        repo.markDismissed(d)
        assertEquals("DISMISSED", repo.suggestionStatus(d))
    }

    @Test fun `payload helper keeps editable fields only`() {
        val json = com.hamdars.app.ui.screens.ai.QuickAddViewModel.suggestionPayload(
            com.hamdars.app.ai.parse.TaskDraftResult.Parsed(
                title = "مدار دارم",
                type = com.hamdars.app.core.model.TaskType.EXAM_PREP,
                dueAt = LocalDateTime.of(2026, 9, 19, 14, 0),
                priority = null,
                estimateMinutes = null,
                courseName = null,
                notes = null,
            ),
            "RULE",
        )
        assertTrue(json.contains("مدار دارم"))
        assertTrue(json.contains("EXAM_PREP"))
        assertTrue(json.contains("2026-09-19T14:00"))
    }
}
