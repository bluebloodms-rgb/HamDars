package com.hamdars.app.ai.di

import com.hamdars.app.ai.data.AiDao
import com.hamdars.app.ai.provider.AiMode
import com.hamdars.app.ai.provider.AiProvider
import com.hamdars.app.ai.provider.RemoteAiProvider
import com.hamdars.app.ai.provider.local.LocalAiProvider
import com.hamdars.app.ai.provider.RemoteConfigProvider
import com.hamdars.app.ai.provider.RemoteEndpoint
import com.hamdars.app.ai.settings.AiSettingsRepository
import com.hamdars.app.ai.settings.ApiKeyStore
import com.hamdars.app.ai.settings.FileApiKeyStore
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
}
