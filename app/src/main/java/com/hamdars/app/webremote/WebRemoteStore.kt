package com.hamdars.app.webremote

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * WebRemote prefs (Keystore-backed; never in Room, so never in backups/logs).
 * Part A: auto-stop toggle (default ON). Part B: per-install random salt +
 * SHA-256 passphrase hash beside it (hash never leaves this file).
 */
@Singleton
class WebRemoteStore @Inject constructor(
    @ApplicationContext context: Context,
) {
    private val appCtx = context.applicationContext

    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(appCtx)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            appCtx,
            "hamdars_webremote",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    var autoStopEnabled: Boolean
        get() = try {
            prefs.getBoolean(KEY_AUTO_STOP, true)
        } catch (e: Exception) {
            true
        }
        set(value) {
            runCatching { prefs.edit().putBoolean(KEY_AUTO_STOP, value).apply() }
        }

    /** True once a passphrase has been set (salt row exists). */
    val passphraseSet: Boolean
        get() = try {
            prefs.getString(KEY_SALT, null) != null && prefs.getString(KEY_HASH, null) != null
        } catch (e: Exception) {
            false
        }

    /**
     * Store a NEW passphrase: generates a fresh salt, invalidating nothing by
     * itself — the caller (controller) invalidates sessions + resets the
     * rate limiter. [normalized] must already pass `PassphraseRules.validate`.
     */
    fun setPassphrase(normalized: String) {
        val salt = PassphraseHash.newSalt()
        val hash = PassphraseHash.hash(salt, normalized)
        prefs.edit()
            .putString(KEY_SALT, android.util.Base64.encodeToString(salt, android.util.Base64.NO_WRAP))
            .putString(KEY_HASH, android.util.Base64.encodeToString(hash, android.util.Base64.NO_WRAP))
            .apply()
    }

    /** Timing-safe verify against the stored salt+hash; false when unset. */
    fun verifyPassphrase(normalized: String): Boolean {
        return try {
            val saltB64 = prefs.getString(KEY_SALT, null) ?: return false
            val hashB64 = prefs.getString(KEY_HASH, null) ?: return false
            val salt = android.util.Base64.decode(saltB64, android.util.Base64.NO_WRAP)
            val expected = android.util.Base64.decode(hashB64, android.util.Base64.NO_WRAP)
            PassphraseHash.matches(salt, normalized, expected)
        } catch (e: Exception) {
            false
        }
    }

    companion object {
        private const val KEY_AUTO_STOP = "auto_stop"
        private const val KEY_SALT = "web_pass_salt"
        private const val KEY_HASH = "web_pass_hash"
    }
}
