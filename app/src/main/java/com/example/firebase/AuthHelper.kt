package com.example.firebase

import android.app.Activity
import android.content.Context
import android.util.Log
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PhoneAndroid
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.ShowChart
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.LocalAuthManager
import com.example.data.LocalVaultMetadata
import com.example.data.WallpaperPreferenceStore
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

private fun googleWebClientIdOrNull(context: Context): String? {
    // Firebase generates this resource from google-services.json. Resolve it dynamically so
    // local-vault builds and CI can compile without shipping Firebase project configuration.
    val resourceId = context.resources.getIdentifier(
        "default_web_client_id",
        "string",
        context.packageName
    )
    if (resourceId == 0) return null
    return context.getString(resourceId).takeIf(String::isNotBlank)
}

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
    val clientId = googleWebClientIdOrNull(context)
    if (clientId == null) {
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
    val clientId = googleWebClientIdOrNull(context)
    if (clientId == null) {
        onAuthError("Google Sign-In isn't configured for this build.")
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
            .height(54.dp)
            .testTag("google_sign_in_button"),
        shape = RoundedCornerShape(18.dp),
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
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(24.dp)
                        .clip(CircleShape)
                        .background(StrideColors.AmoledBlack.copy(alpha = 0.14f)),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "G",
                        fontWeight = FontWeight.Black,
                        fontSize = 14.sp,
                        color = StrideColors.AmoledBlack
                    )
                }
                Text(
                    text = "Continue with Google",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold
                )
            }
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

private data class BentoPillar(
    val icon: ImageVector,
    val title: String,
    val tag: String,
    val accent: Color,
    val detail: String
)

@Composable
fun AuthScreen(
    localAuthManager: LocalAuthManager,
    onAuthSuccess: () -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val vaultMeta by localAuthManager.vaultMetadataFlow.collectAsStateWithLifecycle(initialValue = LocalVaultMetadata())
    WallpaperPreferenceStore.ensureInitialized(context)
    val currentWallpaper by WallpaperPreferenceStore.styleFlow.collectAsStateWithLifecycle()

    var authError by remember { mutableStateOf<String?>(null) }
    var checkingSilent by remember { mutableStateOf(true) }
    var isEnteringDemo by remember { mutableStateOf(false) }
    var localMode by remember { mutableStateOf(LocalVaultMode.NONE) }
    var selectedBentoIndex by remember { mutableIntStateOf(0) }

    // Vault Unlock target: false = Personal Vault, true = Demo Account (PIN 2027)
    var unlockUsingDemo by remember(vaultMeta.hasVault) { mutableStateOf(!vaultMeta.hasVault) }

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

    val bentoPillars = remember {
        listOf(
            BentoPillar(
                icon = Icons.Rounded.ShowChart,
                title = "Wealth & SMS AI",
                tag = "5 FX",
                accent = StrideColors.StrideEmerald,
                detail = "KES, USD, GBP, JPY & ZAR with M-PESA/Bank parser and AI budget-fit scoring."
            ),
            BentoPillar(
                icon = Icons.Rounded.AutoAwesome,
                title = "Gemini Co-Pilot",
                tag = "/tools",
                accent = StrideColors.InflowCyan,
                detail = "Use /decide, /sort, /docs (PDF & Office), and /match multimodal similarity search."
            ),
            BentoPillar(
                icon = Icons.Rounded.Bolt,
                title = "Goals & Streaks",
                tag = "2027",
                accent = StrideColors.StrideMint,
                detail = "Automated surplus savings allocator, milestone celebrations & 21-day habit heatmaps."
            ),
            BentoPillar(
                icon = Icons.Rounded.Wallpaper,
                title = "Live Glass OS",
                tag = "4 BGs",
                accent = StrideColors.AccentViolet,
                detail = "Liquid-glass dock over Still Water Ripples, Aurora Silk, Orbs & Chrono Horizon."
            )
        )
    }

    val pulseTransition = rememberInfiniteTransition(label = "auth_pulse")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.4f,
        animationSpec = infiniteRepeatable(tween(1200), RepeatMode.Reverse),
        label = "auth_dot_alpha"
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
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 560.dp),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                // Top Brand Crest & Live Wallpaper Preview Pill
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(38.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(
                                    Brush.linearGradient(
                                        listOf(
                                            StrideColors.StrideEmerald.copy(alpha = 0.28f),
                                            StrideColors.InflowCyan.copy(alpha = 0.14f)
                                        )
                                    )
                                )
                                .border(
                                    1.2.dp,
                                    StrideColors.StrideEmerald.copy(alpha = 0.65f),
                                    RoundedCornerShape(12.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "S",
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Black,
                                color = StrideColors.StrideMint
                            )
                        }
                        Column {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = "STRIDE",
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = StrideColors.TextPrimary
                                )
                                Box(
                                    modifier = Modifier
                                        .size(7.dp)
                                        .alpha(dotAlpha)
                                        .clip(CircleShape)
                                        .background(StrideColors.StrideEmerald)
                                )
                                Text(
                                    text = "2027 OS",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StrideColors.StrideEmerald
                                )
                            }
                            Text(
                                text = "Personal Wealth & Life OS",
                                style = MaterialTheme.typography.bodySmall,
                                color = StrideColors.TextMuted
                            )
                        }
                    }

                    LiquidSubCard(
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("auth_cycle_wallpaper_btn"),
                        cornerRadius = 20.dp,
                        borderColor = StrideColors.StrideEmerald.copy(alpha = 0.4f),
                        onClick = { WallpaperPreferenceStore.cycleNext(context) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Wallpaper,
                                contentDescription = "Switch live wallpaper",
                                tint = StrideColors.StrideMint,
                                modifier = Modifier.size(15.dp)
                            )
                            Text(
                                text = currentWallpaper.title.substringBefore(" "),
                                style = MaterialTheme.typography.labelMedium,
                                color = StrideColors.StrideMint,
                                maxLines = 1
                            )
                        }
                    }
                }

                AnimatedContent(
                    targetState = localMode,
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(180)) },
                    label = "auth_mode_transition"
                ) { mode ->
                    if (mode == LocalVaultMode.NONE) {
                        Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                            // Editorial Hero Header directly floating over AMOLED Liquid Waves
                            Column(
                                modifier = Modifier.padding(top = 4.dp),
                                verticalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                Text(
                                    text = "COMMAND CENTER · EDITION 2027",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StrideColors.StrideEmerald,
                                    letterSpacing = 1.4.sp
                                )
                                Text(
                                    text = "Command money,\ngoals & daily focus.",
                                    style = MaterialTheme.typography.headlineLarge,
                                    fontWeight = FontWeight.ExtraBold,
                                    color = StrideColors.TextPrimary,
                                    lineHeight = 36.sp
                                )
                                Text(
                                    text = "Sync in the cloud with Google, lock privately on-device with a PIN, or explore immediately with the live Demo Account.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = StrideColors.TextSecondary
                                )
                            }

                            // 2x2 Interactive Liquid Glass Bento Matrix
                            LiquidGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                highlightBorder = true,
                                cornerRadius = 26.dp
                            ) {
                                Column(
                                    modifier = Modifier.padding(14.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    bentoPillars.chunked(2).forEachIndexed { rowIdx, pair ->
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                                        ) {
                                            pair.forEachIndexed { colIdx, pillar ->
                                                val idx = rowIdx * 2 + colIdx
                                                val selected = selectedBentoIndex == idx
                                                LiquidSubCard(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .testTag("auth_bento_$idx"),
                                                    cornerRadius = 18.dp,
                                                    borderColor = if (selected) pillar.accent.copy(alpha = 0.72f) else StrideColors.GlassBorderSubtle,
                                                    onClick = { selectedBentoIndex = idx }
                                                ) {
                                                    Column(
                                                        modifier = Modifier.padding(12.dp),
                                                        verticalArrangement = Arrangement.spacedBy(8.dp)
                                                    ) {
                                                        Row(
                                                            modifier = Modifier.fillMaxWidth(),
                                                            horizontalArrangement = Arrangement.SpaceBetween,
                                                            verticalAlignment = Alignment.CenterVertically
                                                        ) {
                                                            Box(
                                                                modifier = Modifier
                                                                    .size(32.dp)
                                                                    .clip(RoundedCornerShape(10.dp))
                                                                    .background(pillar.accent.copy(alpha = 0.16f)),
                                                                contentAlignment = Alignment.Center
                                                            ) {
                                                                Icon(
                                                                    imageVector = pillar.icon,
                                                                    contentDescription = null,
                                                                    tint = pillar.accent,
                                                                    modifier = Modifier.size(17.dp)
                                                                )
                                                            }
                                                            StatusPill(text = pillar.tag, color = pillar.accent)
                                                        }
                                                        Text(
                                                            text = pillar.title,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            fontWeight = FontWeight.Bold,
                                                            color = if (selected) StrideColors.TextPrimary else StrideColors.TextSecondary,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                    }
                                                }
                                            }
                                        }
                                    }

                                    val activePillar = bentoPillars[selectedBentoIndex]
                                    LiquidSubCard(
                                        modifier = Modifier.fillMaxWidth(),
                                        cornerRadius = 14.dp,
                                        borderColor = activePillar.accent.copy(alpha = 0.35f)
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = activePillar.icon,
                                                contentDescription = null,
                                                tint = activePillar.accent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = activePillar.detail,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = StrideColors.TextSecondary
                                            )
                                        }
                                    }
                                }
                            }

                            // Instant Demo Sandbox Credentials Card
                            LiquidGlassCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 24.dp,
                                highlightBorder = false
                            ) {
                                Column(
                                    modifier = Modifier.padding(16.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Row(
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Person,
                                                contentDescription = null,
                                                tint = StrideColors.InflowCyan,
                                                modifier = Modifier.size(18.dp)
                                            )
                                            Text(
                                                text = "Live Demo Account Ready",
                                                style = MaterialTheme.typography.titleSmall,
                                                fontWeight = FontWeight.Bold,
                                                color = StrideColors.TextPrimary
                                            )
                                        }
                                        StatusPill(text = "Pre-Seeded", color = StrideColors.InflowCyan)
                                    }

                                    // Explicit Demo Credentials Display
                                    LiquidSubCard(
                                        modifier = Modifier.fillMaxWidth(),
                                        cornerRadius = 14.dp,
                                        borderColor = StrideColors.InflowCyan.copy(alpha = 0.35f)
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                                Text(
                                                    text = "Account: ${LocalAuthManager.DEMO_EMAIL}",
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = StrideColors.TextPrimary,
                                                    fontWeight = FontWeight.SemiBold
                                                )
                                                Text(
                                                    text = "Vault PIN: ${LocalAuthManager.DEMO_PIN}  ·  Key: ${LocalAuthManager.DEMO_RECOVERY_CODE}",
                                                    style = MaterialTheme.typography.labelMedium,
                                                    color = StrideColors.StrideMint
                                                )
                                            }
                                            Icon(
                                                imageVector = Icons.Rounded.CheckCircle,
                                                contentDescription = null,
                                                tint = StrideColors.StrideEmerald,
                                                modifier = Modifier.size(18.dp)
                                            )
                                        }
                                    }

                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                                    ) {
                                        Button(
                                            onClick = {
                                                authError = null
                                                isEnteringDemo = true
                                                scope.launch {
                                                    localAuthManager.enterDemoAccount(forceReset = false)
                                                        .onSuccess {
                                                            isEnteringDemo = false
                                                            onAuthSuccess()
                                                        }
                                                        .onFailure { err ->
                                                            isEnteringDemo = false
                                                            authError = err.localizedMessage
                                                        }
                                                }
                                            },
                                            enabled = !isEnteringDemo,
                                            modifier = Modifier
                                                .weight(1f)
                                                .height(48.dp)
                                                .testTag("demo_enter_button"),
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = StrideColors.InflowCyan,
                                                contentColor = StrideColors.AmoledBlack
                                            )
                                        ) {
                                            if (isEnteringDemo) {
                                                CircularProgressIndicator(
                                                    modifier = Modifier.size(18.dp),
                                                    color = StrideColors.AmoledBlack,
                                                    strokeWidth = 2.dp
                                                )
                                            } else {
                                                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                                                Spacer(modifier = Modifier.width(6.dp))
                                                Text("Enter Demo Account", fontWeight = FontWeight.ExtraBold)
                                            }
                                        }

                                        LiquidSubCard(
                                            modifier = Modifier
                                                .height(48.dp)
                                                .testTag("demo_reset_button"),
                                            cornerRadius = 14.dp,
                                            borderColor = StrideColors.GlassBorderSubtle,
                                            onClick = {
                                                authError = null
                                                isEnteringDemo = true
                                                scope.launch {
                                                    localAuthManager.enterDemoAccount(forceReset = true)
                                                        .onSuccess {
                                                            isEnteringDemo = false
                                                            onAuthSuccess()
                                                        }
                                                        .onFailure { err ->
                                                            isEnteringDemo = false
                                                            authError = err.localizedMessage
                                                        }
                                                }
                                            }
                                        ) {
                                            Box(
                                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
                                                contentAlignment = Alignment.Center
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.Refresh,
                                                    contentDescription = "Reset and enter fresh demo data",
                                                    tint = StrideColors.TextSecondary,
                                                    modifier = Modifier.size(19.dp)
                                                )
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    } else {
                        // PIN Vault & Demo PIN Sub-flow Card
                        LiquidGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            highlightBorder = true,
                            cornerRadius = 26.dp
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
                                        text = when (mode) {
                                            LocalVaultMode.CREATE_PIN -> "Create Phone PIN Vault"
                                            LocalVaultMode.UNLOCK_PIN -> if (unlockUsingDemo) "Unlock Demo Account" else "Unlock ${vaultMeta.displayName.ifBlank { "Phone" }} Vault"
                                            LocalVaultMode.RECOVER_PIN -> "Recover & Reset PIN"
                                            LocalVaultMode.SHOW_RECOVERY_KEY -> "Save Your Recovery Key"
                                            LocalVaultMode.NONE -> ""
                                        },
                                        style = MaterialTheme.typography.titleLarge,
                                        color = StrideColors.TextPrimary
                                    )
                                    TextButton(
                                        onClick = {
                                            authError = null
                                            localMode = LocalVaultMode.NONE
                                        },
                                        modifier = Modifier.minimumInteractiveComponentSize()
                                    ) {
                                        Icon(
                                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                            contentDescription = null,
                                            tint = StrideColors.TextSecondary,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Back", color = StrideColors.TextSecondary)
                                    }
                                }

                                when (mode) {
                                    LocalVaultMode.CREATE_PIN -> {
                                        Text(
                                            text = "Your financial & goal data stays private on this device. Create a 4–6 digit PIN plus a recovery question.",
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
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .minimumInteractiveComponentSize()
                                                    .clickable { selectedQuestion = q },
                                                borderColor = if (selected) StrideColors.StrideEmerald else StrideColors.GlassBorderSubtle
                                            ) {
                                                Text(
                                                    text = q,
                                                    modifier = Modifier.padding(11.dp),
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
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = StrideColors.StrideEmerald,
                                                contentColor = StrideColors.AmoledBlack
                                            )
                                        ) {
                                            Text("Create Phone Vault & Recovery Key", fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    LocalVaultMode.SHOW_RECOVERY_KEY -> {
                                        Text(
                                            text = "Save this backup recovery key. You can use your recovery answer or this key to reset a forgotten PIN:",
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
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = StrideColors.StrideEmerald,
                                                contentColor = StrideColors.AmoledBlack
                                            )
                                        ) {
                                            Text("Continue to Stride", fontWeight = FontWeight.ExtraBold)
                                        }
                                    }

                                    LocalVaultMode.UNLOCK_PIN -> {
                                        // Vault selector: Personal Vault (if created) vs Demo Account (PIN 2027)
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            if (vaultMeta.hasVault) {
                                                LiquidSubCard(
                                                    modifier = Modifier
                                                        .weight(1f)
                                                        .minimumInteractiveComponentSize(),
                                                    cornerRadius = 12.dp,
                                                    borderColor = if (!unlockUsingDemo) StrideColors.StrideEmerald else StrideColors.GlassBorderSubtle,
                                                    onClick = {
                                                        unlockUsingDemo = false
                                                        unlockPin = ""
                                                        authError = null
                                                    }
                                                ) {
                                                    Text(
                                                        text = vaultMeta.displayName.ifBlank { "My Vault" },
                                                        modifier = Modifier.padding(10.dp),
                                                        style = MaterialTheme.typography.labelLarge,
                                                        color = if (!unlockUsingDemo) StrideColors.StrideMint else StrideColors.TextSecondary,
                                                        textAlign = TextAlign.Center
                                                    )
                                                }
                                            }
                                            LiquidSubCard(
                                                modifier = Modifier
                                                    .weight(1f)
                                                    .minimumInteractiveComponentSize(),
                                                cornerRadius = 12.dp,
                                                borderColor = if (unlockUsingDemo) StrideColors.InflowCyan else StrideColors.GlassBorderSubtle,
                                                onClick = {
                                                    unlockUsingDemo = true
                                                    authError = null
                                                }
                                            ) {
                                                Text(
                                                    text = "Demo (PIN ${LocalAuthManager.DEMO_PIN})",
                                                    modifier = Modifier.padding(10.dp),
                                                    style = MaterialTheme.typography.labelLarge,
                                                    color = if (unlockUsingDemo) StrideColors.InflowCyan else StrideColors.TextSecondary,
                                                    textAlign = TextAlign.Center
                                                )
                                            }
                                        }

                                        if (unlockUsingDemo) {
                                            LiquidSubCard(
                                                modifier = Modifier.fillMaxWidth(),
                                                borderColor = StrideColors.InflowCyan.copy(alpha = 0.4f)
                                            ) {
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .padding(12.dp),
                                                    horizontalArrangement = Arrangement.SpaceBetween,
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    Column {
                                                        Text(
                                                            text = "Demo PIN: ${LocalAuthManager.DEMO_PIN}",
                                                            style = MaterialTheme.typography.labelLarge,
                                                            color = StrideColors.InflowCyan
                                                        )
                                                        Text(
                                                            text = "Key: ${LocalAuthManager.DEMO_RECOVERY_CODE}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = StrideColors.TextSecondary
                                                        )
                                                    }
                                                    TextButton(
                                                        onClick = {
                                                            unlockPin = LocalAuthManager.DEMO_PIN
                                                            authError = null
                                                        }
                                                    ) {
                                                        Text("Auto-fill", color = StrideColors.StrideMint, fontWeight = FontWeight.Bold)
                                                    }
                                                }
                                            }
                                        }

                                        OutlinedTextField(
                                            value = unlockPin,
                                            onValueChange = { if (it.length <= 6 && it.all(Char::isDigit)) unlockPin = it; authError = null },
                                            label = { Text(if (unlockUsingDemo) "Enter Demo PIN (${LocalAuthManager.DEMO_PIN})" else "Enter 4–6 Digit PIN") },
                                            singleLine = true,
                                            visualTransformation = PasswordVisualTransformation(),
                                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                            modifier = Modifier.fillMaxWidth().testTag("local_unlock_pin_input"),
                                            colors = strideTextFieldColors()
                                        )
                                        Button(
                                            onClick = {
                                                scope.launch {
                                                    val res = if (unlockUsingDemo) {
                                                        localAuthManager.signInDemoWithPin(unlockPin)
                                                    } else {
                                                        localAuthManager.verifyPinAndUnlock(unlockPin)
                                                    }
                                                    res.onSuccess {
                                                        onAuthSuccess()
                                                    }.onFailure { err ->
                                                        authError = err.localizedMessage
                                                    }
                                                }
                                            },
                                            modifier = Modifier.fillMaxWidth().height(50.dp).testTag("local_unlock_submit_btn"),
                                            shape = RoundedCornerShape(14.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = if (unlockUsingDemo) StrideColors.InflowCyan else StrideColors.StrideEmerald,
                                                contentColor = StrideColors.AmoledBlack
                                            )
                                        ) {
                                            Text(
                                                text = if (unlockUsingDemo) "Unlock Demo Account" else "Unlock Phone Vault",
                                                fontWeight = FontWeight.Bold
                                            )
                                        }
                                        if (!unlockUsingDemo && vaultMeta.hasVault) {
                                            TextButton(
                                                onClick = { authError = null; localMode = LocalVaultMode.RECOVER_PIN },
                                                modifier = Modifier
                                                    .align(Alignment.CenterHorizontally)
                                                    .minimumInteractiveComponentSize()
                                                    .testTag("local_forgot_pin_btn")
                                            ) {
                                                Text("Forgot PIN? Recover using Question or Key", color = StrideColors.InflowCyan)
                                            }
                                        } else if (!vaultMeta.hasVault) {
                                            TextButton(
                                                onClick = { authError = null; localMode = LocalVaultMode.CREATE_PIN },
                                                modifier = Modifier
                                                    .align(Alignment.CenterHorizontally)
                                                    .minimumInteractiveComponentSize()
                                            ) {
                                                Text("Or Create Your Own Private PIN Vault", color = StrideColors.StrideMint)
                                            }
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
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = StrideColors.StrideEmerald,
                                                contentColor = StrideColors.AmoledBlack
                                            )
                                        ) {
                                            Text("Reset PIN & Unlock Vault", fontWeight = FontWeight.Bold)
                                        }
                                    }

                                    LocalVaultMode.NONE -> Unit
                                }
                            }
                        }
                    }
                }

                // Bottom Sign-in Action Dock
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
                                modifier = Modifier.size(15.dp),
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
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            OutlinedButton(
                                onClick = {
                                    authError = null
                                    unlockUsingDemo = false
                                    localMode = if (vaultMeta.hasVault) LocalVaultMode.UNLOCK_PIN else LocalVaultMode.CREATE_PIN
                                },
                                modifier = Modifier
                                    .weight(1f)
                                    .height(50.dp)
                                    .testTag("local_pin_auth_button"),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, StrideColors.StrideEmerald.copy(alpha = 0.52f))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PhoneAndroid,
                                    contentDescription = null,
                                    tint = StrideColors.StrideMint,
                                    modifier = Modifier.size(17.dp)
                                )
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = if (vaultMeta.hasVault) "Unlock PIN Vault" else "Create PIN Vault",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = StrideColors.StrideMint,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            OutlinedButton(
                                onClick = {
                                    authError = null
                                    unlockUsingDemo = true
                                    unlockPin = ""
                                    localMode = LocalVaultMode.UNLOCK_PIN
                                },
                                modifier = Modifier
                                    .weight(0.85f)
                                    .height(50.dp)
                                    .testTag("demo_pin_signin_button"),
                                shape = RoundedCornerShape(16.dp),
                                border = BorderStroke(1.dp, StrideColors.InflowCyan.copy(alpha = 0.52f))
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Key,
                                    contentDescription = null,
                                    tint = StrideColors.InflowCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Spacer(modifier = Modifier.width(5.dp))
                                Text(
                                    text = "Demo PIN",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = StrideColors.InflowCyan,
                                    fontWeight = FontWeight.Bold,
                                    maxLines = 1
                                )
                                Spacer(modifier = Modifier.width(3.dp))
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = StrideColors.InflowCyan,
                                    modifier = Modifier.size(14.dp)
                                )
                            }
                        }
                    }

                    authError?.let { error ->
                        LiquidSubCard(
                            modifier = Modifier.fillMaxWidth(),
                            borderColor = StrideColors.AlertCoral.copy(alpha = 0.55f)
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
                        modifier = Modifier.padding(top = 2.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(13.dp),
                            tint = StrideColors.TextMuted
                        )
                        Text(
                            text = "Encrypted Google Cloud, PIN Phone Vault & Demo Sandbox",
                            style = MaterialTheme.typography.bodySmall,
                            color = StrideColors.TextMuted
                        )
                    }
                }
            }
        }
    }
}
