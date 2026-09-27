package com.hamdars.app.ai.proxy

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

interface ProxyStore {
    fun get(): ProxySettings
    fun set(value: ProxySettings)
}

/**
 * Proxy settings in their own `EncryptedSharedPreferences` file
 * (`hamdars_ai_proxy`), same AES256_SIV/AES256_GCM scheme as the API key store.
 *
 * Why encrypted and why separate:
 *
 *  - **Encrypted** because a proxy may carry a username and password, which is
 *    the same class of secret as the API key. That is also why SOCKS5 credentials
 *    are refused outright rather than stored and ignored.
 *  - **A separate file** so this never lands in a backup export. The AI key is
 *    already excluded from backups on purpose; network plumbing belongs to the
 *    install, not to the exported data. A separate file also means enabling the
 *    backup round-trip has nothing to learn about proxies.
 *
 * There is deliberately **no Room table**: a proxy needs no migration, no
 * `MIGRATION_6_7`, and no `BACKUP_VERSION` bump — which matters while the owner's
 * gold backup v6 is still pending restore (STATUS_FOR_REVIEW.md §4).
 *
 * Every read and write is failure-tolerant. A store that cannot be opened must
 * degrade to "no proxy", never crash the app on launch.
 */
@Singleton
class EncryptedProxyStore @Inject constructor(
    @ApplicationContext context: Context,
) : ProxyStore {

    private val appCtx = context.applicationContext

    private val prefs: SharedPreferences? by lazy {
        try {
            val masterKey = MasterKey.Builder(appCtx)
                .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
                .build()
            EncryptedSharedPreferences.create(
                appCtx,
                FILE,
                masterKey,
                EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
                EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
            )
        } catch (e: Exception) {
            null
        }
    }

    @Synchronized
    override fun get(): ProxySettings {
        val p = prefs ?: return ProxySettings()
        return try {
            ProxySettings(
                type = ProxyType.parse(p.getString(KEY_TYPE, null)),
                host = p.getString(KEY_HOST, "").orEmpty(),
                port = p.getInt(KEY_PORT, 0),
                user = p.getString(KEY_USER, "").orEmpty(),
                password = p.getString(KEY_PASSWORD, "").orEmpty(),
            )
        } catch (e: Exception) {
            ProxySettings()
        }
    }

    @Synchronized
    override fun set(value: ProxySettings) {
        val p = prefs ?: return
        try {
            p.edit()
                .putString(KEY_TYPE, value.type.name)
                .putString(KEY_HOST, value.host.trim())
                .putInt(KEY_PORT, value.port)
                .putString(KEY_USER, value.user)
                .putString(KEY_PASSWORD, value.password)
                .apply()
        } catch (e: Exception) {
            // Nothing to do: the store is unusable and `get` already reports
            // "no proxy", so the app keeps working without one.
        }
    }

    companion object {
        const val FILE = "hamdars_ai_proxy"
        private const val KEY_TYPE = "proxy_type"
        private const val KEY_HOST = "proxy_host"
        private const val KEY_PORT = "proxy_port"
        private const val KEY_USER = "proxy_user"
        private const val KEY_PASSWORD = "proxy_password"
    }
}
