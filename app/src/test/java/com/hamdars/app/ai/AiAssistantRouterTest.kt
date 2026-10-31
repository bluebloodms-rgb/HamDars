package com.hamdars.app.ai

import com.hamdars.app.ai.data.AiDao
import com.hamdars.app.ai.data.AiHistoryRow
import com.hamdars.app.ai.data.AiLocalModel
import com.hamdars.app.ai.data.AiRemoteConfig
import com.hamdars.app.ai.data.AiSettings
import com.hamdars.app.ai.data.AiSuggestionRow
import com.hamdars.app.ai.history.AiHistoryRepository
import com.hamdars.app.ai.provider.AiCapability
import com.hamdars.app.ai.provider.AiMode
import com.hamdars.app.ai.provider.AiOutcome
import com.hamdars.app.ai.provider.AiProvider
import com.hamdars.app.ai.provider.AiRequest
import com.hamdars.app.ai.provider.AiRouter
import com.hamdars.app.ai.safety.AiSafetyPolicy
import com.hamdars.app.ai.settings.AiSettingsRepository
import com.hamdars.app.core.time.AppClock
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Test

/**
 * Regression: AiAssistant must resolve the router's *active* mode for telemetry
 * (AiRouter.mode throws by design — every AI refine used to die with
 * UnsupportedOperationException and silently fall back to rule-based).
 */
class AiAssistantRouterTest {

    private class FakeDao : AiDao {
        var settings: AiSettings? = null
        val history = mutableListOf<AiHistoryRow>()
        override fun observeSettings(): Flow<AiSettings?> = MutableStateFlow(settings)
        override suspend fun settings(): AiSettings? = settings
        override suspend fun upsertSettings(value: AiSettings) { settings = value }
        override fun observeRemoteConfig(): Flow<AiRemoteConfig?> = MutableStateFlow(null)
        override suspend fun remoteConfig(): AiRemoteConfig? = null
        override suspend fun upsertRemoteConfig(value: AiRemoteConfig) = Unit
        override fun observeLocalModel(): Flow<AiLocalModel?> = MutableStateFlow(null)
        override suspend fun localModel(): AiLocalModel? = null
        override suspend fun upsertLocalModel(value: AiLocalModel) = Unit
        override suspend fun insertHistory(row: AiHistoryRow): Long {
            history.add(row); return history.size.toLong()
        }
        override suspend fun recentHistory(limit: Int): List<AiHistoryRow> = history.takeLast(limit)
        override suspend fun historyCount(): Int = history.size
        override suspend fun pruneHistory(keep: Int) = Unit
        override suspend fun clearHistory() { history.clear() }
        override suspend fun insertSuggestion(row: AiSuggestionRow): Long = 0
        override suspend fun suggestion(id: Long): AiSuggestionRow? = null
        override suspend fun allSuggestions(): List<AiSuggestionRow> = emptyList()
        override suspend fun decideSuggestion(id: Long, status: String, targetId: Long?, decidedAt: Long) = Unit
        override suspend fun clearSuggestions() = Unit
        override suspend fun pruneSuggestions(keep: Int) = Unit
        override suspend fun clearPendingForCapability(capability: String) = Unit
    }

    private class FakeProvider(override val mode: AiMode, val text: String) : AiProvider {
        override suspend fun isReady(): Boolean = true
        override suspend fun complete(request: AiRequest): AiOutcome =
            AiOutcome.Success(text, 1)
    }

    private val clock = object : AppClock {
        override fun now(): LocalDateTime = LocalDateTime.of(2026, 9, 18, 10, 0)
        override fun today(): LocalDate = LocalDate.of(2026, 9, 18)
    }

    @Test fun `refine through the router records history with the active mode`() = runTest {
        val dao = FakeDao()
        dao.settings = AiSettings(mode = "REMOTE", consentVersion = 2, consentAt = 1L)
        val settings = AiSettingsRepository(dao, com.hamdars.app.ai.provider.local.ModelFileStore(java.nio.file.Files.createTempDirectory("model-store-stub").toFile(), Unit))
        val router = AiRouter(
            modeProvider = { settings.mode() },
            local = FakeProvider(AiMode.LOCAL, "unused"),
            remote = FakeProvider(AiMode.REMOTE, """{"title":"x","type":"PROJECT"}"""),
        )
        val assistant = AiAssistant(router, AiSafetyPolicy(settings), AiHistoryRepository(dao, clock), clock)
        val bundle = assistant.refineWithAi("فردا مدار", listOf("مدار"))
        // No UnsupportedOperationException: the AI draft parses and history lands.
        // (merge keeps the rule-based title floor; the AI-contributed type proves
        // the AI leg ran.)
        assertEquals("مدار", bundle.aiRefined?.title)
        assertEquals(com.hamdars.app.core.model.TaskType.PROJECT, bundle.aiRefined?.type)
        assertEquals(1, dao.history.size)
        assertEquals("REMOTE", dao.history.single().providerMode)
    }
}
