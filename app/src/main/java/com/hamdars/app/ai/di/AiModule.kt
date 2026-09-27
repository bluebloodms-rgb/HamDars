package com.hamdars.app.ai.di

import com.hamdars.app.ai.agent.ChellehServiceChecker
import com.hamdars.app.ai.agent.VocabQueries
import com.hamdars.app.ai.agent.VocabServiceQueries
import com.hamdars.app.ai.agent.HabitChecker
import com.hamdars.app.ai.agent.TaskServiceWriter
import com.hamdars.app.ai.agent.TaskWriter
import com.hamdars.app.ai.data.AiDao
import com.hamdars.app.ai.http.CappedHttp
import com.hamdars.app.ai.provider.AiMode
import com.hamdars.app.ai.provider.AiProvider
import com.hamdars.app.ai.provider.RemoteAiProvider
import com.hamdars.app.ai.provider.local.LocalAiProvider
import com.hamdars.app.ai.provider.RemoteConfigProvider
import com.hamdars.app.ai.provider.RemoteEndpoint
import com.hamdars.app.ai.settings.AiSettingsRepository
import com.hamdars.app.ai.proxy.EncryptedProxyStore
import com.hamdars.app.ai.proxy.ProxyStore
import com.hamdars.app.ai.settings.ApiKeyStore
import com.hamdars.app.ai.settings.FileApiKeyStore
import com.hamdars.app.service.ChellehService
import com.hamdars.app.service.TaskService
import com.hamdars.app.service.VocabService
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.components.SingletonComponent
import kotlinx.coroutines.flow.first
import javax.inject.Singleton

/** AI wiring (AI execution doc §3.4). */
@Module
@InstallIn(SingletonComponent::class)
object AiModule {

    @Provides @Singleton
    fun provideApiKeyStore(store: FileApiKeyStore): ApiKeyStore = store

    @Provides @Singleton
    fun provideProxyStore(store: EncryptedProxyStore): ProxyStore = store

    @Provides @Singleton
    fun provideRemoteConfigProvider(settings: AiSettingsRepository): RemoteConfigProvider =
        RemoteConfigProvider {
            val c = settings.remoteConfig()
            RemoteEndpoint(
                baseUrl = c.baseUrl,
                model = c.model,
                timeoutSeconds = c.timeoutSeconds,
            )
        }

    @Provides @Singleton
    fun provideAiProvider(
        settings: AiSettingsRepository,
        local: LocalAiProvider,
        remote: RemoteAiProvider,
    ): AiProvider {
        // Wrap with the router for mode delegation + withTimeout + cancel policy.
        return com.hamdars.app.ai.provider.AiRouter(
            modeProvider = { settings.mode() },
            local = local,
            remote = remote,
        )
    }

    // The agent writes through narrow seams rather than the concrete services,
    // so its tests do not need a real DAO graph plus a real ReminderScheduler.
    // `TaskService` and `ChellehService` satisfy these structurally — nothing in
    // `service/` changes or even knows this module exists.
    @Provides @Singleton
    fun provideCappedHttp(proxyStore: ProxyStore) = CappedHttp(proxyStore)

    @Provides
    fun provideTaskWriter(service: TaskService): TaskWriter = TaskServiceWriter(service)

    @Provides
    fun provideHabitChecker(service: ChellehService): HabitChecker = ChellehServiceChecker(service)

    @Provides
    fun provideVocabQueries(service: VocabService): VocabQueries = VocabServiceQueries(service)
}
