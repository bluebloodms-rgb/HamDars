package com.hamdars.app.data.repo

import android.content.Context
import android.content.SharedPreferences
import androidx.security.crypto.EncryptedSharedPreferences
import androidx.security.crypto.MasterKey
import com.hamdars.app.core.time.AppClock
import com.hamdars.app.data.db.MeetingNote
import com.hamdars.app.data.db.Note
import com.google.gson.Gson
import dagger.hilt.android.qualifiers.ApplicationContext
import java.security.SecureRandom
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

/**
 * AES-256-GCM payload encryption for private notes and meeting-note action
 * items (DATA_MODEL §3, PD-010). Pure JVM on purpose: the key arrives through
 * an injected provider, so unit tests encrypt/decrypt with a raw AES key while
 * production resolves the Keystore master key (see [KeystoreNoteKeyProvider]).
 *
 * Fail-closed contract: any failure (missing key, tampered ciphertext, wrong
 * nonce) throws — callers surface the Persian error. There is no plaintext
 * fallback, ever.
 */
class NoteCrypto(private val keyProvider: () -> SecretKey) {

    /** Encrypts [plaintext]; returns the 12-byte nonce and ciphertext+tag. */
    fun encrypt(plaintext: String): EncryptedPayload {
        val nonce = ByteArray(NONCE_BYTES).also { SecureRandom().nextBytes(it) }
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.ENCRYPT_MODE, keyProvider(), GCMParameterSpec(TAG_BITS, nonce))
        return EncryptedPayload(nonce, cipher.doFinal(plaintext.toByteArray(Charsets.UTF_8)))
    }

    /** Decrypts; throws [javax.crypto.AEADBadTagException] on tamper. */
    fun decrypt(nonce: ByteArray, ciphertext: ByteArray): String {
        val cipher = Cipher.getInstance(TRANSFORM)
        cipher.init(Cipher.DECRYPT_MODE, keyProvider(), GCMParameterSpec(TAG_BITS, nonce))
        return String(cipher.doFinal(ciphertext), Charsets.UTF_8)
    }

    /**
     * Seals [plaintext] into a self-contained TEXT envelope for columns such as
     * `meeting_notes.actionItemsJson`: `"v1.<nonce-b64>.<ciphertext-b64>"`.
     */
    fun seal(plaintext: String): String {
        val p = encrypt(plaintext)
        val n = java.util.Base64.getEncoder().encodeToString(p.nonce)
        val c = java.util.Base64.getEncoder().encodeToString(p.ciphertext)
        return "$ENVELOPE_PREFIX$n.$c"
    }

    /** Opens a [seal] envelope. Anything else (including null) is rejected. */
    fun open(envelope: String): String {
        require(envelope.startsWith(ENVELOPE_PREFIX)) { "قالب رمزنگاری نامعتبر است" }
        val parts = envelope.removePrefix(ENVELOPE_PREFIX).split('.')
        require(parts.size == 2) { "قالب رمزنگاری نامعتبر است" }
        val decoder = java.util.Base64.getDecoder()
        val nonce = decoder.decode(parts[0])
        val ciphertext = decoder.decode(parts[1])
        return decrypt(nonce, ciphertext)
    }

    data class EncryptedPayload(val nonce: ByteArray, val ciphertext: ByteArray) {
        override fun equals(other: Any?): Boolean =
            other is EncryptedPayload && other.nonce.contentEquals(nonce) &&
                other.ciphertext.contentEquals(ciphertext)

        override fun hashCode(): Int = 31 * nonce.contentHashCode() + ciphertext.contentHashCode()
    }

    companion object {
        const val NONCE_BYTES = 12
        const val TAG_BITS = 128
        const val TRANSFORM = "AES/GCM/NoPadding"
        const val ENVELOPE_PREFIX = "v1."
    }
}

/**
 * Production key provider: resolves the Android Keystore master key that the
 * `hamdars_notes_keys` EncryptedSharedPreferences file is built on — the same
 * primitive family as `ApiKeyStore` (`hamdars_ai_keys`), per DATA_MODEL §3.
 * Touching the prefs file on first use is what guarantees the master key has
 * been generated before [invoke] reads it back from the Keystore.
 *
 * If the Keystore is unreadable this throws and the caller fails closed —
 * never a plaintext fallback.
 */
@Singleton
class KeystoreNoteKeyProvider @Inject constructor(
    @ApplicationContext context: Context,
) : () -> SecretKey {
    private val appCtx = context.applicationContext

    private val prefs: SharedPreferences by lazy {
        val masterKey = MasterKey.Builder(appCtx)
            .setKeyScheme(MasterKey.KeyScheme.AES256_GCM)
            .build()
        EncryptedSharedPreferences.create(
            appCtx,
            "hamdars_notes_keys",
            masterKey,
            EncryptedSharedPreferences.PrefKeyEncryptionScheme.AES256_SIV,
            EncryptedSharedPreferences.PrefValueEncryptionScheme.AES256_GCM,
        )
    }

    @Synchronized
    override fun invoke(): SecretKey {
        // Force master-key generation exactly once; the value itself is unused.
        prefs.edit().putBoolean(PROVISIONED_KEY, true).apply()
        val keyStore = java.security.KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        val key = keyStore.getKey(MasterKey.DEFAULT_MASTER_KEY_ALIAS, null) as? SecretKey
        requireNotNull(key) { "کلید رمزنگاری یادداشت‌ها در دسترس نیست" }
        return key
    }

    companion object {
        private const val ANDROID_KEYSTORE = "AndroidKeyStore"
        private const val PROVISIONED_KEY = "provisioned"
    }
}

/**
 * Serializes action items between a [List] and the JSON plaintext that goes
 * into `meeting_notes.actionItemsJson` (via [NoteCrypto.seal]). Gson already
 * ships for BackupService; escaping user text (quotes, newlines) is exactly
 * what it is for — hand-rolled JSON here would be a tamper risk.
 */
object ActionItemCodec {
    private val gson = Gson()

    fun toJson(items: List<String>): String = gson.toJson(items)

    fun fromJson(json: String): List<String> = runCatching {
        gson.fromJson(json, Array<String>::class.java).toList()
    }.getOrDefault(emptyList())

    /** Extracts action-item lines from meeting content: lines starting with `-` or `•`. */
    fun extract(content: String): List<String> = content
        .lines()
        .map { it.trim() }
        .filter { it.startsWith("-") || it.startsWith("•") }
        .map { it.removePrefix("-").removePrefix("•").trim() }
        .filter { it.isNotEmpty() }

    /** Encrypts [items] into the sealed envelope; blank items drop out, an empty result stays NULL. */
    fun sealItems(crypto: NoteCrypto, items: List<String>): String? {
        val clean = items.map { it.trim() }.filter { it.isNotEmpty() }
        return if (clean.isEmpty()) null else crypto.seal(toJson(clean))
    }

    /** Decrypts a note's action items; NULL column = no items, tampered = Persian error. */
    fun openItems(crypto: NoteCrypto, note: MeetingNote): List<String> {
        val envelope = note.actionItemsJson ?: return emptyList()
        return fromJson(crypto.open(envelope))
    }

    /** Builds an encrypted private-note row from plaintext payload (Slice 5 surface). */
    fun sealNote(
        crypto: NoteCrypto,
        clock: AppClock,
        id: Long,
        domain: String,
        ownerEntity: String?,
        ownerId: Long?,
        title: String,
        payload: String,
        isPrivate: Boolean,
        createdAt: String,
    ): Note {
        val sealed = crypto.encrypt(payload)
        val now = clock.now().toString()
        return Note(
            id = id,
            domain = domain,
            ownerEntity = ownerEntity,
            ownerId = ownerId,
            title = title,
            payloadEncrypted = sealed.ciphertext,
            nonce = sealed.nonce,
            isPrivate = isPrivate,
            createdAt = createdAt.ifEmpty { now },
            updatedAt = now,
        )
    }
}
