package com.example.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.automirrored.rounded.ShowChart
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.SouthWest
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.HabitItem
import com.example.model.LivingGoal
import com.example.model.MomentumPillar
import com.example.model.SurplusAllocationStrategy
import com.example.model.TimeframeOption
import com.example.model.WealthGraphStyle
import com.example.ui.charts.WealthFlowChart
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidSubCard
import com.example.ui.components.SavingsGoalTrackerCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.StrideColors
import com.example.viewmodel.StrideDashboardData
import java.util.Locale

enum class QuickActionType {
    ADD_EXPENSE,
    ADD_INCOME,
    NEW_GOAL,
    SAVE_MOVE,
    LOG_HABIT,
    ADD_ASSET,
    ADD_LIABILITY,
    WEEKLY_REPORT,
    SMS_PARSER
}

@Composable
fun HomeScreen(
    data: StrideDashboardData,
    onToggleHideBalances: () -> Unit,
    onQuickAction: (QuickActionType) -> Unit,
    onOpenGraphSelector: () -> Unit,
    onSelectTimeframe: (TimeframeOption) -> Unit,
    onPillarClick: (MomentumPillar) -> Unit,
    onToggleHabitToday: (HabitItem) -> Unit,
    onDepositToGoal: (LivingGoal) -> Unit,
    onUpdateSavingsRules: (Boolean, Int, SurplusAllocationStrategy, String?) -> Unit,
    onAllocateSurplusNow: () -> Unit,
    onNavigateToBudgets: () -> Unit,
    onNavigateToGoals: () -> Unit,
    onNavigateToAi: () -> Unit
) {
    val graphStyle = WealthGraphStyle.fromId(data.profile?.graphStyle)
    val timeframe = TimeframeOption.fromCode(data.profile?.timeframe)
    val hidden = data.profile?.hideBalances ?: false

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            HeroCarousel(
                data = data,
                hidden = hidden,
                onToggleHide = onToggleHideBalances
            )
        }

        item {
            QuickActionsCard(onQuickAction = onQuickAction)
        }

        item {
            WealthFlowCard(
                data = data,
                graphStyle = graphStyle,
                timeframe = timeframe,
                onOpenGraphSelector = onOpenGraphSelector,
                onSelectTimeframe = onSelectTimeframe
            )
        }

        item {
            MomentumCard(
                data = data,
                onPillarClick = onPillarClick
            )
        }

        item {
            TodaysExecutionCard(
                habits = data.habits,
                todayIso = data.todayIso,
                onToggleHabit = onToggleHabitToday,
                onAddHabit = { onQuickAction(QuickActionType.LOG_HABIT) }
            )
        }

        item {
            SavingsGoalTrackerCard(
                data = data,
                onDepositToGoal = onDepositToGoal,
                onCreateSavingsGoal = { onQuickAction(QuickActionType.NEW_GOAL) },
                onCreateBudget = onNavigateToBudgets,
                onUpdateAutomationRules = onUpdateSavingsRules,
                onAllocateSurplusNow = onAllocateSurplusNow,
                onViewAllGoals = onNavigateToGoals
            )
        }

        item {
            GoalsPreviewCard(
                data = data,
                goals = data.goals,
                onViewAll = onNavigateToGoals,
                onAddGoal = { onQuickAction(QuickActionType.NEW_GOAL) }
            )
        }

        item {
            StrideIntelligenceBanner(
                data = data,
                onOpenAi = onNavigateToAi
            )
        }
    }
}

@Composable
private fun HeroCarousel(
    data: StrideDashboardData,
    hidden: Boolean,
    onToggleHide: () -> Unit
) {
    val pagerState = rememberPagerState(pageCount = { 3 })

    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
        HorizontalPager(
            state = pagerState,
            pageSpacing = 12.dp,
            modifier = Modifier.fillMaxWidth()
        ) { page ->
            LiquidGlassCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(186.dp),
                highlightBorder = page == 0
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    verticalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        when (page) {
                            0 -> Text(
                                text = "TOTAL NET WORTH",
                                style = MaterialTheme.typography.labelSmall,
                                color = StrideColors.StrideEmerald
                            )
                            1 -> Text(
                                text = "AVAILABLE CASH & SAVINGS",
                                style = MaterialTheme.typography.labelSmall,
                                color = StrideColors.TextSecondary
                            )
                            else -> Text(
                                text = "2027 CURRENT POSITION",
                                style = MaterialTheme.typography.labelSmall,
                                color = StrideColors.TextSecondary
                            )
                        }

                        if (page < 2) {
                            LiquidSubCard(
                                modifier = Modifier.size(38.dp),
                                cornerRadius = 12.dp
                            ) {
                                IconButton(
                                    onClick = onToggleHide,
                                    modifier = Modifier
                                        .fillMaxSize()
                                        .testTag("toggle_balance_visibility")
                                ) {
                                    Icon(
                                        imageVector = if (hidden) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                        contentDescription = "Toggle balance visibility",
                                        tint = StrideColors.TextSecondary,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        } else {
                            val scoreColor = if (data.overallLifeScore >= 65) StrideColors.StrideEmerald else StrideColors.WarningAmber
                            StatusPill(
                                text = if (data.overallLifeScore >= 65) "On track" else "Needs attention",
                                color = scoreColor
                            )
                        }
                    }

                    when (page) {
                        0 -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = data.formatMoney(data.netWorthCents),
                                    style = MaterialTheme.typography.displaySmall,
                                    color = StrideColors.TextPrimary
                                )
                                val deltaStr = String.format(Locale.US, "%+.1f%%", data.netWorthDeltaPercent)
                                StatusPill(
                                    text = deltaStr,
                                    color = if (data.netWorthDeltaPercent >= 0) StrideColors.StrideEmerald else StrideColors.AlertCoral
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Total Assets", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextMuted)
                                    Text(data.formatMoney(data.totalAssetsCents), style = MaterialTheme.typography.titleSmall, color = StrideColors.TextPrimary)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Liabilities", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextMuted)
                                    Text(data.formatMoney(data.totalLiabilitiesCents), style = MaterialTheme.typography.titleSmall, color = StrideColors.AlertCoral)
                                }
                            }
                        }

                        1 -> {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = data.formatMoney(data.totalLiquidCashCents),
                                    style = MaterialTheme.typography.displaySmall,
                                    color = StrideColors.TextPrimary
                                )
                                Text(
                                    text = "Liquid Cash",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = StrideColors.StrideEmerald,
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Saved This Month", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextMuted)
                                    Text(data.formatMoney(data.monthlySavingsCents), style = MaterialTheme.typography.titleSmall, color = StrideColors.StrideEmerald)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Spent This Month", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextMuted)
                                    Text(data.formatMoney(data.monthlyExpenseCents), style = MaterialTheme.typography.titleSmall, color = StrideColors.TextPrimary)
                                }
                            }
                        }

                        else -> {
                            Row(
                                verticalAlignment = Alignment.Bottom,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Text(
                                    text = "${data.overallLifeScore}%",
                                    style = MaterialTheme.typography.displaySmall,
                                    color = StrideColors.TextPrimary
                                )
                                Text(
                                    text = "Overall Life Score",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = StrideColors.TextSecondary,
                                    modifier = Modifier.padding(bottom = 6.dp)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Active Goals Avg", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextMuted)
                                    Text("${data.activeGoalsAvgPercent}%", style = MaterialTheme.typography.titleSmall, color = StrideColors.TextPrimary)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Best Streak", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextMuted)
                                    Text("${data.bestStreak} days", style = MaterialTheme.typography.titleSmall, color = StrideColors.StrideEmerald)
                                }
                            }
                        }
                    }
                }
            }
        }

        // Carousel pill indicator
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            repeat(3) { idx ->
                val active = pagerState.currentPage == idx
                Box(
                    modifier = Modifier
                        .padding(horizontal = 3.dp)
                        .height(6.dp)
                        .width(if (active) 24.dp else 6.dp)
                        .clip(CircleShape)
                        .background(if (active) StrideColors.StrideEmerald else StrideColors.TextMuted.copy(alpha = 0.45f))
                )
            }
        }
    }
}

@Composable
private fun QuickActionsCard(onQuickAction: (QuickActionType) -> Unit) {
    val actions = listOf(
        Triple(QuickActionType.ADD_EXPENSE, "Add Expense", Icons.Rounded.ArrowOutward to StrideColors.AlertCoral),
        Triple(QuickActionType.ADD_INCOME, "Add Income", Icons.Rounded.SouthWest to StrideColors.StrideEmerald),
        Triple(QuickActionType.NEW_GOAL, "New Goal", Icons.Rounded.TrackChanges to StrideColors.StrideEmerald),
        Triple(QuickActionType.SAVE_MOVE, "Save / Move", Icons.Rounded.Savings to StrideColors.InflowCyan),
        Triple(QuickActionType.LOG_HABIT, "Log Habit", Icons.Rounded.CheckBox to StrideColors.StrideEmerald),
        Triple(QuickActionType.ADD_ASSET, "Add Asset", Icons.Rounded.AccountBalance to StrideColors.InflowCyan),
        Triple(QuickActionType.ADD_LIABILITY, "Liability", Icons.Rounded.CreditCard to StrideColors.WarningAmber),
        Triple(QuickActionType.WEEKLY_REPORT, "Weekly Report", Icons.Rounded.BarChart to StrideColors.StrideEmerald)
    )

    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Quick Actions", style = MaterialTheme.typography.titleMedium, color = StrideColors.TextPrimary)
                Text("Fixed Command Grid", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextMuted)
            }

            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                actions.chunked(4).forEach { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        rowItems.forEach { (type, label, iconPair) ->
                            QuickActionTile(
                                label = label,
                                icon = iconPair.first,
                                tint = iconPair.second,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("quick_action_${type.name.lowercase()}"),
                                onClick = { onQuickAction(type) }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickActionTile(
    label: String,
    icon: ImageVector,
    tint: Color,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    LiquidSubCard(
        modifier = modifier.height(84.dp),
        cornerRadius = 16.dp,
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 4.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(tint.copy(alpha = 0.14f))
                    .border(1.dp, tint.copy(alpha = 0.25f), CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(icon, contentDescription = label, tint = tint, modifier = Modifier.size(16.dp))
            }
            Text(
                text = label,
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                color = StrideColors.TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun WealthFlowCard(
    data: StrideDashboardData,
    graphStyle: WealthGraphStyle,
    timeframe: TimeframeOption,
    onOpenGraphSelector: () -> Unit,
    onSelectTimeframe: (TimeframeOption) -> Unit
) {
    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Wealth Flow", style = MaterialTheme.typography.titleMedium, color = StrideColors.TextPrimary)
                    Text(
                        text = "Style: ${graphStyle.title}",
                        style = MaterialTheme.typography.bodySmall,
                        color = StrideColors.StrideEmerald
                    )
                }
                LiquidSubCard(
                    modifier = Modifier.testTag("change_graph_button"),
                    cornerRadius = 12.dp,
                    onClick = onOpenGraphSelector
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(Icons.Rounded.Tune, contentDescription = null, tint = StrideColors.TextPrimary, modifier = Modifier.size(16.dp))
                        Text("Change Graph", style = MaterialTheme.typography.labelLarge, color = StrideColors.TextPrimary)
                    }
                }
            }

            WealthFlowChart(data = data, style = graphStyle)

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                TimeframeOption.entries.forEach { tf ->
                    val selected = tf == timeframe
                    LiquidSubCard(
                        modifier = Modifier
                            .weight(1f)
                            .clickable { onSelectTimeframe(tf) },
                        cornerRadius = 10.dp,
                        borderColor = if (selected) StrideColors.StrideEmerald else StrideColors.GlassBorderSubtle
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 7.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = tf.code,
                                style = MaterialTheme.typography.labelMedium,
                                color = if (selected) StrideColors.StrideEmerald else StrideColors.TextMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun MomentumCard(
    data: StrideDashboardData,
    onPillarClick: (MomentumPillar) -> Unit
) {
    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.Top
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text("Your Momentum", style = MaterialTheme.typography.titleMedium, color = StrideColors.TextPrimary)
                        val badgeColor = if (data.overallLifeScore >= 65) StrideColors.StrideEmerald else StrideColors.WarningAmber
                        StatusPill(
                            text = if (data.overallLifeScore >= 65) "ON TRACK" else "NEEDS ATTENTION",
                            color = badgeColor
                        )
                    }
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "Tap any pillar for issues, remedies & track boosters",
                        style = MaterialTheme.typography.bodySmall,
                        color = StrideColors.TextSecondary
                    )
                }
                Column(horizontalAlignment = Alignment.End) {
                    Text(
                        text = "${data.overallLifeScore}%",
                        style = MaterialTheme.typography.headlineSmall,
                        color = StrideColors.StrideEmerald
                    )
                    Text("LIFE SCORE", style = MaterialTheme.typography.labelSmall, color = StrideColors.TextMuted)
                }
            }

            data.momentumPillars.forEach { pillar ->
                val pillColor = when (pillar.statusLabel) {
                    "On track" -> StrideColors.StrideEmerald
                    "Needs attention" -> StrideColors.WarningAmber
                    else -> StrideColors.AlertCoral
                }
                LiquidSubCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onPillarClick(pillar) }
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(pillar.title, style = MaterialTheme.typography.titleSmall, color = StrideColors.TextPrimary)
                            StatusPill(text = pillar.statusLabel, color = pillColor)
                        }

                        // Progress bar with expected pace tick marker
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(16.dp),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.08f))
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(pillar.actualPercent / 100f)
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .background(pillColor)
                            )
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth(pillar.expectedPercent / 100f)
                                    .height(16.dp),
                                contentAlignment = Alignment.CenterEnd
                            ) {
                                Box(
                                    modifier = Modifier
                                        .width(2.dp)
                                        .height(16.dp)
                                        .background(Color.White.copy(alpha = 0.85f), CircleShape)
                                )
                            }
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${pillar.actualPercent}% / ${pillar.expectedPercent}% exp",
                                style = MaterialTheme.typography.bodySmall,
                                color = StrideColors.TextSecondary
                            )
                            Text(
                                text = if (pillar.deltaPercent >= 0) "+${pillar.deltaPercent}% ahead ›" else "${pillar.deltaPercent}% behind ›",
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = FontWeight.SemiBold,
                                color = if (pillar.deltaPercent >= 0) StrideColors.StrideEmerald else StrideColors.WarningAmber
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TodaysExecutionCard(
    habits: List<HabitItem>,
    todayIso: String,
    onToggleHabit: (HabitItem) -> Unit,
    onAddHabit: () -> Unit
) {
    val doneCount = habits.count { todayIso in it.completedDates }
    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("Today's Execution", style = MaterialTheme.typography.titleMedium, color = StrideColors.TextPrimary)
                    Text(
                        text = if (habits.isEmpty()) "No habits tracked yet" else "$doneCount of ${habits.size} completed today",
                        style = MaterialTheme.typography.bodySmall,
                        color = StrideColors.TextSecondary
                    )
                }
                StatusPill(text = "Today", color = StrideColors.StrideEmerald)
            }

            if (habits.isEmpty()) {
                LiquidSubCard(modifier = Modifier.fillMaxWidth(), onClick = onAddHabit) {
                    Text(
                        text = "+ Create your first daily habit",
                        modifier = Modifier.padding(14.dp),
                        style = MaterialTheme.typography.titleSmall,
                        color = StrideColors.StrideEmerald
                    )
                }
            } else {
                habits.forEach { habit ->
                    val done = todayIso in habit.completedDates
                    LiquidSubCard(
                        modifier = Modifier.fillMaxWidth(),
                        onClick = { onToggleHabit(habit) }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Checkbox(
                                    checked = done,
                                    onCheckedChange = { onToggleHabit(habit) },
                                    colors = CheckboxDefaults.colors(
                                        checkedColor = StrideColors.StrideEmerald,
                                        checkmarkColor = StrideColors.AmoledBlack,
                                        uncheckedColor = StrideColors.TextMuted
                                    )
                                )
                                Column {
                                    Text(
                                        text = habit.title,
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (done) StrideColors.TextSecondary else StrideColors.TextPrimary,
                                        textDecoration = if (done) TextDecoration.LineThrough else TextDecoration.None
                                    )
                                    Text(
                                        text = "${habit.routine} · ${habit.streak}d streak",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StrideColors.TextMuted
                                    )
                                }
                            }
                            Text(
                                text = if (done) "Done" else "Pending",
                                style = MaterialTheme.typography.labelMedium,
                                color = if (done) StrideColors.StrideEmerald else StrideColors.TextMuted
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GoalsPreviewCard(
    data: StrideDashboardData,
    goals: List<LivingGoal>,
    onViewAll: () -> Unit,
    onAddGoal: () -> Unit
) {
    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Your 2027 Goals", style = MaterialTheme.typography.titleMedium, color = StrideColors.TextPrimary)
                Text(
                    text = "View all ->",
                    style = MaterialTheme.typography.labelLarge,
                    color = StrideColors.StrideEmerald,
                    modifier = Modifier.clickable(onClick = onViewAll)
                )
            }

            if (goals.isEmpty()) {
                LiquidSubCard(modifier = Modifier.fillMaxWidth(), onClick = onAddGoal) {
                    Text(
                        text = "+ Launch your first 2027 Living Goal",
                        modifier = Modifier.padding(14.dp),
                        style = MaterialTheme.typography.titleSmall,
                        color = StrideColors.StrideEmerald
                    )
                }
            } else {
                goals.take(2).forEach { goal ->
                    val pct = goal.progressPercent
                    val barColor = if (goal.paceDeltaPercent >= 0) StrideColors.StrideEmerald else StrideColors.WarningAmber
                    LiquidSubCard(modifier = Modifier.fillMaxWidth(), onClick = onViewAll) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = goal.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = StrideColors.TextPrimary,
                                    modifier = Modifier.weight(1f),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.width(8.dp))
                                StatusPill(text = "$pct%", color = barColor)
                            }
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.08f))
                            ) {
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth(pct / 100f)
                                        .fillMaxHeight()
                                        .clip(CircleShape)
                                        .background(barColor)
                                )
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                val progLabel = if (goal.numericUnit) {
                                    "${goal.currentValue}${goal.unitLabel} / ${goal.targetValue}${goal.unitLabel}"
                                } else {
                                    "${data.formatMoney(goal.currentValue)} / ${data.formatMoney(goal.targetValue)}"
                                }
                                Text(progLabel, style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                                Text("Due ${goal.deadlineIso}", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextMuted)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun StrideIntelligenceBanner(
    data: StrideDashboardData,
    onOpenAi: () -> Unit
) {
    val headline = data.alerts.firstOrNull()?.message
        ?: "Stride Intelligence is ready to analyze your finances, receipts, and 2027 goal pace."

    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        onClick = onOpenAi
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.AutoAwesome,
                    contentDescription = null,
                    tint = StrideColors.StrideEmerald,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "STRIDE INTELLIGENCE",
                    style = MaterialTheme.typography.labelMedium,
                    color = StrideColors.StrideEmerald
                )
            }
            Text(
                text = headline,
                style = MaterialTheme.typography.bodyLarge,
                color = StrideColors.TextPrimary
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "Open Stride AI & Insights",
                    style = MaterialTheme.typography.labelLarge,
                    color = StrideColors.StrideEmerald
                )
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                    contentDescription = null,
                    tint = StrideColors.StrideEmerald,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}
