package com.example.firebase

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.data.LocalAuthManager
import com.example.data.LocalVaultMetadata
import com.example.ui.components.AmoledWavesBackground
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidSubCard
import com.example.ui.components.StatusPill
import com.example.ui.screens.strideTextFieldColors
import com.example.ui.theme.StrideColors
import com.google.android.libraries.identity.googleid.GetGoogleIdOption
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential.Companion.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.GoogleAuthProvider
import com.google.firebase.auth.auth
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import kotlinx.coroutines.withContext

fun FirebaseAuth.authStateFlow(): Flow<FirebaseUser?> = callbackFlow {
    val listener = FirebaseAuth.AuthStateListener { auth ->
        trySend(auth.currentUser)
    }
    addAuthStateListener(listener)
    awaitClose { removeAuthStateListener(listener) }
}

fun attemptAutoSignIn(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onUnauthenticated: () -> Unit,
    scope: CoroutineScope
) {
    if (Firebase.auth.currentUser != null) {
        onAuthSuccess()
        return
    }
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onUnauthenticated()
        return
    }
    val googleIdOption = GetGoogleIdOption.Builder()
        .setFilterByAuthorizedAccounts(true)
        .setServerClientId(clientId)
        .setAutoSelectEnabled(true)
        .build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(googleIdOption)
        .build()
    scope.launch {
        try {
            val cred = credentialManager.getCredential(context, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onUnauthenticated()
            }
        } catch (_: Exception) {
            onUnauthenticated()
        }
    }
}

fun onGoogleSignInClicked(
    context: Context,
    credentialManager: CredentialManager,
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    scope: CoroutineScope,
    onAuthCancelled: () -> Unit = {}
) {
    val clientId = try {
        context.getString(R.string.default_web_client_id)
    } catch (_: Exception) {
        onAuthError("Google Sign-In configuration missing: default_web_client_id not found")
        return
    }
    val signInOption = GetSignInWithGoogleOption.Builder(serverClientId = clientId).build()
    val request = GetCredentialRequest.Builder()
        .addCredentialOption(signInOption)
        .build()
    scope.launch {
        try {
            val activityContext = context as? Activity ?: context
            val cred = credentialManager.getCredential(activityContext, request).credential
            if (cred is CustomCredential && cred.type == TYPE_GOOGLE_ID_TOKEN_CREDENTIAL) {
                val token = GoogleIdTokenCredential.createFrom(cred.data).idToken
                Firebase.auth.signInWithCredential(GoogleAuthProvider.getCredential(token, null)).await()
                onAuthSuccess()
            } else {
                onAuthError("Unexpected credential type returned.")
            }
        } catch (e: GetCredentialCancellationException) {
            Log.w("Auth", "Google Sign-In flow cancelled or dismissed: ${e.message}", e)
            onAuthCancelled()
        } catch (e: Exception) {
            Log.e("Auth", "Google Sign-In failed", e)
            onAuthError(e.localizedMessage ?: "Sign in failed")
        }
    }
}

fun signOut(
    credentialManager: CredentialManager,
    scope: CoroutineScope,
    onSignOutComplete: () -> Unit = {}
) {
    scope.launch {
        withContext(NonCancellable) {
            try {
                credentialManager.clearCredentialState(ClearCredentialStateRequest())
            } catch (e: Exception) {
                Log.w("Auth", "Failed to clear credential state: ${e.message}")
            } finally {
                Firebase.auth.signOut()
                onSignOutComplete()
            }
        }
    }
}

@Composable
fun GoogleSignInButton(
    onAuthSuccess: () -> Unit,
    onAuthError: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    var isLoading by remember { mutableStateOf(false) }

    Button(
        onClick = {
            isLoading = true
            onGoogleSignInClicked(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isLoading = false
                    onAuthSuccess()
                },
                onAuthError = { msg ->
                    isLoading = false
                    onAuthError(msg)
                },
                scope = scope,
                onAuthCancelled = { isLoading = false }
            )
        },
        enabled = !isLoading,
        modifier = modifier
            .fillMaxWidth()
            .height(52.dp)
            .testTag("google_sign_in_button"),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = StrideColors.StrideEmerald,
            contentColor = StrideColors.AmoledBlack
        )
    ) {
        if (isLoading) {
            CircularProgressIndicator(
                modifier = Modifier.size(22.dp),
                color = StrideColors.AmoledBlack,
                strokeWidth = 2.5.dp
            )
        } else {
            Text(
                text = "Sign in with Google",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

private enum class LocalVaultMode {
    NONE,
    CREATE_PIN,
    UNLOCK_PIN,
    RECOVER_PIN,
    SHOW_RECOVERY_KEY
}

@Composable
fun AuthScreen(
    localAuthManager: LocalAuthManager,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val vaultMeta by localAuthManager.vaultMetadataFlow.collectAsStateWithLifecycle(initialValue = LocalVaultMetadata())

    var authError by remember { mutableStateOf<String?>(null) }
    var checkingSilent by remember { mutableStateOf(true) }
    var localMode by remember { mutableStateOf(LocalVaultMode.NONE) }

    // Create PIN state
    var localName by remember { mutableStateOf("") }
    var pinInput by remember { mutableStateOf("") }
    var confirmPinInput by remember { mutableStateOf("") }
    var selectedQuestion by remember { mutableStateOf("What is your first school name?") }
    var recoveryAnswer by remember { mutableStateOf("") }
    var generatedRecoveryKey by remember { mutableStateOf("") }

    // Unlock / Recover state
    var unlockPin by remember { mutableStateOf("") }
    var recoverAnswerOrKey by remember { mutableStateOf("") }
    var newResetPin by remember { mutableStateOf("") }

    val recoveryQuestions = listOf(
        "What is your first school name?",
        "What city were you born in?",
        "What was your childhood nickname?",
        "What is your mother's maiden name?"
    )

    LaunchedEffect(Unit) {
        attemptAutoSignIn(
            context = context,
            credentialManager = credentialManager,
            onAuthSuccess = {
                checkingSilent = false
                onAuthSuccess()
            },
            onUnauthenticated = {
                checkingSilent = false
            },
            scope = scope
        )
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AmoledWavesBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 22.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = "STRIDE · 2027",
                    style = MaterialTheme.typography.labelLarge,
                    color = StrideColors.StrideEmerald
                )
                StatusPill(text = "PERSONAL LIFE OS", color = StrideColors.StrideMint)
            }

            if (localMode == LocalVaultMode.NONE) {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    highlightBorder = true
                ) {
                    Column(
                        modifier = Modifier.padding(22.dp),
                        verticalArrangement = Arrangement.spacedBy(16.dp)
                    ) {
                        Text(
                            text = "Command your money, goals & daily momentum.",
                            style = MaterialTheme.typography.headlineMedium,
                            color = StrideColors.TextPrimary
                        )
                        Text(
                            text = "Sync in the cloud with Google, or save privately on your phone protected by a PIN & recovery passcode.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = StrideColors.TextSecondary
                        )

                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            FeatureRow(
                                icon = Icons.Rounded.ShowChart,
                                title = "Net Worth, Budgets & SMS Parser",
                                subtitle = "KES, USD, GBP, JPY & ZAR + M-PESA/Bank alert parsing"
                            )
                            FeatureRow(
                                icon = Icons.Rounded.Bolt,
                                title = "Living Goals & Habit Streaks",
                                subtitle = "Parallel plans, pace markers & 14-day dot matrix"
                            )
                            FeatureRow(
                                icon = Icons.Rounded.AutoAwesome,
                                title = "Stride Intelligence",
                                subtitle = "Gemini advisor, receipt scanner, voice & vision studio"
                            )
                        }
                    }
                }
            } else {
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    highlightBorder = true
                ) {
                    Column(
                        modifier = Modifier.padding(20.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = when (localMode) {
                                    LocalVaultMode.CREATE_PIN -> "Create Phone PIN Vault"
                                    LocalVaultMode.UNLOCK_PIN -> "Unlock ${vaultMeta.displayName.ifBlank { "Phone" }} Vault"
                                    LocalVaultMode.RECOVER_PIN -> "Recover & Reset PIN"
                                    LocalVaultMode.SHOW_RECOVERY_KEY -> "Save Your Recovery Key"
                                    LocalVaultMode.NONE -> ""
                                },
                                style = MaterialTheme.typography.titleLarge,
                                color = StrideColors.TextPrimary
                            )
                            TextButton(onClick = {
                                authError = null
                                localMode = LocalVaultMode.NONE
                            }) {
                                Text("Back", color = StrideColors.TextSecondary)
                            }
                        }

                        when (localMode) {
                            LocalVaultMode.CREATE_PIN -> {
                                Text(
                                    text = "Your financial & goal data stays on this phone. Create a 4–6 digit PIN plus a recovery question in case you forget it.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StrideColors.TextSecondary
                                )
                                OutlinedTextField(
                                    value = localName,
                                    onValueChange = { localName = it; authError = null },
                                    label = { Text("Display Name") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("local_name_input"),
                                    colors = strideTextFieldColors()
                                )
                                OutlinedTextField(
                                    value = pinInput,
                                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) pinInput = it; authError = null },
                                    label = { Text("Create 4–6 Digit PIN") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    modifier = Modifier.fillMaxWidth().testTag("local_pin_input"),
                                    colors = strideTextFieldColors()
                                )
                                OutlinedTextField(
                                    value = confirmPinInput,
                                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) confirmPinInput = it; authError = null },
                                    label = { Text("Confirm PIN") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    modifier = Modifier.fillMaxWidth().testTag("local_confirm_pin_input"),
                                    colors = strideTextFieldColors()
                                )
                                Text("Recovery Question", style = MaterialTheme.typography.labelLarge, color = StrideColors.StrideEmerald)
                                recoveryQuestions.forEach { q ->
                                    val selected = selectedQuestion == q
                                    LiquidSubCard(
                                        modifier = Modifier.fillMaxWidth().clickable { selectedQuestion = q },
                                        borderColor = if (selected) StrideColors.StrideEmerald else StrideColors.GlassBorderSubtle
                                    ) {
                                        Text(
                                            text = q,
                                            modifier = Modifier.padding(10.dp),
                                            style = MaterialTheme.typography.bodySmall,
                                            color = if (selected) StrideColors.StrideMint else StrideColors.TextSecondary
                                        )
                                    }
                                }
                                OutlinedTextField(
                                    value = recoveryAnswer,
                                    onValueChange = { recoveryAnswer = it; authError = null },
                                    label = { Text("Recovery Answer") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("local_recovery_answer_input"),
                                    colors = strideTextFieldColors()
                                )
                                Button(
                                    onClick = {
                                        if (pinInput != confirmPinInput) {
                                            authError = "PINs do not match."
                                            return@Button
                                        }
                                        scope.launch {
                                            val res = localAuthManager.createLocalVault(
                                                displayName = localName,
                                                pin = pinInput,
                                                recoveryQuestion = selectedQuestion,
                                                recoveryAnswer = recoveryAnswer
                                            )
                                            res.onSuccess { key ->
                                                generatedRecoveryKey = key
                                                localMode = LocalVaultMode.SHOW_RECOVERY_KEY
                                            }.onFailure { err ->
                                                authError = err.localizedMessage
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("local_create_submit_btn"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = StrideColors.StrideEmerald, contentColor = StrideColors.AmoledBlack)
                                ) {
                                    Text("Create Phone Vault & Recovery Key", fontWeight = FontWeight.Bold)
                                }
                            }

                            LocalVaultMode.SHOW_RECOVERY_KEY -> {
                                Text(
                                    text = "Write down this backup recovery code. You can use either your recovery answer or this code to reset a forgotten PIN:",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StrideColors.TextSecondary
                                )
                                LiquidSubCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    borderColor = StrideColors.StrideEmerald
                                ) {
                                    Column(
                                        modifier = Modifier.fillMaxWidth().padding(16.dp),
                                        horizontalAlignment = Alignment.CenterHorizontally,
                                        verticalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(Icons.Rounded.Key, contentDescription = null, tint = StrideColors.StrideEmerald)
                                        Text(
                                            text = generatedRecoveryKey,
                                            style = MaterialTheme.typography.headlineSmall,
                                            color = StrideColors.StrideMint,
                                            fontWeight = FontWeight.ExtraBold
                                        )
                                    }
                                }
                                Button(
                                    onClick = {
                                        localAuthManager.confirmVaultSetupUnlock()
                                        onAuthSuccess()
                                    },
                                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("local_enter_stride_btn"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = StrideColors.StrideEmerald, contentColor = StrideColors.AmoledBlack)
                                ) {
                                    Text("Continue to Stride", fontWeight = FontWeight.ExtraBold)
                                }
                            }

                            LocalVaultMode.UNLOCK_PIN -> {
                                OutlinedTextField(
                                    value = unlockPin,
                                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) unlockPin = it; authError = null },
                                    label = { Text("Enter 4–6 Digit PIN") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    modifier = Modifier.fillMaxWidth().testTag("local_unlock_pin_input"),
                                    colors = strideTextFieldColors()
                                )
                                Button(
                                    onClick = {
                                        scope.launch {
                                            localAuthManager.verifyPinAndUnlock(unlockPin).onSuccess {
                                                onAuthSuccess()
                                            }.onFailure { err ->
                                                authError = err.localizedMessage
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("local_unlock_submit_btn"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = StrideColors.StrideEmerald, contentColor = StrideColors.AmoledBlack)
                                ) {
                                    Text("Unlock Phone Vault", fontWeight = FontWeight.Bold)
                                }
                                TextButton(
                                    onClick = { authError = null; localMode = LocalVaultMode.RECOVER_PIN },
                                    modifier = Modifier.align(Alignment.CenterHorizontally).testTag("local_forgot_pin_btn")
                                ) {
                                    Text("Forgot PIN? Recover using Question or Key", color = StrideColors.InflowCyan)
                                }
                            }

                            LocalVaultMode.RECOVER_PIN -> {
                                if (vaultMeta.recoveryQuestion.isNotBlank()) {
                                    LiquidSubCard(modifier = Modifier.fillMaxWidth()) {
                                        Column(modifier = Modifier.padding(12.dp)) {
                                            Text("RECOVERY QUESTION", style = MaterialTheme.typography.labelSmall, color = StrideColors.StrideEmerald)
                                            Text(vaultMeta.recoveryQuestion, style = MaterialTheme.typography.bodyMedium, color = StrideColors.TextPrimary)
                                        }
                                    }
                                }
                                OutlinedTextField(
                                    value = recoverAnswerOrKey,
                                    onValueChange = { recoverAnswerOrKey = it; authError = null },
                                    label = { Text("Recovery Answer OR Key (STRD-XXXX-XXXX)") },
                                    singleLine = true,
                                    modifier = Modifier.fillMaxWidth().testTag("local_recover_answer_input"),
                                    colors = strideTextFieldColors()
                                )
                                OutlinedTextField(
                                    value = newResetPin,
                                    onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) newResetPin = it; authError = null },
                                    label = { Text("New 4–6 Digit PIN") },
                                    singleLine = true,
                                    visualTransformation = PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    modifier = Modifier.fillMaxWidth().testTag("local_new_pin_input"),
                                    colors = strideTextFieldColors()
                                )
                                Button(
                                    onClick = {
                                        scope.launch {
                                            localAuthManager.recoverAndResetPin(recoverAnswerOrKey, newResetPin).onSuccess {
                                                onAuthSuccess()
                                            }.onFailure { err ->
                                                authError = err.localizedMessage
                                            }
                                        }
                                    },
                                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("local_reset_pin_submit_btn"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(containerColor = StrideColors.StrideEmerald, contentColor = StrideColors.AmoledBlack)
                                ) {
                                    Text("Reset PIN & Unlock Vault", fontWeight = FontWeight.Bold)
                                }
                            }

                            LocalVaultMode.NONE -> Unit
                        }
                    }
                }
            }

            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (checkingSilent) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            color = StrideColors.StrideEmerald,
                            strokeWidth = 2.dp
                        )
                        Text(
                            text = "Checking Google session...",
                            style = MaterialTheme.typography.bodySmall,
                            color = StrideColors.TextSecondary
                        )
                    }
                }

                GoogleSignInButton(
                    onAuthSuccess = onAuthSuccess,
                    onAuthError = { msg -> authError = msg }
                )

                if (localMode == LocalVaultMode.NONE) {
                    OutlinedButton(
                        onClick = {
                            authError = null
                            localMode = if (vaultMeta.hasVault) LocalVaultMode.UNLOCK_PIN else LocalVaultMode.CREATE_PIN
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(52.dp)
                            .testTag("local_pin_auth_button"),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, StrideColors.StrideEmerald.copy(alpha = 0.55f))
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PhoneAndroid,
                            contentDescription = null,
                            tint = StrideColors.StrideMint,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = if (vaultMeta.hasVault) "Unlock Phone Vault with PIN" else "Save on Phone (Create PIN)",
                            style = MaterialTheme.typography.titleSmall,
                            color = StrideColors.StrideMint,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }

                authError?.let { error ->
                    LiquidSubCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = StrideColors.AlertCoral.copy(alpha = 0.5f)
                    ) {
                        Text(
                            text = error,
                            modifier = Modifier.padding(12.dp),
                            style = MaterialTheme.typography.bodySmall,
                            color = StrideColors.AlertCoral,
                            textAlign = TextAlign.Center
                        )
                    }
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Lock,
                        contentDescription = null,
                        modifier = Modifier.size(14.dp),
                        tint = StrideColors.TextMuted
                    )
                    Text(
                        text = "Cloud sync with Google or offline PIN-locked phone vault",
                        style = MaterialTheme.typography.bodySmall,
                        color = StrideColors.TextMuted
                    )
                }
            }
        }
    }
}

@Composable
private fun FeatureRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String
) {
    LiquidSubCard(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LiquidSubCard(
                modifier = Modifier.size(38.dp),
                cornerRadius = 12.dp,
                borderColor = StrideColors.StrideEmerald.copy(alpha = 0.35f)
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = StrideColors.StrideEmerald,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }
            Spacer(modifier = Modifier.width(12.dp))
            Column {
                Text(
                    text = title,
                    style = MaterialTheme.typography.titleSmall,
                    color = StrideColors.TextPrimary
                )
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = StrideColors.TextSecondary
                )
            }
        }
    }
}
