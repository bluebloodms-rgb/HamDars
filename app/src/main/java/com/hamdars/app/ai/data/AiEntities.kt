package com.hamdars.app.ai.data

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.PrimaryKey
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/*
 * AI-phase tables (schema v4 — AI execution doc §9).
 * The API key lives in app-private storage (ApiKeyStore), NEVER in any of these
 * tables, so backups can never leak it. History stores only a prompt digest,
 * never the full prompt text.
 */

/** Single-row AI master switch. mode=NONE keeps the app 100% AI-free. */
@Entity(tableName = "ai_settings")
data class AiSettings(
    @PrimaryKey val id: Int = 1,
    val mode: String = "NONE",                 // NONE | LOCAL | REMOTE
    val consentVersion: Int = 0,               // remote consent text version accepted
    val consentAt: Long? = null,               // epoch ms, from AppClock
)

/** Single-row remote (OpenAI-compatible) endpoint configuration. */
@Entity(tableName = "ai_remote_config")
data class AiRemoteConfig(
    @PrimaryKey val id: Int = 1,
    val baseUrl: String = "",
    val model: String = "",
    val timeoutSeconds: Int = 60,
    val maxTokens: Int = 512,
    val temperature: Double = 0.2,
    // RESERVED — not yet honoured by the request path. Kept deliberately (owner
    // instruction, 2026-09-27: do not remove): it is the knob 9Router-style
    // multi-endpoint routing will need, where one provider 429s or times out and
    // the call has to be replayed against the next endpoint rather than the same
    // one. Today `retryMax` has no reader, so do not assume a retry loop honours
    // it — see STATUS §3 for the unverified note. Deleting it now would silently
    // drop a stored preference and lose the value on the next remote-config sync.
    val retryMax: Int = 2,
    val sendCourseNames: Int = 1,              // privacy toggle (1 = send)
)

/** Single-row local model installation state. */
@Entity(tableName = "ai_local_model")
data class AiLocalModel(
    @PrimaryKey val id: Int = 1,
    val displayName: String = "",
    val fileName: String = "",
    val expectedSha256: String = "",
    val sizeBytes: Long = 0,
    val status: String = "NOT_INSTALLED",      // NOT_INSTALLED|DOWNLOADING|IMPORTING|VERIFYING|READY|FAILED|MISSING
    val sourceUrl: String? = null,
    /** Verified at startup by AiRepository.verifyLocalModel() (BUG-015/025). */
    val fileExists: Boolean = true,
)

/** Telemetry only: outcome stats. Full prompt text is never stored. */
@Entity(tableName = "ai_history")
data class AiHistoryRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val capability: String,
    val providerMode: String,
    val promptDigest: String,                  // sha256 of the prompt text
    val success: Boolean,
    val errorKind: String? = null,
    val elapsedMs: Long,
    val createdAt: Long,                       // epoch ms, from AppClock
)

/** Every AI suggestion with the user's decision (PENDING|ACCEPTED|REJECTED|DISMISSED). */
@Entity(tableName = "ai_suggestions")
data class AiSuggestionRow(
    @PrimaryKey(autoGenerate = true) val id: Long = 0,
    val capability: String,
    val payloadJson: String,                   // serialized TaskDraft
    val status: String = "PENDING",
    val targetEntity: String? = null,
    val targetId: Long? = null,
    val createdAt: Long,
    val decidedAt: Long? = null,
)

@Dao
interface AiDao {
    // ---- settings ----
    @Query("SELECT * FROM ai_settings WHERE id = 1")
    fun observeSettings(): Flow<AiSettings?>

    @Query("SELECT * FROM ai_settings WHERE id = 1")
    suspend fun settings(): AiSettings?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertSettings(value: AiSettings)

    @Query("SELECT * FROM ai_remote_config WHERE id = 1")
    fun observeRemoteConfig(): Flow<AiRemoteConfig?>

    @Query("SELECT * FROM ai_remote_config WHERE id = 1")
    suspend fun remoteConfig(): AiRemoteConfig?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertRemoteConfig(value: AiRemoteConfig)

    @Query("SELECT * FROM ai_local_model WHERE id = 1")
    fun observeLocalModel(): Flow<AiLocalModel?>

    @Query("SELECT * FROM ai_local_model WHERE id = 1")
    suspend fun localModel(): AiLocalModel?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertLocalModel(value: AiLocalModel)

    // ---- history ----
    @Insert
    suspend fun insertHistory(row: AiHistoryRow): Long

    @Query("SELECT * FROM ai_history ORDER BY createdAt DESC LIMIT :limit")
    suspend fun recentHistory(limit: Int): List<AiHistoryRow>

    @Query("SELECT COUNT(*) FROM ai_history")
    suspend fun historyCount(): Int

    @Query("DELETE FROM ai_history WHERE id NOT IN (SELECT id FROM ai_history ORDER BY createdAt DESC LIMIT :keep)")
    suspend fun pruneHistory(keep: Int)

    @Query("DELETE FROM ai_history")
    suspend fun clearHistory()

    // ---- suggestions ----
    @Insert
    suspend fun insertSuggestion(row: AiSuggestionRow): Long

    /**
     * BUG-016 retention: keep the newest `keep` suggestions by createdAt DESC
     * (bound parameter; mirrors [pruneHistory] exactly).
     */
    @Query(
        "DELETE FROM ai_suggestions WHERE id NOT IN " +
            "(SELECT id FROM ai_suggestions ORDER BY createdAt DESC LIMIT :keep)"
    )
    suspend fun pruneSuggestions(keep: Int)

    @Query("SELECT * FROM ai_suggestions WHERE id = :id")
    suspend fun suggestion(id: Long): AiSuggestionRow?

    @Query("SELECT * FROM ai_suggestions ORDER BY createdAt DESC")
    suspend fun allSuggestions(): List<AiSuggestionRow>

    @Query("UPDATE ai_suggestions SET status = :status, targetId = :targetId, decidedAt = :decidedAt WHERE id = :id")
    suspend fun decideSuggestion(id: Long, status: String, targetId: Long?, decidedAt: Long)

    @Query("DELETE FROM ai_suggestions")
    suspend fun clearSuggestions()

    /**
     * Drops undecided suggestions for one capability.
     *
     * Scoped by capability on purpose: `clearSuggestions()` would also throw away
     * the user's own quick-add history, which is the app's record of what it
     * suggested and what they did about it.
     */
    @Query("DELETE FROM ai_suggestions WHERE capability = :capability AND status = 'PENDING'")
    suspend fun clearPendingForCapability(capability: String)
}

/** UI-friendly view of [AiSettings] (mode enum + derived consent flag). */
data class AiSettingsUi(
    val mode: com.hamdars.app.ai.provider.AiMode = com.hamdars.app.ai.provider.AiMode.NONE,
    val consentOk: Boolean = false,
)

/** Maps the stored row to UI state; unknown mode strings fall back to NONE. */
fun AiSettings.toUi(): AiSettingsUi = AiSettingsUi(
    mode = com.hamdars.app.ai.settings.AiSettingsRepository.effectiveMode(this),
    consentOk = consentVersion == com.hamdars.app.ai.settings.AiSettingsRepository.CONSENT_VERSION &&
        consentAt != null,
)

/** UI-friendly view of [AiRemoteConfig] (privacy toggle as Boolean). */
data class AiRemoteConfigUi(
    val baseUrl: String = "",
    val model: String = "",
    val timeoutSeconds: Int = 60,
    val maxTokens: Int = 512,
    val temperature: Double = 0.2,
    val retryMax: Int = 2,
    val sendCourseNames: Boolean = true,
)

/** Maps the stored row to UI state. */
fun AiRemoteConfig.toUi(): AiRemoteConfigUi = AiRemoteConfigUi(
    baseUrl = baseUrl,
    model = model,
    timeoutSeconds = timeoutSeconds,
    maxTokens = maxTokens,
    temperature = temperature,
    retryMax = retryMax,
    sendCourseNames = sendCourseNames != 0,
)

/** Maps edited UI state back to the stored row. */
fun AiRemoteConfigUi.toEntity(): AiRemoteConfig = AiRemoteConfig(
    baseUrl = baseUrl,
    model = model,
    timeoutSeconds = timeoutSeconds,
    maxTokens = maxTokens,
    temperature = temperature,
    retryMax = retryMax,
    sendCourseNames = if (sendCourseNames) 1 else 0,
)

