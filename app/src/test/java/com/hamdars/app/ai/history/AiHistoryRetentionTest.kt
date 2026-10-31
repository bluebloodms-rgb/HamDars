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
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Item 9 — `ai_history` retention.
 *
 * Decision: **prune, do not keep everything**. `ai_history` is a telemetry
 * table of digests (never raw prompt text), it is exported in every backup,
 * and nothing in the product reads more than the recent window. Unbounded
 * growth would be pure cost — DB size and backup size — for rows no code path
 * consumes. The cap is [AiHistoryRepository.HISTORY_KEEP] = 100.
 *
 * The pruning call itself already existed; what was missing was anything that
 * would notice if it were removed or its argument changed, so these tests lock
 * the behaviour rather than the implementation.
 */
class AiHistoryRetentionTest {

    private class FakeDao : AiDao {
        var history = mutableListOf<AiHistoryRow>()
        val pruneCalls = mutableListOf<Int>()
        /** True when a prune happened after the last insert. */
        var insertSinceLastPrune = false
        var pruneOrderViolations = 0

        private val settingsFlow = MutableStateFlow<AiSettings?>(null)
        private val suggestions = mutableMapOf<Long, AiSuggestionRow>()
        private var nextId = 1L

        override fun observeSettings(): Flow<AiSettings?> = settingsFlow
        override suspend fun settings(): AiSettings? = settingsFlow.value
        override suspend fun upsertSettings(value: AiSettings) { settingsFlow.value = value }
        override fun observeRemoteConfig(): Flow<AiRemoteConfig?> = MutableStateFlow(null)
        override suspend fun remoteConfig(): AiRemoteConfig? = null
        override suspend fun upsertRemoteConfig(value: AiRemoteConfig) = Unit
        override fun observeLocalModel(): Flow<AiLocalModel?> = MutableStateFlow(null)
        override suspend fun localModel(): AiLocalModel? = null
        override suspend fun upsertLocalModel(value: AiLocalModel) = Unit

        override suspend fun insertHistory(row: AiHistoryRow): Long {
            insertSinceLastPrune = true
            history.add(row)
            return history.size.toLong()
        }

        override suspend fun recentHistory(limit: Int): List<AiHistoryRow> = history.takeLast(limit)
        override suspend fun historyCount(): Int = history.size

        // Mirrors the DAO SQL: keep the newest `keep` rows by createdAt DESC.
        // A prune with no insert since the last one would mean record() ever
        // prunes without writing — the ordering bug this fake is watching for.
        override suspend fun pruneHistory(keep: Int) {
            if (!insertSinceLastPrune) pruneOrderViolations++
            insertSinceLastPrune = false
            pruneCalls.add(keep)
            history = history.takeLast(keep).toMutableList()
        }

        override suspend fun clearHistory() { history.clear() }
        override suspend fun insertSuggestion(row: AiSuggestionRow): Long {
            val id = nextId++
            suggestions[id] = row.copy(id = id)
            return id
        }
        override suspend fun suggestion(id: Long): AiSuggestionRow? = suggestions[id]
        override suspend fun allSuggestions(): List<AiSuggestionRow> = suggestions.values.toList()
        override suspend fun decideSuggestion(id: Long, status: String, targetId: Long?, decidedAt: Long) {
            suggestions[id]?.let { suggestions[id] = it.copy(status = status, targetId = targetId, decidedAt = decidedAt) }
        }
        override suspend fun clearSuggestions() { suggestions.clear() }
        override suspend fun pruneSuggestions(keep: Int) = Unit
        override suspend fun clearPendingForCapability(capability: String) = Unit
    }

    private val clock = object : AppClock {
        override fun now(): LocalDateTime = LocalDateTime.of(2026, 9, 25, 12, 0)
        override fun today(): LocalDate = LocalDate.of(2026, 9, 25)
    }

    private suspend fun FakeDao.record(repo: AiHistoryRepository, n: Int) {
        repeat(n) { i ->
            repo.record(
                capability = "NL_TASK_PARSE",
                providerMode = "REMOTE",
                promptText = "کار شماره $i",
                success = i % 2 == 0,
                errorKind = null,
                elapsedMs = 100L + i,
            )
        }
    }

    @Test fun `every record prunes with the documented cap`() = runTest {
        val dao = FakeDao()
        val repo = AiHistoryRepository(dao, clock)
        repeat(5) { repo.record("NL_TASK_PARSE", "REMOTE", "p$it", true, null, 1L) }
        assertEquals(5, dao.pruneCalls.size)
        assertTrue(dao.pruneCalls.all { it == 100 })
        assertEquals(0, dao.pruneOrderViolations)
    }

    @Test fun `the cap is one hundred`() {
        assertEquals(100, AiHistoryRepository.HISTORY_KEEP)
    }

    @Test fun `rows beyond the cap are dropped and the newest survive`() = runTest {
        val dao = FakeDao()
        val repo = AiHistoryRepository(dao, clock)
        dao.record(repo, 130)
        assertEquals(100, dao.history.size)
        // 130 records -> 130 prunes, each with the documented cap, and none of
        // them ever ran before the insert it belongs to.
        assertEquals(130, dao.pruneCalls.size)
        assertTrue(dao.pruneCalls.all { it == 100 })
        assertEquals(0, dao.pruneOrderViolations)
        assertTrue(dao.history.last().promptDigest.isNotEmpty())
    }

    @Test fun `never prunes below the cap when the table is small`() = runTest {
        val dao = FakeDao()
        val repo = AiHistoryRepository(dao, clock)
        dao.record(repo, 7)
        assertEquals(7, dao.history.size)
    }

    @Test fun `exactly at the cap keeps everything`() = runTest {
        val dao = FakeDao()
        val repo = AiHistoryRepository(dao, clock)
        dao.record(repo, 100)
        assertEquals(100, dao.history.size)
    }

    /** Adjacent privacy property: the table is digests, never prompt text. */
    @Test fun `prompts are stored as digests, never raw text`() = runTest {
        val dao = FakeDao()
        val repo = AiHistoryRepository(dao, clock)
        repo.record("NL_TASK_PARSE", "REMOTE", "کتاب مدار فردا", true, null, 1L)
        val row = dao.history.single()
        assertNotEquals("کتاب مدار فردا", row.promptDigest)
        assertEquals(64, row.promptDigest.length) // sha256 hex
        assertTrue(dao.history.none { it.promptDigest.contains("مدار") })
    }
}
