package com.example.data

import android.content.Context
import androidx.room.withTransaction
import com.example.model.SurplusAllocationStrategy
import org.json.JSONArray
import org.json.JSONObject
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale

object DemoAccountSeeder {

    suspend fun ensureDemoSeeded(context: Context, forceReset: Boolean = false) {
        val db = StrideLocalDatabase.getInstance(context)
        val dao = db.strideLocalDao()
        val uid = LocalAuthManager.DEMO_UID

        if (!forceReset && dao.getProfileOnce(uid) != null) {
            return
        }

        val now = System.currentTimeMillis()
        val dateFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val monthFmt = SimpleDateFormat("MMM", Locale.US)
        val cal = Calendar.getInstance()

        fun daysAgoIso(days: Int): String {
            val c = Calendar.getInstance()
            c.add(Calendar.DAY_OF_YEAR, -days)
            return dateFmt.format(c.time)
        }

        fun monthLabelAgo(monthsAgo: Int): String {
            val c = Calendar.getInstance()
            c.add(Calendar.MONTH, -monthsAgo)
            return monthFmt.format(c.time)
        }

        val todayIso = dateFmt.format(Date())
        val dayOfMonth = cal.get(Calendar.DAY_OF_MONTH).coerceAtLeast(1)
        fun currentMonthDayIso(targetDayOffsetFromStart: Int): String {
            val clampedDay = targetDayOffsetFromStart.coerceIn(1, dayOfMonth)
            val c = Calendar.getInstance()
            c.set(Calendar.DAY_OF_MONTH, clampedDay)
            return dateFmt.format(c.time)
        }

        db.withTransaction {
            if (forceReset) {
                dao.clearProfilesForUser(uid)
                dao.clearAccountsForUser(uid)
                dao.clearAssetsForUser(uid)
                dao.clearLiabilitiesForUser(uid)
                dao.clearBudgetsForUser(uid)
                dao.clearTransactionsForUser(uid)
                dao.clearGoalsForUser(uid)
                dao.clearHabitsForUser(uid)
                dao.clearNetWorthHistoryForUser(uid)
                dao.clearAiMessagesForUser(uid)
            }

            // 1. Profile
            dao.upsertProfile(
                LocalProfileEntity(
                    userId = uid,
                    displayName = LocalAuthManager.DEMO_DISPLAY_NAME,
                    baseCurrency = "KES",
                    displayCurrency = "KES",
                    hideBalances = false,
                    graphStyle = "gradient_spline",
                    timeframe = "1M",
                    onboardingCompleted = true
                )
            )

            // 2. Accounts (Total liquid cash = 846,500 KES = 84,650,000 cents)
            val mpesaId = "demo_acc_mpesa"
            val kcbId = "demo_acc_kcb"
            val mmfId = "demo_acc_mmf"
            dao.upsertAccount(
                LocalAccountEntity(
                    id = mpesaId,
                    userId = uid,
                    name = "M-PESA Personal",
                    accountType = "Mobile Money",
                    balanceCents = 8_450_000L
                )
            )
            dao.upsertAccount(
                LocalAccountEntity(
                    id = kcbId,
                    userId = uid,
                    name = "KCB Advantage",
                    accountType = "Bank Account",
                    balanceCents = 31_200_000L
                )
            )
            dao.upsertAccount(
                LocalAccountEntity(
                    id = mmfId,
                    userId = uid,
                    name = "Ziidi Money Market",
                    accountType = "Investment",
                    balanceCents = 45_000_000L
                )
            )

            // 3. Long-term Assets (1,100,000 KES)
            dao.upsertAsset(
                LocalAssetEntity(
                    id = "demo_asset_nse",
                    userId = uid,
                    name = "NSE Blue-Chip Portfolio",
                    category = "Equities",
                    valueCents = 62_000_000L
                )
            )
            dao.upsertAsset(
                LocalAssetEntity(
                    id = "demo_asset_sacco",
                    userId = uid,
                    name = "Stima Sacco Share Capital",
                    category = "SACCO",
                    valueCents = 48_000_000L
                )
            )

            // 4. Liabilities (145,000 KES)
            dao.upsertLiability(
                LocalLiabilityEntity(
                    id = "demo_liab_1",
                    userId = uid,
                    name = "Equipment Financing",
                    category = "Credit",
                    balanceCents = 14_500_000L
                )
            )

            // 5. Budgets
            dao.upsertBudget(LocalBudgetEntity("demo_bud_food", uid, "Food", 2_500_000L))
            dao.upsertBudget(LocalBudgetEntity("demo_bud_transport", uid, "Transport", 1_400_000L))
            dao.upsertBudget(LocalBudgetEntity("demo_bud_utilities", uid, "Utilities", 1_200_000L))
            dao.upsertBudget(LocalBudgetEntity("demo_bud_shopping", uid, "Shopping", 1_800_000L))
            dao.upsertBudget(LocalBudgetEntity("demo_bud_ent", uid, "Entertainment", 1_000_000L))

            // 6. Current-month Transactions (shows healthy monthly surplus + Food alert ~86%)
            val txs = listOf(
                LocalTransactionEntity(
                    id = "demo_tx_1",
                    userId = uid,
                    title = "Product Consulting Retainer",
                    amountCents = 24_500_000L,
                    txType = "income",
                    category = "Salary",
                    accountId = kcbId,
                    dateIso = currentMonthDayIso(1),
                    createdAtMs = now - 86_400_000L * 8
                ),
                LocalTransactionEntity(
                    id = "demo_tx_2",
                    userId = uid,
                    title = "Freelance UI Sprint Payout",
                    amountCents = 4_800_000L,
                    txType = "income",
                    category = "Side Hustle",
                    accountId = mpesaId,
                    dateIso = currentMonthDayIso(3),
                    createdAtMs = now - 86_400_000L * 6
                ),
                LocalTransactionEntity(
                    id = "demo_tx_3",
                    userId = uid,
                    title = "Auto-Transfer to Ziidi MMF",
                    amountCents = 4_500_000L,
                    txType = "savings",
                    category = "Savings",
                    accountId = mmfId,
                    dateIso = currentMonthDayIso(4),
                    createdAtMs = now - 86_400_000L * 5
                ),
                LocalTransactionEntity(
                    id = "demo_tx_4",
                    userId = uid,
                    title = "Naivas Fresh Market",
                    amountCents = 1_380_000L,
                    txType = "expense",
                    category = "Food",
                    accountId = mpesaId,
                    dateIso = currentMonthDayIso(5),
                    createdAtMs = now - 86_400_000L * 4
                ),
                LocalTransactionEntity(
                    id = "demo_tx_5",
                    userId = uid,
                    title = "Java House Espresso & Lunch",
                    amountCents = 770_000L,
                    txType = "expense",
                    category = "Food",
                    accountId = mpesaId,
                    dateIso = todayIso,
                    createdAtMs = now - 3_600_000L * 3
                ),
                LocalTransactionEntity(
                    id = "demo_tx_6",
                    userId = uid,
                    title = "TotalEnergies Fuel & Uber",
                    amountCents = 820_000L,
                    txType = "expense",
                    category = "Transport",
                    accountId = mpesaId,
                    dateIso = daysAgoIso(2),
                    createdAtMs = now - 86_400_000L * 2
                ),
                LocalTransactionEntity(
                    id = "demo_tx_7",
                    userId = uid,
                    title = "Kenya Power & Safaricom Fibre",
                    amountCents = 910_000L,
                    txType = "expense",
                    category = "Utilities",
                    accountId = mpesaId,
                    dateIso = daysAgoIso(3),
                    createdAtMs = now - 86_400_000L * 3
                ),
                LocalTransactionEntity(
                    id = "demo_tx_8",
                    userId = uid,
                    title = "Westgate Tech Accessories",
                    amountCents = 950_000L,
                    txType = "expense",
                    category = "Shopping",
                    accountId = kcbId,
                    dateIso = daysAgoIso(1),
                    createdAtMs = now - 86_400_000L * 1
                ),
                LocalTransactionEntity(
                    id = "demo_tx_9",
                    userId = uid,
                    title = "IMAX Cinema & Dinner",
                    amountCents = 480_000L,
                    txType = "expense",
                    category = "Entertainment",
                    accountId = mpesaId,
                    dateIso = daysAgoIso(1),
                    createdAtMs = now - 3_600_000L * 14
                )
            )
            txs.forEach { dao.insertTransaction(it) }

            // 7. 2027 Living Goals (Savings + Fitness)
            val emergencyPlansJson = JSONArray().apply {
                put(JSONObject().apply {
                    put("id", "plan_mmf")
                    put("title", "Automated Ziidi MMF Sweeps")
                    put("status", "Active")
                    put("contributionValue", 45_000_000L)
                    put("subplans", JSONArray().apply {
                        put(JSONObject().apply {
                            put("id", "sp_1")
                            put("title", "Monthly Salary Allocation")
                            put("tasks", JSONArray().apply {
                                put(JSONObject().apply {
                                    put("id", "t_1")
                                    put("title", "Set 40% monthly surplus rule")
                                    put("done", true)
                                })
                                put(JSONObject().apply {
                                    put("id", "t_2")
                                    put("title", "Reach KSh 750,000 milestone")
                                    put("done", false)
                                })
                            })
                        })
                    })
                })
            }.toString()

            dao.upsertGoal(
                LocalGoalEntity(
                    id = "demo_goal_emergency",
                    userId = uid,
                    title = "Build KSh 1,000,000 Emergency Fund",
                    description = "12-month liquidity runway in high-yield MMF",
                    category = "Financial",
                    priority = "High",
                    deadlineIso = "2027-12-31",
                    targetValue = 100_000_000L,
                    currentValue = 68_500_000L,
                    expectedValue = 60_000_000L,
                    numericUnit = false,
                    unitLabel = "",
                    status = "Active",
                    plansJson = emergencyPlansJson,
                    historyJson = JSONArray(
                        listOf(
                            "Seeded initial KSh 450,000 MMF vault",
                            "Allocated KSh 45,000 monthly surplus"
                        )
                    ).toString()
                )
            )

            dao.upsertGoal(
                LocalGoalEntity(
                    id = "demo_goal_studio",
                    userId = uid,
                    title = "MacBook Studio Upgrade Fund",
                    description = "Dedicated hardware & workstation reserve",
                    category = "Savings",
                    priority = "Medium",
                    deadlineIso = "2027-09-30",
                    targetValue = 28_000_000L,
                    currentValue = 19_600_000L,
                    expectedValue = 16_000_000L,
                    numericUnit = false,
                    unitLabel = "",
                    status = "Active",
                    plansJson = "[]",
                    historyJson = JSONArray(listOf("70% funded via consulting side-income")).toString()
                )
            )

            dao.upsertGoal(
                LocalGoalEntity(
                    id = "demo_goal_run",
                    userId = uid,
                    title = "Run 600 km in 2027",
                    description = "Consistent endurance training 4x per week",
                    category = "Health",
                    priority = "High",
                    deadlineIso = "2027-12-31",
                    targetValue = 600L,
                    currentValue = 342L,
                    expectedValue = 310L,
                    numericUnit = true,
                    unitLabel = "km",
                    status = "Active",
                    plansJson = "[]",
                    historyJson = JSONArray(listOf("Logged 342 km YTD")).toString()
                )
            )

            // 8. Habits with rich heatmap completion dates over the past 21 days
            val runDates = (1..14).map { daysAgoIso(it) } + listOf(16, 17, 19, 20).map { daysAgoIso(it) }
            val deepWorkDates = (0..17).map { daysAgoIso(it) }
            val zeroSpendDates = (1..9).map { daysAgoIso(it) } + listOf(12, 13, 15, 18).map { daysAgoIso(it) }
            val readDates = (0..5).map { daysAgoIso(it) } + listOf(8, 9, 11, 14, 15).map { daysAgoIso(it) }

            dao.upsertHabit(
                LocalHabitEntity(
                    id = "demo_hab_run",
                    userId = uid,
                    title = "Morning 5km Run & Mobility",
                    routine = "Morning",
                    streak = 14L,
                    completedDatesJson = JSONArray(runDates.distinct()).toString()
                )
            )
            dao.upsertHabit(
                LocalHabitEntity(
                    id = "demo_hab_deep",
                    userId = uid,
                    title = "Deep Work 90m Sprint",
                    routine = "Morning",
                    streak = 18L,
                    completedDatesJson = JSONArray(deepWorkDates.distinct()).toString()
                )
            )
            dao.upsertHabit(
                LocalHabitEntity(
                    id = "demo_hab_spend",
                    userId = uid,
                    title = "Zero Impulse Spend Audit",
                    routine = "Evening",
                    streak = 9L,
                    completedDatesJson = JSONArray(zeroSpendDates.distinct()).toString()
                )
            )
            dao.upsertHabit(
                LocalHabitEntity(
                    id = "demo_hab_read",
                    userId = uid,
                    title = "Read 20 Pages Strategy / Tech",
                    routine = "Night",
                    streak = 6L,
                    completedDatesJson = JSONArray(readDates.distinct()).toString()
                )
            )

            // 9. Net Worth History (6-month upward curve)
            val nwCurve = listOf(
                Triple(5, 1_420_000_00L, 195_000_00L),
                Triple(4, 1_515_000_00L, 185_000_00L),
                Triple(3, 1_610_000_00L, 175_000_00L),
                Triple(2, 1_725_000_00L, 165_000_00L),
                Triple(1, 1_830_000_00L, 155_000_00L),
                Triple(0, 1_946_500_00L, 145_000_00L)
            )
            nwCurve.forEachIndexed { idx, (mAgo, assetsC, liabC) ->
                dao.insertNetWorthPoint(
                    LocalNetWorthPointEntity(
                        id = "demo_nw_$idx",
                        userId = uid,
                        label = monthLabelAgo(mAgo),
                        assetsCents = assetsC,
                        liabilitiesCents = liabC,
                        netWorthCents = assetsC - liabC,
                        orderIndex = idx.toLong()
                    )
                )
            }

            // 10. Starter Stride AI Welcome Conversation
            dao.insertAiMessage(
                LocalAiMessageEntity(
                    id = "demo_ai_1",
                    userId = uid,
                    role = "assistant",
                    text = "Welcome to your STRIDE 2027 Demo Vault. Your net worth stands at KSh 1,801,500 with a strong monthly savings rate. Try /decide, /sort, /docs, or /match right here, or switch Live Wallpapers from the top header.",
                    usedSearch = false,
                    usedDeepThinking = false,
                    createdAtMs = now - 60_000L
                )
            )
        }

        // Pre-configure Savings Surplus Automation store for Demo account
        SavingsAutomationStore(context, uid).updateRules(
            autoAllocateEnabled = true,
            surplusAllocationPercent = 40,
            strategy = SurplusAllocationStrategy.PRIORITY_WEIGHTED,
            targetGoalId = "demo_goal_emergency"
        )
    }
}
