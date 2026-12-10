package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.example.data.FxRateRepository
import com.example.data.LocalAuthManager
import com.example.data.LocalStrideRepository
import com.example.data.LocalVaultMetadata
import com.example.data.SavingsAutomationStore
import com.example.data.StrideAiRepository
import com.example.data.StrideDataRepository
import com.example.data.StrideFirestoreRepository
import com.example.data.StrideLocalDatabase
import com.example.firebase.AuthScreen
import com.example.firebase.authStateFlow
import com.example.firebase.configureAppCheck
import com.example.firebase.signOut
import com.example.model.UiState
import com.example.ui.StrideAppShell
import com.example.ui.components.AmoledWavesBackground
import com.example.ui.components.LiquidGlassCard
import com.example.ui.screens.OnboardingScreen
import com.example.ui.theme.StrideColors
import com.example.ui.theme.StrideTheme
import com.example.viewmodel.StrideAiViewModel
import com.example.viewmodel.StrideMainViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // MUST execute App Check configuration BEFORE setContent or any Firebase SDK calls
        configureAppCheck(this, intent)

        enableEdgeToEdge()

        setContent {
            StrideTheme {
                val context = LocalContext.current
                val appContext = context.applicationContext
                val scope = rememberCoroutineScope()
                val credentialManager = remember(context) { CredentialManager.create(context) }
                val localAuthManager = remember(appContext) { LocalAuthManager(appContext) }

                val auth = remember { Firebase.auth }
                val firebaseUser by remember(auth) { auth.authStateFlow() }
                    .collectAsStateWithLifecycle(initialValue = auth.currentUser)
                val localUid by LocalAuthManager.unlockedUid.collectAsStateWithLifecycle()
                val localMeta by localAuthManager.vaultMetadataFlow
                    .collectAsStateWithLifecycle(initialValue = LocalVaultMetadata())

                val isLocalMode = firebaseUser == null && localUid != null
                val activeUid = firebaseUser?.uid ?: localUid

                if (activeUid == null) {
                    AuthScreen(
                        localAuthManager = localAuthManager,
                        onAuthSuccess = {}
                    )
                } else {
                    val defaultDisplayName = when {
                        activeUid == LocalAuthManager.DEMO_UID -> LocalAuthManager.DEMO_DISPLAY_NAME
                        isLocalMode -> localMeta.displayName.ifBlank { "Alan" }
                        else -> firebaseUser?.displayName ?: firebaseUser?.email?.substringBefore("@") ?: "Alan"
                    }

                    key("${isLocalMode}_$activeUid") {
                        AuthenticatedStrideHost(
                            uid = activeUid,
                            defaultDisplayName = defaultDisplayName,
                            isLocalVaultMode = isLocalMode,
                            onSignOutOrLock = {
                                if (isLocalMode) {
                                    localAuthManager.lockVault()
                                } else {
                                    signOut(credentialManager = credentialManager, scope = scope)
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun AuthenticatedStrideHost(
    uid: String,
    defaultDisplayName: String,
    isLocalVaultMode: Boolean,
    onSignOutOrLock: () -> Unit
) {
    val appContext = LocalContext.current.applicationContext

    val retryCounter = remember(appContext, isLocalVaultMode, uid) { mutableIntStateOf(0) }
    val dataRepoResult by produceState<Result<StrideDataRepository>?>(
        null,
        appContext,
        isLocalVaultMode,
        uid,
        retryCounter.intValue
    ) {
        value = try {
            Result.success(
                withContext(Dispatchers.IO) {
                    if (isLocalVaultMode) {
                        LocalStrideRepository(
                            db = StrideLocalDatabase.getInstance(appContext),
                            localUserId = uid
                        )
                    } else {
                        StrideFirestoreRepository(appContext)
                    }
                }
            )
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            Result.failure(error)
        }
    }

    val dataRepo = dataRepoResult?.getOrNull()
    if (dataRepo == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            AmoledWavesBackground()
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (dataRepoResult == null) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(34.dp),
                        color = StrideColors.StrideEmerald,
                        strokeWidth = 3.dp
                    )
                    Text(
                        text = if (isLocalVaultMode) "Opening secure phone vault..." else "Preparing your account...",
                        color = StrideColors.TextSecondary
                    )
                } else {
                    Text(
                        text = "Your data has not been deleted. We could not open it safely.",
                        color = StrideColors.TextSecondary
                    )
                    Button(onClick = { retryCounter.intValue++ }) {
                        Text("Try again")
                    }
                }
            }
        }
        return
    }
    val fxRepo = remember(appContext) { FxRateRepository(appContext) }
    val savingsAutomationStore = remember(appContext, uid) {
        SavingsAutomationStore(appContext, uid)
    }
    val aiRepo = remember { StrideAiRepository() }

    val mainViewModel: StrideMainViewModel = viewModel(
        key = "main_${isLocalVaultMode}_$uid",
        factory = viewModelFactory {
            initializer {
                StrideMainViewModel(
                    repo = dataRepo,
                    fxRepo = fxRepo,
                    savingsAutomationStore = savingsAutomationStore,
                    currentUserId = uid
                )
            }
        }
    )

    val aiViewModel: StrideAiViewModel = viewModel(
        key = "ai_${isLocalVaultMode}_$uid",
        factory = viewModelFactory {
            initializer {
                StrideAiViewModel(
                    aiRepo = aiRepo,
                    firestoreRepo = dataRepo
                )
            }
        }
    )

    val dashboardState by mainViewModel.dashboardState.collectAsStateWithLifecycle()

    when (val state = dashboardState) {
        is UiState.Loading -> {
            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                AmoledWavesBackground()
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(34.dp),
                        color = StrideColors.StrideEmerald,
                        strokeWidth = 3.dp
                    )
                    Text(
                        text = when {
                            uid == LocalAuthManager.DEMO_UID -> "Opening STRIDE Demo Account..."
                            isLocalVaultMode -> "Unlocking Phone Vault..."
                            else -> "Syncing STRIDE 2027..."
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = StrideColors.TextSecondary
                    )
                }
            }
        }

        is UiState.Error -> {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                AmoledWavesBackground()
                LiquidGlassCard(highlightBorder = true) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = if (isLocalVaultMode) "Local Vault Issue" else "Cloud Sync Issue",
                            style = MaterialTheme.typography.titleLarge,
                            color = StrideColors.AlertCoral
                        )
                        Text(
                            text = state.message,
                            style = MaterialTheme.typography.bodyMedium,
                            color = StrideColors.TextSecondary
                        )
                        Button(
                            onClick = onSignOutOrLock,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StrideColors.StrideEmerald,
                                contentColor = StrideColors.AmoledBlack
                            )
                        ) {
                            Text(
                                text = if (isLocalVaultMode) "Lock Vault" else "Switch Account",
                                fontWeight = FontWeight.Bold
                            )
                        }
                    }
                }
            }
        }

        is UiState.Success -> {
            val data = state.data
            if (data.profile?.onboardingCompleted != true) {
                OnboardingScreen(
                    defaultName = defaultDisplayName,
                    fxRates = data.fxRates,
                    onComplete = { name, cur, accName, accType, accBal, goalTitle, goalTarget, habitTitle, habitRoutine ->
                        mainViewModel.completeOnboarding(
                            displayName = name,
                            currency = cur,
                            accountName = accName,
                            accountType = accType,
                            accountBalanceMajor = accBal,
                            goalTitle = goalTitle,
                            goalTargetMajor = goalTarget,
                            habitTitle = habitTitle,
                            habitRoutine = habitRoutine,
                            fxRates = data.fxRates
                        )
                    }
                )
            } else {
                StrideAppShell(
                    data = data,
                    mainViewModel = mainViewModel,
                    aiViewModel = aiViewModel,
                    isLocalVaultMode = isLocalVaultMode,
                    onSignOutOrLock = onSignOutOrLock
                )
            }
        }
    }
}
