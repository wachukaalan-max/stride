package com.example.ui

import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Notifications
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.Wallpaper
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExtendedFloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.WallpaperPreferenceStore
import com.example.firebase.signOut
import com.example.model.BudgetCategory
import com.example.model.LivingGoal
import com.example.model.MomentumPillar
import com.example.model.WealthGraphStyle
import com.example.ui.StrideAppShell
import com.example.ui.components.AmoledWavesBackground
import com.example.ui.components.LiquidSubCard
import com.example.ui.components.MilestoneCelebrationOverlay
import com.example.ui.screens.AiScreen
import com.example.ui.screens.GoalsScreen
import com.example.ui.screens.HabitsScreen
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.MoneyScreen
import com.example.ui.screens.QuickActionType
import com.example.ui.sheets.AddAssetOrDebtSheetContent
import com.example.ui.sheets.AddHabitSheetContent
import com.example.ui.sheets.AddPlanToGoalSheetContent
import com.example.ui.sheets.AddTransactionSheetContent
import com.example.ui.sheets.AlertsSheetContent
import com.example.ui.sheets.CreateGoalWizardSheetContent
import com.example.ui.sheets.GraphSelectorSheetContent
import com.example.ui.sheets.LogGoalProgressSheetContent
import com.example.ui.sheets.PillarDiagnosticSheetContent
import com.example.ui.sheets.QuickAddMenuSheetContent
import com.example.ui.sheets.SearchStrideSheetContent
import com.example.ui.sheets.SettingsSheetContent
import com.example.ui.sheets.SmsParserSheetContent
import com.example.ui.sheets.UpsertBudgetSheetContent
import com.example.ui.sheets.WallpaperStudioSheetContent
import com.example.ui.sheets.WeeklyReportSheetContent
import com.example.ui.theme.StrideColors
import com.example.viewmodel.StrideAiViewModel
import com.example.viewmodel.StrideDashboardData
import com.example.viewmodel.StrideMainViewModel
import java.util.Calendar

enum class StrideTab(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Home),
    GOALS("Goals", Icons.Rounded.TrackChanges),
    MONEY("Money", Icons.Rounded.AccountBalanceWallet),
    HABITS("Habits", Icons.Rounded.CheckCircle),
    AI("Stride AI", Icons.Rounded.AutoAwesome)
}

sealed interface ActiveSheet {
    data object Alerts : ActiveSheet
    data object Search : ActiveSheet
    data object Settings : ActiveSheet
    data object GraphSelector : ActiveSheet
    data object QuickAddMenu : ActiveSheet
    data object CreateGoal : ActiveSheet
    data object AddHabit : ActiveSheet
    data object AddAsset : ActiveSheet
    data object AddLiability : ActiveSheet
    data object WeeklyReport : ActiveSheet
    data object SmsParser : ActiveSheet
    data object WallpaperStudio : ActiveSheet
    data class AddTransaction(
        val initialType: String,
        val prefillMerchant: String = "",
        val prefillAmount: String = "",
        val prefillCategory: String = "Food"
    ) : ActiveSheet
    data class LogGoalProgress(val goal: LivingGoal) : ActiveSheet
    data class AddPlanToGoal(val goal: LivingGoal) : ActiveSheet
    data class UpsertBudget(val existing: BudgetCategory?) : ActiveSheet
    data class PillarDiagnostic(val pillar: MomentumPillar) : ActiveSheet
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun StrideAppShell(
    data: StrideDashboardData,
    mainViewModel: StrideMainViewModel,
    aiViewModel: StrideAiViewModel,
    isLocalVaultMode: Boolean,
    onSignOutOrLock: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }

    var currentTabName by rememberSaveable { mutableStateOf(StrideTab.HOME.name) }
    val currentTab = StrideTab.valueOf(currentTabName)
    var activeSheet by remember { mutableStateOf<ActiveSheet?>(null) }

    val context = LocalContext.current
    WallpaperPreferenceStore.ensureInitialized(context)
    val hasTriedNewWallpaper by WallpaperPreferenceStore.hasTriedNewFlow.collectAsStateWithLifecycle()

    val toastMsg by mainViewModel.toastMessage.collectAsStateWithLifecycle()
    val isRefreshingFx by mainViewModel.isRefreshingFx.collectAsStateWithLifecycle()
    val milestoneCelebration by mainViewModel.milestoneCelebration.collectAsStateWithLifecycle()
    val habitCoachingState by aiViewModel.habitCoachingState.collectAsStateWithLifecycle()

    LaunchedEffect(toastMsg) {
        toastMsg?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            mainViewModel.clearToast()
        }
    }

    BackHandler(enabled = currentTab != StrideTab.HOME) {
        currentTabName = StrideTab.HOME.name
    }

    val openQuickAction: (QuickActionType) -> Unit = { action ->
        activeSheet = when (action) {
            QuickActionType.ADD_EXPENSE -> ActiveSheet.AddTransaction("expense")
            QuickActionType.ADD_INCOME -> ActiveSheet.AddTransaction("income")
            QuickActionType.SAVE_MOVE -> ActiveSheet.AddTransaction("savings")
            QuickActionType.NEW_GOAL -> ActiveSheet.CreateGoal
            QuickActionType.LOG_HABIT -> ActiveSheet.AddHabit
            QuickActionType.ADD_ASSET -> ActiveSheet.AddAsset
            QuickActionType.ADD_LIABILITY -> ActiveSheet.AddLiability
            QuickActionType.WEEKLY_REPORT -> ActiveSheet.WeeklyReport
            QuickActionType.SMS_PARSER -> ActiveSheet.SmsParser
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        AmoledWavesBackground()

        BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
            val useRail = maxWidth >= 700.dp

            Row(modifier = Modifier.fillMaxSize()) {
                if (useRail) {
                    NavigationRail(
                        modifier = Modifier
                            .fillMaxHeight()
                            .padding(vertical = 12.dp, horizontal = 8.dp)
                            .clip(RoundedCornerShape(28.dp))
                            .background(
                                Brush.verticalGradient(
                                    listOf(
                                        Color(0x9916251D),
                                        Color(0x80080E0B)
                                    )
                                )
                            )
                            .border(
                                1.dp,
                                Brush.linearGradient(
                                    listOf(
                                        StrideColors.GlassBorderTop,
                                        StrideColors.GlassEmeraldRim,
                                        StrideColors.GlassBorderSubtle
                                    )
                                ),
                                RoundedCornerShape(28.dp)
                            ),
                        containerColor = Color.Transparent
                    ) {
                        Spacer(modifier = Modifier.weight(0.2f))
                        StrideTab.entries.forEach { tab ->
                            NavigationRailItem(
                                selected = currentTab == tab,
                                onClick = { currentTabName = tab.name },
                                icon = { Icon(tab.icon, contentDescription = tab.label) },
                                label = { Text(tab.label, style = MaterialTheme.typography.labelSmall) },
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = StrideColors.StrideEmerald,
                                    selectedTextColor = StrideColors.StrideEmerald,
                                    unselectedIconColor = StrideColors.TextMuted,
                                    unselectedTextColor = StrideColors.TextMuted,
                                    indicatorColor = StrideColors.StrideDim
                                )
                            )
                        }
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }

                Scaffold(
                    modifier = Modifier.weight(1f).fillMaxHeight(),
                    containerColor = Color.Transparent,
                    contentWindowInsets = WindowInsets(0, 0, 0, 0),
                    snackbarHost = { SnackbarHost(snackbarHostState) },
                    topBar = {
                        StrideTopHeader(
                            displayName = data.profile?.displayName ?: "Alan",
                            alertCount = data.alerts.size,
                            showWallpaperNewBadge = !hasTriedNewWallpaper,
                            onWallpaperClick = { activeSheet = ActiveSheet.WallpaperStudio },
                            onAlertsClick = { activeSheet = ActiveSheet.Alerts },
                            onSearchClick = { activeSheet = ActiveSheet.Search },
                            onSettingsClick = { activeSheet = ActiveSheet.Settings }
                        )
                    },
                    bottomBar = {
                        if (!useRail) {
                            StrideBottomBar(
                                currentTab = currentTab,
                                onSelectTab = { currentTabName = it.name }
                            )
                        }
                    },
                    floatingActionButton = {
                        if (currentTab != StrideTab.AI) {
                            ExtendedFloatingActionButton(
                                onClick = { activeSheet = ActiveSheet.QuickAddMenu },
                                modifier = Modifier.testTag("fab_quick_add"),
                                shape = RoundedCornerShape(24.dp),
                                containerColor = StrideColors.StrideFabGreen,
                                contentColor = StrideColors.AmoledBlack,
                                elevation = FloatingActionButtonDefaults.elevation(defaultElevation = 10.dp),
                                icon = { Icon(Icons.Rounded.Add, contentDescription = null) },
                                text = { Text("Add", fontWeight = FontWeight.ExtraBold) }
                            )
                        }
                    }
                ) { innerPadding ->
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                    ) {
                        when (currentTab) {
                            StrideTab.HOME -> HomeScreen(
                                data = data,
                                onToggleHideBalances = { mainViewModel.toggleHideBalances(data.profile?.hideBalances ?: false) },
                                onQuickAction = openQuickAction,
                                onOpenGraphSelector = { activeSheet = ActiveSheet.GraphSelector },
                                onSelectTimeframe = { mainViewModel.setTimeframe(it) },
                                onPillarClick = { activeSheet = ActiveSheet.PillarDiagnostic(it) },
                                onToggleHabitToday = { mainViewModel.toggleHabitToday(it, data.todayIso) },
                                onDepositToGoal = { activeSheet = ActiveSheet.LogGoalProgress(it) },
                                onUpdateSavingsRules = { enabled, pct, strat, targetId ->
                                    mainViewModel.updateSavingsAutomationRules(enabled, pct, strat, targetId)
                                },
                                onAllocateSurplusNow = { mainViewModel.allocateBudgetSurplusToSavings(data, isAutomatic = false) },
                                onNavigateToBudgets = { activeSheet = ActiveSheet.UpsertBudget(null) },
                                onNavigateToGoals = { currentTabName = StrideTab.GOALS.name },
                                onNavigateToAi = { currentTabName = StrideTab.AI.name }
                            )

                            StrideTab.GOALS -> GoalsScreen(
                                data = data,
                                onNewGoal = { activeSheet = ActiveSheet.CreateGoal },
                                onLogProgress = { activeSheet = ActiveSheet.LogGoalProgress(it) },
                                onAddPlan = { activeSheet = ActiveSheet.AddPlanToGoal(it) },
                                onToggleTask = { goal, pId, spId, tId -> mainViewModel.toggleGoalTask(goal, pId, spId, tId) },
                                onDeleteGoal = { mainViewModel.deleteGoal(it.id) },
                                onCreateBudget = { activeSheet = ActiveSheet.UpsertBudget(null) },
                                onUpdateSavingsRules = { enabled, pct, strat, targetId ->
                                    mainViewModel.updateSavingsAutomationRules(enabled, pct, strat, targetId)
                                },
                                onAllocateSurplusNow = { mainViewModel.allocateBudgetSurplusToSavings(data, isAutomatic = false) }
                            )

                            StrideTab.MONEY -> MoneyScreen(
                                data = data,
                                onManageAccountsInSettings = { activeSheet = ActiveSheet.Settings },
                                onAddTransaction = { type -> activeSheet = ActiveSheet.AddTransaction(type) },
                                onScanReceipt = { activeSheet = ActiveSheet.AddTransaction("expense") },
                                onOpenSmsParser = { activeSheet = ActiveSheet.SmsParser },
                                onAddOrEditBudget = { activeSheet = ActiveSheet.UpsertBudget(it) },
                                onAddAsset = { activeSheet = ActiveSheet.AddAsset },
                                onDeleteAsset = { mainViewModel.deleteAsset(it.id) },
                                onAddLiability = { activeSheet = ActiveSheet.AddLiability },
                                onDeleteLiability = { mainViewModel.deleteLiability(it.id) },
                                onDepositToGoal = { activeSheet = ActiveSheet.LogGoalProgress(it) },
                                onCreateSavingsGoal = { activeSheet = ActiveSheet.CreateGoal },
                                onUpdateSavingsRules = { enabled, pct, strat, targetId ->
                                    mainViewModel.updateSavingsAutomationRules(enabled, pct, strat, targetId)
                                },
                                onAllocateSurplusNow = { mainViewModel.allocateBudgetSurplusToSavings(data, isAutomatic = false) }
                            )

                            StrideTab.HABITS -> HabitsScreen(
                                data = data,
                                coachingState = habitCoachingState,
                                onAddHabit = { activeSheet = ActiveSheet.AddHabit },
                                onToggleHabitToday = { mainViewModel.toggleHabitToday(it, data.todayIso) },
                                onToggleHabitForDate = { habit, dateIso -> mainViewModel.toggleHabitToday(habit, dateIso) },
                                onDeleteHabit = { mainViewModel.deleteHabit(it.id) },
                                onRequestAiCoaching = { analytics ->
                                    aiViewModel.generateHabitCoaching(data, analytics)
                                },
                                onOpenStrideAiChat = { currentTabName = StrideTab.AI.name }
                            )

                            StrideTab.AI -> AiScreen(
                                data = data,
                                aiViewModel = aiViewModel,
                                onOpenWeeklyReport = { activeSheet = ActiveSheet.WeeklyReport },
                                onNavigateToTab = { idx ->
                                    currentTabName = StrideTab.entries.getOrElse(idx) { StrideTab.HOME }.name
                                },
                                onApplyParsedReceipt = { merchant, amount, category, txType ->
                                    activeSheet = ActiveSheet.AddTransaction(
                                        initialType = txType,
                                        prefillMerchant = merchant,
                                        prefillAmount = if (amount > 0.0) amount.toString() else "",
                                        prefillCategory = category
                                    )
                                }
                            )
                        }
                    }
                }
            }
        }

        activeSheet?.let { sheet ->
            val modalState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
            ModalBottomSheet(
                onDismissRequest = { activeSheet = null },
                sheetState = modalState,
                containerColor = Color(0xEB0B130F),
                contentColor = StrideColors.TextPrimary,
                shape = RoundedCornerShape(topStart = 30.dp, topEnd = 30.dp)
            ) {
                when (sheet) {
                    is ActiveSheet.Alerts -> AlertsSheetContent(
                        data = data,
                        onDismiss = { activeSheet = null }
                    )

                    is ActiveSheet.Search -> SearchStrideSheetContent(
                        data = data,
                        aiViewModel = aiViewModel,
                        onDismiss = { activeSheet = null },
                        onNavigateToTab = { idx ->
                            currentTabName = StrideTab.entries.getOrElse(idx) { StrideTab.HOME }.name
                        }
                    )

                    is ActiveSheet.GraphSelector -> GraphSelectorSheetContent(
                        currentStyle = WealthGraphStyle.fromId(data.profile?.graphStyle),
                        onSelectStyle = { mainViewModel.setGraphStyle(it) },
                        onDismiss = { activeSheet = null }
                    )

                    is ActiveSheet.Settings -> SettingsSheetContent(
                        data = data,
                        isLocalVaultMode = isLocalVaultMode,
                        isRefreshingFx = isRefreshingFx,
                        onRefreshFx = { mainViewModel.refreshExchangeRates() },
                        onSaveSettings = { name, cur, style -> mainViewModel.updateSettings(name, cur, style) },
                        onAddAccount = { name, type, bal -> mainViewModel.addAccount(name, type, bal, data) },
                        onDeleteAccount = { mainViewModel.deleteAccount(it) },
                        onSignOut = {
                            activeSheet = null
                            onSignOutOrLock()
                        },
                        onDismiss = { activeSheet = null }
                    )

                    is ActiveSheet.QuickAddMenu -> QuickAddMenuSheetContent(
                        onDismiss = { activeSheet = null },
                        onAction = openQuickAction
                    )

                    is ActiveSheet.CreateGoal -> CreateGoalWizardSheetContent(
                        data = data,
                        onDismiss = { activeSheet = null },
                        onCreate = { title, desc, cat, prio, deadline, target, isPct, planTitle, contrib, subTitle, taskTitle ->
                            mainViewModel.createGoal(
                                title, desc, cat, prio, deadline, target, isPct,
                                planTitle, contrib, subTitle, taskTitle, data
                            )
                        }
                    )

                    is ActiveSheet.LogGoalProgress -> LogGoalProgressSheetContent(
                        data = data,
                        goal = sheet.goal,
                        onDismiss = { activeSheet = null },
                        onSubmit = { delta -> mainViewModel.logGoalProgress(sheet.goal, delta, data) }
                    )

                    is ActiveSheet.AddPlanToGoal -> AddPlanToGoalSheetContent(
                        goal = sheet.goal,
                        onDismiss = { activeSheet = null },
                        onSubmit = { pTitle, spTitle, tTitle ->
                            mainViewModel.addPlanToGoal(sheet.goal, pTitle, spTitle, tTitle)
                        }
                    )

                    is ActiveSheet.AddTransaction -> AddTransactionSheetContent(
                        data = data,
                        initialType = sheet.initialType,
                        prefillMerchant = sheet.prefillMerchant,
                        prefillAmount = sheet.prefillAmount,
                        prefillCategory = sheet.prefillCategory,
                        aiViewModel = aiViewModel,
                        onDismiss = { activeSheet = null },
                        onSubmit = { title, amt, type, cat, acc, dest ->
                            mainViewModel.recordTransaction(title, amt, type, cat, acc, dest, data)
                        }
                    )

                    is ActiveSheet.AddAsset -> AddAssetOrDebtSheetContent(
                        data = data,
                        isAsset = true,
                        onDismiss = { activeSheet = null },
                        onSubmit = { name, cat, amt -> mainViewModel.addAsset(name, cat, amt, data) }
                    )

                    is ActiveSheet.AddLiability -> AddAssetOrDebtSheetContent(
                        data = data,
                        isAsset = false,
                        onDismiss = { activeSheet = null },
                        onSubmit = { name, cat, amt -> mainViewModel.addLiability(name, cat, amt, data) }
                    )

                    is ActiveSheet.UpsertBudget -> UpsertBudgetSheetContent(
                        data = data,
                        existing = sheet.existing,
                        onDismiss = { activeSheet = null },
                        onSubmit = { id, cat, limit -> mainViewModel.upsertBudget(id, cat, limit, data) }
                    )

                    is ActiveSheet.AddHabit -> AddHabitSheetContent(
                        onDismiss = { activeSheet = null },
                        onSubmit = { title, routine -> mainViewModel.addHabit(title, routine) }
                    )

                    is ActiveSheet.PillarDiagnostic -> PillarDiagnosticSheetContent(
                        pillar = sheet.pillar,
                        onDismiss = { activeSheet = null },
                        onBoostAction = {
                            when (sheet.pillar.id) {
                                "financial" -> currentTabName = StrideTab.MONEY.name
                                "habits" -> currentTabName = StrideTab.HABITS.name
                                else -> currentTabName = StrideTab.GOALS.name
                            }
                        }
                    )

                    is ActiveSheet.WeeklyReport -> WeeklyReportSheetContent(
                        data = data,
                        onDismiss = { activeSheet = null },
                        onSpeakBriefing = {
                            val briefing = "Your Net Worth is ${data.formatMoney(data.netWorthCents)}. " +
                                "Monthly saved is ${data.formatMoney(data.monthlySavingsCents)}. " +
                                "Overall Life Score is ${data.overallLifeScore} percent."
                            aiViewModel.speakBriefing(briefing)
                        }
                    )

                    is ActiveSheet.SmsParser -> SmsParserSheetContent(
                        data = data,
                        aiViewModel = aiViewModel,
                        onDismiss = { activeSheet = null },
                        onAutoLogBatch = { items, acc ->
                            mainViewModel.recordParsedSmsTransactions(items, acc, data)
                        }
                    )

                    is ActiveSheet.WallpaperStudio -> WallpaperStudioSheetContent(
                        onDismiss = { activeSheet = null }
                    )
                }
            }
        }

        milestoneCelebration?.let { celebrationEvent ->
            MilestoneCelebrationOverlay(
                event = celebrationEvent,
                data = data,
                onDismiss = { mainViewModel.dismissMilestoneCelebration() }
            )
        }
    }
}

@Composable
private fun StrideTopHeader(
    displayName: String,
    alertCount: Int,
    showWallpaperNewBadge: Boolean,
    onWallpaperClick: () -> Unit,
    onAlertsClick: () -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit
) {
    val pulseTransition = rememberInfiniteTransition(label = "live_dot")
    val dotAlpha by pulseTransition.animateFloat(
        initialValue = 1f,
        targetValue = 0.45f,
        animationSpec = infiniteRepeatable(tween(1100), RepeatMode.Reverse),
        label = "dot_alpha"
    )

    val initial = displayName.trim().firstOrNull()?.uppercase() ?: "A"
    val greeting = remember(displayName) {
        val hr = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val period = when {
            hr < 12 -> "Good morning"
            hr < 18 -> "Good afternoon"
            else -> "Good evening"
        }
        "$period, ${displayName.trim().ifBlank { "Alan" }}"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .background(
                Brush.verticalGradient(
                    listOf(
                        Color(0x99050907),
                        Color(0x4D050907),
                        Color.Transparent
                    )
                )
            )
            .statusBarsPadding()
            .padding(horizontal = 16.dp, vertical = 10.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            modifier = Modifier.weight(1f)
        ) {
            Box(modifier = Modifier.size(40.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .clip(CircleShape)
                        .background(StrideColors.StrideDim)
                        .border(1.5.dp, StrideColors.StrideEmerald.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = initial,
                        style = MaterialTheme.typography.titleMedium,
                        color = StrideColors.StrideEmerald
                    )
                }
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(11.dp)
                        .alpha(dotAlpha)
                        .clip(CircleShape)
                        .background(StrideColors.StrideEmerald)
                        .border(2.dp, StrideColors.AmoledBlack, CircleShape)
                )
            }

            Column {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "STRIDE · 2027",
                        style = MaterialTheme.typography.labelLarge,
                        color = StrideColors.TextPrimary
                    )
                    Row(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(StrideColors.StrideDim)
                            .border(1.dp, StrideColors.StrideEmerald.copy(alpha = 0.3f), CircleShape)
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(6.dp)
                                .alpha(dotAlpha)
                                .clip(CircleShape)
                                .background(StrideColors.StrideEmerald)
                        )
                        Text(
                            text = "LIVE",
                            style = MaterialTheme.typography.labelSmall,
                            color = StrideColors.StrideEmerald
                        )
                    }
                }
                Text(
                    text = greeting,
                    style = MaterialTheme.typography.bodySmall,
                    color = StrideColors.TextSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }

        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Box {
                LiquidSubCard(
                    modifier = Modifier.size(38.dp).testTag("header_wallpaper_button"),
                    cornerRadius = 13.dp,
                    borderColor = if (showWallpaperNewBadge) StrideColors.StrideEmerald.copy(alpha = 0.55f) else StrideColors.GlassBorderSubtle,
                    onClick = onWallpaperClick
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Wallpaper,
                            contentDescription = "Try New Live Wallpaper",
                            tint = if (showWallpaperNewBadge) StrideColors.StrideMint else StrideColors.TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (showWallpaperNewBadge) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 2.dp, y = (-2).dp)
                            .size(9.dp)
                            .alpha(dotAlpha)
                            .clip(CircleShape)
                            .background(StrideColors.StrideEmerald)
                    )
                }
            }

            Box {
                LiquidSubCard(
                    modifier = Modifier.size(38.dp).testTag("header_alerts_button"),
                    cornerRadius = 13.dp,
                    onClick = onAlertsClick
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.Rounded.Notifications,
                            contentDescription = "Alerts",
                            tint = StrideColors.TextPrimary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
                if (alertCount > 0) {
                    Box(
                        modifier = Modifier
                            .align(Alignment.TopEnd)
                            .offset(x = 2.dp, y = (-2).dp)
                            .size(10.dp)
                            .clip(CircleShape)
                            .background(StrideColors.WarningAmber)
                    )
                }
            }

            LiquidSubCard(
                modifier = Modifier.size(38.dp).testTag("header_search_button"),
                cornerRadius = 13.dp,
                onClick = onSearchClick
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search Stride",
                        tint = StrideColors.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            LiquidSubCard(
                modifier = Modifier.size(38.dp).testTag("header_settings_button"),
                cornerRadius = 13.dp,
                onClick = onSettingsClick
            ) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Settings,
                        contentDescription = "Settings",
                        tint = StrideColors.TextPrimary,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun StrideBottomBar(
    currentTab: StrideTab,
    onSelectTab: (StrideTab) -> Unit
) {
    val dockShape = RoundedCornerShape(32.dp)
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 14.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .shadow(
                    elevation = 18.dp,
                    shape = dockShape,
                    ambientColor = StrideColors.StrideEmerald.copy(alpha = 0.4f),
                    spotColor = StrideColors.StrideEmerald.copy(alpha = 0.35f)
                )
                .clip(dockShape)
                .background(
                    brush = Brush.verticalGradient(
                        colors = listOf(
                            Color(0xB8192A21),
                            Color(0x9C08100C)
                        )
                    )
                )
                .drawWithContent {
                    drawContent()
                    val rPx = 32.dp.toPx()
                    drawRoundRect(
                        brush = Brush.verticalGradient(
                            colors = listOf(
                                Color(0x28FFFFFF),
                                Color.Transparent
                            ),
                            startY = 0f,
                            endY = size.height * 0.45f
                        ),
                        topLeft = Offset(1.dp.toPx(), 1.dp.toPx()),
                        size = Size(
                            width = (size.width - 2.dp.toPx()).coerceAtLeast(0f),
                            height = (size.height * 0.46f).coerceAtLeast(0f)
                        ),
                        cornerRadius = CornerRadius(rPx, rPx)
                    )
                }
                .border(
                    width = 1.2.dp,
                    brush = Brush.linearGradient(
                        colors = listOf(
                            Color(0x66FFFFFF),
                            Color(0x4520E66B),
                            Color(0x24FFFFFF)
                        )
                    ),
                    shape = dockShape
                )
                .padding(horizontal = 6.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.SpaceEvenly,
            verticalAlignment = Alignment.CenterVertically
        ) {
            StrideTab.entries.forEach { tab ->
                val selected = currentTab == tab
                val pillBg by animateColorAsState(
                    targetValue = if (selected) StrideColors.StrideEmerald.copy(alpha = 0.20f) else Color.Transparent,
                    animationSpec = tween(200),
                    label = "dock_pill_bg"
                )
                val pillBorder by animateColorAsState(
                    targetValue = if (selected) StrideColors.StrideEmerald.copy(alpha = 0.48f) else Color.Transparent,
                    animationSpec = tween(200),
                    label = "dock_pill_border"
                )
                val contentTint by animateColorAsState(
                    targetValue = if (selected) StrideColors.StrideMint else StrideColors.TextSecondary,
                    animationSpec = tween(200),
                    label = "dock_tint"
                )

                Column(
                    modifier = Modifier
                        .weight(1f)
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(26.dp))
                        .background(pillBg)
                        .border(1.dp, pillBorder, RoundedCornerShape(26.dp))
                        .clickable { onSelectTab(tab) }
                        .testTag("nav_tab_${tab.name.lowercase()}")
                        .padding(vertical = 8.dp, horizontal = 4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = tab.icon,
                        contentDescription = tab.label,
                        tint = if (selected) StrideColors.StrideEmerald else contentTint,
                        modifier = Modifier.size(21.dp)
                    )
                    Text(
                        text = tab.label,
                        fontSize = 11.sp,
                        lineHeight = 13.sp,
                        maxLines = 1,
                        softWrap = false,
                        overflow = TextOverflow.Ellipsis,
                        color = contentTint,
                        fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium
                    )
                }
            }
        }
    }
}
