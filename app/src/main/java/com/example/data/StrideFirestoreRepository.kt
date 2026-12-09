package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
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
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import java.util.UUID

class StrideFirestoreRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) : StrideDataRepository {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun userDoc(uid: String) = db.collection("users").document(uid)

    override fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            userDoc(userId).snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            UserProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else null
                }
                .catch { error -> handleStreamError(error, OperationType.GET, path, userId) }
        )
    }

    override fun observeAccounts(userId: String): Flow<List<FinancialAccount>> =
        observeSubcollection(userId, "accounts", FinancialAccount::class.java)

    override fun observeAssets(userId: String): Flow<List<AssetItem>> =
        observeSubcollection(userId, "assets", AssetItem::class.java)

    override fun observeLiabilities(userId: String): Flow<List<LiabilityItem>> =
        observeSubcollection(userId, "liabilities", LiabilityItem::class.java)

    override fun observeBudgets(userId: String): Flow<List<BudgetCategory>> =
        observeSubcollection(userId, "budgets", BudgetCategory::class.java)

    override fun observeTransactions(userId: String): Flow<List<MoneyTransaction>> =
        observeSubcollection(userId, "transactions", MoneyTransaction::class.java)

    override fun observeGoals(userId: String): Flow<List<LivingGoal>> =
        observeSubcollection(userId, "goals", LivingGoal::class.java)

    override fun observeHabits(userId: String): Flow<List<HabitItem>> =
        observeSubcollection(userId, "habits", HabitItem::class.java)

    override fun observeNetWorthHistory(userId: String): Flow<List<NetWorthPoint>> =
        observeSubcollection(userId, "netWorthHistory", NetWorthPoint::class.java)

    override fun observeAiMessages(userId: String): Flow<List<AiMessageRecord>> =
        observeSubcollection(userId, "aiMessages", AiMessageRecord::class.java)

    private fun <T : Any> observeSubcollection(
        userId: String,
        subcollection: String,
        clazz: Class<T>
    ): Flow<List<T>> = flow {
        val path = "users/$userId/$subcollection"
        emitAll(
            userDoc(userId).collection(subcollection).snapshots()
                .map { snapshot ->
                    snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error -> handleStreamError(error, OperationType.LIST, path, userId) }
        )
    }

    private fun handleStreamError(
        error: Throwable,
        operationType: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(exceptionToLog, operationType, path)
        }
        throw error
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
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val cleanName = displayName.trim().ifBlank { "Alan" }.take(40)
            val safeCurrency = currencyCode.takeIf { it in setOf("KES", "USD", "GBP", "JPY", "ZAR") } ?: "KES"
            val batch = db.batch()

            val profilePayload = mapOf(
                "userId" to uid,
                "displayName" to cleanName,
                "baseCurrency" to "KES",
                "displayCurrency" to safeCurrency,
                "hideBalances" to false,
                "graphStyle" to "gradient_spline",
                "timeframe" to "1M",
                "onboardingCompleted" to true,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            batch.set(userDoc(uid), profilePayload)

            var initialBalance = 0L
            if (!firstAccountName.isNullOrBlank()) {
                val accRef = userDoc(uid).collection("accounts").document()
                val safeType = firstAccountType.takeIf {
                    it in setOf("Mobile Money", "Bank Account", "Investment", "Cash")
                } ?: "Mobile Money"
                initialBalance = firstAccountBalanceCents.coerceAtLeast(0L)
                batch.set(
                    accRef,
                    mapOf(
                        "userId" to uid,
                        "name" to firstAccountName.trim().take(60),
                        "accountType" to safeType,
                        "balanceCents" to initialBalance,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            if (!firstGoalTitle.isNullOrBlank() && firstGoalTargetValue > 0L) {
                val goalRef = userDoc(uid).collection("goals").document()
                batch.set(
                    goalRef,
                    buildGoalPayload(
                        userId = uid,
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
                        plans = emptyList(),
                        history = listOf("Created during onboarding")
                    )
                )
            }

            if (!firstHabitTitle.isNullOrBlank()) {
                val habitRef = userDoc(uid).collection("habits").document()
                val safeRoutine = firstHabitRoutine.takeIf { it in setOf("Morning", "Evening", "Anytime") } ?: "Morning"
                batch.set(
                    habitRef,
                    mapOf(
                        "userId" to uid,
                        "title" to firstHabitTitle.trim().take(100),
                        "routine" to safeRoutine,
                        "streak" to 0L,
                        "completedDates" to emptyList<String>(),
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            if (initialBalance > 0L) {
                val nwRef = userDoc(uid).collection("netWorthHistory").document()
                batch.set(
                    nwRef,
                    mapOf(
                        "userId" to uid,
                        "label" to todayMonthLabel.take(20),
                        "assetsCents" to initialBalance,
                        "liabilitiesCents" to 0L,
                        "netWorthCents" to initialBalance,
                        "orderIndex" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateProfilePreferences(
        displayName: String?,
        displayCurrency: String?,
        hideBalances: Boolean?,
        graphStyle: String?,
        timeframe: String?
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid"
        return try {
            val updates = mutableMapOf<String, Any>(
                "updatedAt" to FieldValue.serverTimestamp()
            )
            displayName?.trim()?.takeIf { it.isNotEmpty() }?.let { updates["displayName"] = it.take(40) }
            displayCurrency?.takeIf { it in setOf("KES", "USD", "GBP", "JPY", "ZAR") }?.let {
                updates["displayCurrency"] = it
            }
            hideBalances?.let { updates["hideBalances"] = it }
            graphStyle?.let { updates["graphStyle"] = it }
            timeframe?.let { updates["timeframe"] = it }
            userDoc(uid).update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun addAccount(name: String, accountType: String, balanceCents: Long): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/accounts"
        return try {
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "Account name cannot be empty" }
            val safeType = accountType.takeIf {
                it in setOf("Mobile Money", "Bank Account", "Investment", "Cash")
            } ?: "Mobile Money"
            val docRef = userDoc(uid).collection("accounts").document()
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "accountType" to safeType,
                    "balanceCents" to balanceCents,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteAccount(accountId: String): Result<Unit> =
        deleteSubdoc("accounts", accountId)

    override suspend fun addAsset(name: String, category: String, valueCents: Long): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/assets"
        return try {
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Asset name cannot be empty" }
            require(valueCents >= 0L) { "Asset value must be non-negative" }
            userDoc(uid).collection("assets").document().set(
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "category" to category.trim().ifBlank { "Property" }.take(40),
                    "valueCents" to valueCents,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteAsset(assetId: String): Result<Unit> =
        deleteSubdoc("assets", assetId)

    override suspend fun addLiability(name: String, category: String, balanceCents: Long): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/liabilities"
        return try {
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Liability name cannot be empty" }
            require(balanceCents >= 0L) { "Liability balance must be non-negative" }
            userDoc(uid).collection("liabilities").document().set(
                mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "category" to category.trim().ifBlank { "Loan" }.take(40),
                    "balanceCents" to balanceCents,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteLiability(liabilityId: String): Result<Unit> =
        deleteSubdoc("liabilities", liabilityId)

    override suspend fun upsertBudget(existingBudgetId: String?, category: String, limitCents: Long): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/budgets"
        return try {
            val cleanCategory = category.trim().take(40)
            require(cleanCategory.isNotEmpty()) { "Category is required" }
            require(limitCents > 0L) { "Budget limit must be positive" }
            if (existingBudgetId.isNullOrBlank()) {
                userDoc(uid).collection("budgets").document().set(
                    mapOf(
                        "userId" to uid,
                        "category" to cleanCategory,
                        "limitCents" to limitCents,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                userDoc(uid).collection("budgets").document(existingBudgetId).update(
                    mapOf(
                        "category" to cleanCategory,
                        "limitCents" to limitCents,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    override suspend fun recordTransaction(
        title: String,
        amountCents: Long,
        txType: String,
        category: String,
        account: FinancialAccount?,
        destinationAccount: FinancialAccount?,
        dateIso: String
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/transactions"
        return try {
            val cleanTitle = title.trim().take(100)
            require(cleanTitle.isNotEmpty()) { "Transaction title is required" }
            require(amountCents > 0L) { "Amount must be greater than zero" }
            require(txType in setOf("income", "expense", "savings")) { "Invalid transaction type" }
            val safeAccountId = account?.id?.ifBlank { "default" } ?: "default"
            val batch = db.batch()
            val txRef = userDoc(uid).collection("transactions").document()
            batch.set(
                txRef,
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "amountCents" to amountCents,
                    "txType" to txType,
                    "category" to category.trim().ifBlank { "General" }.take(40),
                    "accountId" to safeAccountId,
                    "dateIso" to dateIso.take(20),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            if (account != null && account.id.isNotBlank()) {
                val accRef = userDoc(uid).collection("accounts").document(account.id)
                val delta = when (txType) {
                    "income" -> amountCents
                    "expense" -> -amountCents
                    "savings" -> if (destinationAccount != null && destinationAccount.id != account.id) -amountCents else amountCents
                    else -> 0L
                }
                batch.update(
                    accRef,
                    mapOf(
                        "balanceCents" to FieldValue.increment(delta),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            if (txType == "savings" && destinationAccount != null && destinationAccount.id.isNotBlank() && destinationAccount.id != account?.id) {
                val destRef = userDoc(uid).collection("accounts").document(destinationAccount.id)
                batch.update(
                    destRef,
                    mapOf(
                        "balanceCents" to FieldValue.increment(amountCents),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun recordNetWorthSnapshot(
        label: String,
        assetsCents: Long,
        liabilitiesCents: Long,
        orderIndex: Long
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/netWorthHistory"
        return try {
            userDoc(uid).collection("netWorthHistory").document().set(
                mapOf(
                    "userId" to uid,
                    "label" to label.trim().ifBlank { "Now" }.take(20),
                    "assetsCents" to assetsCents.coerceAtLeast(0L),
                    "liabilitiesCents" to liabilitiesCents.coerceAtLeast(0L),
                    "netWorthCents" to (assetsCents.coerceAtLeast(0L) - liabilitiesCents.coerceAtLeast(0L)),
                    "orderIndex" to orderIndex.coerceAtLeast(0L),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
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
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/goals"
        return try {
            val cleanTitle = title.trim().take(120)
            require(cleanTitle.isNotEmpty()) { "Goal title is required" }
            require(targetValue > 0L) { "Target must be greater than zero" }

            val initialPlans = if (planTitle.isNotBlank()) {
                val tasks = if (firstTaskTitle.isNotBlank()) {
                    listOf(GoalTask(id = "t_${UUID.randomUUID().toString().take(8)}", title = firstTaskTitle.trim(), done = false))
                } else emptyList()
                val subplans = if (subplanTitle.isNotBlank() || tasks.isNotEmpty()) {
                    listOf(
                        GoalSubplan(
                            id = "sp_${UUID.randomUUID().toString().take(8)}",
                            title = subplanTitle.trim().ifBlank { "Primary Action Track" },
                            tasks = tasks
                        )
                    )
                } else emptyList()
                listOf(
                    GoalPlan(
                        id = "p_${UUID.randomUUID().toString().take(8)}",
                        title = planTitle.trim(),
                        status = "Active",
                        contributionValue = planContribution.coerceAtLeast(0L),
                        subplans = subplans
                    )
                )
            } else emptyList()

            val payload = buildGoalPayload(
                userId = uid,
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
                plans = initialPlans,
                history = listOf("Created ${deadlineIso.take(10)}")
            )
            userDoc(uid).collection("goals").document().set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun updateGoal(goal: LivingGoal): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/goals/${goal.id}"
        return try {
            require(goal.id.isNotBlank()) { "Goal ID required" }
            val plansList = serializePlans(goal.plans.take(20))
            val historyList = goal.history.takeLast(50)
            userDoc(uid).collection("goals").document(goal.id).update(
                mapOf(
                    "title" to goal.title.trim().take(120),
                    "description" to goal.description.trim().take(500),
                    "category" to goal.category.trim().take(40),
                    "priority" to goal.priority,
                    "deadlineIso" to goal.deadlineIso.take(20),
                    "targetValue" to goal.targetValue.coerceAtLeast(1L),
                    "currentValue" to goal.currentValue.coerceAtLeast(0L),
                    "expectedValue" to goal.expectedValue.coerceAtLeast(0L),
                    "numericUnit" to goal.numericUnit,
                    "unitLabel" to goal.unitLabel.take(16),
                    "status" to goal.status,
                    "plans" to plansList,
                    "history" to historyList,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteGoal(goalId: String): Result<Unit> = deleteSubdoc("goals", goalId)

    override suspend fun addHabit(title: String, routine: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/habits"
        return try {
            val cleanTitle = title.trim().take(100)
            require(cleanTitle.isNotEmpty()) { "Habit title is required" }
            val safeRoutine = routine.takeIf { it in setOf("Morning", "Evening", "Anytime") } ?: "Morning"
            userDoc(uid).collection("habits").document().set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "routine" to safeRoutine,
                    "streak" to 0L,
                    "completedDates" to emptyList<String>(),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun toggleHabitForDate(habit: HabitItem, dateIso: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/habits/${habit.id}"
        return try {
            require(habit.id.isNotBlank()) { "Habit ID required" }
            val wasDone = dateIso in habit.completedDates
            val updatedDates = if (wasDone) {
                habit.completedDates.filterNot { it == dateIso }
            } else {
                (habit.completedDates + dateIso).distinct().sorted().takeLast(90)
            }
            val todayIso = java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.US).format(java.util.Date())
            val updatedStreak = com.example.model.HabitAnalyticsCalculator.computeConsecutiveStreak(updatedDates, todayIso)
            userDoc(uid).collection("habits").document(habit.id).update(
                mapOf(
                    "streak" to updatedStreak,
                    "completedDates" to updatedDates,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    override suspend fun deleteHabit(habitId: String): Result<Unit> = deleteSubdoc("habits", habitId)

    override suspend fun saveAiMessage(
        role: String,
        text: String,
        usedSearch: Boolean,
        usedDeepThinking: Boolean
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/aiMessages"
        return try {
            val cleanText = text.trim().take(12000)
            require(cleanText.isNotEmpty()) { "Message text cannot be empty" }
            val safeRole = role.takeIf { it in setOf("user", "assistant") } ?: "assistant"
            userDoc(uid).collection("aiMessages").document().set(
                mapOf(
                    "userId" to uid,
                    "role" to safeRole,
                    "text" to cleanText,
                    "usedSearch" to usedSearch,
                    "usedDeepThinking" to usedDeepThinking,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    override suspend fun clearAiHistory(messageIds: List<String>): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/aiMessages"
        return try {
            if (messageIds.isEmpty()) return Result.success(Unit)
            val batch = db.batch()
            messageIds.forEach { id ->
                if (id.isNotBlank()) {
                    batch.delete(userDoc(uid).collection("aiMessages").document(id))
                }
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private suspend fun deleteSubdoc(subcollection: String, docId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: return Result.failure(IllegalStateException("Not signed in"))
        val path = "users/$uid/$subcollection/$docId"
        return try {
            require(docId.isNotBlank()) { "Document ID cannot be blank" }
            userDoc(uid).collection(subcollection).document(docId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun buildGoalPayload(
        userId: String,
        title: String,
        description: String,
        category: String,
        priority: String,
        deadlineIso: String,
        targetValue: Long,
        currentValue: Long,
        expectedValue: Long,
        numericUnit: Boolean,
        unitLabel: String,
        status: String,
        plans: List<GoalPlan>,
        history: List<String>
    ): Map<String, Any> = mapOf(
        "userId" to userId,
        "title" to title,
        "description" to description,
        "category" to category,
        "priority" to priority,
        "deadlineIso" to deadlineIso,
        "targetValue" to targetValue,
        "currentValue" to currentValue,
        "expectedValue" to expectedValue,
        "numericUnit" to numericUnit,
        "unitLabel" to unitLabel,
        "status" to status,
        "plans" to serializePlans(plans.take(20)),
        "history" to history.take(50),
        "createdAt" to FieldValue.serverTimestamp(),
        "updatedAt" to FieldValue.serverTimestamp()
    )

    private fun serializePlans(plans: List<GoalPlan>): List<Map<String, Any>> =
        plans.map { plan ->
            mapOf(
                "id" to plan.id,
                "title" to plan.title,
                "status" to plan.status,
                "contributionValue" to plan.contributionValue,
                "subplans" to plan.subplans.map { sub ->
                    mapOf(
                        "id" to sub.id,
                        "title" to sub.title,
                        "tasks" to sub.tasks.map { task ->
                            mapOf(
                                "id" to task.id,
                                "title" to task.title,
                                "done" to task.done
                            )
                        }
                    )
                }
            )
        }
}
