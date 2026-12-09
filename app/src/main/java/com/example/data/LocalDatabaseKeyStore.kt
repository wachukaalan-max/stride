package com.example.data

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * Keeps the SQLCipher passphrase encrypted by a non-exportable Android Keystore AES key.
 * Losing the wrapped passphrase is treated as a hard failure; never silently replace a key
 * when an encrypted database may already exist.
 */
internal class LocalDatabaseKeyStore(context: Context) {
    private val preferences = context.applicationContext.getSharedPreferences(
        PREFERENCES_NAME,
        Context.MODE_PRIVATE
    )

    @Synchronized
    fun getOrCreatePassphrase(): ByteArray {
        val wrapped = preferences.getString(WRAPPED_KEY, null)
        val iv = preferences.getString(WRAPPING_IV, null)

        if (wrapped != null || iv != null) {
            require(!wrapped.isNullOrBlank() && !iv.isNullOrBlank()) {
                "Local database key metadata is incomplete."
            }
            val key = loadWrappingKey(createIfMissing = false)
                ?: error("Local database wrapping key is unavailable.")
            return decrypt(
                key,
                Base64.decode(iv, Base64.NO_WRAP),
                Base64.decode(wrapped, Base64.NO_WRAP)
            ).also { require(it.size == PASSPHRASE_BYTES) { "Invalid local database key." } }
        }

        check(!hasExistingDatabaseKeyAlias()) {
            "Local database key metadata is missing; refusing to replace the database key."
        }

        val wrappingKey = loadWrappingKey(createIfMissing = true)
            ?: error("Unable to create local database wrapping key.")
        val passphrase = ByteArray(PASSPHRASE_BYTES).also(SECURE_RANDOM::nextBytes)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, wrappingKey)
        val encrypted = cipher.doFinal(passphrase)
        val saved = preferences.edit()
            .putString(WRAPPING_IV, Base64.encodeToString(cipher.iv, Base64.NO_WRAP))
            .putString(WRAPPED_KEY, Base64.encodeToString(encrypted, Base64.NO_WRAP))
            .commit()
        if (!saved) {
            passphrase.fill(0)
            error("Unable to persist local database key metadata.")
        }
        return passphrase
    }

    private fun loadWrappingKey(createIfMissing: Boolean): SecretKey? {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        (keyStore.getKey(KEY_ALIAS, null) as? SecretKey)?.let { return it }
        if (!createIfMissing) return null

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, ANDROID_KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                KEY_ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .setRandomizedEncryptionRequired(true)
                .build()
        )
        return generator.generateKey()
    }

    private fun hasExistingDatabaseKeyAlias(): Boolean {
        val keyStore = KeyStore.getInstance(ANDROID_KEYSTORE).apply { load(null) }
        return keyStore.containsAlias(KEY_ALIAS)
    }

    private fun decrypt(key: SecretKey, iv: ByteArray, ciphertext: ByteArray): ByteArray {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key, GCMParameterSpec(GCM_TAG_BITS, iv))
        return cipher.doFinal(ciphertext)
    }

    private companion object {
        const val PREFERENCES_NAME = "stride_local_database_key"
        const val WRAPPED_KEY = "wrapped_database_passphrase"
        const val WRAPPING_IV = "database_passphrase_iv"
        const val KEY_ALIAS = "stride.local.database.key.v1"
        const val ANDROID_KEYSTORE = "AndroidKeyStore"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val PASSPHRASE_BYTES = 32
        const val GCM_TAG_BITS = 128
        val SECURE_RANDOM = java.security.SecureRandom()
    }
}
