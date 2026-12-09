package com.example.data

import androidx.room.withTransaction
import com.example.model.AiMessageRecord
import com.example.model.AssetItem
import com.example.model.BudgetCategory
import com.example.model.FinancialAccount
import com.example.model.GoalPlan
import com.example.model.GoalSubplan
import com.example.model.GoalTask
import com.example.model.HabitItem
import com.example.model.LiabilityItem
import com.example.model.LivingGoal
import com.example.model.MoneyTransaction
import com.example.model.NetWorthPoint
import com.example.model.UserProfile
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import java.util.UUID

class LocalStrideRepository(
    private val db: StrideLocalDatabase,
    private val localUserId: String
) : StrideDataRepository {

    private val dao = db.strideLocalDao()

    override fun observeProfile(userId: String): Flow<UserProfile?> =
        dao.observeProfile(userId).map { entity ->
            entity?.let {
                UserProfile(
                    id = it.userId,
                    userId = it.userId,
                    displayName = it.displayName,
                    baseCurrency = it.baseCurrency,
                    displayCurrency = it.displayCurrency,
                    hideBalances = it.hideBalances,
                    graphStyle = it.graphStyle,
                    timeframe = it.timeframe,
                    onboardingCompleted = it.onboardingCompleted
                )
            }
        }

    override fun observeAccounts(userId: String): Flow<List<FinancialAccount>> =
        dao.observeAccounts(userId).map { list ->
            list.map {
                FinancialAccount(
                    id = it.id,
                    userId = it.userId,
                    name = it.name,
                    accountType = it.accountType,
                    balanceCents = it.balanceCents
                )
            }
        }

    override fun observeAssets(userId: String): Flow<List<AssetItem>> =
        dao.observeAssets(userId).map { list ->
            list.map {
                AssetItem(
                    id = it.id,
                    userId = it.userId,
                    name = it.name,
                    category = it.category,
                    valueCents = it.valueCents
                )
            }
        }

    override fun observeLiabilities(userId: String): Flow<List<LiabilityItem>> =
        dao.observeLiabilities(userId).map { list ->
            list.map {
                LiabilityItem(
                    id = it.id,
                    userId = it.userId,
                    name = it.name,
                    category = it.category,
                    balanceCents = it.balanceCents
                )
            }
        }

    override fun observeBudgets(userId: String): Flow<List<BudgetCategory>> =
        dao.observeBudgets(userId).map { list ->
            list.map {
                BudgetCategory(
                    id = it.id,
                    userId = it.userId,
                    category = it.category,
                    limitCents = it.limitCents
                )
            }
        }

    override fun observeTransactions(userId: String): Flow<List<MoneyTransaction>> =
        dao.observeTransactions(userId).map { list ->
            list.map {
                MoneyTransaction(
                    id = it.id,
                    userId = it.userId,
                    title = it.title,
                    amountCents = it.amountCents,
                    txType = it.txType,
                    category = it.category,
                    accountId = it.accountId,
                    dateIso = it.dateIso,
                    createdAt = Timestamp(Date(it.createdAtMs))
                )
            }
        }

    override fun observeGoals(userId: String): Flow<List<LivingGoal>> =
        dao.observeGoals(userId).map { list ->
            list.map {
                LivingGoal(
                    id = it.id,
                    userId = it.userId,
                    title = it.title,
                    description = it.description,
                    category = it.category,
                    priority = it.priority,
                    deadlineIso = it.deadlineIso,
                    targetValue = it.targetValue,
                    currentValue = it.currentValue,
                    expectedValue = it.expectedValue,
                    numericUnit = it.numericUnit,
                    unitLabel = it.unitLabel,
                    status = it.status,
                    plans = decodePlans(it.plansJson),
                    history = decodeStringList(it.historyJson)
                )
            }
        }

    override fun observeHabits(userId: String): Flow<List<HabitItem>> =
        dao.observeHabits(userId).map { list ->
            list.map {
                HabitItem(
                    id = it.id,
                    userId = it.userId,
                    title = it.title,
                    routine = it.routine,
                    streak = it.streak,
                    completedDates = decodeStringList(it.completedDatesJson)
                )
            }
        }

    override fun observeNetWorthHistory(userId: String): Flow<List<NetWorthPoint>> =
        dao.observeNetWorthHistory(userId).map { list ->
            list.map {
                NetWorthPoint(
                    id = it.id,
                    userId = it.userId,
                    label = it.label,
                    assetsCents = it.assetsCents,
                    liabilitiesCents = it.liabilitiesCents,
                    netWorthCents = it.netWorthCents,
                    orderIndex = it.orderIndex
                )
            }
        }

    override fun observeAiMessages(userId: String): Flow<List<AiMessageRecord>> =
        dao.observeAiMessages(userId).map { list ->
            list.map {
                AiMessageRecord(
                    id = it.id,
                    userId = it.userId,
                    role = it.role,
                    text = it.text,
                    usedSearch = it.usedSearch,
                    usedDeepThinking = it.usedDeepThinking,
                    createdAt = Timestamp(Date(it.createdAtMs))
                )
            }
        }

    override suspend fun completeOnboarding(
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
    ): Result<Unit> = runCatching {
        val cleanName = displayName.trim().ifBlank { "Alan" }.take(40)
        val safeCurrency = currencyCode.takeIf { it in setOf("KES", "USD", "GBP", "JPY", "ZAR") } ?: "KES"

        db.withTransaction {
            dao.upsertProfile(
                LocalProfileEntity(
                    userId = localUserId,
                    displayName = cleanName,
                    baseCurrency = "KES",
                    displayCurrency = safeCurrency,
                    hideBalances = false,
                    graphStyle = "gradient_spline",
                    timeframe = "1M",
                    onboardingCompleted = true
                )
            )

            var initialBalance = 0L
            if (!firstAccountName.isNullOrBlank()) {
                initialBalance = firstAccountBalanceCents.coerceAtLeast(0L)
                val safeType = firstAccountType.takeIf {
                    it in setOf("Mobile Money", "Bank Account", "Investment", "Cash")
                } ?: "Mobile Money"
                dao.upsertAccount(
                    LocalAccountEntity(
                        id = newId("acc"),
                        userId = localUserId,
                        name = firstAccountName.trim().take(60),
                        accountType = safeType,
                        balanceCents = initialBalance
                    )
                )
            }

            if (!firstGoalTitle.isNullOrBlank() && firstGoalTargetValue > 0L) {
                dao.upsertGoal(
                    LocalGoalEntity(
                        id = newId("goal"),
                        userId = localUserId,
                        title = firstGoalTitle.trim().take(120),
                        description = "Created during Stride onboarding",
                        category = "Financial",
                        priority = "High",
                        deadlineIso = "2027-12-31",
                        targetValue = firstGoalTargetValue,
                        currentValue = 0L,
                        expectedValue = (firstGoalTargetValue / 10L).coerceAtLeast(1L),
                        numericUnit = false,
                        unitLabel = "",
                        status = "Active",
                        plansJson = "[]",
                        historyJson = encodeStringList(listOf("Created during onboarding"))
                    )
                )
            }

            if (!firstHabitTitle.isNullOrBlank()) {
                val safeRoutine = firstHabitRoutine.takeIf { it in setOf("Morning", "Evening", "Anytime") } ?: "Morning"
                dao.upsertHabit(
                    LocalHabitEntity(
                        id = newId("hab"),
                        userId = localUserId,
                        title = firstHabitTitle.trim().take(100),
                        routine = safeRoutine,
                        streak = 0L,
                        completedDatesJson = "[]"
                    )
                )
            }

            if (initialBalance > 0L) {
                dao.insertNetWorthPoint(
                    LocalNetWorthPointEntity(
                        id = newId("nw"),
                        userId = localUserId,
                        label = todayMonthLabel.take(20),
                        assetsCents = initialBalance,
                        liabilitiesCents = 0L,
                        netWorthCents = initialBalance,
                        orderIndex = 0L
                    )
                )
            }
        }
    }

    override suspend fun updateProfilePreferences(
        displayName: String?,
        displayCurrency: String?,
        hideBalances: Boolean?,
        graphStyle: String?,
        timeframe: String?
    ): Result<Unit> = runCatching {
        val existing = dao.getProfileOnce(localUserId) ?: LocalProfileEntity(
            userId = localUserId,
            displayName = "Alan",
            onboardingCompleted = true
        )
        dao.upsertProfile(
            existing.copy(
                displayName = displayName?.trim()?.takeIf { it.isNotEmpty() }?.take(40) ?: existing.displayName,
                displayCurrency = displayCurrency?.takeIf { it in setOf("KES", "USD", "GBP", "JPY", "ZAR") } ?: existing.displayCurrency,
                hideBalances = hideBalances ?: existing.hideBalances,
                graphStyle = graphStyle ?: existing.graphStyle,
                timeframe = timeframe ?: existing.timeframe
            )
        )
    }

    override suspend fun addAccount(name: String, accountType: String, balanceCents: Long): Result<Unit> = runCatching {
        val cleanName = name.trim().take(60)
        require(cleanName.isNotEmpty()) { "Account name cannot be empty" }
        val safeType = accountType.takeIf {
            it in setOf("Mobile Money", "Bank Account", "Investment", "Cash")
        } ?: "Mobile Money"
        dao.upsertAccount(
            LocalAccountEntity(
                id = newId("acc"),
                userId = localUserId,
                name = cleanName,
                accountType = safeType,
                balanceCents = balanceCents
            )
        )
    }

    override suspend fun deleteAccount(accountId: String): Result<Unit> = runCatching {
        dao.deleteAccount(accountId, localUserId)
    }

    override suspend fun addAsset(name: String, category: String, valueCents: Long): Result<Unit> = runCatching {
        val cleanName = name.trim().take(80)
        require(cleanName.isNotEmpty()) { "Asset name cannot be empty" }
        require(valueCents >= 0L) { "Asset value must be non-negative" }
        dao.upsertAsset(
            LocalAssetEntity(
                id = newId("ast"),
                userId = localUserId,
                name = cleanName,
                category = category.trim().ifBlank { "Property" }.take(40),
                valueCents = valueCents
            )
        )
    }

    override suspend fun deleteAsset(assetId: String): Result<Unit> = runCatching {
        dao.deleteAsset(assetId, localUserId)
    }

    override suspend fun addLiability(name: String, category: String, balanceCents: Long): Result<Unit> = runCatching {
        val cleanName = name.trim().take(80)
        require(cleanName.isNotEmpty()) { "Liability name cannot be empty" }
        require(balanceCents >= 0L) { "Liability balance must be non-negative" }
        dao.upsertLiability(
            LocalLiabilityEntity(
                id = newId("lib"),
                userId = localUserId,
                name = cleanName,
                category = category.trim().ifBlank { "Loan" }.take(40),
                balanceCents = balanceCents
            )
        )
    }

    override suspend fun deleteLiability(liabilityId: String): Result<Unit> = runCatching {
        dao.deleteLiability(liabilityId, localUserId)
    }

    override suspend fun upsertBudget(existingBudgetId: String?, category: String, limitCents: Long): Result<Unit> = runCatching {
        val cleanCategory = category.trim().take(40)
        require(cleanCategory.isNotEmpty()) { "Category is required" }
        require(limitCents > 0L) { "Budget limit must be positive" }
        val ownedBudgetId = existingBudgetId
            ?.takeIf { it.isNotBlank() && dao.getBudgetById(it, localUserId) != null }
        dao.upsertBudget(
            LocalBudgetEntity(
                id = ownedBudgetId ?: newId("bdg"),
                userId = localUserId,
                category = cleanCategory,
                limitCents = limitCents
            )
        )
    }

    override suspend fun recordTransaction(
        title: String,
        amountCents: Long,
        txType: String,
        category: String,
        account: FinancialAccount?,
        destinationAccount: FinancialAccount?,
        dateIso: String
    ): Result<Unit> = runCatching {
        val cleanTitle = title.trim().take(100)
        require(cleanTitle.isNotEmpty()) { "Transaction title is required" }
        require(amountCents > 0L) { "Amount must be greater than zero" }
        require(txType in setOf("income", "expense", "savings")) { "Invalid transaction type" }
        val safeAccountId = account?.id?.ifBlank { "default" } ?: "default"

        db.withTransaction {
            dao.insertTransaction(
                LocalTransactionEntity(
                    id = newId("tx"),
                    userId = localUserId,
                    title = cleanTitle,
                    amountCents = amountCents,
                    txType = txType,
                    category = category.trim().ifBlank { "General" }.take(40),
                    accountId = safeAccountId,
                    dateIso = dateIso.take(20)
                )
            )
            if (account != null && account.id.isNotBlank()) {
                val current = dao.getAccountById(account.id, localUserId)
                if (current != null) {
                    val delta = when (txType) {
                        "income" -> amountCents
                        "expense" -> -amountCents
                        "savings" -> if (destinationAccount != null && destinationAccount.id != account.id) -amountCents else amountCents
                        else -> 0L
                    }
                    dao.upsertAccount(current.copy(balanceCents = current.balanceCents + delta))
                }
            }
            if (txType == "savings" && destinationAccount != null && destinationAccount.id.isNotBlank() && destinationAccount.id != account?.id) {
                val dest = dao.getAccountById(destinationAccount.id, localUserId)
                if (dest != null) {
                    dao.upsertAccount(dest.copy(balanceCents = dest.balanceCents + amountCents))
                }
            }
        }
    }

    override suspend fun recordNetWorthSnapshot(
        label: String,
        assetsCents: Long,
        liabilitiesCents: Long,
        orderIndex: Long
    ): Result<Unit> = runCatching {
        val safeAssets = assetsCents.coerceAtLeast(0L)
        val safeDebts = liabilitiesCents.coerceAtLeast(0L)
        dao.insertNetWorthPoint(
            LocalNetWorthPointEntity(
                id = newId("nw"),
                userId = localUserId,
                label = label.trim().ifBlank { "Now" }.take(20),
                assetsCents = safeAssets,
                liabilitiesCents = safeDebts,
                netWorthCents = safeAssets - safeDebts,
                orderIndex = orderIndex.coerceAtLeast(0L)
            )
        )
    }

    override suspend fun createGoal(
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
    ): Result<Unit> = runCatching {
        val cleanTitle = title.trim().take(120)
        require(cleanTitle.isNotEmpty()) { "Goal title is required" }
        require(targetValue > 0L) { "Target must be greater than zero" }

        val initialPlans = if (planTitle.isNotBlank()) {
            val tasks = if (firstTaskTitle.isNotBlank()) {
                listOf(GoalTask(id = newId("t"), title = firstTaskTitle.trim(), done = false))
            } else emptyList()
            val subplans = if (subplanTitle.isNotBlank() || tasks.isNotEmpty()) {
                listOf(
                    GoalSubplan(
                        id = newId("sp"),
                        title = subplanTitle.trim().ifBlank { "Primary Action Track" },
                        tasks = tasks
                    )
                )
            } else emptyList()
            listOf(
                GoalPlan(
                    id = newId("p"),
                    title = planTitle.trim(),
                    status = "Active",
                    contributionValue = planContribution.coerceAtLeast(0L),
                    subplans = subplans
                )
            )
        } else emptyList()

        dao.upsertGoal(
            LocalGoalEntity(
                id = newId("goal"),
                userId = localUserId,
                title = cleanTitle,
                description = description.trim().take(500),
                category = category.trim().ifBlank { "Financial" }.take(40),
                priority = priority.takeIf { it in setOf("High", "Medium", "Low") } ?: "High",
                deadlineIso = deadlineIso.ifBlank { "2027-12-31" }.take(20),
                targetValue = targetValue,
                currentValue = 0L,
                expectedValue = (targetValue / 10L).coerceAtLeast(1L),
                numericUnit = numericUnit,
                unitLabel = unitLabel.take(16),
                status = "Active",
                plansJson = encodePlans(initialPlans),
                historyJson = encodeStringList(listOf("Created ${deadlineIso.take(10)}"))
            )
        )
    }

    override suspend fun updateGoal(goal: LivingGoal): Result<Unit> = runCatching {
        require(dao.getGoalById(goal.id, localUserId) != null) { "Goal not found for this user." }
        dao.upsertGoal(
            LocalGoalEntity(
                id = goal.id,
                userId = localUserId,
                title = goal.title.trim().take(120),
                description = goal.description.trim().take(500),
                category = goal.category.trim().take(40),
                priority = goal.priority,
                deadlineIso = goal.deadlineIso.take(20),
                targetValue = goal.targetValue.coerceAtLeast(1L),
                currentValue = goal.currentValue.coerceAtLeast(0L),
                expectedValue = goal.expectedValue.coerceAtLeast(0L),
                numericUnit = goal.numericUnit,
                unitLabel = goal.unitLabel.take(16),
                status = goal.status,
                plansJson = encodePlans(goal.plans.take(20)),
                historyJson = encodeStringList(goal.history.takeLast(50))
            )
        )
    }

    override suspend fun deleteGoal(goalId: String): Result<Unit> = runCatching {
        dao.deleteGoal(goalId, localUserId)
    }

    override suspend fun addHabit(title: String, routine: String): Result<Unit> = runCatching {
        val cleanTitle = title.trim().take(100)
        require(cleanTitle.isNotEmpty()) { "Habit title is required" }
        val safeRoutine = routine.takeIf { it in setOf("Morning", "Evening", "Anytime") } ?: "Morning"
        dao.upsertHabit(
            LocalHabitEntity(
                id = newId("hab"),
                userId = localUserId,
                title = cleanTitle,
                routine = safeRoutine,
                streak = 0L,
                completedDatesJson = "[]"
            )
        )
    }

    override suspend fun toggleHabitForDate(habit: HabitItem, dateIso: String): Result<Unit> = runCatching {
        val ownedHabit = requireNotNull(dao.getHabitById(habit.id, localUserId)) {
            "Habit not found for this user."
        }
        val existingDates = decodeStringList(ownedHabit.completedDatesJson)
        val wasDone = dateIso in existingDates
        val updatedDates = if (wasDone) {
            existingDates.filterNot { it == dateIso }
        } else {
            (existingDates + dateIso).distinct().sorted().takeLast(90)
        }
        val todayIso = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
        val updatedStreak = com.example.model.HabitAnalyticsCalculator.computeConsecutiveStreak(updatedDates, todayIso)
        dao.upsertHabit(
            LocalHabitEntity(
                id = habit.id,
                userId = localUserId,
                title = ownedHabit.title,
                routine = ownedHabit.routine,
                streak = updatedStreak,
                completedDatesJson = encodeStringList(updatedDates)
            )
        )
    }

    override suspend fun deleteHabit(habitId: String): Result<Unit> = runCatching {
        dao.deleteHabit(habitId, localUserId)
    }

    override suspend fun saveAiMessage(
        role: String,
        text: String,
        usedSearch: Boolean,
        usedDeepThinking: Boolean
    ): Result<Unit> = runCatching {
        val cleanText = text.trim().take(12000)
        require(cleanText.isNotEmpty()) { "Message text cannot be empty" }
        val safeRole = role.takeIf { it in setOf("user", "assistant") } ?: "assistant"
        dao.insertAiMessage(
            LocalAiMessageEntity(
                id = newId("ai"),
                userId = localUserId,
                role = safeRole,
                text = cleanText,
                usedSearch = usedSearch,
                usedDeepThinking = usedDeepThinking
            )
        )
    }

    override suspend fun clearAiHistory(messageIds: List<String>): Result<Unit> = runCatching {
        if (messageIds.isNotEmpty()) {
            dao.deleteAiMessagesByIds(messageIds, localUserId)
        }
    }

    private fun newId(prefix: String): String =
        "${prefix}_${UUID.randomUUID().toString().replace("-", "").take(12)}"

    private fun encodeStringList(items: List<String>): String =
        JSONArray(items).toString()

    private fun decodeStringList(raw: String): List<String> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotEmpty() } }
    }.getOrDefault(emptyList())

    private fun encodePlans(plans: List<GoalPlan>): String {
        val arr = JSONArray()
        plans.forEach { p ->
            val subArr = JSONArray()
            p.subplans.forEach { sp ->
                val taskArr = JSONArray()
                sp.tasks.forEach { t ->
                    taskArr.put(JSONObject().apply {
                        put("id", t.id)
                        put("title", t.title)
                        put("done", t.done)
                    })
                }
                subArr.put(JSONObject().apply {
                    put("id", sp.id)
                    put("title", sp.title)
                    put("tasks", taskArr)
                })
            }
            arr.put(JSONObject().apply {
                put("id", p.id)
                put("title", p.title)
                put("status", p.status)
                put("contributionValue", p.contributionValue)
                put("subplans", subArr)
            })
        }
        return arr.toString()
    }

    private fun decodePlans(raw: String): List<GoalPlan> = runCatching {
        val arr = JSONArray(raw)
        (0 until arr.length()).map { i ->
            val obj = arr.getJSONObject(i)
            val subArr = obj.optJSONArray("subplans") ?: JSONArray()
            val subplans = (0 until subArr.length()).map { j ->
                val subObj = subArr.getJSONObject(j)
                val taskArr = subObj.optJSONArray("tasks") ?: JSONArray()
                val tasks = (0 until taskArr.length()).map { k ->
                    val tObj = taskArr.getJSONObject(k)
                    GoalTask(
                        id = tObj.optString("id"),
                        title = tObj.optString("title"),
                        done = tObj.optBoolean("done", false)
                    )
                }
                GoalSubplan(
                    id = subObj.optString("id"),
                    title = subObj.optString("title"),
                    tasks = tasks
                )
            }
            GoalPlan(
                id = obj.optString("id"),
                title = obj.optString("title"),
                status = obj.optString("status", "Active"),
                contributionValue = obj.optLong("contributionValue", 0L),
                subplans = subplans
            )
        }
    }.getOrDefault(emptyList())
}
