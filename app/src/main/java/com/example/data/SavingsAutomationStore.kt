package com.example.data

import android.content.Context
import com.example.model.SavingsAutomationConfig
import com.example.model.SurplusAllocationStrategy
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

class SavingsAutomationStore(
    context: Context,
    private val userId: String
) {
    private val prefs = context.applicationContext.getSharedPreferences(
        "stride_savings_automation_${userId.ifBlank { "default" }}",
        Context.MODE_PRIVATE
    )

    private val _configFlow = MutableStateFlow(loadConfig())
    val configFlow: StateFlow<SavingsAutomationConfig> = _configFlow.asStateFlow()

    private fun loadConfig(): SavingsAutomationConfig {
        val enabled = prefs.getBoolean(KEY_AUTO_ENABLED, false)
        val percent = prefs.getInt(KEY_PERCENT, 50).coerceIn(10, 100)
        val strategy = SurplusAllocationStrategy.fromId(prefs.getString(KEY_STRATEGY, null))
        val targetGoalId = prefs.getString(KEY_TARGET_GOAL_ID, null)?.takeIf { it.isNotBlank() }
        val lastMonth = prefs.getString(KEY_LAST_AUTO_MONTH, "") ?: ""
        val celebrated = prefs.getStringSet(KEY_CELEBRATED_MILESTONES, emptySet())?.toSet() ?: emptySet()
        return SavingsAutomationConfig(
            autoAllocateEnabled = enabled,
            surplusAllocationPercent = percent,
            strategy = strategy,
            targetGoalId = targetGoalId,
            lastAutoAllocatedMonth = lastMonth,
            celebratedMilestones = celebrated
        )
    }

    fun updateRules(
        autoAllocateEnabled: Boolean,
        surplusAllocationPercent: Int,
        strategy: SurplusAllocationStrategy,
        targetGoalId: String?
    ) {
        prefs.edit()
            .putBoolean(KEY_AUTO_ENABLED, autoAllocateEnabled)
            .putInt(KEY_PERCENT, surplusAllocationPercent.coerceIn(10, 100))
            .putString(KEY_STRATEGY, strategy.id)
            .putString(KEY_TARGET_GOAL_ID, targetGoalId ?: "")
            .apply()
        _configFlow.value = loadConfig()
    }

    fun markAutoAllocatedMonth(monthKey: String) {
        prefs.edit()
            .putString(KEY_LAST_AUTO_MONTH, monthKey)
            .apply()
        _configFlow.value = loadConfig()
    }

    fun recordCelebratedMilestone(goalId: String, milestonePercent: Int) {
        val current = prefs.getStringSet(KEY_CELEBRATED_MILESTONES, emptySet())?.toMutableSet() ?: mutableSetOf()
        current.add("${goalId}_$milestonePercent")
        prefs.edit()
            .putStringSet(KEY_CELEBRATED_MILESTONES, current)
            .apply()
        _configFlow.value = loadConfig()
    }

    fun hasCelebrated(goalId: String, milestonePercent: Int): Boolean {
        return "${goalId}_$milestonePercent" in _configFlow.value.celebratedMilestones
    }

    private companion object {
        const val KEY_AUTO_ENABLED = "auto_allocate_enabled"
        const val KEY_PERCENT = "surplus_percent"
        const val KEY_STRATEGY = "allocation_strategy"
        const val KEY_TARGET_GOAL_ID = "target_goal_id"
        const val KEY_LAST_AUTO_MONTH = "last_auto_month"
        const val KEY_CELEBRATED_MILESTONES = "celebrated_milestones"
    }
}
