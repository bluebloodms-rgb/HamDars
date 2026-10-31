package com.hamdars.app.ai.settings

import com.hamdars.app.ai.data.AiDao
import com.hamdars.app.ai.data.AiHistoryRow
import com.hamdars.app.ai.data.AiLocalModel
import com.hamdars.app.ai.data.AiRemoteConfig
import com.hamdars.app.ai.data.AiSettings
import com.hamdars.app.ai.data.AiSuggestionRow
import com.hamdars.app.ai.provider.local.ModelFileStore
import com.hamdars.app.core.time.AppClock
import java.io.File
import java.nio.file.Files
import java.time.LocalDateTime
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * BUG-015/025 — the model-integrity check that used to be inert (callers
 * passed `""` as the expected SHA) now has a real digest and a real verdict:
 * a READY row whose file is gone/corrupt transitions to MISSING with
 * `fileExists=false`, and a healthy model leaves the row untouched (cold
 * start stays write-free in the steady state).
 */
class VerifyLocalModelTest {

    private val clock = object : AppClock {
        override fun now(): LocalDateTime = LocalDateTime.of(2026, 10, 31, 16, 0)
    }

    private class FakeAiDao(initial: AiLocalModel?) : AiDao {
        var model: AiLocalModel? = initial
        var writes = 0

        private val settingsFlow = MutableStateFlow<AiSettings?>(null)

        override fun observeSettings(): Flow<AiSettings?> = settingsFlow
        override suspend fun settings(): AiSettings? = settingsFlow.value
        override suspend fun upsertSettings(value: AiSettings) { settingsFlow.value = value }
        override fun observeRemoteConfig(): Flow<AiRemoteConfig?> = MutableStateFlow(null)
        override suspend fun remoteConfig(): AiRemoteConfig? = null
        override suspend fun upsertRemoteConfig(value: AiRemoteConfig) = Unit
        override fun observeLocalModel(): Flow<AiLocalModel?> = MutableStateFlow(model)
        override suspend fun localModel(): AiLocalModel? = model
        override suspend fun upsertLocalModel(value: AiLocalModel) { writes++; model = value }
        override suspend fun insertHistory(row: AiHistoryRow): Long = 0
        override suspend fun recentHistory(limit: Int): List<AiHistoryRow> = emptyList()
        override suspend fun historyCount(): Int = 0
        override suspend fun pruneHistory(keep: Int) = Unit
        override suspend fun clearHistory() = Unit
        override suspend fun insertSuggestion(row: AiSuggestionRow): Long = 0
        override suspend fun pruneSuggestions(keep: Int) = Unit
        override suspend fun suggestion(id: Long): AiSuggestionRow? = null
        override suspend fun allSuggestions(): List<AiSuggestionRow> = emptyList()
        override suspend fun decideSuggestion(id: Long, status: String, targetId: Long?, decidedAt: Long) = Unit
        override suspend fun clearSuggestions() = Unit
        override suspend fun clearPendingForCapability(capability: String) = Unit
    }

    private fun tempStore(): ModelFileStore {
        val dir = Files.createTempDirectory("models-test").toFile()
        return ModelFileStore(dir, Unit)
    }

    private fun seedFile(store: ModelFileStore, name: String, bytes: ByteArray): String {
        val f = File(store.modelFile(name).path)
        f.parentFile?.mkdirs()
        f.writeBytes(bytes)
        return ModelFileStore.sha256Of(f)
    }

    @Test
    fun `healthy READY model verifies without a single write`() = runTest {
        val store = tempStore()
        val sha = seedFile(store, "model.task", byteArrayOf(1, 2, 3, 4, 5))
        val dao = FakeAiDao(
            AiLocalModel(
                displayName = "qwen", fileName = "model.task", expectedSha256 = sha,
                sizeBytes = 5, status = "READY", fileExists = true,
            ),
        )
        val repo = AiSettingsRepository(dao, store)

        assertTrue(repo.verifyLocalModel())
        assertEquals("steady state must not rewrite the row", 0, dao.writes)
    }

    @Test
    fun `deleted file transitions READY to MISSING`() = runTest {
        val store = tempStore()
        val sha = seedFile(store, "model.task", byteArrayOf(1, 2, 3))
        store.deleteModel("model.task")
        val dao = FakeAiDao(
            AiLocalModel(
                displayName = "qwen", fileName = "model.task", expectedSha256 = sha,
                sizeBytes = 3, status = "READY", fileExists = true,
            ),
        )
        val repo = AiSettingsRepository(dao, store)

        assertFalse(repo.verifyLocalModel())
        val m = dao.model!!
        assertEquals("MISSING", m.status)
        assertFalse(m.fileExists)
    }

    @Test
    fun `corrupted file (sha mismatch) transitions READY to MISSING`() = runTest {
        val store = tempStore()
        val sha = seedFile(store, "model.task", byteArrayOf(1, 2, 3))
        // Corrupt after hashing: same length, different content.
        File(store.modelFile("model.task").path).writeBytes(byteArrayOf(9, 9, 9))
        val dao = FakeAiDao(
            AiLocalModel(
                displayName = "qwen", fileName = "model.task", expectedSha256 = sha,
                sizeBytes = 3, status = "READY", fileExists = true,
            ),
        )
        val repo = AiSettingsRepository(dao, store)

        assertFalse(repo.verifyLocalModel())
        assertEquals("MISSING", dao.model!!.status)
    }

    @Test
    fun `blank expected sha still catches deletion (the pre-v8 rows)`() = runTest {
        val store = tempStore()
        seedFile(store, "model.task", byteArrayOf(1, 2, 3))
        store.deleteModel("model.task")
        val dao = FakeAiDao(
            AiLocalModel(
                displayName = "old", fileName = "model.task", expectedSha256 = "",
                sizeBytes = 3, status = "READY", fileExists = true,
            ),
        )
        val repo = AiSettingsRepository(dao, store)

        assertFalse(repo.verifyLocalModel())
        assertEquals("MISSING", dao.model!!.status)
    }

    @Test
    fun `non-READY rows are not touched`() = runTest {
        val store = tempStore()
        val dao = FakeAiDao(AiLocalModel(displayName = "", fileName = "", status = "NOT_INSTALLED"))
        val repo = AiSettingsRepository(dao, store)

        assertFalse(repo.verifyLocalModel())
        assertEquals("NOT_INSTALLED", dao.model!!.status)
        assertEquals(0, dao.writes)
    }

    @Test
    fun `drifted fileExists flag heals without changing status`() = runTest {
        val store = tempStore()
        val sha = seedFile(store, "model.task", byteArrayOf(7, 7, 7))
        val dao = FakeAiDao(
            AiLocalModel(
                displayName = "qwen", fileName = "model.task", expectedSha256 = sha,
                sizeBytes = 3, status = "READY", fileExists = false, // pre-v8 drift
            ),
        )
        val repo = AiSettingsRepository(dao, store)

        assertTrue(repo.verifyLocalModel())
        assertEquals("READY", dao.model!!.status)
        assertTrue(dao.model!!.fileExists)
    }
}
