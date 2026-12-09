package com.example.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AutoMode
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EmojiEvents
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.LivingGoal
import com.example.model.MilestoneCelebrationEvent
import com.example.model.SavingsGoalTrackerSummary
import com.example.model.SavingsSurplusAllocator
import com.example.model.SurplusAllocationStrategy
import com.example.ui.theme.StrideColors
import com.example.viewmodel.StrideDashboardData
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@Composable
fun SavingsGoalTrackerCard(
    data: StrideDashboardData,
    onDepositToGoal: (LivingGoal) -> Unit,
    onCreateSavingsGoal: () -> Unit,
    onCreateBudget: () -> Unit,
    onUpdateAutomationRules: (enabled: Boolean, percent: Int, strategy: SurplusAllocationStrategy, targetGoalId: String?) -> Unit,
    onAllocateSurplusNow: () -> Unit,
    onViewAllGoals: (() -> Unit)? = null
) {
    val tracker = data.savingsTracker
    var showRuleConfig by remember { mutableStateOf(false) }

    val activePercent = tracker.config.surplusAllocationPercent
    val activeStrategy = tracker.config.strategy
    val autoEnabled = tracker.config.autoAllocateEnabled

    LiquidGlassCard(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("savings_goal_tracker_card"),
        highlightBorder = true
    ) {
        Column(
            modifier = Modifier.padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    modifier = Modifier.weight(1f)
                ) {
                    Box(
                        modifier = Modifier
                            .size(38.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(StrideColors.StrideEmerald.copy(alpha = 0.16f))
                            .border(1.dp, StrideColors.StrideEmerald.copy(alpha = 0.4f), RoundedCornerShape(12.dp)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Savings,
                            contentDescription = null,
                            tint = StrideColors.StrideEmerald,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                    Column {
                        Text(
                            text = "SAVINGS GOAL TRACKER",
                            style = MaterialTheme.typography.labelSmall,
                            color = StrideColors.StrideEmerald
                        )
                        Text(
                            text = if (tracker.savingsGoals.isEmpty()) "Automated Vault Goals"
                            else "${data.formatMoney(tracker.totalSavedCents)} saved · ${tracker.overallProgressPercent}%",
                            style = MaterialTheme.typography.titleMedium,
                            color = StrideColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                LiquidSubCard(
                    modifier = Modifier.testTag("savings_rules_toggle_btn"),
                    cornerRadius = 12.dp,
                    borderColor = if (autoEnabled) StrideColors.StrideEmerald.copy(alpha = 0.55f) else StrideColors.GlassBorderSubtle,
                    onClick = { showRuleConfig = !showRuleConfig }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = "Configure auto deposit",
                            tint = if (autoEnabled) StrideColors.StrideEmerald else StrideColors.TextSecondary,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = if (autoEnabled) "Auto $activePercent%" else "Rules",
                            style = MaterialTheme.typography.labelMedium,
                            color = if (autoEnabled) StrideColors.StrideEmerald else StrideColors.TextPrimary
                        )
                    }
                }
            }

            // Budget Surplus Auto-Allocator Strip
            LiquidSubCard(
                modifier = Modifier.fillMaxWidth(),
                cornerRadius = 16.dp,
                borderColor = if (tracker.availableSurplusCents > 0L) {
                    StrideColors.InflowCyan.copy(alpha = 0.45f)
                } else {
                    StrideColors.GlassBorderSubtle
                }
            ) {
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
                                imageVector = Icons.Rounded.AutoMode,
                                contentDescription = null,
                                tint = StrideColors.InflowCyan,
                                modifier = Modifier.size(16.dp)
                            )
                            Text(
                                text = "Monthly Budget Surplus",
                                style = MaterialTheme.typography.titleSmall,
                                color = StrideColors.TextPrimary
                            )
                        }
                        StatusPill(
                            text = if (tracker.availableSurplusCents > 0L) {
                                "${data.formatMoney(tracker.availableSurplusCents)} Free"
                            } else if (data.budgets.isEmpty()) {
                                "No Budgets"
                            } else {
                                "Fully Allocated"
                            },
                            color = if (tracker.availableSurplusCents > 0L) StrideColors.InflowCyan else StrideColors.TextMuted
                        )
                    }

                    if (data.budgets.isEmpty()) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Set monthly budgets to unlock automated surplus deposits into savings goals.",
                                style = MaterialTheme.typography.bodySmall,
                                color = StrideColors.TextSecondary,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            LiquidSubCard(
                                cornerRadius = 10.dp,
                                borderColor = StrideColors.StrideEmerald.copy(alpha = 0.45f),
                                onClick = onCreateBudget
                            ) {
                                Text(
                                    text = "+ Budget",
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                                    style = MaterialTheme.typography.labelMedium,
                                    color = StrideColors.StrideEmerald
                                )
                            }
                        }
                    } else {
                        if (tracker.categorySurpluses.isNotEmpty()) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                tracker.categorySurpluses.take(3).forEach { cat ->
                                    StatusPill(
                                        text = "${cat.category} +${data.formatMoney(cat.surplusCents, compact = true)}",
                                        color = StrideColors.StrideMint
                                    )
                                }
                            }
                        }

                        if (tracker.alreadyAllocatedThisMonthCents > 0L) {
                            Text(
                                text = "Swept this month: ${data.formatMoney(tracker.alreadyAllocatedThisMonthCents)} · Strategy: ${activeStrategy.title}",
                                style = MaterialTheme.typography.bodySmall,
                                color = StrideColors.StrideEmerald
                            )
                        }

                        if (tracker.plannedAllocations.isNotEmpty() && tracker.plannedSweepTotalCents > 0L) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text(
                                    text = "READY TO ALLOCATE ($activePercent% OF SURPLUS = ${data.formatMoney(tracker.plannedSweepTotalCents)})",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = StrideColors.TextMuted
                                )
                                tracker.plannedAllocations.take(3).forEach { preview ->
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween
                                    ) {
                                        Text(
                                            text = "-> ${preview.goal.title}",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = StrideColors.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.weight(1f)
                                        )
                                        Text(
                                            text = "+${data.formatMoney(preview.allocatedCents)}" +
                                                (preview.willTriggerMilestone?.let { " · ${it}%!" } ?: ""),
                                            style = MaterialTheme.typography.labelMedium,
                                            color = if (preview.willTriggerMilestone != null) StrideColors.WarningAmber else StrideColors.InflowCyan
                                        )
                                    }
                                }
                            }

                            Button(
                                onClick = onAllocateSurplusNow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(42.dp)
                                    .testTag("allocate_surplus_now_button"),
                                shape = RoundedCornerShape(12.dp),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = StrideColors.StrideEmerald,
                                    contentColor = StrideColors.AmoledBlack
                                ),
                                contentPadding = PaddingValues(horizontal = 12.dp)
                            ) {
                                Icon(Icons.Rounded.Bolt, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text(
                                    text = "Allocate ${data.formatMoney(tracker.plannedSweepTotalCents)} Surplus Now",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold
                                )
                            }
                        }
                    }

                    // Expandable Automation Rule Settings
                    AnimatedVisibility(
                        visible = showRuleConfig,
                        enter = fadeIn(tween(150)) + expandVertically(tween(180)),
                        exit = fadeOut(tween(120)) + shrinkVertically(tween(150))
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(top = 6.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Auto-Deposit Monthly Surplus",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = StrideColors.TextPrimary
                                    )
                                    Text(
                                        text = "Automatically sweep unspent budget surplus into goals each month",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = StrideColors.TextMuted
                                    )
                                }
                                Switch(
                                    checked = autoEnabled,
                                    onCheckedChange = { checked ->
                                        onUpdateAutomationRules(
                                            checked,
                                            activePercent,
                                            activeStrategy,
                                            tracker.config.targetGoalId
                                        )
                                    },
                                    colors = SwitchDefaults.colors(
                                        checkedThumbColor = StrideColors.AmoledBlack,
                                        checkedTrackColor = StrideColors.StrideEmerald,
                                        uncheckedThumbColor = StrideColors.TextSecondary,
                                        uncheckedTrackColor = Color.White.copy(alpha = 0.12f)
                                    ),
                                    modifier = Modifier.testTag("auto_surplus_switch")
                                )
                            }

                            Text("Surplus Allocation %", style = MaterialTheme.typography.labelMedium, color = StrideColors.TextSecondary)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                listOf(25, 50, 75, 100).forEach { pct ->
                                    val selected = activePercent == pct
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (selected) StrideColors.StrideEmerald else Color.White.copy(alpha = 0.06f))
                                            .clickable {
                                                onUpdateAutomationRules(
                                                    autoEnabled,
                                                    pct,
                                                    activeStrategy,
                                                    tracker.config.targetGoalId
                                                )
                                            }
                                            .padding(vertical = 7.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = "$pct%",
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.Bold,
                                            color = if (selected) StrideColors.AmoledBlack else StrideColors.TextSecondary
                                        )
                                    }
                                }
                            }

                            Text("Distribution Strategy", style = MaterialTheme.typography.labelMedium, color = StrideColors.TextSecondary)
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                SurplusAllocationStrategy.entries.forEach { strat ->
                                    val selected = activeStrategy == strat
                                    Box(
                                        modifier = Modifier
                                            .weight(1f)
                                            .clip(RoundedCornerShape(10.dp))
                                            .background(if (selected) StrideColors.InflowCyan.copy(alpha = 0.22f) else Color.White.copy(alpha = 0.06f))
                                            .border(
                                                1.dp,
                                                if (selected) StrideColors.InflowCyan else Color.Transparent,
                                                RoundedCornerShape(10.dp)
                                            )
                                            .clickable {
                                                onUpdateAutomationRules(
                                                    autoEnabled,
                                                    activePercent,
                                                    strat,
                                                    tracker.config.targetGoalId
                                                )
                                            }
                                            .padding(vertical = 7.dp, horizontal = 4.dp),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = strat.title,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (selected) StrideColors.InflowCyan else StrideColors.TextSecondary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }

            // Individual Savings Goal Rows with Milestone Progress Bars
            if (tracker.savingsGoals.isEmpty()) {
                LiquidSubCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = StrideColors.StrideEmerald.copy(alpha = 0.4f),
                    onClick = onCreateSavingsGoal
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("Create a Savings Goal", style = MaterialTheme.typography.titleSmall, color = StrideColors.StrideEmerald)
                            Text("Track 25%, 50%, 75% & 100% milestones with auto surplus deposits.", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                        }
                        Icon(Icons.Rounded.Add, contentDescription = "Add savings goal", tint = StrideColors.StrideEmerald)
                    }
                }
            } else {
                tracker.savingsGoals.take(4).forEach { goal ->
                    SavingsGoalMilestoneRow(
                        data = data,
                        goal = goal,
                        onDeposit = { onDepositToGoal(goal) }
                    )
                }

                if (onViewAllGoals != null && tracker.savingsGoals.size > 4) {
                    Text(
                        text = "View all ${tracker.savingsGoals.size} savings goals ->",
                        style = MaterialTheme.typography.labelLarge,
                        color = StrideColors.StrideEmerald,
                        modifier = Modifier
                            .align(Alignment.End)
                            .clickable(onClick = onViewAllGoals)
                    )
                }
            }
        }
    }
}

@Composable
private fun SavingsGoalMilestoneRow(
    data: StrideDashboardData,
    goal: LivingGoal,
    onDeposit: () -> Unit
) {
    val pct = goal.progressPercent
    val reachedMilestones = remember(pct) { SavingsSurplusAllocator.milestonesReached(pct) }
    val nextMilestone = remember(pct) { SavingsSurplusAllocator.nextMilestone(pct) }
    val animatedFill by animateFloatAsState(
        targetValue = (pct / 100f).coerceIn(0f, 1f),
        animationSpec = tween(durationMillis = 550),
        label = "savings_progress_${goal.id}"
    )
    val accent = when {
        pct >= 100 -> StrideColors.StrideMint
        pct >= 50 -> StrideColors.StrideEmerald
        else -> StrideColors.InflowCyan
    }

    LiquidSubCard(
        modifier = Modifier.fillMaxWidth(),
        cornerRadius = 16.dp,
        borderColor = if (pct >= 100) StrideColors.StrideEmerald.copy(alpha = 0.55f) else StrideColors.GlassBorderSubtle
    ) {
        Column(
            modifier = Modifier.padding(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = goal.title,
                            style = MaterialTheme.typography.titleSmall,
                            color = StrideColors.TextPrimary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (pct >= 100) {
                            Icon(
                                imageVector = Icons.Rounded.EmojiEvents,
                                contentDescription = "Goal completed",
                                tint = StrideColors.WarningAmber,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                    Text(
                        text = "${data.formatMoney(goal.currentValue)} / ${data.formatMoney(goal.targetValue)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = StrideColors.TextSecondary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    StatusPill(text = "$pct%", color = accent)
                    LiquidSubCard(
                        modifier = Modifier.testTag("savings_deposit_btn_${goal.id}"),
                        cornerRadius = 10.dp,
                        borderColor = StrideColors.StrideEmerald.copy(alpha = 0.45f),
                        onClick = onDeposit
                    ) {
                        Text(
                            text = "+ Deposit",
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            style = MaterialTheme.typography.labelMedium,
                            color = StrideColors.StrideEmerald
                        )
                    }
                }
            }

            // Milestone Progress Track with 25% / 50% / 75% / 100% nodes
            BoxWithConstraints(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(22.dp),
                contentAlignment = Alignment.CenterStart
            ) {
                val trackWidth = maxWidth
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(9.dp)
                        .clip(CircleShape)
                        .background(Color.White.copy(alpha = 0.09f))
                )
                Box(
                    modifier = Modifier
                        .fillMaxWidth(animatedFill)
                        .height(9.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.horizontalGradient(
                                listOf(StrideColors.InflowCyan, accent)
                            )
                        )
                )

                SavingsGoalTrackerSummary.MILESTONES.forEach { m ->
                    val hit = pct >= m
                    val nodeSize = if (hit) 14.dp else 10.dp
                    val xOffset = (trackWidth * (m / 100f)) - nodeSize
                    Box(
                        modifier = Modifier
                            .offset(x = xOffset.coerceAtLeast(0.dp))
                            .size(nodeSize)
                            .clip(CircleShape)
                            .background(if (hit) StrideColors.StrideMint else Color(0xFF1A2520))
                            .border(
                                width = 1.5.dp,
                                color = if (hit) StrideColors.AmoledBlack else Color.White.copy(alpha = 0.28f),
                                shape = CircleShape
                            ),
                        contentAlignment = Alignment.Center
                    ) {
                        if (hit) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "$m% milestone reached",
                                tint = StrideColors.AmoledBlack,
                                modifier = Modifier.size(9.dp)
                            )
                        }
                    }
                }
            }

            // Milestone Badges Row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    SavingsGoalTrackerSummary.MILESTONES.forEach { m ->
                        val unlocked = m in reachedMilestones
                        Box(
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(
                                    if (unlocked) StrideColors.StrideEmerald.copy(alpha = 0.22f)
                                    else Color.White.copy(alpha = 0.05f)
                                )
                                .border(
                                    1.dp,
                                    if (unlocked) StrideColors.StrideEmerald.copy(alpha = 0.55f)
                                    else Color.White.copy(alpha = 0.1f),
                                    CircleShape
                                )
                                .padding(horizontal = 7.dp, vertical = 2.dp)
                        ) {
                            Text(
                                text = if (unlocked) "✓ $m%" else "$m%",
                                style = MaterialTheme.typography.labelSmall,
                                color = if (unlocked) StrideColors.StrideMint else StrideColors.TextMuted
                            )
                        }
                    }
                }

                if (nextMilestone != null) {
                    val neededCents = (((goal.targetValue * nextMilestone) / 100L) - goal.currentValue).coerceAtLeast(0L)
                    Text(
                        text = "${data.formatMoney(neededCents, compact = true)} to $nextMilestone%",
                        style = MaterialTheme.typography.labelSmall,
                        color = StrideColors.TextMuted
                    )
                } else {
                    Text(
                        text = "Goal Funded!",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = FontWeight.Bold,
                        color = StrideColors.StrideMint
                    )
                }
            }
        }
    }
}

@Composable
fun MilestoneCelebrationOverlay(
    event: MilestoneCelebrationEvent,
    data: StrideDashboardData,
    onDismiss: () -> Unit
) {
    val animProgress = remember(event.id) { Animatable(0f) }
    LaunchedEffect(event.id) {
        animProgress.snapTo(0f)
        animProgress.animateTo(1f, animationSpec = tween(durationMillis = 2200, easing = LinearEasing))
    }

    val particles = remember(event.id) {
        val rng = Random(event.id.hashCode())
        val colors = listOf(
            StrideColors.StrideEmerald,
            StrideColors.StrideMint,
            StrideColors.InflowCyan,
            StrideColors.WarningAmber,
            Color.White
        )
        List(44) {
            ConfettiParticle(
                angleRad = rng.nextFloat() * 6.283185f,
                speed = 0.35f + rng.nextFloat() * 0.85f,
                sizeDp = 4f + rng.nextFloat() * 6f,
                color = colors[rng.nextInt(colors.size)]
            )
        }
    }

    val milestoneHeadline = when (event.milestonePercent) {
        100 -> "100% Goal Crushed!"
        75 -> "75% Final Stretch!"
        50 -> "50% Halfway Milestone!"
        else -> "25% Liftoff Milestone!"
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB8030605))
            .clickable(onClick = onDismiss)
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        // Confetti burst canvas
        Canvas(modifier = Modifier.fillMaxSize()) {
            val p = animProgress.value
            val cx = size.width / 2f
            val cy = size.height * 0.44f
            val maxSpread = minOf(size.width, size.height) * 0.62f
            val alpha = (1f - p * 0.85f).coerceIn(0f, 1f)
            particles.forEach { part ->
                val dist = maxSpread * part.speed * p
                val gravity = p * p * 160.dp.toPx()
                val x = cx + cos(part.angleRad) * dist
                val y = cy + sin(part.angleRad) * dist * 0.85f + gravity
                drawCircle(
                    color = part.color.copy(alpha = alpha),
                    radius = part.sizeDp.dp.toPx() * (1f - p * 0.3f),
                    center = Offset(x, y)
                )
            }
        }

        LiquidGlassCard(
            modifier = Modifier
                .fillMaxWidth()
                .widthIn(max = 420.dp)
                .clickable(enabled = false, onClick = {})
                .testTag("milestone_celebration_dialog"),
            cornerRadius = 28.dp,
            highlightBorder = true
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(68.dp)
                        .clip(CircleShape)
                        .background(
                            Brush.radialGradient(
                                listOf(
                                    StrideColors.StrideEmerald.copy(alpha = 0.34f),
                                    StrideColors.StrideDim
                                )
                            )
                        )
                        .border(1.5.dp, StrideColors.StrideMint.copy(alpha = 0.65f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.EmojiEvents,
                        contentDescription = "Milestone Trophy",
                        tint = StrideColors.WarningAmber,
                        modifier = Modifier.size(34.dp)
                    )
                }

                StatusPill(text = "MILESTONE CELEBRATION", color = StrideColors.StrideMint)

                Text(
                    text = milestoneHeadline,
                    style = MaterialTheme.typography.headlineSmall,
                    color = StrideColors.TextPrimary,
                    textAlign = TextAlign.Center
                )

                Text(
                    text = event.goalTitle,
                    style = MaterialTheme.typography.titleMedium,
                    color = StrideColors.StrideEmerald,
                    textAlign = TextAlign.Center
                )

                LiquidSubCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "+${data.formatMoney(event.depositAmountCents)} via ${event.sourceLabel}",
                            style = MaterialTheme.typography.labelLarge,
                            color = StrideColors.InflowCyan,
                            textAlign = TextAlign.Center
                        )
                        Text(
                            text = "${data.formatMoney(event.currentAmountCents)} / ${data.formatMoney(event.targetAmountCents)}",
                            style = MaterialTheme.typography.titleMedium,
                            color = StrideColors.TextPrimary
                        )
                    }
                }

                Button(
                    onClick = onDismiss,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("dismiss_milestone_celebration_btn"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StrideColors.StrideEmerald,
                        contentColor = StrideColors.AmoledBlack
                    )
                ) {
                    Text("Keep Momentum ->", fontWeight = FontWeight.Bold)
                }
            }
        }
    }
}

private data class ConfettiParticle(
    val angleRad: Float,
    val speed: Float,
    val sizeDp: Float,
    val color: Color
)
