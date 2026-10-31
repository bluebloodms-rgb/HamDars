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

    suspend fun addSuggestion(capability: String, payloadJson: String): Long {
        val id = dao.insertSuggestion(
            AiSuggestionRow(
                capability = capability,
                payloadJson = payloadJson,
                createdAt = clock.now().toEpochSecond(java.time.ZoneOffset.UTC) * 1000,
            ),
        )
        // BUG-016: same retention contract as history — the suggestion log is
        // exported in every backup, so it cannot grow without bound.
        dao.pruneSuggestions(HISTORY_KEEP)
        return id
    }

    /**
     * [targetId] is the row the suggestion produced, when it produced one. A
     * tool that only reads has no target, and an agent action may legitimately
     * create nothing referencable — so null is allowed and stored as null.
     */
    suspend fun markAccepted(id: Long, targetId: Long?) =
        dao.decideSuggestion(id, "ACCEPTED", targetId, clock.now().toEpochSecond(java.time.ZoneOffset.UTC) * 1000)

    suspend fun markRejected(id: Long) =
        dao.decideSuggestion(id, "REJECTED", null, clock.now().toEpochSecond(java.time.ZoneOffset.UTC) * 1000)

    suspend fun markDismissed(id: Long) =
        dao.decideSuggestion(id, "DISMISSED", null, clock.now().toEpochSecond(java.time.ZoneOffset.UTC) * 1000)

    suspend fun suggestionStatus(id: Long): String? = dao.suggestion(id)?.status

    /**
     * Forgets undecided suggestions from one source. Used to clear agent
     * proposals the user never acted on — the rows are inert (nothing can commit
     * a PENDING row without the in-memory action, which does not survive process
     * death) but they would otherwise sit in the log and in every backup export.
     */
    suspend fun clearPendingForCapability(capability: String) =
        dao.clearPendingForCapability(capability)

    suspend fun clearAll() {
        dao.clearHistory()
        dao.clearSuggestions()
    }

    private fun sha256(text: String): String =
        MessageDigest.getInstance("SHA-256").digest(text.toByteArray())
            .joinToString("") { "%02x".format(it) }
}
