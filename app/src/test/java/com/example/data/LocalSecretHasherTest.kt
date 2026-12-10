package com.example.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.junit.Test

@RunWith(RobolectricTestRunner::class)
class LocalSecretHasherTest {
    private val salt = "AAECAwQFBgcICQoLDA0ODw=="

    @Test
    fun createsAndVerifiesVersionedPbkdf2Hash() {
        val encoded = LocalSecretHasher.hash(salt, "4826")

        assertTrue(encoded.startsWith("pbkdf2"))
        assertTrue(LocalSecretHasher.verify(salt, "4826", encoded))
        assertFalse(LocalSecretHasher.verify(salt, "4827", encoded))
    }

    @Test
    fun verifiesLegacySha256HashForExistingVaultMigration() {
        val legacy = LocalSecretHasher.legacySha256(salt, "4826")

        assertTrue(LocalSecretHasher.isLegacy(legacy))
        assertTrue(LocalSecretHasher.verify(salt, "4826", legacy))
        assertFalse(LocalSecretHasher.verify(salt, "4827", legacy))
    }

    @Test
    fun rejectsMalformedVersionedHash() {
        assertFalse(LocalSecretHasher.verify(salt, "4826", "pbkdf2sha256:not-a-number:bad"))
        assertFalse(LocalSecretHasher.verify(salt, "4826", "pbkdf2unknown:210000:AAAA"))
    }
}
