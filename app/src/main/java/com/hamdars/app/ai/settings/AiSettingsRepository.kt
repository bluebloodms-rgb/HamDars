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
class AiSettingsRepository @Inject constructor(private val dao: AiDao) {

    companion object {
        const val CONSENT_VERSION = 1 // bump → consent asked again
    }

    fun observeMode(): Flow<AiMode> =
        dao.observeSettings().map { it?.mode?.let { m -> AiMode.valueOf(m) } ?: AiMode.NONE }

    suspend fun mode(): AiMode = observeMode().first()

    fun observeSettings(): Flow<AiSettings> = dao.observeSettings().map { it ?: AiSettings() }

    fun observeRemoteConfig(): Flow<AiRemoteConfig> =
        dao.observeRemoteConfig().map { it ?: AiRemoteConfig() }

    suspend fun remoteConfig(): AiRemoteConfig = dao.remoteConfig() ?: AiRemoteConfig()

    fun observeLocalModel(): Flow<AiLocalModel> =
        dao.observeLocalModel().map { it ?: AiLocalModel() }

    suspend fun setMode(mode: AiMode) {
        val s = dao.settings() ?: AiSettings()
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
        return s.consentVersion >= CONSENT_VERSION && s.consentAt != null
    }

    suspend fun saveRemoteConfig(value: AiRemoteConfig) = dao.upsertRemoteConfig(value)

    suspend fun saveLocalModel(value: AiLocalModel) = dao.upsertLocalModel(value)
}

