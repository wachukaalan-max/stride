package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.CurrencyFormatter
import com.example.data.FxRateRepository
import com.example.data.FxRatesSnapshot
import com.example.data.SavingsAutomationStore
import com.example.data.StrideDataRepository
import com.example.model.AiMessageRecord
import com.example.model.AlertSeverity
import com.example.model.AssetItem
import com.example.model.BudgetCategory
import com.example.model.FinancialAccount
import com.example.model.GoalPlan
import com.example.model.GoalSubplan
import com.example.model.GoalTask
import com.example.model.HabitItem
import com.example.model.LiabilityItem
import com.example.model.LivingGoal
import com.example.model.MilestoneCelebrationEvent
import com.example.model.MomentumPillar
import com.example.model.MoneyTransaction
import com.example.model.NetWorthPoint
import com.example.model.SavingsGoalTrackerSummary
import com.example.model.SavingsSurplusAllocator
import com.example.model.StrideAlert
import com.example.model.StrideCurrency
import com.example.model.SurplusAllocationStrategy
import com.example.model.TimeframeOption
import com.example.model.UiState
import com.example.model.UserProfile
import com.example.model.WealthGraphStyle
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

data class StrideDashboardData(
    val profile: UserProfile?,
    val displayCurrency: StrideCurrency,
    val fxRates: FxRatesSnapshot,
    val accounts: List<FinancialAccount>,
    val assets: List<AssetItem>,
    val liabilities: List<LiabilityItem>,
    val budgets: List<BudgetCategory>,
    val transactions: List<MoneyTransaction>,
    val goals: List<LivingGoal>,
    val habits: List<HabitItem>,
    val netWorthHistory: List<NetWorthPoint>,
    val aiMessages: List<AiMessageRecord>,
    val todayIso: String,
    val totalLiquidCashCents: Long,
    val totalAssetsCents: Long,
    val totalLiabilitiesCents: Long,
    val netWorthCents: Long,
    val netWorthDeltaPercent: Double,
    val monthlyIncomeCents: Long,
    val monthlyExpenseCents: Long,
    val monthlySavingsCents: Long,
    val savingsRatePercent: Double,
    val budgetSpendByCategory: Map<String, Long>,
    val habitsDoneToday: Int,
    val bestStreak: Int,
    val activeGoalsAvgPercent: Int,
    val momentumPillars: List<MomentumPillar>,
    val overallLifeScore: Int,
    val alerts: List<StrideAlert>,
    val savingsTracker: SavingsGoalTrackerSummary
) {
    fun formatMoney(kesCents: Long, compact: Boolean = false): String =
        CurrencyFormatter.format(
            kesCents = kesCents,
            currency = displayCurrency,
            ratesFromKes = fxRates.ratesFromKes,
            hidden = profile?.hideBalances ?: false,
            compact = compact
        )

    fun toMajorValue(kesCents: Long): Float =
        CurrencyFormatter.convertFromKesCents(kesCents, displayCurrency, fxRates.ratesFromKes).toFloat()

    fun parseDisplayInputToKesCents(majorInput: Double): Long =
        CurrencyFormatter.convertMajorToKesCents(majorInput, displayCurrency, fxRates.ratesFromKes)

    fun buildLiveAiContext(): String {
        val sb = StringBuilder()
        sb.appendLine("User: ${profile?.displayName ?: "User"} | Currency: ${displayCurrency.code} (${fxRates.sourceLabel})")
        sb.appendLine("Net Worth: ${formatMoney(netWorthCents)} (Assets: ${formatMoney(totalAssetsCents)}, Liabilities: ${formatMoney(totalLiabilitiesCents)})")
        sb.appendLine("Liquid Cash: ${formatMoney(totalLiquidCashCents)} across ${accounts.size} accounts")
        sb.appendLine("Monthly Cashflow: Income ${formatMoney(monthlyIncomeCents)}, Expenses ${formatMoney(monthlyExpenseCents)}, Saved ${formatMoney(monthlySavingsCents)} (${String.format(Locale.US, "%.1f", savingsRatePercent)}% rate)")
        if (budgets.isNotEmpty()) {
            sb.appendLine("Budgets:")
            budgets.forEach { b ->
                val spent = budgetSpendByCategory[b.category] ?: 0L
                val pct = if (b.limitCents > 0L) ((spent * 100L) / b.limitCents).toInt() else 0
                sb.appendLine("  - ${b.category}: ${formatMoney(spent)} / ${formatMoney(b.limitCents)} ($pct%)")
            }
        }
        if (goals.isNotEmpty()) {
            sb.appendLine("2027 Goals:")
            goals.forEach { g ->
                val progText = if (g.numericUnit) "${g.currentValue}${g.unitLabel} / ${g.targetValue}${g.unitLabel}" else "${formatMoney(g.currentValue)} / ${formatMoney(g.targetValue)}"
                sb.appendLine("  - ${g.title} [${g.category}, ${g.priority}]: ${g.progressPercent}% ($progText, due ${g.deadlineIso})")
            }
        }
        sb.appendLine("Habits: $habitsDoneToday of ${habits.size} done today, best streak ${bestStreak}d. Life Score: $overallLifeScore%.")
        return sb.toString()
    }
}

class StrideMainViewModel(
    private val repo: StrideDataRepository,
    private val fxRepo: FxRateRepository,
    private val savingsAutomationStore: SavingsAutomationStore,
    private val currentUserId: String
) : ViewModel() {

    private val _toastMessage = MutableStateFlow<String?>(null)
    val toastMessage: StateFlow<String?> = _toastMessage.asStateFlow()

    private val _isRefreshingFx = MutableStateFlow(false)
    val isRefreshingFx: StateFlow<Boolean> = _isRefreshingFx.asStateFlow()

    private val _milestoneCelebration = MutableStateFlow<MilestoneCelebrationEvent?>(null)
    val milestoneCelebration: StateFlow<MilestoneCelebrationEvent?> = _milestoneCelebration.asStateFlow()

    private var isAllocatingSurplus = false

    init {
        viewModelScope.launch {
            fxRepo.refreshRatesIfStale(force = false)
        }
    }

    fun dismissMilestoneCelebration() {
        _milestoneCelebration.value = null
    }

    fun clearToast() {
        _toastMessage.value = null
    }

    private fun showToast(message: String) {
        _toastMessage.value = message
    }

    private fun todayIso(): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date())

    private fun currentMonthLabel(): String =
        SimpleDateFormat("MMM", Locale.US).format(Date())

    private val baseDataFlow = combine(
        repo.observeProfile(currentUserId),
        fxRepo.ratesFlow,
        repo.observeAccounts(currentUserId),
        repo.observeAssets(currentUserId),
        repo.observeLiabilities(currentUserId)
    ) { profile, fxRates, accounts, assets, liabilities ->
        BaseSlice(profile, fxRates, accounts, assets, liabilities)
    }

    private val trackingDataFlow = combine(
        repo.observeBudgets(currentUserId),
        repo.observeTransactions(currentUserId),
        repo.observeGoals(currentUserId),
        repo.observeHabits(currentUserId),
        repo.observeNetWorthHistory(currentUserId)
    ) { budgets, transactions, goals, habits, nwHistory ->
        TrackingSlice(budgets, transactions, goals, habits, nwHistory)
    }

    val dashboardState: StateFlow<UiState<StrideDashboardData>> = combine(
        baseDataFlow,
        trackingDataFlow,
        repo.observeAiMessages(currentUserId),
        savingsAutomationStore.configFlow
    ) { base, tracking, aiMessages, savingsConfig ->
        val today = todayIso()
        val displayCurrency = StrideCurrency.fromCode(base.profile?.displayCurrency)
        val totalLiquid = base.accounts.sumOf { it.balanceCents }
        val nonLiquidAssets = base.assets.sumOf { it.valueCents }
        val totalAssets = totalLiquid + nonLiquidAssets
        val totalLiabilities = base.liabilities.sumOf { it.balanceCents }
        val netWorth = totalAssets - totalLiabilities

        val sortedHistory = tracking.nwHistory.sortedBy { it.orderIndex }
        val deltaPct = if (sortedHistory.isNotEmpty() && sortedHistory.first().netWorthCents != 0L) {
            val firstNw = sortedHistory.first().netWorthCents.toDouble()
            ((netWorth - firstNw) / kotlin.math.abs(firstNw)) * 100.0
        } else 0.0

        val currentMonthPrefix = today.take(7)
        val monthTxs = tracking.transactions.filter { it.dateIso.startsWith(currentMonthPrefix) || it.dateIso.isBlank() }
        val incomeCents = monthTxs.filter { it.txType == "income" }.sumOf { it.amountCents }
        val expenseCents = monthTxs.filter { it.txType == "expense" }.sumOf { it.amountCents }
        val savingsCents = monthTxs.filter { it.txType == "savings" }.sumOf { it.amountCents }
        val savingsRate = if (incomeCents > 0L) ((savingsCents.toDouble() / incomeCents.toDouble()) * 100.0) else 0.0

        val spendMap = monthTxs
            .filter { it.txType == "expense" }
            .groupBy { it.category }
            .mapValues { (_, list) -> list.sumOf { it.amountCents } }

        val habitsDoneToday = tracking.habits.count { today in it.completedDates }
        val bestStreak = tracking.habits.maxOfOrNull { it.streak.toInt() } ?: 0
        val activeGoals = tracking.goals.filter { it.status == "Active" }
        val goalsAvg = if (activeGoals.isNotEmpty()) {
            activeGoals.map { it.progressPercent }.average().roundToInt()
        } else 0
        val expectedGoalsAvg = if (activeGoals.isNotEmpty()) {
            activeGoals.map { it.expectedPercent }.average().roundToInt()
        } else 50

        val financialActual = if (incomeCents > 0L) {
            ((savingsRate / 25.0) * 100.0).roundToInt().coerceIn(0, 100)
        } else if (netWorth > 0L) 60 else 0
        val habitActual = if (tracking.habits.isNotEmpty()) {
            ((habitsDoneToday * 100f) / tracking.habits.size).roundToInt()
        } else 0
        val skillGoals = tracking.goals.filter {
            it.category.contains("Education", ignoreCase = true) ||
                it.category.contains("Skill", ignoreCase = true) ||
                it.category.contains("Career", ignoreCase = true)
        }
        val skillActual = if (skillGoals.isNotEmpty()) {
            skillGoals.map { it.progressPercent }.average().roundToInt()
        } else goalsAvg

        val pillars = listOf(
            buildPillar(
                id = "financial",
                title = "Financial Growth",
                actual = financialActual,
                expected = 70,
                issueIfBehind = "Monthly savings rate is ${String.format(Locale.US, "%.1f", savingsRate)}% against a 25% growth benchmark.",
                remedy = "Automate a weekly transfer into your savings or investment account right after income arrives."
            ),
            buildPillar(
                id = "habits",
                title = "Daily Habits",
                actual = habitActual,
                expected = 75,
                issueIfBehind = "$habitsDoneToday of ${tracking.habits.size} daily habits checked off today.",
                remedy = "Knock out one quick Morning or Anytime habit now to protect your ${bestStreak}d streak."
            ),
            buildPillar(
                id = "goals",
                title = "Personal Goals",
                actual = goalsAvg,
                expected = expectedGoalsAvg.coerceAtLeast(50),
                issueIfBehind = "Active 2027 goals average $goalsAvg% vs ${expectedGoalsAvg.coerceAtLeast(50)}% expected pace.",
                remedy = "Open your priority Living Goal and check off the next actionable subplan task."
            ),
            buildPillar(
                id = "learning",
                title = "Learning & Skills",
                actual = skillActual,
                expected = 55,
                issueIfBehind = "Skill-track milestones are currently at $skillActual% completion.",
                remedy = "Schedule a 45-minute focused study block and log progress on your education goal."
            )
        )
        val lifeScore = pillars.map { it.actualPercent }.average().roundToInt()

        val alerts = buildList {
            tracking.budgets.forEach { b ->
                val spent = spendMap[b.category] ?: 0L
                val pct = if (b.limitCents > 0L) ((spent * 100L) / b.limitCents).toInt() else 0
                if (pct >= 80) {
                    add(
                        StrideAlert(
                            id = "alert_budget_${b.id}",
                            title = "${b.category} Budget Alert",
                            message = "${b.category} budget is at $pct% (${CurrencyFormatter.format(spent, displayCurrency, base.fxRates.ratesFromKes)} / ${CurrencyFormatter.format(b.limitCents, displayCurrency, base.fxRates.ratesFromKes)}).",
                            severity = if (pct >= 100) AlertSeverity.WARNING else AlertSeverity.WARNING
                        )
                    )
                }
            }
            activeGoals.filter { it.paceDeltaPercent < -10 }.forEach { g ->
                add(
                    StrideAlert(
                        id = "alert_goal_${g.id}",
                        title = "Goal Pace Behind",
                        message = "${g.title} is ${-g.paceDeltaPercent}% behind expected pace (${g.progressPercent}% vs ${g.expectedPercent}%).",
                        severity = AlertSeverity.INFO
                    )
                )
            }
            if (tracking.habits.isNotEmpty() && habitsDoneToday < tracking.habits.size) {
                add(
                    StrideAlert(
                        id = "alert_habits",
                        title = "Daily Execution Pending",
                        message = "${tracking.habits.size - habitsDoneToday} habit(s) remaining today to keep your momentum strong.",
                        severity = AlertSeverity.INFO
                    )
                )
            }
        }

        val sortedTransactions = tracking.transactions.sortedByDescending { it.dateIso }
        val sortedAi = aiMessages.sortedBy { it.createdAt?.toDate()?.time ?: Long.MAX_VALUE }
        val savingsTracker = SavingsSurplusAllocator.buildSummary(
            goals = tracking.goals,
            budgets = tracking.budgets,
            spendByCategory = spendMap,
            monthTransactions = monthTxs,
            config = savingsConfig
        )

        UiState.Success(
            StrideDashboardData(
                profile = base.profile,
                displayCurrency = displayCurrency,
                fxRates = base.fxRates,
                accounts = base.accounts,
                assets = base.assets,
                liabilities = base.liabilities,
                budgets = tracking.budgets,
                transactions = sortedTransactions,
                goals = tracking.goals,
                habits = tracking.habits,
                netWorthHistory = sortedHistory,
                aiMessages = sortedAi,
                todayIso = today,
                totalLiquidCashCents = totalLiquid,
                totalAssetsCents = totalAssets,
                totalLiabilitiesCents = totalLiabilities,
                netWorthCents = netWorth,
                netWorthDeltaPercent = deltaPct,
                monthlyIncomeCents = incomeCents,
                monthlyExpenseCents = expenseCents,
                monthlySavingsCents = savingsCents,
                savingsRatePercent = savingsRate,
                budgetSpendByCategory = spendMap,
                habitsDoneToday = habitsDoneToday,
                bestStreak = bestStreak,
                activeGoalsAvgPercent = goalsAvg,
                momentumPillars = pillars,
                overallLifeScore = lifeScore,
                alerts = alerts,
                savingsTracker = savingsTracker
            )
        ) as UiState<StrideDashboardData>
    }.catch { error ->
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val rootError = firestoreError ?: error
        Log.e("StrideMainVM", "Error observing dashboard", rootError)
        emit(UiState.Error(rootError.localizedMessage ?: "Failed to sync Stride data"))
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000L),
        initialValue = UiState.Loading
    )

    init {
        viewModelScope.launch {
            dashboardState.collect { state ->
                val data = (state as? UiState.Success)?.data ?: return@collect
                val summary = data.savingsTracker
                val monthKey = data.todayIso.take(7)
                if (
                    summary.config.autoAllocateEnabled &&
                    summary.config.lastAutoAllocatedMonth != monthKey &&
                    summary.plannedAllocations.isNotEmpty() &&
                    summary.plannedSweepTotalCents > 0L &&
                    !isAllocatingSurplus
                ) {
                    allocateBudgetSurplusToSavings(data = data, isAutomatic = true)
                }
            }
        }
    }

    private fun buildPillar(
        id: String,
        title: String,
        actual: Int,
        expected: Int,
        issueIfBehind: String,
        remedy: String
    ): MomentumPillar {
        val delta = actual - expected
        val status = when {
            delta >= 0 -> "On track"
            delta >= -18 -> "Needs attention"
            else -> "Off track"
        }
        val issue = if (delta >= 0) {
            "Performing ahead of pace (+$delta%). Keep consistency steady."
        } else issueIfBehind
        return MomentumPillar(
            id = id,
            title = title,
            actualPercent = actual.coerceIn(0, 100),
            expectedPercent = expected.coerceIn(1, 100),
            statusLabel = status,
            issueSummary = issue,
            remedyAction = remedy
        )
    }

    fun refreshExchangeRates() {
        viewModelScope.launch {
            _isRefreshingFx.value = true
            val res = fxRepo.refreshRatesIfStale(force = true)
            _isRefreshingFx.value = false
            res.onSuccess { snap ->
                showToast("FX updated (${snap.sourceLabel})")
            }.onFailure {
                showToast("Using cached FX rates (offline)")
            }
        }
    }

    fun completeOnboarding(
        displayName: String,
        currency: StrideCurrency,
        accountName: String?,
        accountType: String,
        accountBalanceMajor: Double,
        goalTitle: String?,
        goalTargetMajor: Double,
        habitTitle: String?,
        habitRoutine: String,
        fxRates: FxRatesSnapshot
    ) {
        viewModelScope.launch {
            val balCents = CurrencyFormatter.convertMajorToKesCents(accountBalanceMajor, currency, fxRates.ratesFromKes)
            val goalCents = CurrencyFormatter.convertMajorToKesCents(goalTargetMajor, currency, fxRates.ratesFromKes)
            val result = repo.completeOnboarding(
                displayName = displayName,
                currencyCode = currency.code,
                firstAccountName = accountName,
                firstAccountType = accountType,
                firstAccountBalanceCents = balCents,
                firstGoalTitle = goalTitle,
                firstGoalTargetValue = goalCents,
                firstHabitTitle = habitTitle,
                firstHabitRoutine = habitRoutine,
                todayMonthLabel = currentMonthLabel()
            )
            result.onSuccess {
                showToast("Welcome to STRIDE 2027")
            }.onFailure { err ->
                showToast(err.localizedMessage ?: "Failed to save onboarding")
            }
        }
    }

    fun toggleHideBalances(current: Boolean) {
        viewModelScope.launch {
            repo.updateProfilePreferences(hideBalances = !current)
        }
    }

    fun updateSettings(
        displayName: String,
        currency: StrideCurrency,
        graphStyle: WealthGraphStyle
    ) {
        viewModelScope.launch {
            val res = repo.updateProfilePreferences(
                displayName = displayName,
                displayCurrency = currency.code,
                graphStyle = graphStyle.id
            )
            res.onSuccess {
                showToast("Settings saved (${currency.code})")
            }.onFailure {
                showToast(it.localizedMessage ?: "Failed to update settings")
            }
        }
    }

    fun setGraphStyle(style: WealthGraphStyle) {
        viewModelScope.launch {
            repo.updateProfilePreferences(graphStyle = style.id)
        }
    }

    fun setTimeframe(timeframe: TimeframeOption) {
        viewModelScope.launch {
            repo.updateProfilePreferences(timeframe = timeframe.code)
        }
    }

    fun addAccount(name: String, type: String, balanceMajor: Double, data: StrideDashboardData) {
        viewModelScope.launch {
            val cents = data.parseDisplayInputToKesCents(balanceMajor)
            repo.addAccount(name, type, cents).onSuccess {
                showToast("Account added")
                syncNetWorthPoint(data, extraAssetsCents = cents)
            }.onFailure { showToast(it.localizedMessage ?: "Failed to add account") }
        }
    }

    fun deleteAccount(accountId: String) {
        viewModelScope.launch {
            repo.deleteAccount(accountId).onSuccess { showToast("Account removed") }
        }
    }

    fun addAsset(name: String, category: String, valueMajor: Double, data: StrideDashboardData) {
        viewModelScope.launch {
            val cents = data.parseDisplayInputToKesCents(valueMajor)
            repo.addAsset(name, category, cents).onSuccess {
                showToast("Asset added")
                syncNetWorthPoint(data, extraAssetsCents = cents)
            }.onFailure { showToast(it.localizedMessage ?: "Failed to add asset") }
        }
    }

    fun deleteAsset(assetId: String) {
        viewModelScope.launch {
            repo.deleteAsset(assetId).onSuccess { showToast("Asset removed") }
        }
    }

    fun addLiability(name: String, category: String, balanceMajor: Double, data: StrideDashboardData) {
        viewModelScope.launch {
            val cents = data.parseDisplayInputToKesCents(balanceMajor)
            repo.addLiability(name, category, cents).onSuccess {
                showToast("Liability recorded")
                syncNetWorthPoint(data, extraLiabilitiesCents = cents)
            }.onFailure { showToast(it.localizedMessage ?: "Failed to add liability") }
        }
    }

    fun deleteLiability(liabilityId: String) {
        viewModelScope.launch {
            repo.deleteLiability(liabilityId).onSuccess { showToast("Liability removed") }
        }
    }

    fun upsertBudget(existingId: String?, category: String, limitMajor: Double, data: StrideDashboardData) {
        viewModelScope.launch {
            val cents = data.parseDisplayInputToKesCents(limitMajor)
            repo.upsertBudget(existingId, category, cents).onSuccess {
                showToast("Budget saved")
            }.onFailure { showToast(it.localizedMessage ?: "Failed to save budget") }
        }
    }

    fun recordTransaction(
        title: String,
        amountMajor: Double,
        txType: String,
        category: String,
        account: FinancialAccount?,
        destinationAccount: FinancialAccount?,
        data: StrideDashboardData
    ) {
        viewModelScope.launch {
            val cents = data.parseDisplayInputToKesCents(amountMajor)
            repo.recordTransaction(
                title = title,
                amountCents = cents,
                txType = txType,
                category = category,
                account = account,
                destinationAccount = destinationAccount,
                dateIso = data.todayIso
            ).onSuccess {
                showToast(
                    when (txType) {
                        "income" -> "Income logged"
                        "savings" -> "Transfer saved"
                        else -> "Expense logged"
                    }
                )
            }.onFailure {
                showToast(it.localizedMessage ?: "Transaction failed")
            }
        }
    }

    fun recordParsedSmsTransactions(
        items: List<com.example.data.ParsedSmsTransaction>,
        selectedAccountOverride: FinancialAccount?,
        data: StrideDashboardData
    ) {
        if (items.isEmpty()) return
        viewModelScope.launch {
            var successCount = 0
            items.forEach { parsed ->
                val kesCents = CurrencyFormatter.convertMajorToKesCents(
                    amountInDisplayCurrency = parsed.amountMajor,
                    currency = parsed.currency,
                    ratesFromKes = data.fxRates.ratesFromKes
                )
                val targetAccount = selectedAccountOverride ?: run {
                    if (parsed.provider.equals("M-PESA", ignoreCase = true)) {
                        data.accounts.firstOrNull {
                            it.accountType.contains("Mobile", ignoreCase = true) ||
                                it.name.contains("M-PESA", ignoreCase = true) ||
                                it.name.contains("MPESA", ignoreCase = true)
                        }
                    } else {
                        data.accounts.firstOrNull {
                            it.accountType.contains("Bank", ignoreCase = true)
                        }
                    } ?: data.accounts.firstOrNull()
                }

                val res = repo.recordTransaction(
                    title = "${parsed.merchantTitle} (${parsed.provider})",
                    amountCents = kesCents,
                    txType = parsed.txType,
                    category = parsed.category,
                    account = targetAccount,
                    destinationAccount = null,
                    dateIso = data.todayIso
                )
                if (res.isSuccess) successCount++
            }
            if (successCount > 0) {
                showToast("Auto-logged $successCount SMS transaction${if (successCount > 1) "s" else ""}")
            } else {
                showToast("Could not log parsed SMS alert(s)")
            }
        }
    }

    private suspend fun syncNetWorthPoint(
        data: StrideDashboardData,
        extraAssetsCents: Long = 0L,
        extraLiabilitiesCents: Long = 0L
    ) {
        val nextIndex = (data.netWorthHistory.maxOfOrNull { it.orderIndex } ?: -1L) + 1L
        repo.recordNetWorthSnapshot(
            label = currentMonthLabel(),
            assetsCents = data.totalAssetsCents + extraAssetsCents,
            liabilitiesCents = data.totalLiabilitiesCents + extraLiabilitiesCents,
            orderIndex = nextIndex
        )
    }

    fun createGoal(
        title: String,
        description: String,
        category: String,
        priority: String,
        deadlineIso: String,
        targetInput: Double,
        isPercentageUnit: Boolean,
        planTitle: String,
        planContributionInput: Double,
        subplanTitle: String,
        firstTaskTitle: String,
        data: StrideDashboardData
    ) {
        viewModelScope.launch {
            val targetVal = if (isPercentageUnit) {
                targetInput.roundToInt().coerceIn(1, 100000).toLong()
            } else {
                data.parseDisplayInputToKesCents(targetInput)
            }
            val contribVal = if (isPercentageUnit) {
                planContributionInput.roundToInt().coerceAtLeast(0).toLong()
            } else {
                data.parseDisplayInputToKesCents(planContributionInput)
            }
            repo.createGoal(
                title = title,
                description = description,
                category = category,
                priority = priority,
                deadlineIso = deadlineIso,
                targetValue = targetVal,
                numericUnit = isPercentageUnit,
                unitLabel = if (isPercentageUnit) "%" else "",
                planTitle = planTitle,
                planContribution = contribVal,
                subplanTitle = subplanTitle,
                firstTaskTitle = firstTaskTitle
            ).onSuccess {
                showToast("Living Goal created")
            }.onFailure {
                showToast(it.localizedMessage ?: "Failed to create goal")
            }
        }
    }

    fun logGoalProgress(goal: LivingGoal, deltaInput: Double, data: StrideDashboardData) {
        viewModelScope.launch {
            val delta = if (goal.numericUnit) {
                deltaInput.roundToInt().toLong()
            } else {
                data.parseDisplayInputToKesCents(deltaInput)
            }
            val beforePct = goal.progressPercent
            val nextCurrent = (goal.currentValue + delta).coerceAtLeast(0L)
            val nextStatus = if (nextCurrent >= goal.targetValue) "Completed" else "Active"
            val updated = goal.copy(
                currentValue = nextCurrent,
                status = nextStatus,
                history = (goal.history + "Logged progress on ${data.todayIso}").takeLast(50)
            )
            repo.updateGoal(updated).onSuccess {
                showToast("Goal progress updated")
                val afterPct = updated.progressPercent
                val crossed = SavingsSurplusAllocator.highestCrossedMilestone(beforePct, afterPct)
                if (!goal.numericUnit && crossed != null && !savingsAutomationStore.hasCelebrated(goal.id, crossed)) {
                    savingsAutomationStore.recordCelebratedMilestone(goal.id, crossed)
                    _milestoneCelebration.value = MilestoneCelebrationEvent(
                        id = "mile_${goal.id}_$crossed",
                        goalTitle = goal.title,
                        milestonePercent = crossed,
                        currentAmountCents = nextCurrent,
                        targetAmountCents = goal.targetValue,
                        depositAmountCents = delta.coerceAtLeast(0L),
                        sourceLabel = "Direct Goal Deposit"
                    )
                }
            }
        }
    }

    fun updateSavingsAutomationRules(
        enabled: Boolean,
        surplusPercent: Int,
        strategy: SurplusAllocationStrategy,
        targetGoalId: String?
    ) {
        savingsAutomationStore.updateRules(
            autoAllocateEnabled = enabled,
            surplusAllocationPercent = surplusPercent,
            strategy = strategy,
            targetGoalId = targetGoalId
        )
        showToast(
            if (enabled) "Auto-allocation ON ($surplusPercent% surplus)"
            else "Auto-allocation paused"
        )
    }

    fun allocateBudgetSurplusToSavings(
        data: StrideDashboardData,
        isAutomatic: Boolean = false
    ) {
        if (isAllocatingSurplus) return
        val summary = data.savingsTracker
        val allocations = summary.plannedAllocations
        if (allocations.isEmpty() || summary.plannedSweepTotalCents <= 0L) {
            if (!isAutomatic) showToast("No unallocated budget surplus or active savings goals available.")
            return
        }

        isAllocatingSurplus = true
        viewModelScope.launch {
            try {
                val monthKey = data.todayIso.take(7)
                if (isAutomatic) {
                    savingsAutomationStore.markAutoAllocatedMonth(monthKey)
                }

                var topMilestoneEvent: MilestoneCelebrationEvent? = null
                var totalAllocatedCents = 0L

                allocations.forEach { item ->
                    val goal = item.goal
                    val addCents = item.allocatedCents
                    if (addCents <= 0L) return@forEach

                    val beforePct = goal.progressPercent
                    val nextCurrent = (goal.currentValue + addCents).coerceAtLeast(0L)
                    val nextStatus = if (nextCurrent >= goal.targetValue) "Completed" else "Active"
                    val formattedDeposit = data.formatMoney(addCents)

                    val updatedGoal = goal.copy(
                        currentValue = nextCurrent,
                        status = nextStatus,
                        history = (goal.history + "Surplus auto-deposit ($formattedDeposit) on ${data.todayIso}").takeLast(50)
                    )
                    val goalRes = repo.updateGoal(updatedGoal)
                    if (goalRes.isSuccess) {
                        totalAllocatedCents += addCents
                        repo.recordTransaction(
                            title = "Surplus -> ${goal.title}",
                            amountCents = addCents,
                            txType = "savings",
                            category = "Surplus Allocation",
                            account = null,
                            destinationAccount = null,
                            dateIso = data.todayIso
                        )

                        val afterPct = updatedGoal.progressPercent
                        val crossed = SavingsSurplusAllocator.highestCrossedMilestone(beforePct, afterPct)
                        if (crossed != null && !savingsAutomationStore.hasCelebrated(goal.id, crossed)) {
                            savingsAutomationStore.recordCelebratedMilestone(goal.id, crossed)
                            if (topMilestoneEvent == null || crossed >= topMilestoneEvent!!.milestonePercent) {
                                topMilestoneEvent = MilestoneCelebrationEvent(
                                    id = "mile_surplus_${goal.id}_$crossed",
                                    goalTitle = goal.title,
                                    milestonePercent = crossed,
                                    currentAmountCents = nextCurrent,
                                    targetAmountCents = goal.targetValue,
                                    depositAmountCents = addCents,
                                    sourceLabel = if (isAutomatic) "Automated Monthly Budget Surplus" else "Budget Surplus Sweep"
                                )
                            }
                        }
                    }
                }

                if (totalAllocatedCents > 0L) {
                    val label = data.formatMoney(totalAllocatedCents)
                    showToast(
                        if (isAutomatic) "Auto-allocated $label from monthly budget surplus"
                        else "Allocated $label from budget surplus"
                    )
                }
                topMilestoneEvent?.let { event ->
                    _milestoneCelebration.value = event
                }
            } finally {
                isAllocatingSurplus = false
            }
        }
    }

    fun addPlanToGoal(goal: LivingGoal, planTitle: String, subplanTitle: String, firstTask: String) {
        viewModelScope.launch {
            val taskList = if (firstTask.isNotBlank()) {
                listOf(GoalTask(id = "t_${UUID.randomUUID().toString().take(8)}", title = firstTask.trim(), done = false))
            } else emptyList()
            val subList = listOf(
                GoalSubplan(
                    id = "sp_${UUID.randomUUID().toString().take(8)}",
                    title = subplanTitle.trim().ifBlank { "Action Track" },
                    tasks = taskList
                )
            )
            val newPlan = GoalPlan(
                id = "p_${UUID.randomUUID().toString().take(8)}",
                title = planTitle.trim(),
                status = "Active",
                contributionValue = 0L,
                subplans = subList
            )
            val updated = goal.copy(plans = (goal.plans + newPlan).take(20))
            repo.updateGoal(updated).onSuccess { showToast("Parallel plan added") }
        }
    }

    fun toggleGoalTask(goal: LivingGoal, planId: String, subplanId: String, taskId: String) {
        viewModelScope.launch {
            val updatedPlans = goal.plans.map { plan ->
                if (plan.id != planId) plan else {
                    plan.copy(
                        subplans = plan.subplans.map { sub ->
                            if (sub.id != subplanId) sub else {
                                sub.copy(
                                    tasks = sub.tasks.map { task ->
                                        if (task.id == taskId) task.copy(done = !task.done) else task
                                    }
                                )
                            }
                        }
                    )
                }
            }
            repo.updateGoal(goal.copy(plans = updatedPlans))
        }
    }

    fun deleteGoal(goalId: String) {
        viewModelScope.launch {
            repo.deleteGoal(goalId).onSuccess { showToast("Goal deleted") }
        }
    }

    fun addHabit(title: String, routine: String) {
        viewModelScope.launch {
            repo.addHabit(title, routine).onSuccess {
                showToast("Habit created")
            }.onFailure { showToast(it.localizedMessage ?: "Failed to create habit") }
        }
    }

    fun toggleHabitToday(habit: HabitItem, dateIso: String) {
        viewModelScope.launch {
            repo.toggleHabitForDate(habit, dateIso)
        }
    }

    fun deleteHabit(habitId: String) {
        viewModelScope.launch {
            repo.deleteHabit(habitId).onSuccess { showToast("Habit removed") }
        }
    }

    private data class BaseSlice(
        val profile: UserProfile?,
        val fxRates: FxRatesSnapshot,
        val accounts: List<FinancialAccount>,
        val assets: List<AssetItem>,
        val liabilities: List<LiabilityItem>
    )

    private data class TrackingSlice(
        val budgets: List<BudgetCategory>,
        val transactions: List<MoneyTransaction>,
        val goals: List<LivingGoal>,
        val habits: List<HabitItem>,
        val nwHistory: List<NetWorthPoint>
    )
}
