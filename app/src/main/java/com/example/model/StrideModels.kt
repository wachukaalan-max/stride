package com.example.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class StrideCurrency(
    val code: String,
    val symbol: String,
    val displayName: String,
    val decimals: Int,
    val fallbackRateFromKes: Double
) {
    KES("KES", "KSh", "Kenyan Shilling", 0, 1.0),
    USD("USD", "$", "US Dollar", 2, 0.00775),
    GBP("GBP", "£", "British Pound", 2, 0.00612),
    JPY("JPY", "¥", "Japanese Yen", 0, 1.18),
    ZAR("ZAR", "R", "South African Rand", 2, 0.141);

    companion object {
        fun fromCode(raw: String?): StrideCurrency =
            entries.firstOrNull { it.code.equals(raw, ignoreCase = true) } ?: KES
    }
}

enum class WealthGraphStyle(
    val id: String,
    val title: String,
    val subtitle: String
) {
    GRADIENT_SPLINE("gradient_spline", "Gradient Spline", "Multi-color glowing curve"),
    WAVE_OVERLAP("wave_overlap", "Overlapping Waves", "Dual translucent area curves"),
    MULTI_GLOW("multi_glow", "Multi-Line Glow", "3-series wealth comparison"),
    STACKED_CAPSULE("stacked_capsule", "Stacked Capsule Bars", "Rounded pill bar stacks"),
    RADIAL_RINGS("radial_rings", "Concentric Rings", "Multi-ring arc gauges"),
    NEON_ZIGZAG("neon_zigzag", "Dual Pulse Zig-Zag", "Sharp angular pulse lines");

    companion object {
        fun fromId(raw: String?): WealthGraphStyle =
            entries.firstOrNull { it.id == raw } ?: GRADIENT_SPLINE
    }
}

enum class TimeframeOption(val code: String) {
    W1("1W"),
    M1("1M"),
    M3("3M"),
    Y1("1Y");

    companion object {
        fun fromCode(raw: String?): TimeframeOption =
            entries.firstOrNull { it.code == raw } ?: M1
    }
}

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val baseCurrency: String = "KES",
    val displayCurrency: String = "KES",
    val hideBalances: Boolean = false,
    val graphStyle: String = "gradient_spline",
    val timeframe: String = "1M",
    val onboardingCompleted: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FinancialAccount(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val accountType: String = "Mobile Money",
    val balanceCents: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AssetItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = "Equipment",
    val valueCents: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LiabilityItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val name: String = "",
    val category: String = "Loan",
    val balanceCents: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class BudgetCategory(
    @DocumentId val id: String = "",
    val userId: String = "",
    val category: String = "",
    val limitCents: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MoneyTransaction(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val amountCents: Long = 0L,
    val txType: String = "expense",
    val category: String = "Food",
    val accountId: String = "",
    val dateIso: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class GoalTask(
    val id: String = "",
    val title: String = "",
    val done: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class GoalSubplan(
    val id: String = "",
    val title: String = "",
    val tasks: List<GoalTask> = emptyList()
)

@Keep
@IgnoreExtraProperties
data class GoalPlan(
    val id: String = "",
    val title: String = "",
    val status: String = "Active",
    val contributionValue: Long = 0L,
    val subplans: List<GoalSubplan> = emptyList()
)

@Keep
@IgnoreExtraProperties
data class LivingGoal(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val description: String = "",
    val category: String = "Financial",
    val priority: String = "High",
    val deadlineIso: String = "2027-12-31",
    val targetValue: Long = 100L,
    val currentValue: Long = 0L,
    val expectedValue: Long = 0L,
    val numericUnit: Boolean = false,
    val unitLabel: String = "",
    val status: String = "Active",
    val plans: List<GoalPlan> = emptyList(),
    val history: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    val progressPercent: Int
        get() = if (targetValue <= 0L) 0 else ((currentValue * 100L) / targetValue).toInt().coerceIn(0, 100)

    val expectedPercent: Int
        get() = if (targetValue <= 0L) 0 else ((expectedValue * 100L) / targetValue).toInt().coerceIn(0, 100)

    val paceDeltaPercent: Int
        get() = progressPercent - expectedPercent
}

@Keep
@IgnoreExtraProperties
data class HabitItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val routine: String = "Morning",
    val streak: Long = 0L,
    val completedDates: List<String> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class NetWorthPoint(
    @DocumentId val id: String = "",
    val userId: String = "",
    val label: String = "",
    val assetsCents: Long = 0L,
    val liabilitiesCents: Long = 0L,
    val netWorthCents: Long = 0L,
    val orderIndex: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class AiMessageRecord(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "assistant",
    val text: String = "",
    val usedSearch: Boolean = false,
    val usedDeepThinking: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
)

data class MomentumPillar(
    val id: String,
    val title: String,
    val actualPercent: Int,
    val expectedPercent: Int,
    val statusLabel: String,
    val issueSummary: String,
    val remedyAction: String
) {
    val deltaPercent: Int get() = actualPercent - expectedPercent
}

data class StrideAlert(
    val id: String,
    val title: String,
    val message: String,
    val severity: AlertSeverity
)

enum class AlertSeverity { WARNING, INFO, SUCCESS }

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}
