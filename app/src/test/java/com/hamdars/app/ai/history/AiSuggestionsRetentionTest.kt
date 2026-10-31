package com.hamdars.app.ai.history

import com.hamdars.app.ai.data.AiDao
import com.hamdars.app.ai.data.AiHistoryRow
import com.hamdars.app.ai.data.AiLocalModel
import com.hamdars.app.ai.data.AiRemoteConfig
import com.hamdars.app.ai.data.AiSettings
import com.hamdars.app.ai.data.AiSuggestionRow
import com.hamdars.app.core.time.AppClock
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BUG-016 — `ai_suggestions` retention: the suggestion log is exported in
 * every backup, so it must be capped exactly like `ai_history`
 * ([AiHistoryRepository.HISTORY_KEEP] = 100, newest kept, pruned after every
 * insert). Before Slice 6 the pruning call simply did not exist.
 */
class AiSuggestionsRetentionTest {

    /** Advances on every read: retention is ordered by createdAt, so a frozen
     *  clock would make "newest 100" ambiguous (stable sort keeps oldest). */
    private var tick = 0L
    private val clock = object : AppClock {
        override fun now(): LocalDateTime =
            LocalDateTime.of(2026, 10, 31, 15, 0).plusSeconds(tick++)
    }

    private class FakeDao : AiDao {
        val suggestions = mutableListOf<AiSuggestionRow>()
        val pruneCalls = mutableListOf<Int>()
        var insertSinceLastPrune = false

        private val settingsFlow = MutableStateFlow<AiSettings?>(null)

        override fun observeSettings(): Flow<AiSettings?> = settingsFlow
        override suspend fun settings(): AiSettings? = settingsFlow.value
        override suspend fun upsertSettings(value: AiSettings) { settingsFlow.value = value }
        override fun observeRemoteConfig(): Flow<AiRemoteConfig?> = MutableStateFlow(null)
        override suspend fun remoteConfig(): AiRemoteConfig? = null
        override suspend fun upsertRemoteConfig(value: AiRemoteConfig) = Unit
        override fun observeLocalModel(): Flow<AiLocalModel?> = MutableStateFlow(null)
        override suspend fun localModel(): AiLocalModel? = null
        override suspend fun upsertLocalModel(value: AiLocalModel) = Unit
        override suspend fun insertHistory(row: AiHistoryRow): Long = 0
        override suspend fun recentHistory(limit: Int): List<AiHistoryRow> = emptyList()
        override suspend fun historyCount(): Int = 0
        override suspend fun pruneHistory(keep: Int) = Unit
        override suspend fun clearHistory() = Unit

        override suspend fun insertSuggestion(row: AiSuggestionRow): Long {
            insertSinceLastPrune = true
            val id = suggestions.size.toLong() + 1
            suggestions += row.copy(id = id)
            return id
        }

        // Mirrors the DAO SQL: keep the newest `keep` rows by createdAt DESC.
        override suspend fun pruneSuggestions(keep: Int) {
            if (!insertSinceLastPrune) return // no prune-without-insert ordering bug
            insertSinceLastPrune = false
            pruneCalls += keep
            val newest = suggestions.sortedByDescending { it.createdAt }.take(keep)
            suggestions.clear()
            suggestions.addAll(newest)
        }

        override suspend fun suggestion(id: Long): AiSuggestionRow? =
            suggestions.find { it.id == id }

        override suspend fun allSuggestions(): List<AiSuggestionRow> = suggestions.toList()
        override suspend fun decideSuggestion(id: Long, status: String, targetId: Long?, decidedAt: Long) {
            val i = suggestions.indexOfFirst { it.id == id }
            if (i >= 0) suggestions[i] = suggestions[i].copy(status = status, targetId = targetId, decidedAt = decidedAt)
        }

        override suspend fun clearSuggestions() {
            suggestions.clear()
        }

        override suspend fun clearPendingForCapability(capability: String) {
            suggestions.removeAll { it.capability == capability && it.status == "PENDING" }
        }
    }

    @Test
    fun `every insert prunes to the 100-row cap`() = runTest {
        val dao = FakeDao()
        val repo = AiHistoryRepository(dao, clock)
        repeat(120) { repo.addSuggestion("QUICK_ADD", """{"i":$it}""") }

        assertEquals(120, dao.pruneCalls.size)
        assertTrue("cap must be HISTORY_KEEP=100, got ${dao.pruneCalls.first()}", dao.pruneCalls.all { it == 100 })
        assertEquals(100, dao.suggestions.size)
        // The NEWEST 100 survive — the first 20 rows are gone.
        assertTrue(dao.suggestions.none { it.payloadJson == """{"i":0}""" })
        assertTrue(dao.suggestions.any { it.payloadJson == """{"i":119}""" })
    }

    @Test
    fun `decided rows keep their decision across pruning`() = runTest {
        val dao = FakeDao()
        val repo = AiHistoryRepository(dao, clock)
        val id = repo.addSuggestion("QUICK_ADD", """{"i":0}""")
        repo.markAccepted(id, targetId = 7)

        repeat(50) { repo.addSuggestion("QUICK_ADD", """{"i":${it + 1}""") }

        assertEquals("ACCEPTED", dao.suggestion(id)?.status)
        assertEquals(7L, dao.suggestion(id)?.targetId)
    }
}
