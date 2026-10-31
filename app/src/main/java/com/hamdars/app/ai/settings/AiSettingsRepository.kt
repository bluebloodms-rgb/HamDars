package com.hamdars.app.ai.settings

import com.hamdars.app.ai.data.AiDao
import com.hamdars.app.ai.provider.AiMode
import com.hamdars.app.ai.data.AiLocalModel
import com.hamdars.app.ai.data.AiRemoteConfig
import com.hamdars.app.ai.data.AiSettings
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Flow-based AI settings (AI execution doc §3.1 / §10). */
@Singleton
class AiSettingsRepository @Inject constructor(
    private val dao: AiDao,
    private val modelStore: com.hamdars.app.ai.provider.local.ModelFileStore,
) {

    companion object {
        const val CONSENT_VERSION = 2

        fun effectiveMode(settings: AiSettings?): AiMode {
            val mode = AiMode.entries.firstOrNull { it.name == settings?.mode } ?: AiMode.NONE
            return if (mode == AiMode.REMOTE &&
                (settings?.consentVersion != CONSENT_VERSION || settings.consentAt == null)
            ) AiMode.NONE else mode
        }
    }

    fun observeMode(): Flow<AiMode> =
        dao.observeSettings().map { effectiveMode(it) }

    suspend fun mode(): AiMode = observeMode().first()

    fun observeSettings(): Flow<AiSettings> = dao.observeSettings().map { it ?: AiSettings() }

    fun observeRemoteConfig(): Flow<AiRemoteConfig> =
        dao.observeRemoteConfig().map { it ?: AiRemoteConfig() }

    suspend fun remoteConfig(): AiRemoteConfig = dao.remoteConfig() ?: AiRemoteConfig()

    fun observeLocalModel(): Flow<AiLocalModel> =
        dao.observeLocalModel().map { it ?: AiLocalModel() }

    suspend fun localModel(): AiLocalModel = dao.localModel() ?: AiLocalModel()

    suspend fun setMode(mode: AiMode) {
        val s = dao.settings() ?: AiSettings()
        if (mode == AiMode.REMOTE && !hasValidConsent()) return
        dao.upsertSettings(s.copy(mode = mode.name))
    }

    suspend fun acceptConsent(clockNow: Long) {
        val s = dao.settings() ?: AiSettings()
        dao.upsertSettings(
            s.copy(consentVersion = CONSENT_VERSION, consentAt = clockNow),
        )
    }

    suspend fun hasValidConsent(): Boolean {
        val s = dao.settings() ?: return false
        return s.consentVersion == CONSENT_VERSION && s.consentAt != null
    }

    suspend fun saveRemoteConfig(value: AiRemoteConfig) = dao.upsertRemoteConfig(value)

    suspend fun saveLocalModel(value: AiLocalModel) = dao.upsertLocalModel(value)

    /**
     * BUG-015/025: startup model-integrity check. A `READY` row is only as
     * good as the file behind it — if the file was deleted, emptied or
     * corrupted after the install, the row is transitioned to `MISSING`
     * (`fileExists = false`) so the UI can offer a re-seed instead of a bogus
     * READY. A healthy model is NOT rewritten (cold start stays write-free in
     * the steady state); only drift heals.
     *
     * @return true when a READY model is really on disk with a matching SHA-256.
     */
    suspend fun verifyLocalModel(): Boolean {
        val model = localModel()
        if (model.status != "READY") return false
        val file = modelStore.modelFile(model.fileName)
        if (!file.exists() || file.length() == 0L) {
            saveLocalModel(model.copy(status = "MISSING", fileExists = false))
            return false
        }
        val actualSha = com.hamdars.app.ai.provider.local.ModelFileStore.sha256Of(file)
        if (model.expectedSha256.isNotBlank() && !actualSha.equals(model.expectedSha256, ignoreCase = true)) {
            saveLocalModel(model.copy(status = "MISSING", fileExists = false))
            return false
        }
        if (!model.fileExists) {
            // The flag drifted (e.g. an older row from before v8): heal it.
            saveLocalModel(model.copy(fileExists = true))
        }
        return true
    }
}

