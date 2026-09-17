package com.hamdars.app.ai.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

interface ApiKeyStore {
    fun get(): String?
    fun set(value: String?)
}

/**
 * Remote API key in Keystore-backed EncryptedSharedPreferences (AI doc §8).
 * Migration chain, oldest first: plaintext filesDir/ai_key.bin → hand-rolled
 * Keystore AES-GCM noBackupFilesDir/ai_key.enc → here. Each stage moves the
 * value forward and deletes its own files, so at most one copy ever exists.
 * Never in Room (backups are JSON from Room rows), never logged.
 */
@Singleton
class FileApiKeyStore @Inject constructor(
    @ApplicationContext context: Context,
) : ApiKeyStore {
    private val appCtx = context.applicationContext
    private val legacyPlain = File(appCtx.filesDir, "ai_key.bin")
    private val legacyEnc = File(appCtx.noBackupFilesDir, "ai_key.enc")

    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(appCtx)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            appCtx,
            "hamdars_ai_keys",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    @Synchronized
    override fun get(): String? = try {
        migrateLegacy()?.let { return it }
        prefs.getString(KEY, null)?.takeIf { it.isNotBlank() }
    } catch (e: Exception) {
        null
    }

    @Synchronized
    override fun set(value: String?) {
        if (value.isNullOrBlank()) {
            runCatching { prefs.edit().remove(KEY).apply() }
            legacyPlain.delete()
            legacyEnc.delete()
            return
        }
        prefs.edit().putString(KEY, value.trim()).apply()
        legacyPlain.delete()
        legacyEnc.delete()
    }

    /**
     * One-shot forward migration from the two previous formats. The hand-rolled
     * AES-GCM blob needs its original alias/key, which may be gone (e.g. key
     * rotation) — then it is deleted rather than left readable-ish on disk.
     */
    private fun migrateLegacy(): String? {
        if (legacyPlain.exists()) {
            val value = runCatching { legacyPlain.readText().trim().takeIf { it.isNotBlank() } }
                .getOrNull()
            legacyPlain.delete()
            if (value != null) {
                runCatching { prefs.edit().putString(KEY, value).apply() }
                legacyEnc.delete()
                return value
            }
        }
        if (legacyEnc.exists()) {
            // Undecryptable without the old hand-rolled key path: drop it. The
            // user re-enters the key once; nothing plaintext is left behind.
            legacyEnc.delete()
        }
        return null
    }

    companion object {
        private const val KEY = "remote_api_key"
    }
}
