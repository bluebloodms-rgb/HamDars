package com.hamdars.app.ai.settings

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.AtomicFile
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec
import javax.inject.Inject
import javax.inject.Singleton

interface ApiKeyStore {
    fun get(): String?
    fun set(value: String?)
}

@Singleton
class FileApiKeyStore @Inject constructor(
    @ApplicationContext context: Context,
) : ApiKeyStore {
    private val legacy = File(context.filesDir, "ai_key.bin")
    private val encrypted = AtomicFile(File(context.noBackupFilesDir, "ai_key.enc"))
    private val alias = "hamdars.ai.api_key.v1"

    private fun key(): SecretKey {
        val store = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (store.getKey(alias, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(
                KeyGenParameterSpec.Builder(
                    alias,
                    KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT,
                ).setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                    .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                    .setKeySize(256)
                    .build(),
            )
        }.generateKey()
    }

    @Synchronized
    override fun get(): String? = try {
        if (encrypted.baseFile.exists()) {
            val bytes = encrypted.openRead().use { it.readBytes() }
            require(bytes.size >= 29 && bytes[0] == 1.toByte())
            val cipher = Cipher.getInstance("AES/GCM/NoPadding")
            cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes.copyOfRange(1, 13)))
            val value = cipher.doFinal(bytes.copyOfRange(13, bytes.size)).toString(Charsets.UTF_8)
            if (legacy.exists()) check(legacy.delete())
            value.takeIf { it.isNotBlank() }
        } else {
            val value = if (legacy.exists()) legacy.readText().trim().takeIf { it.isNotBlank() } else null
            if (value != null) set(value)
            value
        }
    } catch (e: Exception) {
        null
    }

    @Synchronized
    override fun set(value: String?) {
        if (value.isNullOrBlank()) {
            if (legacy.exists()) check(legacy.delete())
            encrypted.delete()
            check(!encrypted.baseFile.exists())
            return
        }
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key())
        check(cipher.iv.size == 12)
        val bytes = byteArrayOf(1) + cipher.iv + cipher.doFinal(value.trim().toByteArray(Charsets.UTF_8))
        val stream = encrypted.startWrite()
        try {
            stream.write(bytes)
            encrypted.finishWrite(stream)
        } catch (e: Exception) {
            encrypted.failWrite(stream)
            throw e
        }
        if (legacy.exists()) check(legacy.delete())
    }
}
