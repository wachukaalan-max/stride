package com.example.model

enum class SurplusAllocationStrategy(
    val id: String,
    val title: String,
    val subtitle: String
) {
    PRIORITY_WEIGHTED("priority_weighted", "Priority First", "High-priority & nearest-deadline goals get larger shares"),
    PROPORTIONAL_NEED("proportional_need", "By Need", "Allocates proportionally to remaining target balance"),
    EQUAL_SPLIT("equal_split", "Equal Split", "Splits monthly budget surplus evenly across active goals");

    companion object {
        fun fromId(raw: String?): SurplusAllocationStrategy =
            entries.firstOrNull { it.id == raw } ?: PRIORITY_WEIGHTED
    }
}

data class SavingsAutomationConfig(
    val autoAllocateEnabled: Boolean = false,
    val surplusAllocationPercent: Int = 50,
    val strategy: SurplusAllocationStrategy = SurplusAllocationStrategy.PRIORITY_WEIGHTED,
    val targetGoalId: String? = null,
    val lastAutoAllocatedMonth: String = "",
    val celebratedMilestones: Set<String> = emptySet()
)

data class BudgetCategorySurplus(
    val category: String,
    val limitCents: Long,
    val spentCents: Long,
    val surplusCents: Long
)

data class GoalSurplusAllocationPreview(
    val goal: LivingGoal,
    val allocatedCents: Long,
    val projectedPercentAfter: Int,
    val willTriggerMilestone: Int?
)

data class MilestoneCelebrationEvent(
    val id: String,
    val goalTitle: String,
    val milestonePercent: Int,
    val currentAmountCents: Long,
    val targetAmountCents: Long,
    val depositAmountCents: Long,
    val sourceLabel: String
)

data class SavingsGoalTrackerSummary(
    val savingsGoals: List<LivingGoal>,
    val totalSavedCents: Long,
    val totalTargetCents: Long,
    val overallProgressPercent: Int,
    val totalBudgetLimitCents: Long,
    val totalBudgetSpentCents: Long,
    val grossBudgetSurplusCents: Long,
    val alreadyAllocatedThisMonthCents: Long,
    val availableSurplusCents: Long,
    val plannedSweepTotalCents: Long,
    val categorySurpluses: List<BudgetCategorySurplus>,
    val plannedAllocations: List<GoalSurplusAllocationPreview>,
    val config: SavingsAutomationConfig
) {
    companion object {
        val MILESTONES = listOf(25, 50, 75, 100)
    }
}

object SavingsSurplusAllocator {

    fun milestonesReached(progressPercent: Int): List<Int> =
        SavingsGoalTrackerSummary.MILESTONES.filter { progressPercent >= it }

    fun nextMilestone(progressPercent: Int): Int? =
        SavingsGoalTrackerSummary.MILESTONES.firstOrNull { progressPercent < it }

    fun highestCrossedMilestone(beforePercent: Int, afterPercent: Int): Int? =
        SavingsGoalTrackerSummary.MILESTONES.lastOrNull { m -> beforePercent < m && afterPercent >= m }

    fun buildSummary(
        goals: List<LivingGoal>,
        budgets: List<BudgetCategory>,
        spendByCategory: Map<String, Long>,
        monthTransactions: List<MoneyTransaction>,
        config: SavingsAutomationConfig
    ): SavingsGoalTrackerSummary {
        // Dedicated tracker focuses on monetary goals (non-percentage currency targets)
        val monetaryGoals = goals
            .filter { !it.numericUnit && it.targetValue > 0L }
            .sortedWith(
                compareByDescending<LivingGoal> { it.status == "Active" }
                    .thenBy {
                        when (it.priority) {
                            "High" -> 0
                            "Medium" -> 1
                            else -> 2
                        }
                    }
                    .thenBy { it.deadlineIso }
            )

        val totalSaved = monetaryGoals.sumOf { it.currentValue.coerceAtLeast(0L) }
        val totalTarget = monetaryGoals.sumOf { it.targetValue.coerceAtLeast(1L) }
        val overallPct = if (totalTarget > 0L) ((totalSaved * 100L) / totalTarget).toInt().coerceIn(0, 100) else 0

        val categorySurpluses = budgets.mapNotNull { b ->
            val spent = spendByCategory[b.category] ?: 0L
            val surplus = (b.limitCents - spent).coerceAtLeast(0L)
            if (surplus > 0L) {
                BudgetCategorySurplus(
                    category = b.category,
                    limitCents = b.limitCents,
                    spentCents = spent,
                    surplusCents = surplus
                )
            } else null
        }.sortedByDescending { it.surplusCents }

        val totalLimit = budgets.sumOf { it.limitCents }
        val totalSpent = budgets.sumOf { spendByCategory[it.category] ?: 0L }
        val grossSurplus = (totalLimit - totalSpent).coerceAtLeast(0L)
        val allocatedThisMonth = monthTransactions
            .filter { it.txType == "savings" && it.category.equals("Surplus Allocation", ignoreCase = true) }
            .sumOf { it.amountCents }
        val availableSurplus = (grossSurplus - allocatedThisMonth).coerceAtLeast(0L)

        val activeNeedGoals = monetaryGoals.filter { it.status != "Completed" && it.currentValue < it.targetValue }
        val targetPool = if (!config.targetGoalId.isNullOrBlank()) {
            activeNeedGoals.filter { it.id == config.targetGoalId }.ifEmpty { activeNeedGoals }
        } else {
            activeNeedGoals
        }

        val desiredSweep = ((availableSurplus * config.surplusAllocationPercent.coerceIn(1, 100)) / 100L)
        val totalRemainingNeed = targetPool.sumOf { (it.targetValue - it.currentValue).coerceAtLeast(0L) }
        val cappedSweep = desiredSweep.coerceAtMost(totalRemainingNeed)

        val allocations = distributeSweep(
            sweepCents = cappedSweep,
            goals = targetPool,
            strategy = config.strategy
        )

        return SavingsGoalTrackerSummary(
            savingsGoals = monetaryGoals,
            totalSavedCents = totalSaved,
            totalTargetCents = totalTarget,
            overallProgressPercent = overallPct,
            totalBudgetLimitCents = totalLimit,
            totalBudgetSpentCents = totalSpent,
            grossBudgetSurplusCents = grossSurplus,
            alreadyAllocatedThisMonthCents = allocatedThisMonth,
            availableSurplusCents = availableSurplus,
            plannedSweepTotalCents = allocations.sumOf { it.allocatedCents },
            categorySurpluses = categorySurpluses,
            plannedAllocations = allocations,
            config = config
        )
    }

    private fun distributeSweep(
        sweepCents: Long,
        goals: List<LivingGoal>,
        strategy: SurplusAllocationStrategy
    ): List<GoalSurplusAllocationPreview> {
        if (sweepCents <= 0L || goals.isEmpty()) return emptyList()

        val remainingById = goals.associate { it.id to (it.targetValue - it.currentValue).coerceAtLeast(0L) }
            .toMutableMap()
        val allocatedById = goals.associate { it.id to 0L }.toMutableMap()

        var pool = sweepCents
        var safety = 0
        while (pool > 0L && safety < 5) {
            safety++
            val eligible = goals.filter { (remainingById[it.id] ?: 0L) > 0L }
            if (eligible.isEmpty()) break

            val weights: List<Pair<LivingGoal, Double>> = when (strategy) {
                SurplusAllocationStrategy.PRIORITY_WEIGHTED -> eligible.map { g ->
                    val w = when (g.priority) {
                        "High" -> 3.0
                        "Medium" -> 2.0
                        else -> 1.0
                    }
                    g to w
                }
                SurplusAllocationStrategy.PROPORTIONAL_NEED -> eligible.map { g ->
                    g to (remainingById[g.id] ?: 1L).toDouble().coerceAtLeast(1.0)
                }
                SurplusAllocationStrategy.EQUAL_SPLIT -> eligible.map { g -> g to 1.0 }
            }

            val totalWeight = weights.sumOf { it.second }.coerceAtLeast(1.0)
            var distributedThisRound = 0L

            weights.forEachIndexed { idx, (goal, w) ->
                if (pool <= 0L) return@forEachIndexed
                val rem = remainingById[goal.id] ?: 0L
                if (rem <= 0L) return@forEachIndexed
                val rawShare = if (idx == weights.lastIndex) {
                    pool
                } else {
                    ((sweepCents.toDouble() * (w / totalWeight)).toLong()).coerceAtMost(pool)
                }
                val actualAdd = rawShare.coerceAtMost(rem).coerceAtMost(pool)
                if (actualAdd > 0L) {
                    allocatedById[goal.id] = (allocatedById[goal.id] ?: 0L) + actualAdd
                    remainingById[goal.id] = rem - actualAdd
                    pool -= actualAdd
                    distributedThisRound += actualAdd
                }
            }
            if (distributedThisRound == 0L) break
        }

        return goals.mapNotNull { g ->
            val add = allocatedById[g.id] ?: 0L
            if (add <= 0L) null
            else {
                val beforePct = g.progressPercent
                val afterPct = if (g.targetValue > 0L) {
                    (((g.currentValue + add) * 100L) / g.targetValue).toInt().coerceIn(0, 100)
                } else 0
                GoalSurplusAllocationPreview(
                    goal = g,
                    allocatedCents = add,
                    projectedPercentAfter = afterPct,
                    willTriggerMilestone = highestCrossedMilestone(beforePct, afterPct)
                )
            }
        }
    }
}
