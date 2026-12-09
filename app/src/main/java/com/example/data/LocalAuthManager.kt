package com.example.data

import android.content.Context
import android.util.Base64
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.security.SecureRandom

private val Context.localAuthStore by preferencesDataStore(name = "stride_local_vault_auth")

data class LocalVaultMetadata(
    val hasVault: Boolean = false,
    val localUserId: String = "local_device_user",
    val displayName: String = "",
    val recoveryQuestion: String = ""
)

class LocalAuthManager(private val context: Context) {
    private val keyHasVault = booleanPreferencesKey("has_vault")
    private val keyLocalUid = stringPreferencesKey("local_uid")
    private val keyDisplayName = stringPreferencesKey("display_name")
    private val keySalt = stringPreferencesKey("salt_b64")
    private val keyPinHash = stringPreferencesKey("pin_hash")
    private val keyRecoveryQuestion = stringPreferencesKey("recovery_question")
    private val keyRecoveryAnswerHash = stringPreferencesKey("recovery_answer_hash")
    private val keyRecoveryCodeHash = stringPreferencesKey("recovery_code_hash")

    val vaultMetadataFlow: Flow<LocalVaultMetadata> = context.localAuthStore.data.map { prefs ->
        LocalVaultMetadata(
            hasVault = prefs[keyHasVault] ?: false,
            localUserId = prefs[keyLocalUid] ?: "local_device_user",
            displayName = prefs[keyDisplayName] ?: "",
            recoveryQuestion = prefs[keyRecoveryQuestion] ?: ""
        )
    }

    suspend fun createLocalVault(
        displayName: String,
        pin: String,
        recoveryQuestion: String,
        recoveryAnswer: String
    ): Result<String> {
        val cleanName = displayName.trim().ifBlank { "Alan" }.take(40)
        val cleanPin = pin.trim()
        if (cleanPin.length !in 4..6 || !cleanPin.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("PIN must be 4 to 6 digits."))
        }
        val cleanQuestion = recoveryQuestion.trim()
        val cleanAnswer = recoveryAnswer.trim().lowercase()
        if (cleanQuestion.isEmpty() || cleanAnswer.isEmpty()) {
            return Result.failure(IllegalArgumentException("Recovery question and answer are required."))
        }

        val saltBytes = ByteArray(16).also { SecureRandom().nextBytes(it) }
        val saltB64 = Base64.encodeToString(saltBytes, Base64.NO_WRAP)
        val recoveryCode = generateRecoveryCode()

        val pinHash = hashSecret(saltB64, cleanPin)
        val answerHash = hashSecret(saltB64, cleanAnswer)
        val codeHash = hashSecret(saltB64, recoveryCode.uppercase())

        context.localAuthStore.edit { prefs ->
            prefs[keyHasVault] = true
            prefs[keyLocalUid] = "local_device_user"
            prefs[keyDisplayName] = cleanName
            prefs[keySalt] = saltB64
            prefs[keyPinHash] = pinHash
            prefs[keyRecoveryQuestion] = cleanQuestion
            prefs[keyRecoveryAnswerHash] = answerHash
            prefs[keyRecoveryCodeHash] = codeHash
        }
        return Result.success(recoveryCode)
    }

    fun confirmVaultSetupUnlock() {
        _unlockedUid.value = "local_device_user"
    }

    suspend fun verifyPinAndUnlock(pin: String): Result<String> {
        val prefs = context.localAuthStore.data.first()
        if (prefs[keyHasVault] != true) {
            return Result.failure(IllegalStateException("No local vault found on this device."))
        }
        val salt = prefs[keySalt].orEmpty()
        val expectedHash = prefs[keyPinHash].orEmpty()
        if (LocalSecretHasher.verify(salt, pin.trim(), expectedHash)) {
            // Upgrade legacy SHA-256 vaults only after the user proves knowledge of the PIN.
            if (LocalSecretHasher.isLegacy(expectedHash)) {
                context.localAuthStore.edit { editPrefs ->
                    editPrefs[keyPinHash] = LocalSecretHasher.hash(salt, pin.trim())
                }
            }
            val uid = prefs[keyLocalUid] ?: "local_device_user"
            _unlockedUid.value = uid
            return Result.success(uid)
        }
        return Result.failure(IllegalArgumentException("Incorrect PIN. Try again or use PIN Recovery."))
    }

    suspend fun recoverAndResetPin(
        recoveryAnswerOrCode: String,
        newPin: String
    ): Result<String> {
        val cleanNewPin = newPin.trim()
        if (cleanNewPin.length !in 4..6 || !cleanNewPin.all { it.isDigit() }) {
            return Result.failure(IllegalArgumentException("New PIN must be 4 to 6 digits."))
        }
        val prefs = context.localAuthStore.data.first()
        if (prefs[keyHasVault] != true) {
            return Result.failure(IllegalStateException("No local vault configured."))
        }
        val salt = prefs[keySalt].orEmpty()
        val inputNormalized = recoveryAnswerOrCode.trim()
        val storedAnswerHash = prefs[keyRecoveryAnswerHash].orEmpty()
        val storedCodeHash = prefs[keyRecoveryCodeHash].orEmpty()

        val normalizedAnswer = inputNormalized.lowercase()
        val normalizedCode = inputNormalized.uppercase()
        val matchesAnswer = LocalSecretHasher.verify(salt, normalizedAnswer, storedAnswerHash)
        val matchesCode = LocalSecretHasher.verify(salt, normalizedCode, storedCodeHash)
        if (!matchesAnswer && !matchesCode) {
            return Result.failure(IllegalArgumentException("Recovery answer or backup code did not match."))
        }

        val newPinHash = hashSecret(salt, cleanNewPin)
        context.localAuthStore.edit { editPrefs ->
            editPrefs[keyPinHash] = newPinHash
            // Re-hash the recovery factor that was just successfully presented.
            if (matchesAnswer) {
                editPrefs[keyRecoveryAnswerHash] = hashSecret(salt, normalizedAnswer)
            }
            if (matchesCode) {
                editPrefs[keyRecoveryCodeHash] = hashSecret(salt, normalizedCode)
            }
        }
        val uid = prefs[keyLocalUid] ?: "local_device_user"
        _unlockedUid.value = uid
        return Result.success(uid)
    }

    suspend fun signInDemoWithPin(pin: String): Result<String> {
        val clean = pin.trim()
        if (clean != DEMO_PIN && !clean.equals(DEMO_RECOVERY_CODE, ignoreCase = true)) {
            return Result.failure(IllegalArgumentException("Incorrect demo sign-in details."))
        }
        DemoAccountSeeder.ensureDemoSeeded(context, forceReset = false)
        _unlockedUid.value = DEMO_UID
        return Result.success(DEMO_UID)
    }

    suspend fun enterDemoAccount(forceReset: Boolean = false): Result<String> {
        DemoAccountSeeder.ensureDemoSeeded(context, forceReset = forceReset)
        _unlockedUid.value = DEMO_UID
        return Result.success(DEMO_UID)
    }

    fun lockVault() {
        _unlockedUid.value = null
    }

    private fun hashSecret(saltB64: String, secret: String): String =
        LocalSecretHasher.hash(saltB64, secret)

    private fun generateRecoveryCode(): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        val rnd = SecureRandom()
        val part1 = (1..4).map { alphabet[rnd.nextInt(alphabet.length)] }.joinToString("")
        val part2 = (1..4).map { alphabet[rnd.nextInt(alphabet.length)] }.joinToString("")
        return "STRD-$part1-$part2"
    }

    companion object {
        const val DEMO_UID = "demo_stride_2027"
        const val DEMO_EMAIL = "demo@stride.os"
        const val DEMO_PIN = "2027"
        const val DEMO_RECOVERY_CODE = "STRD-DEMO-2027"
        const val DEMO_DISPLAY_NAME = "Alan (Demo)"

        private val _unlockedUid = MutableStateFlow<String?>(null)
        val unlockedUid: StateFlow<String?> = _unlockedUid.asStateFlow()
    }
}
