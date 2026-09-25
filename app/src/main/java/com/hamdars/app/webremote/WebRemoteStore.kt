package com.hamdars.app.webremote

import android.content.Context
import android.content.SharedPreferences
import android.util.Base64
import android.util.Log
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Outcome of READING the stored passphrase (P0). The three cases are
 * deliberately distinct: a plain `Boolean` "is a passphrase set?" cannot tell
 * "the user never set one" from "the keystore-backed file could not be read",
 * and collapsing those two is what made an unreadable store look like
 * "no passphrase required". [Unreadable] is a hard error the caller MUST fail
 * closed on (see [WebRemoteStart] and [LoginService]).
 */
sealed interface PassphraseState {
    /** Never set — the only state in which "set a passphrase" is the right advice. */
    data object Unset : PassphraseState

    /** Readable salt+hash. */
    data class Available(val salt: ByteArray, val hash: ByteArray) : PassphraseState

    /** Store exists but could not be read/decoded. NEVER treated as Unset. */
    data class Unreadable(val error: String) : PassphraseState
}

/** Result of verifying one passphrase attempt. */
sealed interface PassphraseCheck {
    data object Match : PassphraseCheck
    data object Mismatch : PassphraseCheck

    /** Store unreadable — authentication is impossible, so it fails closed. */
    data class Unavailable(val reason: String) : PassphraseCheck
}

/**
 * Pure decision table for `WebRemoteController.start()`, so the fail-closed
 * rule is unit-testable without Android: an unreadable store must never start
 * the server, and must surface an error instead of the "set a passphrase" hint.
 */
sealed interface WebRemoteStart {
    data object Start : WebRemoteStart
    data object RefuseNoPassphrase : WebRemoteStart
    data class RefuseUnreadable(val error: String) : WebRemoteStart

    companion object {
        fun decide(state: PassphraseState): WebRemoteStart = when (state) {
            is PassphraseState.Available -> Start
            is PassphraseState.Unset -> RefuseNoPassphrase
            is PassphraseState.Unreadable -> RefuseUnreadable(state.error)
        }
    }
}

/**
 * WebRemote prefs (Keystore-backed; never in Room, so never in backups/logs).
 * Part A: auto-stop toggle (default ON). Part B: per-install random salt +
 * SHA-256 passphrase hash beside it (hash never leaves this file).
 *
 * P0: the Keystore-backed `EncryptedSharedPreferences` mechanism is the SAME
 * one `ApiKeyStore` uses and was proven to survive process death on this device
 * (see TEST_REPORT). What was missing here is the read *contract*: read errors
 * used to be swallowed into `false`. Reads now return [PassphraseState] and
 * every failure is logged and surfaced, and writes throw instead of failing
 * silently.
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
            log("auto_stop read failed", e)
            true
        }
        set(value) {
            runCatching { prefs.edit().putBoolean(KEY_AUTO_STOP, value).apply() }
        }

    /**
     * Read the stored salt+hash. Never throws: an I/O or Keystore failure comes
     * back as [PassphraseState.Unreadable] so callers can fail closed.
     */
    @Synchronized
    fun passphraseState(): PassphraseState = try {
        val saltB64 = prefs.getString(KEY_SALT, null)
        val hashB64 = prefs.getString(KEY_HASH, null)
        if (saltB64 == null || hashB64 == null) {
            PassphraseState.Unset
        } else {
            PassphraseState.Available(
                Base64.decode(saltB64, Base64.NO_WRAP),
                Base64.decode(hashB64, Base64.NO_WRAP),
            )
        }
    } catch (e: Exception) {
        // Logged (not swallowed) and typed: the caller must not confuse this
        // with "unset" — that conflation is the P0 defect.
        log("passphrase read failed", e)
        PassphraseState.Unreadable(describe(e))
    }

    /** True only when a passphrase is genuinely readable (not merely "no error"). */
    val passphraseSet: Boolean get() = passphraseState() is PassphraseState.Available

    /**
     * Store a NEW passphrase: generates a fresh salt, invalidating nothing by
     * itself — the caller (controller) invalidates sessions + resets the rate
     * limiter. [normalized] must already pass `PassphraseRules.validate`.
     * Throws when the write cannot be persisted (callers map it to a Persian
     * error) — a silently dropped passphrase is indistinguishable from a lost
     * one later.
     */
    fun setPassphrase(normalized: String) {
        val salt = PassphraseHash.newSalt()
        val hash = PassphraseHash.hash(salt, normalized)
        val saltB64 = Base64.encodeToString(salt, Base64.NO_WRAP)
        val hashB64 = Base64.encodeToString(hash, Base64.NO_WRAP)
        prefs.edit()
            .putString(KEY_SALT, saltB64)
            .putString(KEY_HASH, hashB64)
            .commit() // synchronous: the passphrase must be on disk before we claim success
        // commit() can report false without throwing; verify the round-trip.
        val back = passphraseState()
        if (back !is PassphraseState.Available) {
            val why = (back as? PassphraseState.Unreadable)?.error ?: "not persisted"
            log("passphrase write did not persist: $why")
            throw WebRemoteStoreException("passphrase not persisted ($why)")
        }
    }

    /** Timing-safe verify; [PassphraseCheck.Unavailable] when unreadable. */
    @Synchronized
    fun checkPassphrase(normalized: String): PassphraseCheck =
        when (val s = passphraseState()) {
            is PassphraseState.Unreadable -> PassphraseCheck.Unavailable(s.error)
            is PassphraseState.Unset -> PassphraseCheck.Mismatch
            is PassphraseState.Available ->
                if (PassphraseHash.matches(s.salt, normalized, s.hash)) {
                    PassphraseCheck.Match
                } else {
                    PassphraseCheck.Mismatch
                }
        }

    /** Thrown when a passphrase write cannot be persisted. */
    class WebRemoteStoreException(message: String) : Exception(message)

    private fun describe(e: Throwable): String = "${e.javaClass.simpleName}: ${e.message ?: "no message"}"

    private fun log(msg: String, e: Throwable? = null) {
        // Class + message only. Never values, never the passphrase, never salts.
        Log.e(TAG, "$msg | ${e?.let(::describe) ?: "-"}")
    }

    companion object {
        private const val TAG = "HamDarsWebPass"
        private const val KEY_AUTO_STOP = "auto_stop"
        private const val KEY_SALT = "web_pass_salt"
        private const val KEY_HASH = "web_pass_hash"
    }
}
