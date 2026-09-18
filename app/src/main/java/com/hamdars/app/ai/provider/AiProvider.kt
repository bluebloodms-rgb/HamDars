package com.hamdars.app.ai.provider

import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeout
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.coroutines.cancellation.CancellationException

/**
 * A single inference backend. Implementations must be side-effect free with
 * respect to the app's data layer: string in, string out, nothing else.
 */
interface AiProvider {
    val mode: AiMode

    /** local: model installed & loadable — remote: settings complete. */
    suspend fun isReady(): Boolean

    suspend fun complete(request: AiRequest): AiOutcome
}

/** Delegates to the provider selected in AI settings (AI doc §3.2). */
@Singleton
class AiRouter @Inject constructor(
    private val modeProvider: suspend () -> AiMode,
    private val local: AiProvider,
    private val remote: AiProvider,
) : AiProvider {

    override val mode: AiMode get() = throw UnsupportedOperationException("use activeMode flow")

    /** The currently selected mode (for telemetry labels like ai_history). */
    suspend fun activeMode(): AiMode = currentMode()

    override suspend fun isReady(): Boolean = when (currentMode()) {
        AiMode.LOCAL -> local.isReady()
        AiMode.REMOTE -> remote.isReady()
        AiMode.NONE -> false
    }

    override suspend fun complete(request: AiRequest): AiOutcome {
        val provider = when (val m = currentMode()) {
            AiMode.LOCAL -> local
            AiMode.REMOTE -> remote
            AiMode.NONE -> return AiOutcome.Failure(AiError.NotConfigured)
        }
        return try {
            withTimeout(request.timeoutMs) { provider.complete(request) }
        } catch (e: CancellationException) {
            // Never swallow cancellation — the caller's scope decides.
            if (e is TimeoutCancellationException) AiOutcome.Failure(AiError.Timeout) else throw e
        } catch (e: Exception) {
            AiOutcome.Failure(AiError.Network)
        }
    }

    private suspend fun currentMode(): AiMode = modeProvider()
}
