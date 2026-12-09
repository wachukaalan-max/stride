package com.example.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.LivingGoal
import com.example.model.SurplusAllocationStrategy
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidSubCard
import com.example.ui.components.SavingsGoalTrackerCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.StrideColors
import com.example.viewmodel.StrideDashboardData

@Composable
fun GoalsScreen(
    data: StrideDashboardData,
    onNewGoal: () -> Unit,
    onLogProgress: (LivingGoal) -> Unit,
    onAddPlan: (LivingGoal) -> Unit,
    onToggleTask: (goal: LivingGoal, planId: String, subplanId: String, taskId: String) -> Unit,
    onDeleteGoal: (LivingGoal) -> Unit,
    onCreateBudget: () -> Unit,
    onUpdateSavingsRules: (Boolean, Int, SurplusAllocationStrategy, String?) -> Unit,
    onAllocateSurplusNow: () -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "2027 Living Goals",
                        style = MaterialTheme.typography.headlineMedium,
                        color = StrideColors.TextPrimary
                    )
                    Text(
                        text = "Adaptive trajectories, parallel plans & pace control",
                        style = MaterialTheme.typography.bodySmall,
                        color = StrideColors.TextSecondary
                    )
                }
                Spacer(modifier = Modifier.width(12.dp))
                Button(
                    onClick = onNewGoal,
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("new_goal_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StrideColors.StrideEmerald,
                        contentColor = StrideColors.AmoledBlack
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New Goal", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }

        item {
            SavingsGoalTrackerCard(
                data = data,
                onDepositToGoal = onLogProgress,
                onCreateSavingsGoal = onNewGoal,
                onCreateBudget = onCreateBudget,
                onUpdateAutomationRules = onUpdateSavingsRules,
                onAllocateSurplusNow = onAllocateSurplusNow
            )
        }

        if (data.goals.isEmpty()) {
            item {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth(), highlightBorder = true) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        LiquidSubCard(
                            modifier = Modifier.size(52.dp),
                            cornerRadius = 16.dp,
                            borderColor = StrideColors.StrideEmerald.copy(alpha = 0.4f)
                        ) {
                            Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = Icons.Rounded.TrackChanges,
                                    contentDescription = null,
                                    tint = StrideColors.StrideEmerald,
                                    modifier = Modifier.size(26.dp)
                                )
                            }
                        }
                        Text(
                            text = "No Living Goals Yet",
                            style = MaterialTheme.typography.titleMedium,
                            color = StrideColors.TextPrimary
                        )
                        Text(
                            text = "Launch your first 2027 Living Goal with parallel strategy plans, subplans, and pace tracking.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = StrideColors.TextSecondary
                        )
                        Button(
                            onClick = onNewGoal,
                            shape = RoundedCornerShape(14.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StrideColors.StrideEmerald,
                                contentColor = StrideColors.AmoledBlack
                            )
                        ) {
                            Text("+ Create Living Goal", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        } else {
            items(data.goals, key = { it.id }) { goal ->
                LivingGoalCard(
                    data = data,
                    goal = goal,
                    onLogProgress = { onLogProgress(goal) },
                    onAddPlan = { onAddPlan(goal) },
                    onToggleTask = { pId, spId, tId -> onToggleTask(goal, pId, spId, tId) },
                    onDeleteGoal = { onDeleteGoal(goal) }
                )
            }
        }
    }
}

@Composable
private fun LivingGoalCard(
    data: StrideDashboardData,
    goal: LivingGoal,
    onLogProgress: () -> Unit,
    onAddPlan: () -> Unit,
    onToggleTask: (planId: String, subplanId: String, taskId: String) -> Unit,
    onDeleteGoal: () -> Unit
) {
    val pct = goal.progressPercent
    val expPct = goal.expectedPercent
    val onPace = goal.paceDeltaPercent >= 0
    val barColor = if (goal.status == "Completed" || onPace) StrideColors.StrideEmerald else StrideColors.WarningAmber

    LiquidGlassCard(
        modifier = Modifier.fillMaxWidth(),
        highlightBorder = goal.priority == "High"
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
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                    StatusPill(text = goal.category, color = StrideColors.InflowCyan)
                    StatusPill(
                        text = goal.priority,
                        color = when (goal.priority) {
                            "High" -> StrideColors.AlertCoral
                            "Medium" -> StrideColors.WarningAmber
                            else -> StrideColors.TextSecondary
                        }
                    )
                    StatusPill(
                        text = if (goal.status == "Completed") "Completed" else if (onPace) "On Pace" else "Behind",
                        color = barColor
                    )
                }

                IconButton(
                    onClick = onDeleteGoal,
                    modifier = Modifier.size(36.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.DeleteOutline,
                        contentDescription = "Delete goal ${goal.title}",
                        tint = StrideColors.TextMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.Top
                ) {
                    Text(
                        text = goal.title,
                        style = MaterialTheme.typography.titleLarge,
                        color = StrideColors.TextPrimary,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "$pct%",
                        style = MaterialTheme.typography.headlineSmall,
                        color = barColor
                    )
                }
                if (goal.description.isNotBlank()) {
                    Text(
                        text = goal.description,
                        style = MaterialTheme.typography.bodySmall,
                        color = StrideColors.TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            // Progress Bar with expected pace tick
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(16.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(Color.White.copy(alpha = 0.08f))
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((pct / 100f).coerceIn(0f, 1f))
                            .height(8.dp)
                            .clip(CircleShape)
                            .background(barColor)
                    )
                    Box(
                        modifier = Modifier
                            .fillMaxWidth((expPct / 100f).coerceIn(0.02f, 1f))
                            .height(16.dp),
                        contentAlignment = Alignment.CenterEnd
                    ) {
                        Box(
                            modifier = Modifier
                                .width(2.5.dp)
                                .height(16.dp)
                                .background(Color.White.copy(alpha = 0.9f), CircleShape)
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val valueText = if (goal.numericUnit) {
                        "${goal.currentValue}${goal.unitLabel} / ${goal.targetValue}${goal.unitLabel}"
                    } else {
                        "${data.formatMoney(goal.currentValue)} / ${data.formatMoney(goal.targetValue)}"
                    }
                    Text(
                        text = valueText,
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.SemiBold,
                        color = StrideColors.TextPrimary
                    )
                    Text(
                        text = "Expected $expPct% · Due ${goal.deadlineIso}",
                        style = MaterialTheme.typography.bodySmall,
                        color = StrideColors.TextMuted
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                LiquidSubCard(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("goal_log_progress_${goal.id}"),
                    cornerRadius = 12.dp,
                    borderColor = StrideColors.StrideEmerald.copy(alpha = 0.45f),
                    onClick = onLogProgress
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+ Log Progress",
                            style = MaterialTheme.typography.labelLarge,
                            color = StrideColors.StrideEmerald
                        )
                    }
                }
                LiquidSubCard(
                    modifier = Modifier
                        .weight(1f)
                        .testTag("goal_add_plan_${goal.id}"),
                    cornerRadius = 12.dp,
                    onClick = onAddPlan
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 10.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "+ Add Plan",
                            style = MaterialTheme.typography.labelLarge,
                            color = StrideColors.TextPrimary
                        )
                    }
                }
            }

            // Hierarchical Parallel Plans
            if (goal.plans.isNotEmpty()) {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text(
                        text = "PARALLEL EXECUTION PLANS (${goal.plans.size})",
                        style = MaterialTheme.typography.labelSmall,
                        color = StrideColors.TextMuted
                    )

                    goal.plans.forEachIndexed { idx, plan ->
                        LiquidSubCard(modifier = Modifier.fillMaxWidth()) {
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
                                        text = String.format("%02d · %s", idx + 1, plan.title),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = StrideColors.StrideMint,
                                        modifier = Modifier.weight(1f)
                                    )
                                    StatusPill(text = plan.status, color = StrideColors.StrideEmerald)
                                }

                                plan.subplans.forEach { sub ->
                                    Column(
                                        modifier = Modifier.padding(start = 4.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp)
                                    ) {
                                        Text(
                                            text = sub.title,
                                            style = MaterialTheme.typography.bodySmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = StrideColors.TextSecondary
                                        )
                                        sub.tasks.forEach { task ->
                                            Row(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .clip(RoundedCornerShape(8.dp))
                                                    .clickable { onToggleTask(plan.id, sub.id, task.id) }
                                                    .padding(vertical = 2.dp),
                                                verticalAlignment = Alignment.CenterVertically
                                            ) {
                                                Checkbox(
                                                    checked = task.done,
                                                    onCheckedChange = { onToggleTask(plan.id, sub.id, task.id) },
                                                    colors = CheckboxDefaults.colors(
                                                        checkedColor = StrideColors.StrideEmerald,
                                                        checkmarkColor = StrideColors.AmoledBlack,
                                                        uncheckedColor = StrideColors.TextMuted
                                                    ),
                                                    modifier = Modifier.size(36.dp)
                                                )
                                                Text(
                                                    text = task.title,
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = if (task.done) StrideColors.TextMuted else StrideColors.TextPrimary,
                                                    textDecoration = if (task.done) TextDecoration.LineThrough else TextDecoration.None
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
}
