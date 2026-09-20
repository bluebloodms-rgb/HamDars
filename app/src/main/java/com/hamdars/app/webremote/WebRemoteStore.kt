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
 * Part A: auto-stop toggle (default ON). Part B adds the per-install salt +
 * passphrase hash beside it.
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

    companion object {
        private const val KEY_AUTO_STOP = "auto_stop"
    }
}
