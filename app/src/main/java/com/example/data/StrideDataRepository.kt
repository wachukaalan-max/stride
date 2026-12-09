package com.example.data

import com.example.model.AiMessageRecord
import com.example.model.AssetItem
import com.example.model.BudgetCategory
import com.example.model.FinancialAccount
import com.example.model.HabitItem
import com.example.model.LiabilityItem
import com.example.model.LivingGoal
import com.example.model.MoneyTransaction
import com.example.model.NetWorthPoint
import com.example.model.UserProfile
import kotlinx.coroutines.flow.Flow

interface StrideDataRepository {
    fun observeProfile(userId: String): Flow<UserProfile?>
    fun observeAccounts(userId: String): Flow<List<FinancialAccount>>
    fun observeAssets(userId: String): Flow<List<AssetItem>>
    fun observeLiabilities(userId: String): Flow<List<LiabilityItem>>
    fun observeBudgets(userId: String): Flow<List<BudgetCategory>>
    fun observeTransactions(userId: String): Flow<List<MoneyTransaction>>
    fun observeGoals(userId: String): Flow<List<LivingGoal>>
    fun observeHabits(userId: String): Flow<List<HabitItem>>
    fun observeNetWorthHistory(userId: String): Flow<List<NetWorthPoint>>
    fun observeAiMessages(userId: String): Flow<List<AiMessageRecord>>

    suspend fun completeOnboarding(
        displayName: String,
        currencyCode: String,
        firstAccountName: String?,
        firstAccountType: String,
        firstAccountBalanceCents: Long,
        firstGoalTitle: String?,
        firstGoalTargetValue: Long,
        firstHabitTitle: String?,
        firstHabitRoutine: String,
        todayMonthLabel: String
    ): Result<Unit>

    suspend fun updateProfilePreferences(
        displayName: String? = null,
        displayCurrency: String? = null,
        hideBalances: Boolean? = null,
        graphStyle: String? = null,
        timeframe: String? = null
    ): Result<Unit>

    suspend fun addAccount(name: String, accountType: String, balanceCents: Long): Result<Unit>
    suspend fun deleteAccount(accountId: String): Result<Unit>

    suspend fun addAsset(name: String, category: String, valueCents: Long): Result<Unit>
    suspend fun deleteAsset(assetId: String): Result<Unit>

    suspend fun addLiability(name: String, category: String, balanceCents: Long): Result<Unit>
    suspend fun deleteLiability(liabilityId: String): Result<Unit>

    suspend fun upsertBudget(existingBudgetId: String?, category: String, limitCents: Long): Result<Unit>

    suspend fun recordTransaction(
        title: String,
        amountCents: Long,
        txType: String,
        category: String,
        account: FinancialAccount?,
        destinationAccount: FinancialAccount?,
        dateIso: String
    ): Result<Unit>

    suspend fun recordNetWorthSnapshot(
        label: String,
        assetsCents: Long,
        liabilitiesCents: Long,
        orderIndex: Long
    ): Result<Unit>

    suspend fun createGoal(
        title: String,
        description: String,
        category: String,
        priority: String,
        deadlineIso: String,
        targetValue: Long,
        numericUnit: Boolean,
        unitLabel: String,
        planTitle: String,
        planContribution: Long,
        subplanTitle: String,
        firstTaskTitle: String
    ): Result<Unit>

    suspend fun updateGoal(goal: LivingGoal): Result<Unit>
    suspend fun deleteGoal(goalId: String): Result<Unit>

    suspend fun addHabit(title: String, routine: String): Result<Unit>
    suspend fun toggleHabitForDate(habit: HabitItem, dateIso: String): Result<Unit>
    suspend fun deleteHabit(habitId: String): Result<Unit>

    suspend fun saveAiMessage(
        role: String,
        text: String,
        usedSearch: Boolean,
        usedDeepThinking: Boolean
    ): Result<Unit>

    suspend fun clearAiHistory(messageIds: List<String>): Result<Unit>
}
