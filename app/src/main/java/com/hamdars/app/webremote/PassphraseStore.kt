package com.hamdars.app.webremote

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/** Thrown when the Keystore-backed store cannot be read — always FAIL CLOSED. */
class StoreUnreadable(message: String, cause: Throwable? = null) : Exception(message, cause)

/**
 * SPEC B passphrase storage. Interface so the JVM can simulate a broken store
 * (fail-closed tests); prod impl reuses the proven FileApiKeyStore pattern
 * (Keystore-backed EncryptedSharedPreferences, same "hamdars_webremote" file
 * the lost build used — its keysets survive) with its own key names.
 * SHA-256(salt + UTF-8 passphrase); salt rotates on every passphrase change.
 */
interface PassphraseStore {
    data class Stored(val saltHex: String, val hashHex: String)

    /** null = never set. Throws [StoreUnreadable] when the backend fails. */
    @Throws(StoreUnreadable::class)
    fun load(): Stored?

    fun save(saltHex: String, hashHex: String)

    fun clear()
}

@Singleton
class EncryptedPassphraseStore @Inject constructor(
    @ApplicationContext context: Context,
) : PassphraseStore {
    private val appCtx = context.applicationContext

    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(appCtx)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            appCtx,
            PREFS_FILE,
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    override fun load(): PassphraseStore.Stored? {
        try {
            val salt = prefs.getString(KEY_SALT, null) ?: return null
            val hash = prefs.getString(KEY_HASH, null) ?: return null
            // Hex validation: corrupt rows fail closed, never half-trusted.
            PassphraseAuth.fromHex(salt)
            PassphraseAuth.fromHex(hash)
            return PassphraseStore.Stored(salt, hash)
        } catch (e: StoreUnreadable) {
            throw e
        } catch (e: IllegalArgumentException) {
            throw StoreUnreadable("مقدار ذخیره‌شده خراب است", e)
        } catch (e: Exception) {
            throw StoreUnreadable("خواندن گذرواژه ممکن نشد", e)
        }
    }

    override fun save(saltHex: String, hashHex: String) {
        try {
            prefs.edit().putString(KEY_SALT, saltHex).putString(KEY_HASH, hashHex).apply()
        } catch (e: Exception) {
            throw StoreUnreadable("ذخیره گذرواژه ممکن نشد", e)
        }
    }

    override fun clear() {
        runCatching { prefs.edit().remove(KEY_SALT).remove(KEY_HASH).apply() }
    }

    companion object {
        private const val PREFS_FILE = "hamdars_webremote"
        private const val KEY_SALT = "pp_salt"
        private const val KEY_HASH = "pp_hash"
    }
}
