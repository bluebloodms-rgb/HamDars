package com.hamdars.app.ai

import com.hamdars.app.ai.advisor.StudyAdvisor
import com.hamdars.app.ai.data.AiDao
import com.hamdars.app.ai.data.AiHistoryRow
import com.hamdars.app.ai.data.AiLocalModel
import com.hamdars.app.ai.data.AiRemoteConfig
import com.hamdars.app.ai.data.AiSettings
import com.hamdars.app.ai.data.AiSuggestionRow
import com.hamdars.app.ai.history.AiHistoryRepository
import com.hamdars.app.ai.provider.AiCapability
import com.hamdars.app.ai.provider.AiError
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
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Item-2 contract lock for adviseStudy: the tuning knobs (maxTokens/timeout)
 * travel untouched to the provider, success/failure map correctly, and
 * oversize input is blocked before any network call. Retune = change the
 * two constants + update the first test (deliberate, reviewable).
 */
class AdviseStudyTest {

    private class FakeDao(
        private val config: AiRemoteConfig? = null,
    ) : AiDao {
        override fun observeSettings(): Flow<AiSettings?> = MutableStateFlow(null)
        override suspend fun settings(): AiSettings? = null
        override suspend fun upsertSettings(value: AiSettings) = Unit
        override fun observeRemoteConfig(): Flow<AiRemoteConfig?> = MutableStateFlow(config)
        override suspend fun remoteConfig(): AiRemoteConfig? = config
        override suspend fun upsertRemoteConfig(value: AiRemoteConfig) = Unit
        override fun observeLocalModel(): Flow<AiLocalModel?> = MutableStateFlow(null)
        override suspend fun localModel(): AiLocalModel? = null
        override suspend fun upsertLocalModel(value: AiLocalModel) = Unit
        override suspend fun insertHistory(row: AiHistoryRow): Long = 1
        override suspend fun recentHistory(limit: Int): List<AiHistoryRow> = emptyList()
        override suspend fun historyCount(): Int = 0
        override suspend fun pruneHistory(keep: Int) = Unit
        override suspend fun clearHistory() = Unit
        override suspend fun insertSuggestion(row: AiSuggestionRow): Long = 0
        override suspend fun suggestion(id: Long): AiSuggestionRow? = null
        override suspend fun allSuggestions(): List<AiSuggestionRow> = emptyList()
        override suspend fun decideSuggestion(id: Long, status: String, targetId: Long?, decidedAt: Long) = Unit
        override suspend fun clearSuggestions() = Unit
        override suspend fun pruneSuggestions(keep: Int) = Unit
        override suspend fun clearPendingForCapability(capability: String) = Unit
    }

    private class CapturingProvider(
        override val mode: AiMode = AiMode.REMOTE,
        val reply: AiOutcome = AiOutcome.Success("نکته ۱", 1),
    ) : AiProvider {
        var calls = 0
        var last: AiRequest? = null
        override suspend fun isReady(): Boolean = true
        override suspend fun complete(request: AiRequest): AiOutcome {
            calls++
            last = request
            return reply
        }
    }

    private val COURSE = listOf(
        StudyAdvisor.CourseSnapshot(
            name = "مدارهای الکتریکی",
            importance = 5,
            difficulty = 4,
            volumePages = 120,
            sessions = listOf("شنبه ۰۸:۰۰–۱۰:۰۰"),
            openTasks = listOf("گزارش کار آزمایشگاه"),
            minutes7d = 0,
            nextExam = "۲۱ آبان",
        ),
    )

    private val clock = object : AppClock {
        override fun now(): LocalDateTime = LocalDateTime.of(2026, 9, 22, 10, 0)
        override fun today(): LocalDate = LocalDate.of(2026, 9, 22)
    }

    private fun assistant(provider: AiProvider, sendCourseNames: Boolean = true): AiAssistant {
        val dao = FakeDao(AiRemoteConfig(sendCourseNames = if (sendCourseNames) 1 else 0))
        val settings = AiSettingsRepository(dao, com.hamdars.app.ai.provider.local.ModelFileStore(java.nio.file.Files.createTempDirectory("model-store-stub").toFile(), Unit))
        val router = AiRouter(modeProvider = { AiMode.REMOTE }, local = provider, remote = provider)
        return AiAssistant(router, AiSafetyPolicy(settings), AiHistoryRepository(dao, clock), clock)
    }

    @Test fun `adviseStudy sends current tuning untouched`() = runTest {
        val provider = CapturingProvider()
        val (text, error) = assistant(provider).adviseStudy(COURSE, 90, "۲۹ شهریور ۱۴۰۵")
        assertEquals("نکته ۱", text)
        assertNull(error)
        assertEquals(1, provider.calls)
        // Locked 2026-09-22: change deliberately (item 2) with measured data.
        assertEquals(AiCapability.STUDY_ADVISOR, provider.last?.capability)
        assertEquals(1024, provider.last?.maxTokens)
        assertEquals(90_000L, provider.last?.timeoutMs)
    }

    @Test fun `adviseStudy maps provider failure to error`() = runTest {
        val provider = CapturingProvider(reply = AiOutcome.Failure(AiError.Timeout))
        val (text, error) = assistant(provider).adviseStudy(COURSE, 90, "۲۹ شهریور ۱۴۰۵")
        assertNull(text)
        assertTrue(error is AiError.Timeout)
    }

    @Test fun `adviseStudy blank output is malformed`() = runTest {
        val provider = CapturingProvider(reply = AiOutcome.Success("   ", 1))
        val (text, error) = assistant(provider).adviseStudy(COURSE, 90, "۲۹ شهریور ۱۴۰۵")
        assertNull(text)
        assertTrue(error is AiError.MalformedResponse)
    }

    @Test fun `adviseStudy oversize input is truncated, never sent raw`() = runTest {
        val provider = CapturingProvider()
        val (text, error) = assistant(provider).adviseStudy(COURSE, 90, "x".repeat(5000))
        assertEquals("نکته ۱", text)
        assertNull(error)
        assertEquals(1, provider.calls)
        // sanitizeInput truncates to 4000 chars (policy), so the wire
        // payload is bounded even for hostile input.
        val sent = provider.last?.userPrompt.orEmpty()
        assertTrue(sent.length <= 4000)
    }

    @Test fun `adviseStudy with course names off never calls the provider`() = runTest {
        val provider = CapturingProvider()
        val (text, error) = assistant(provider, sendCourseNames = false)
            .adviseStudy(COURSE, 90, "۲۹ شهریور ۱۴۰۵")
        assertNull(text)
        assertTrue(error is AiError.BlockedByPolicy)
        // The whole point: nothing was sent, so nothing can leak.
        assertEquals(0, provider.calls)
    }

    @Test fun `adviseStudy with course names on includes them`() = runTest {
        val provider = CapturingProvider()
        val (_, error) = assistant(provider).adviseStudy(COURSE, 90, "۲۹ شهریور ۱۴۰۵")
        assertNull(error)
        assertEquals(1, provider.calls)
        assertTrue(provider.last?.userPrompt.orEmpty().contains("مدارهای الکتریکی"))
    }
}
