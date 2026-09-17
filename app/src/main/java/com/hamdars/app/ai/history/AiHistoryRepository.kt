package com.hamdars.app.ai.history

import com.hamdars.app.ai.data.AiDao
import com.hamdars.app.ai.data.AiHistoryRow
import com.hamdars.app.ai.data.AiSuggestionRow
import com.hamdars.app.core.time.AppClock
import java.security.MessageDigest
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AI telemetry + suggestion log (AI doc §9). History keeps only a sha256
 * digest of prompts — never the full text — and is pruned to the last 100 rows.
 */
@Singleton
class AiHistoryRepository @Inject constructor(
    private val dao: AiDao,
    private val clock: AppClock,
) {
    companion object {
        const val HISTORY_KEEP = 100
    }

    suspend fun record(
        capability: String,
        providerMode: String,
        promptText: String,
        success: Boolean,
        errorKind: String?,
        elapsedMs: Long,
    ) {
        dao.insertHistory(
            AiHistoryRow(
                capability = capability,
                providerMode = providerMode,
                promptDigest = sha256(promptText),
                success = success,
                errorKind = errorKind,
                elapsedMs = elapsedMs,
                createdAt = clock.now().toEpochSecond(java.time.ZoneOffset.UTC) * 1000,
            ),
        )
        dao.pruneHistory(HISTORY_KEEP)
    }

    suspend fun addSuggestion(capability: String, payloadJson: String): Long =
        dao.insertSuggestion(
            AiSuggestionRow(
                capability = capability,
                payloadJson = payloadJson,
                createdAt = clock.now().toEpochSecond(java.time.ZoneOffset.UTC) * 1000,
            ),
        )

    suspend fun markAccepted(id: Long, targetId: Long) =
        dao.decideSuggestion(id, "ACCEPTED", targetId, clock.now().toEpochSecond(java.time.ZoneOffset.UTC) * 1000)

    suspend fun markRejected(id: Long) =
        dao.decideSuggestion(id, "REJECTED", null, clock.now().toEpochSecond(java.time.ZoneOffset.UTC) * 1000)

    suspend fun markDismissed(id: Long) =
        dao.decideSuggestion(id, "DISMISSED", null, clock.now().toEpochSecond(java.time.ZoneOffset.UTC) * 1000)

    suspend fun suggestionStatus(id: Long): String? = dao.suggestion(id)?.status

    suspend fun clearAll() {
        dao.clearHistory()
        dao.clearSuggestions()
    }

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
            .joinToString("") { "%02x".format(it) }
}
