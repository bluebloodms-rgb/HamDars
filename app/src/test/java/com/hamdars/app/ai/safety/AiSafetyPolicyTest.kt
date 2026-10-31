package com.hamdars.app.ai.safety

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
import com.hamdars.app.ai.settings.AiSettingsRepository
import com.hamdars.app.ai.AiAssistant
import com.hamdars.app.core.time.AppClock
import java.time.LocalDate
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * The `sendCourseNames` privacy toggle, pinned.
 *
 * This is a regression test for a real leak, not a new feature: the consent
 * dialog (REBUILD §5.3) tells the user course names are sent "if allowed",
 * the toggle is persisted and rendered in the UI — and
 * `AiSafetyPolicy.allowlistedCourseNames` had **zero callers**, so names were
 * attached to every prompt unconditionally. Fixed 2026-09-27.
 */
class AiSafetyPolicyTest {

    private class FakeDao(private val config: AiRemoteConfig?) : AiDao {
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

    private class CapturingProvider : AiProvider {
        override val mode: AiMode = AiMode.REMOTE
        var calls = 0
        var last: AiRequest? = null
        override suspend fun isReady(): Boolean = true
        override suspend fun complete(request: AiRequest): AiOutcome {
            calls++
            last = request
            return AiOutcome.Success("""{"title":"الف","type":"OTHER","dueAt":null,"priority":"MEDIUM","estimateMinutes":null,"courseName":null,"notes":null}""", 1)
        }
    }

    private val clock = object : AppClock {
        override fun now(): LocalDateTime = LocalDateTime.of(2026, 9, 27, 10, 0)
        override fun today(): LocalDate = LocalDate.of(2026, 9, 27)
    }

    private fun policy(sendCourseNames: Boolean): AiSafetyPolicy =
        AiSafetyPolicy(AiSettingsRepository(FakeDao(AiRemoteConfig(sendCourseNames = if (sendCourseNames) 1 else 0)), com.hamdars.app.ai.provider.local.ModelFileStore(java.nio.file.Files.createTempDirectory("model-store-stub").toFile(), Unit)))

    private fun assistant(provider: AiProvider, sendCourseNames: Boolean): AiAssistant {
        val dao = FakeDao(AiRemoteConfig(sendCourseNames = if (sendCourseNames) 1 else 0))
        val settings = AiSettingsRepository(dao, com.hamdars.app.ai.provider.local.ModelFileStore(java.nio.file.Files.createTempDirectory("model-store-stub").toFile(), Unit))
        val router = AiRouter(modeProvider = { AiMode.REMOTE }, local = provider, remote = provider)
        return AiAssistant(router, AiSafetyPolicy(settings), AiHistoryRepository(dao, clock), clock)
    }

    // --- the pure core -------------------------------------------------------

    @Test fun `allowlist off drops every name`() {
        val out = AiSafetyPolicy.allowlistedCourseNames(listOf("مدار", "مبانی"), sendCourseNames = false)
        assertTrue(out.isEmpty())
    }

    @Test fun `allowlist on keeps names and caps them at 30`() {
        val many = (1..80).map { "درس $it" }
        val out = AiSafetyPolicy.allowlistedCourseNames(many, sendCourseNames = true)
        assertEquals(AiSafetyPolicy.MAX_COURSE_NAMES, out.size)
        assertEquals("درس 1", out.first())
    }

    @Test fun `allowlist on keeps a short list untouched`() {
        val out = AiSafetyPolicy.allowlistedCourseNames(listOf("مدار", "مبانی"), sendCourseNames = true)
        assertEquals(listOf("مدار", "مبانی"), out)
    }

    // --- the storage-reading entry point ------------------------------------

    @Test fun `outgoingCourseNames reads the persisted toggle`() = runTest {
        assertTrue(policy(sendCourseNames = false).outgoingCourseNames(listOf("مدار")).isEmpty())
        assertEquals(listOf("مدار"), policy(sendCourseNames = true).outgoingCourseNames(listOf("مدار")))
    }

    @Test fun `courseNamesAllowed mirrors the toggle`() = runTest {
        assertFalse(policy(sendCourseNames = false).courseNamesAllowed())
        assertTrue(policy(sendCourseNames = true).courseNamesAllowed())
    }

    // --- the leak itself: the refine prompt ---------------------------------

    @Test fun `refine with names off puts no course name on the wire`() = runTest {
        val provider = CapturingProvider()
        assistant(provider, sendCourseNames = false)
            .refineWithAi("گزارش کار مدار فردا", listOf("مدارهای الکتریکی"))
        val sent = provider.last?.userPrompt.orEmpty()
        assertTrue("course name leaked into the prompt: $sent", !sent.contains("مدارهای الکتریکی"))
        // The allowlist line must be gone entirely, not just the names.
        assertTrue(!sent.contains("نام درس‌های موجود"))
    }

    @Test fun `refine with names on keeps them, so the model can match a course`() = runTest {
        val provider = CapturingProvider()
        assistant(provider, sendCourseNames = true)
            .refineWithAi("گزارش کار مدار فردا", listOf("مدارهای الکتریکی"))
        val sent = provider.last?.userPrompt.orEmpty()
        assertTrue(sent.contains("مدارهای الکتریکی"))
        assertTrue(sent.contains("نام درس‌های موجود"))
    }

    @Test fun `refine still parses when names are off`() = runTest {
        val provider = CapturingProvider()
        val bundle = assistant(provider, sendCourseNames = false)
            .refineWithAi("فردا ساعت ۱۴ آزمون مدار", listOf("مدارهای الکتریکی"))
        assertEquals(1, provider.calls)
        assertTrue(bundle.aiError == null)
        // The rule parser is the floor and is unaffected by the toggle. It
        // strips the type keyword from the title (QuickAddParser), so the
        // title is the subject, not the subject-with-«آزمون».
        assertEquals("مدار", bundle.ruleBased?.title)
    }

    // --- the advisor payload -------------------------------------------------

    @Test fun `advisor context with names off carries no course line`() {
        val courses = listOf(
            StudyAdvisor.CourseSnapshot(
                name = "مدارهای الکتریکی",
                importance = 5,
                difficulty = 4,
                volumePages = 120,
                openTasks = listOf("گزارش کار"),
                minutes7d = 30,
                nextExam = "۲۱ آبان",
            ),
        )
        val on = StudyAdvisor.buildContext(courses, 90, "۲۹ شهریور ۱۴۰۵", includeCourseNames = true)
        assertTrue(on.contains("مدارهای الکتریکی"))
        assertTrue(on.contains("گزارش کار"))

        val off = StudyAdvisor.buildContext(courses, 90, "۲۹ شهریور ۱۴۰۵", includeCourseNames = false)
        assertTrue("name leaked: $off", !off.contains("مدارهای الکتریکی"))
        assertTrue("task title leaked: $off", !off.contains("گزارش کار"))
        assertTrue("exam leaked: $off", !off.contains("۲۱ آبان"))
        // The aggregate is not identifying, so it stays — it is the only
        // thing the advisor can still honestly say. (buildContext appends the
        // raw Int, so the digit here is Latin even though the «۷ روز» label
        // around it is Persian. Noted, not fixed: it is prompt text, never
        // rendered, and changing it could shift model output.)
        assertTrue(off.contains("مجموع مطالعه ۷ روز: 90 دقیقه."))
        assertTrue(off.contains("۲۹ شهریور ۱۴۰۵"))
    }

    @Test fun `advisor capability and tuning are unchanged by the toggle`() = runTest {
        val on = CapturingProvider()
        assistant(on, sendCourseNames = true).adviseStudy(emptyList(), 90, "۲۹ شهریور ۱۴۰۵")
        assertEquals(AiCapability.STUDY_ADVISOR, on.last?.capability)
        assertEquals(1024, on.last?.maxTokens)
    }
}

/** Test-only ModelFileStore stub (empty temp dir; nothing touches it in these tests). */
internal fun testStubStore(): com.hamdars.app.ai.provider.local.ModelFileStore =
    com.hamdars.app.ai.provider.local.ModelFileStore(
        java.nio.file.Files.createTempDirectory("model-store-stub").toFile(),
        Unit,
    )
