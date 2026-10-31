package com.hamdars.app.ui.screens.more

import com.hamdars.app.ai.data.AiDao
import com.hamdars.app.ai.data.AiHistoryRow
import com.hamdars.app.ai.data.AiLocalModel
import com.hamdars.app.ai.data.AiRemoteConfig
import com.hamdars.app.ai.data.AiSettings
import com.hamdars.app.ai.data.AiSuggestionRow
import com.hamdars.app.ai.provider.AiMode
import com.hamdars.app.ai.settings.AiSettingsRepository
import com.hamdars.app.ui.screens.more.MoreVm
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/**
 * Item 1 — the More row must always show the real mode.
 *
 * The bug: `MoreScreen` rendered the hard-coded string
 * `"هوش مصنوعی (خاموش)"`. It observed *nothing* — not a stale snapshot, not a
 * Flow: no state at all. So with `ai_settings.mode = LOCAL` the hub insisted
 * AI was off, and no restart could fix it.
 *
 * These tests drive every writer that can move `mode` and assert the observed
 * value follows each one:
 *   1. the settings UI path (`AiSettingsRepository.setMode`),
 *   2. the debug `AI_SEED_MODEL` path (which now goes through the repository),
 *   3. a backup import resetting consent (replace-all, the mode comes from the
 *      file — including the unconsented-REMOTE case that must read as off).
 */
class MoreVmModeTest {

    private class FakeDao : AiDao {
        val settingsFlow = MutableStateFlow<AiSettings?>(null)
        var nextId = 1L
        override fun observeSettings(): Flow<AiSettings?> = settingsFlow
        override suspend fun settings(): AiSettings? = settingsFlow.value
        override suspend fun upsertSettings(value: AiSettings) { settingsFlow.value = value }
        override fun observeRemoteConfig(): Flow<AiRemoteConfig?> = MutableStateFlow(null)
        override suspend fun remoteConfig(): AiRemoteConfig? = null
        override suspend fun upsertRemoteConfig(value: AiRemoteConfig) = Unit
        override fun observeLocalModel(): Flow<AiLocalModel?> = MutableStateFlow(null)
        override suspend fun localModel(): AiLocalModel? = null
        override suspend fun upsertLocalModel(value: AiLocalModel) = Unit
        override suspend fun insertHistory(row: AiHistoryRow): Long = nextId++
        override suspend fun recentHistory(limit: Int): List<AiHistoryRow> = emptyList()
        override suspend fun historyCount(): Int = 0
        override suspend fun pruneHistory(keep: Int) = Unit
        override suspend fun clearHistory() = Unit
        override suspend fun insertSuggestion(row: AiSuggestionRow): Long = nextId++
        override suspend fun suggestion(id: Long): AiSuggestionRow? = null
        override suspend fun allSuggestions(): List<AiSuggestionRow> = emptyList()
        override suspend fun decideSuggestion(id: Long, status: String, targetId: Long?, decidedAt: Long) = Unit
        override suspend fun clearSuggestions() = Unit
        override suspend fun pruneSuggestions(keep: Int) = Unit
        override suspend fun clearPendingForCapability(capability: String) = Unit
    }

    @Before fun setUp() { Dispatchers.setMain(StandardTestDispatcher()) }
    @After fun tearDown() { Dispatchers.resetMain() }

    /**
     * Subscribe like a real screen does. `stateIn(WhileSubscribed)` only opens
     * the DB query once something collects, so a bare `first()` would read the
     * pre-seeded default and prove nothing. Collecting for the whole test also
     * lets us assert the value *changes* — the actual regression.
     */
    private fun TestScope.observe(dao: FakeDao): StateFlow<AiMode> {
        val vm = MoreVm(AiSettingsRepository(dao, com.hamdars.app.ai.provider.local.ModelFileStore(java.nio.file.Files.createTempDirectory("model-store-stub").toFile(), Unit)))
        backgroundScope.launch(UnconfinedTestDispatcher(testScheduler)) { vm.aiMode.collect {} }
        runCurrent()
        return vm.aiMode
    }

    // ---- path 1: the settings UI action ----

    @Test fun `row follows a mode set through the settings action live`() = runTest {
        val dao = FakeDao()
        val repo = AiSettingsRepository(dao, com.hamdars.app.ai.provider.local.ModelFileStore(java.nio.file.Files.createTempDirectory("model-store-stub").toFile(), Unit))
        val mode = observe(dao)
        assertEquals(AiMode.NONE, mode.value)

        repo.setMode(AiMode.LOCAL)
        runCurrent()
        assertEquals(AiMode.LOCAL, mode.value) // re-emitted, not a stale snapshot

        repo.setMode(AiMode.NONE)
        runCurrent()
        assertEquals(AiMode.NONE, mode.value)
    }

    @Test fun `every mode maps to its own label`() {
        assertEquals("هوش مصنوعی (خاموش)", MoreVm.aiLabel(AiMode.NONE))
        assertEquals("هوش مصنوعی (روی دستگاه)", MoreVm.aiLabel(AiMode.LOCAL))
        assertEquals("هوش مصنوعی (از راه دور)", MoreVm.aiLabel(AiMode.REMOTE))
    }

    @Test fun `the three labels are distinct — a row cannot read the same for two modes`() {
        val labels = listOf(AiMode.NONE, AiMode.LOCAL, AiMode.REMOTE).map { MoreVm.aiLabel(it) }
        assertEquals(3, labels.distinct().size)
    }

    // ---- path 2: the AI_SEED_MODEL path (now via the repository) ----

    @Test fun `seeding a model switches the row to local without a restart`() = runTest {
        val dao = FakeDao()
        // One long-lived observer, exactly like a screen sitting on the hub.
        val mode = observe(dao)
        assertEquals(AiMode.NONE, mode.value)

        // What the debug seeder does now: setMode through the repository.
        AiSettingsRepository(dao, com.hamdars.app.ai.provider.local.ModelFileStore(java.nio.file.Files.createTempDirectory("model-store-stub").toFile(), Unit)).setMode(AiMode.LOCAL)
        runCurrent()
        // The SAME observer — no new VM, no restart — must now report local.
        // This is the exact regression: the row used to say "(خاموش)" forever.
        assertEquals(AiMode.LOCAL, mode.value)
        assertEquals("هوش مصنوعی (روی دستگاه)", MoreVm.aiLabel(mode.value))
    }

    // ---- path 3: import / consent reset ----

    @Test fun `an import that leaves mode off is reported as off`() = runTest {
        val dao = FakeDao()
        val mode = observe(dao)
        AiSettingsRepository(dao, com.hamdars.app.ai.provider.local.ModelFileStore(java.nio.file.Files.createTempDirectory("model-store-stub").toFile(), Unit)).setMode(AiMode.LOCAL)
        runCurrent()
        assertEquals(AiMode.LOCAL, mode.value)
        // Replace-all import writes the whole row back (this is what an import
        // of a backup taken with AI off does) — on the SAME observer.
        dao.upsertSettings(AiSettings(mode = "NONE", consentVersion = 0, consentAt = null))
        runCurrent()
        assertEquals(AiMode.NONE, mode.value)
    }

    @Test fun `imported REMOTE without consent still reads as off, never as remote`() = runTest {
        val dao = FakeDao()
        // A backup from a device that had granted consent, imported on a fresh
        // install that has not: the row says REMOTE, consent is absent.
        val mode = observe(dao)
        dao.upsertSettings(
            AiSettings(mode = "REMOTE", consentVersion = 0, consentAt = null),
        )
        runCurrent()
        // The consent gate must win over the stored string.
        assertEquals(AiMode.NONE, mode.value)
    }

    @Test fun `imported REMOTE with consent reads as remote`() = runTest {
        val dao = FakeDao()
        val mode = observe(dao)
        dao.upsertSettings(
            AiSettings(
                mode = "REMOTE",
                consentVersion = AiSettingsRepository.CONSENT_VERSION,
                consentAt = 1_700_000_000_000L,
            ),
        )
        runCurrent()
        assertEquals(AiMode.REMOTE, mode.value)
    }

    // ---- the writer invariant ----

    @Test fun `an unknown mode string degrades to off rather than lying`() = runTest {
        val dao = FakeDao()
        val mode = observe(dao)
        dao.upsertSettings(AiSettings(mode = "SOMETHING_NEW", consentVersion = 0, consentAt = null))
        runCurrent()
        assertEquals(AiMode.NONE, mode.value)
    }

    @Test fun `the repository refuses an unconsented remote switch`() = runTest {
        val dao = FakeDao()
        val repo = AiSettingsRepository(dao, com.hamdars.app.ai.provider.local.ModelFileStore(java.nio.file.Files.createTempDirectory("model-store-stub").toFile(), Unit))
        val mode = observe(dao)
        repo.setMode(AiMode.REMOTE) // no consent yet
        runCurrent()
        assertEquals(AiMode.NONE, mode.value)
    }
}
