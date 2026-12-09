package com.example.data

import android.util.Base64
import java.security.MessageDigest
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/**
 * Versioned password hashing for the on-device vault.
 *
 * The legacy SHA-256 format is still verified so existing vaults can be upgraded
 * transparently after a successful authentication.
 */
internal object LocalSecretHasher {
    private const val ITERATIONS = 210_000
    private const val KEY_BITS = 256
    private const val PBKDF2_SHA256 = "PBKDF2WithHmacSHA256"
    private const val PBKDF2_SHA1 = "PBKDF2WithHmacSHA1"

    fun hash(saltBase64: String, secret: String): String {
        val salt = Base64.decode(saltBase64, Base64.NO_WRAP)
        val algorithm = availableAlgorithm()
        val spec = PBEKeySpec(secret.toCharArray(), salt, ITERATIONS, KEY_BITS)
        val derived = try {
            SecretKeyFactory.getInstance(algorithm).generateSecret(spec).encoded
        } finally {
            spec.clearPassword()
        }
        return "pbkdf2${algorithm.removePrefix("PBKDF2WithHmac").lowercase()}:${ITERATIONS}:${Base64.encodeToString(derived, Base64.NO_WRAP)}"
            .also { derived.fill(0) }
    }

    fun verify(saltBase64: String, secret: String, stored: String): Boolean {
        if (!stored.startsWith("pbkdf2")) {
            val legacy = legacySha256(saltBase64, secret)
            return MessageDigest.isEqual(
                legacy.toByteArray(Charsets.UTF_8),
                stored.toByteArray(Charsets.UTF_8)
            )
        }

        val parts = stored.split(':', limit = 3)
        if (parts.size != 3) return false
        val algorithm = when (parts[0]) {
            "pbkdf2sha256" -> PBKDF2_SHA256
            "pbkdf2sha1" -> PBKDF2_SHA1
            else -> return false
        }
        val iterations = parts[1].toIntOrNull()?.takeIf { it in 100_000..1_000_000 } ?: return false
        val expected = try {
            Base64.decode(parts[2], Base64.NO_WRAP)
        } catch (_: IllegalArgumentException) {
            return false
        }
        val salt = try {
            Base64.decode(saltBase64, Base64.NO_WRAP)
        } catch (_: IllegalArgumentException) {
            return false
        }
        if (salt.size !in 8..64 || expected.size !in 16..128) return false
        val spec = PBEKeySpec(secret.toCharArray(), salt, iterations, expected.size * 8)
        val actual = try {
            SecretKeyFactory.getInstance(algorithm).generateSecret(spec).encoded
        } catch (_: Exception) {
            return false
        } finally {
            spec.clearPassword()
        }
        return try {
            MessageDigest.isEqual(expected, actual)
        } finally {
            expected.fill(0)
            actual.fill(0)
        }
    }

    fun isLegacy(stored: String): Boolean = !stored.startsWith("pbkdf2")

    fun legacySha256(saltBase64: String, secret: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
        val bytes = digest.digest("$saltBase64:$secret".toByteArray(Charsets.UTF_8))
        return bytes.joinToString("") { "%02x".format(it) }
    }

    private fun availableAlgorithm(): String = try {
        SecretKeyFactory.getInstance(PBKDF2_SHA256)
        PBKDF2_SHA256
    } catch (_: Exception) {
        PBKDF2_SHA1
    }
}
