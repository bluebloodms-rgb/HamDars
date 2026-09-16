package com.hamdars.app.ai.settings

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Stores the remote API key in app-private storage (filesDir), which is:
 * - NOT part of any backup (backups are JSON built from Room rows only),
 * - excluded from `adb backup` (allowBackup=false in the manifest),
 * - wiped together with the app on `pm clear`.
 *
 * TODO(offline): upgrade to androidx.security:security-crypto
 * (EncryptedSharedPreferences) as soon as the artifact is fetchable — the
 * dependency is currently not in the offline Gradle cache (see BUG_REPORT
 * B5/B6 for the same environment constraint). The interface is stable, so the
 * swap is one file.
 */
interface ApiKeyStore {
    fun get(): String?
    fun set(value: String?)
}

@Singleton
class FileApiKeyStore @Inject constructor(
    @ApplicationContext context: Context,
) : ApiKeyStore {
    private val file: File = File(context.filesDir, "ai_key.bin")

    override fun get(): String? = if (file.exists()) {
        try {
            file.readText().trim().takeIf { it.isNotEmpty() }
        } catch (e: Exception) {
            null
        }
    } else {
        null
    }

    override fun set(value: String?) {
        try {
            if (value.isNullOrBlank()) file.delete() else file.writeText(value)
        } catch (e: Exception) {
            // storage hiccup — never crash the settings UI
        }
    }
}
