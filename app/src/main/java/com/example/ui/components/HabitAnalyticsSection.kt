package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.TrendingUp
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CalendarMonth
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.HabitCoachRecommendation
import com.example.model.HabitAnalyticsCalculator
import com.example.model.HabitAnalyticsSummary
import com.example.model.HabitHeatmapDay
import com.example.model.HabitItem
import com.example.model.UiState
import com.example.ui.theme.StrideColors
import com.example.viewmodel.StrideDashboardData

@Composable
fun HabitAnalyticsDashboard(
    data: StrideDashboardData,
    coachingState: UiState<HabitCoachRecommendation>?,
    onToggleHabitForDate: (HabitItem, String) -> Unit,
    onRequestAiCoaching: (HabitAnalyticsSummary) -> Unit,
    onOpenStrideAiChat: () -> Unit
) {
    var selectedHabitId by remember(data.habits) {
        mutableStateOf<String?>(null)
    }
    var inspectedDateIso by remember(data.todayIso) {
        mutableStateOf(data.todayIso)
    }

    val analytics = remember(data.habits, data.todayIso, selectedHabitId) {
        HabitAnalyticsCalculator.calculate(
            habits = data.habits,
            todayIso = data.todayIso,
            selectedHabitId = selectedHabitId,
            weekCount = 10
        )
    }

    val inspectedDay = remember(analytics, inspectedDateIso) {
        analytics.heatmapWeeks.flatten().firstOrNull { it.dateIso == inspectedDateIso }
            ?: analytics.heatmapWeeks.flatten().lastOrNull { !it.isFuture }
    }

    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        // 1. Streak Analytics + Weekly Consistency Card
        StreakAndConsistencyCard(analytics = analytics)

        // 2. 10-Week Habit Completion Heatmap Card
        HabitCompletionHeatmapCard(
            habits = data.habits,
            selectedHabitId = selectedHabitId,
            onSelectHabitId = { selectedHabitId = it },
            analytics = analytics,
            inspectedDay = inspectedDay,
            onInspectDay = { day ->
                if (!day.isFuture) inspectedDateIso = day.dateIso
            },
            onToggleHabitForDate = onToggleHabitForDate
        )

        // 3. Gemini AI Habit Coach Recommendations
        GeminiHabitCoachCard(
            habitCount = data.habits.size,
            analytics = analytics,
            coachingState = coachingState,
            onGenerateCoaching = { onRequestAiCoaching(analytics) },
            onOpenAiChat = onOpenStrideAiChat
        )
    }
}

@Composable
private fun StreakAndConsistencyCard(analytics: HabitAnalyticsSummary) {
    val trendPositive = analytics.weeklyTrendDelta >= 0
    val trendColor = if (trendPositive) StrideColors.StrideEmerald else StrideColors.WarningAmber

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("habit_streak_analytics_card"),
        highlightBorder = true
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "STREAK & CONSISTENCY ANALYTICS",
                        style = MaterialTheme.typography.labelSmall,
                        color = StrideColors.StrideEmerald
                    )
                    Text(
                        text = "Weekly Momentum: ${analytics.thisWeekScorePercent}%",
                        style = MaterialTheme.typography.titleMedium,
                        color = StrideColors.TextPrimary
                    )
                }
                StatusPill(
                    text = if (trendPositive) "+${analytics.weeklyTrendDelta}% vs last wk" else "${analytics.weeklyTrendDelta}% vs last wk",
                    color = trendColor
                )
            }

            // 4 KPI Sub-Cards
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AnalyticsMetricTile(
                    label = "Current",
                    value = "${analytics.currentActiveStreakDays}d",
                    accent = StrideColors.StrideEmerald,
                    modifier = Modifier.weight(1f)
                )
                AnalyticsMetricTile(
                    label = "Best",
                    value = "${analytics.longestStreakDays}d",
                    accent = StrideColors.WarningAmber,
                    modifier = Modifier.weight(1f)
                )
                AnalyticsMetricTile(
                    label = "Perfect",
                    value = "${analytics.perfectDaysCount}d",
                    accent = StrideColors.InflowCyan,
                    modifier = Modifier.weight(1f)
                )
                AnalyticsMetricTile(
                    label = "Check-Ins",
                    value = "${analytics.totalCheckIns90d}",
                    accent = StrideColors.StrideMint,
                    modifier = Modifier.weight(1f)
                )
            }

            // 5-Week Consistency Score Bars
            LiquidSubCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.TrendingUp,
                                contentDescription = null,
                                tint = StrideColors.StrideEmerald,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Weekly Consistency Scores",
                                style = MaterialTheme.typography.titleSmall,
                                color = StrideColors.TextPrimary
                            )
                        }
                        Text(
                            text = "Last 5 Weeks",
                            style = MaterialTheme.typography.labelSmall,
                            color = StrideColors.TextMuted
                        )
                    }

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(104.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.Bottom
                    ) {
                        analytics.weeklyConsistency.forEachIndexed { idx, week ->
                            val isCurrent = idx == analytics.weeklyConsistency.lastIndex
                            val barFill by animateFloatAsState(
                                targetValue = (week.percent / 100f).coerceIn(0.06f, 1f),
                                animationSpec = tween(durationMillis = 500),
                                label = "week_bar_$idx"
                            )
                            val barColor = when {
                                week.percent >= 80 -> StrideColors.StrideEmerald
                                week.percent >= 50 -> StrideColors.InflowCyan
                                week.percent > 0 -> StrideColors.WarningAmber
                                else -> Color.White.copy(alpha = 0.14f)
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Bottom
                            ) {
                                Text(
                                    text = "${week.percent}%",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = if (isCurrent) StrideColors.StrideMint else StrideColors.TextSecondary,
                                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Box(
                                    modifier = Modifier
                                        .width(22.dp)
                                        .height(62.dp)
                                        .clip(RoundedCornerShape(8.dp))
                                        .background(Color.White.copy(alpha = 0.06f)),
                                    contentAlignment = Alignment.BottomCenter
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .fillMaxHeight(barFill)
                                            .clip(RoundedCornerShape(8.dp))
                                            .background(barColor)
                                    )
                                }
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = week.weekLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontSize = 10.sp,
                                    color = if (isCurrent) StrideColors.StrideEmerald else StrideColors.TextMuted,
                                    maxLines = 1
                                )
                            }
                        }
                    }

                    // Routine Breakdown Strip
                    if (analytics.routineStats.isNotEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            analytics.routineStats.forEach { stat ->
                                Box(
                                    modifier = Modifier
                                        .weight(1f)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(Color.White.copy(alpha = 0.05f))
                                        .padding(horizontal = 8.dp, vertical = 6.dp)
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Text(stat.routine, style = MaterialTheme.typography.labelSmall, color = StrideColors.TextSecondary)
                                            Text("${stat.weeklyRatePercent}%", style = MaterialTheme.typography.labelSmall, color = StrideColors.StrideEmerald)
                                        }
                                        Box(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(4.dp)
                                                .clip(CircleShape)
                                                .background(Color.White.copy(alpha = 0.08f))
                                        ) {
                                            Box(
                                                modifier = Modifier
                                                    .fillMaxWidth((stat.weeklyRatePercent / 100f).coerceIn(0f, 1f))
                                                    .fillMaxHeight()
                                                    .clip(CircleShape)
                                                    .background(StrideColors.StrideEmerald)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AnalyticsMetricTile(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    LiquidSubCard(
        modifier = modifier,
        cornerRadius = 14.dp,
        borderColor = accent.copy(alpha = 0.3f)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 6.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.ExtraBold,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = StrideColors.TextMuted,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun HabitCompletionHeatmapCard(
    habits: List<HabitItem>,
    selectedHabitId: String?,
    onSelectHabitId: (String?) -> Unit,
    analytics: HabitAnalyticsSummary,
    inspectedDay: HabitHeatmapDay?,
    onInspectDay: (HabitHeatmapDay) -> Unit,
    onToggleHabitForDate: (HabitItem, String) -> Unit
) {
    val weekdayLabels = listOf("M", "T", "W", "T", "F", "S", "S")

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("habit_heatmap_card")
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CalendarMonth,
                        contentDescription = null,
                        tint = StrideColors.StrideEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Column {
                        Text(
                            text = "COMPLETION HEATMAP",
                            style = MaterialTheme.typography.labelSmall,
                            color = StrideColors.StrideEmerald
                        )
                        Text(
                            text = "10-Week Daily Execution Matrix",
                            style = MaterialTheme.typography.titleSmall,
                            color = StrideColors.TextPrimary
                        )
                    }
                }

                // Intensity Legend
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text("Less", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = StrideColors.TextMuted)
                    listOf(0f, 0.35f, 0.7f, 1f).forEach { lvl ->
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(RoundedCornerShape(3.dp))
                                .background(heatmapCellColor(lvl, isFuture = false))
                        )
                    }
                    Text("More", style = MaterialTheme.typography.labelSmall, fontSize = 10.sp, color = StrideColors.TextMuted)
                }
            }

            // Scope filter chips: All Habits or individual habit
            if (habits.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val allSelected = selectedHabitId == null
                    HeatmapScopeChip(
                        label = "All Habits",
                        selected = allSelected,
                        onClick = { onSelectHabitId(null) }
                    )
                    habits.forEach { habit ->
                        HeatmapScopeChip(
                            label = habit.title,
                            selected = selectedHabitId == habit.id,
                            onClick = { onSelectHabitId(habit.id) }
                        )
                    }
                }
            }

            // 10-Week Matrix Grid (7 rows Mon..Sun x 10 week columns)
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Weekday rail labels
                Column(
                    modifier = Modifier.padding(top = 18.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    weekdayLabels.forEachIndexed { idx, lbl ->
                        Box(
                            modifier = Modifier.height(22.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = if (idx % 2 == 0) lbl else "",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = StrideColors.TextMuted
                            )
                        }
                    }
                }

                // 10 Week Columns
                Row(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    analytics.heatmapWeeks.forEachIndexed { weekIdx, weekDays ->
                        val prevMonth = analytics.heatmapWeeks.getOrNull(weekIdx - 1)?.firstOrNull()?.monthShort
                        val thisMonth = weekDays.firstOrNull()?.monthShort ?: ""
                        val showMonth = weekIdx == 0 || thisMonth != prevMonth

                        Column(
                            modifier = Modifier.weight(1f),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Text(
                                text = if (showMonth) thisMonth else "",
                                style = MaterialTheme.typography.labelSmall,
                                fontSize = 10.sp,
                                color = StrideColors.TextMuted,
                                maxLines = 1,
                                modifier = Modifier.height(14.dp)
                            )

                            weekDays.forEach { day ->
                                val isSelected = inspectedDay?.dateIso == day.dateIso
                                val cellColor by animateColorAsState(
                                    targetValue = heatmapCellColor(day.intensity, day.isFuture),
                                    animationSpec = tween(220),
                                    label = "heat_cell_${day.dateIso}"
                                )
                                val borderColor = when {
                                    isSelected -> StrideColors.StrideMint
                                    day.isToday -> StrideColors.StrideEmerald
                                    else -> Color.White.copy(alpha = if (day.isFuture) 0.03f else 0.08f)
                                }

                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(22.dp)
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(cellColor)
                                        .border(
                                            width = if (isSelected || day.isToday) 1.5.dp else 0.5.dp,
                                            color = borderColor,
                                            shape = RoundedCornerShape(5.dp)
                                        )
                                        .then(
                                            if (!day.isFuture) Modifier.clickable { onInspectDay(day) }
                                            else Modifier
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (day.isToday) {
                                        Box(
                                            modifier = Modifier
                                                .size(4.dp)
                                                .clip(CircleShape)
                                                .background(if (day.intensity >= 0.6f) StrideColors.AmoledBlack else StrideColors.StrideMint)
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Inspected Day Drill-down & Backfill Toggle Strip
            if (inspectedDay != null && habits.isNotEmpty()) {
                val pct = if (inspectedDay.totalHabits > 0) {
                    (inspectedDay.completedCount * 100) / inspectedDay.totalHabits
                } else 0
                LiquidSubCard(
                    modifier = Modifier.fillMaxWidth(),
                    cornerRadius = 14.dp,
                    borderColor = StrideColors.StrideEmerald.copy(alpha = 0.35f)
                ) {
                    Column(
                        modifier = Modifier.padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "${inspectedDay.weekdayShort}, ${inspectedDay.monthShort} ${inspectedDay.dayOfMonth}" +
                                    if (inspectedDay.isToday) " (Today)" else "",
                                style = MaterialTheme.typography.titleSmall,
                                color = StrideColors.TextPrimary
                            )
                            StatusPill(
                                text = "${inspectedDay.completedCount}/${inspectedDay.totalHabits} Done ($pct%)",
                                color = if (pct == 100) StrideColors.StrideEmerald else StrideColors.InflowCyan
                            )
                        }

                        // Quick tap pills to toggle habits for the inspected day
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            val list = if (selectedHabitId != null) {
                                habits.filter { it.id == selectedHabitId }
                            } else habits
                            list.forEach { habit ->
                                val done = inspectedDay.dateIso in habit.completedDates
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(
                                            if (done) StrideColors.StrideEmerald.copy(alpha = 0.22f)
                                            else Color.White.copy(alpha = 0.06f)
                                        )
                                        .border(
                                            1.dp,
                                            if (done) StrideColors.StrideEmerald else Color.White.copy(alpha = 0.14f),
                                            CircleShape
                                        )
                                        .clickable { onToggleHabitForDate(habit, inspectedDay.dateIso) }
                                        .padding(horizontal = 10.dp, vertical = 5.dp)
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        if (done) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = null,
                                                tint = StrideColors.StrideMint,
                                                modifier = Modifier.size(12.dp)
                                            )
                                        }
                                        Text(
                                            text = habit.title,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (done) StrideColors.StrideMint else StrideColors.TextSecondary,
                                            maxLines = 1
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun HeatmapScopeChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(if (selected) StrideColors.StrideEmerald else Color.White.copy(alpha = 0.06f))
            .border(
                1.dp,
                if (selected) StrideColors.StrideEmerald else Color.White.copy(alpha = 0.14f),
                CircleShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) StrideColors.AmoledBlack else StrideColors.TextSecondary,
            fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
            maxLines = 1
        )
    }
}

private fun heatmapCellColor(intensity: Float, isFuture: Boolean): Color {
    if (isFuture) return Color.White.copy(alpha = 0.025f)
    return when {
        intensity <= 0f -> Color.White.copy(alpha = 0.07f)
        intensity < 0.4f -> Color(0x5220E66B)
        intensity < 0.75f -> Color(0x9920E66B)
        intensity < 0.99f -> Color(0xCC20E66B)
        else -> StrideColors.StrideEmerald
    }
}

@Composable
private fun GeminiHabitCoachCard(
    habitCount: Int,
    analytics: HabitAnalyticsSummary,
    coachingState: UiState<HabitCoachRecommendation>?,
    onGenerateCoaching: () -> Unit,
    onOpenAiChat: () -> Unit
) {
    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("gemini_habit_coach_card"),
        highlightBorder = true
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(StrideColors.StrideEmerald.copy(alpha = 0.18f))
                            .border(1.dp, StrideColors.StrideEmerald.copy(alpha = 0.45f), CircleShape),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = StrideColors.StrideMint,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "GEMINI AI HABIT COACH",
                            style = MaterialTheme.typography.labelSmall,
                            color = StrideColors.StrideEmerald
                        )
                        Text(
                            text = "Personalized Consistency Coaching",
                            style = MaterialTheme.typography.titleSmall,
                            color = StrideColors.TextPrimary
                        )
                    }
                }

                LiquidSubCard(
                    modifier = Modifier.testTag("habit_ai_coach_button"),
                    cornerRadius = 12.dp,
                    borderColor = StrideColors.StrideEmerald.copy(alpha = 0.5f),
                    onClick = onGenerateCoaching
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Refresh coaching",
                            tint = StrideColors.StrideEmerald,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (coachingState is UiState.Success) "Refresh" else "Analyze",
                            style = MaterialTheme.typography.labelMedium,
                            color = StrideColors.StrideEmerald
                        )
                    }
                }
            }

            when (coachingState) {
                null -> {
                    Text(
                        text = if (habitCount == 0) {
                            "Get Gemini AI recommendations to design your keystone 2027 daily habit stack."
                        } else {
                            "Let Gemini inspect your ${analytics.thisWeekScorePercent}% weekly score, ${analytics.longestStreakDays}d best streak, and routine drop-offs for tailored coaching."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = StrideColors.TextSecondary
                    )
                    Button(
                        onClick = onGenerateCoaching,
                        modifier = Modifier.fillMaxWidth().height(44.dp),
                        shape = RoundedCornerShape(14.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StrideColors.StrideEmerald,
                            contentColor = StrideColors.AmoledBlack
                        )
                    ) {
                        Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Generate Gemini Habit Coaching", fontWeight = FontWeight.Bold)
                    }
                }

                is UiState.Loading -> {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            color = StrideColors.StrideEmerald,
                            strokeWidth = 2.5.dp
                        )
                        Text(
                            text = "Gemini is analyzing your heatmap, streaks & weekly consistency...",
                            style = MaterialTheme.typography.bodySmall,
                            color = StrideColors.TextSecondary
                        )
                    }
                }

                is UiState.Error -> {
                    LiquidSubCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = StrideColors.AlertCoral.copy(alpha = 0.45f)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = coachingState.message,
                                style = MaterialTheme.typography.bodySmall,
                                color = StrideColors.AlertCoral
                            )
                            Text(
                                text = "Tap Analyze above to retry.",
                                style = MaterialTheme.typography.labelSmall,
                                color = StrideColors.TextMuted
                            )
                        }
                    }
                }

                is UiState.Success -> {
                    val rec = coachingState.data
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = rec.headline,
                                style = MaterialTheme.typography.titleMedium,
                                color = StrideColors.StrideMint,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            StatusPill(text = rec.focusHabit, color = StrideColors.InflowCyan)
                        }

                        Text(
                            text = rec.consistencyDiagnosis,
                            style = MaterialTheme.typography.bodySmall,
                            color = StrideColors.TextSecondary
                        )

                        rec.recommendations.forEach { action ->
                            LiquidSubCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 14.dp,
                                borderColor = StrideColors.StrideEmerald.copy(alpha = 0.28f)
                            ) {
                                Column(
                                    modifier = Modifier.padding(12.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = action.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = StrideColors.TextPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatusPill(text = action.impactTag, color = StrideColors.StrideEmerald)
                                    }
                                    Text(
                                        text = action.detail,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StrideColors.TextSecondary
                                    )
                                }
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = rec.encouragement,
                                style = MaterialTheme.typography.labelMedium,
                                color = StrideColors.StrideMint,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                                modifier = Modifier.clickable(onClick = onOpenAiChat)
                            ) {
                                Text(
                                    text = "Ask AI",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = StrideColors.StrideEmerald
                                )
                                Icon(
                                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                                    contentDescription = null,
                                    tint = StrideColors.StrideEmerald,
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
