package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.LivingGoal
import com.example.model.MomentumPillar
import com.example.ui.components.LiquidSubCard
import com.example.ui.components.StatusPill
import com.example.ui.screens.strideTextFieldColors
import com.example.ui.theme.StrideColors
import com.example.viewmodel.StrideDashboardData

@Composable
fun CreateGoalWizardSheetContent(
    data: StrideDashboardData,
    onDismiss: () -> Unit,
    onCreate: (
        title: String,
        description: String,
        category: String,
        priority: String,
        deadlineIso: String,
        targetInput: Double,
        isPercentageUnit: Boolean,
        planTitle: String,
        planContributionInput: Double,
        subplanTitle: String,
        firstTaskTitle: String
    ) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var title by remember { mutableStateOf("") }
    var description by remember { mutableStateOf("") }
    var category by remember { mutableStateOf("Financial") }
    var priority by remember { mutableStateOf("High") }
    var deadlineIso by remember { mutableStateOf("2027-12-31") }
    var isPercentageUnit by remember { mutableStateOf(false) }
    var targetText by remember { mutableStateOf("") }
    var planTitle by remember { mutableStateOf("Automate monthly savings") }
    var planContributionText by remember { mutableStateOf("") }
    var subplanTitle by remember { mutableStateOf("Direct Transfer Rule") }
    var firstTaskTitle by remember { mutableStateOf("Set recurring transfer on payday") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val categories = listOf("Financial", "Career", "Education", "Health", "Personal")
    val priorities = listOf("High", "Medium", "Low")

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text(
                    text = "NEW GOAL · STEP ${step + 1} OF 4",
                    style = MaterialTheme.typography.labelSmall,
                    color = StrideColors.StrideEmerald
                )
                Text(
                    text = "Create Living Goal",
                    style = MaterialTheme.typography.headlineSmall,
                    color = StrideColors.TextPrimary
                )
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = StrideColors.TextSecondary)
            }
        }

        // 4-segment indicator matching Screenshot_20261209-172228
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            for (i in 0..3) {
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .height(5.dp)
                        .clip(CircleShape)
                        .background(if (i <= step) StrideColors.StrideEmerald else Color.White.copy(alpha = 0.14f))
                )
            }
        }

        when (step) {
            0 -> {
                Text("Define your 2027 target & priority", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it; errorMsg = null },
                    label = { Text("Goal Title") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("goal_title_input"),
                    colors = strideTextFieldColors()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (Optional)") },
                    modifier = Modifier.fillMaxWidth(),
                    maxLines = 2,
                    colors = strideTextFieldColors()
                )
                Text("Category", style = MaterialTheme.typography.labelLarge, color = StrideColors.TextPrimary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.take(3).forEach { c ->
                        SheetChip(c, category == c, Modifier.weight(1f)) { category = c }
                    }
                }
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    categories.drop(3).forEach { c ->
                        SheetChip(c, category == c, Modifier.weight(1f)) { category = c }
                    }
                }
                Text("Priority", style = MaterialTheme.typography.labelLarge, color = StrideColors.TextPrimary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    priorities.forEach { p ->
                        SheetChip(p, priority == p, Modifier.weight(1f)) { priority = p }
                    }
                }
            }

            1 -> {
                Text("Set quantitative target & primary strategy", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    SheetChip("Currency (${data.displayCurrency.code})", !isPercentageUnit, Modifier.weight(1f)) {
                        isPercentageUnit = false
                    }
                    SheetChip("Percentage (%)", isPercentageUnit, Modifier.weight(1f)) {
                        isPercentageUnit = true
                        if (targetText.isBlank()) targetText = "100"
                    }
                }
                OutlinedTextField(
                    value = targetText,
                    onValueChange = { targetText = it; errorMsg = null },
                    label = { Text(if (isPercentageUnit) "Target Value (%)" else "Target Amount (${data.displayCurrency.code})") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth().testTag("goal_target_input"),
                    colors = strideTextFieldColors()
                )
                OutlinedTextField(
                    value = deadlineIso,
                    onValueChange = { deadlineIso = it },
                    label = { Text("Deadline (YYYY-MM-DD)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = strideTextFieldColors()
                )
                OutlinedTextField(
                    value = planTitle,
                    onValueChange = { planTitle = it },
                    label = { Text("Strategy / Plan Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("goal_plan_input"),
                    colors = strideTextFieldColors()
                )
            }

            2 -> {
                Text("Break down the first actionable subplan & task", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                OutlinedTextField(
                    value = subplanTitle,
                    onValueChange = { subplanTitle = it },
                    label = { Text("Subplan Track Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = strideTextFieldColors()
                )
                OutlinedTextField(
                    value = firstTaskTitle,
                    onValueChange = { firstTaskTitle = it },
                    label = { Text("First Checklist Task") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    colors = strideTextFieldColors()
                )
                OutlinedTextField(
                    value = planContributionText,
                    onValueChange = { planContributionText = it },
                    label = { Text("Expected Plan Contribution (Optional)") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                    modifier = Modifier.fillMaxWidth(),
                    colors = strideTextFieldColors()
                )
            }

            else -> {
                Text("Review Living Goal Blueprint", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                LiquidSubCard(modifier = Modifier.fillMaxWidth(), borderColor = StrideColors.StrideEmerald.copy(alpha = 0.45f)) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Text(title.ifBlank { "Untitled Goal" }, style = MaterialTheme.typography.titleMedium, color = StrideColors.TextPrimary)
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatusPill(text = category, color = StrideColors.InflowCyan)
                            StatusPill(text = priority, color = StrideColors.StrideEmerald)
                        }
                        Text(
                            text = "Target: ${targetText.ifBlank { "100" }} ${if (isPercentageUnit) "%" else data.displayCurrency.code} · Due $deadlineIso",
                            style = MaterialTheme.typography.bodySmall,
                            color = StrideColors.TextSecondary
                        )
                        if (planTitle.isNotBlank()) {
                            Text("Plan 01: $planTitle -> $subplanTitle", style = MaterialTheme.typography.bodySmall, color = StrideColors.StrideMint)
                        }
                    }
                }
            }
        }

        errorMsg?.let {
            Text(it, style = MaterialTheme.typography.bodySmall, color = StrideColors.AlertCoral)
        }

        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (step > 0) {
                OutlinedButton(
                    onClick = { step -= 1 },
                    modifier = Modifier.weight(1f).height(48.dp),
                    shape = RoundedCornerShape(14.dp),
                    border = BorderStroke(1.dp, StrideColors.GlassBorderTop)
                ) {
                    Text("Back", color = StrideColors.TextPrimary)
                }
            }
            Button(
                onClick = {
                    if (step == 0 && title.isBlank()) {
                        errorMsg = "Please enter a goal title."
                        return@Button
                    }
                    if (step == 1) {
                        val valNum = targetText.toDoubleOrNull() ?: 0.0
                        if (valNum <= 0.0) {
                            errorMsg = "Enter a positive target value."
                            return@Button
                        }
                    }
                    if (step < 3) {
                        step += 1
                    } else {
                        val finalTarget = (targetText.toDoubleOrNull() ?: 100.0).coerceAtLeast(1.0)
                        val contrib = planContributionText.toDoubleOrNull() ?: 0.0
                        onCreate(
                            title,
                            description,
                            category,
                            priority,
                            deadlineIso,
                            finalTarget,
                            isPercentageUnit,
                            planTitle,
                            contrib,
                            subplanTitle,
                            firstTaskTitle
                        )
                        onDismiss()
                    }
                },
                modifier = Modifier
                    .weight(1f)
                    .height(48.dp)
                    .testTag("goal_wizard_continue"),
                shape = RoundedCornerShape(14.dp),
                colors = ButtonDefaults.buttonColors(
                    containerColor = StrideColors.StrideEmerald,
                    contentColor = StrideColors.AmoledBlack
                )
            ) {
                Text(if (step < 3) "Continue ->" else "Launch Goal", fontWeight = FontWeight.Bold)
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
fun LogGoalProgressSheetContent(
    data: StrideDashboardData,
    goal: LivingGoal,
    onDismiss: () -> Unit,
    onSubmit: (Double) -> Unit
) {
    var deltaText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("LOG GOAL PROGRESS", style = MaterialTheme.typography.labelSmall, color = StrideColors.StrideEmerald)
                Text(goal.title, style = MaterialTheme.typography.titleLarge, color = StrideColors.TextPrimary)
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = StrideColors.TextSecondary)
            }
        }

        OutlinedTextField(
            value = deltaText,
            onValueChange = { deltaText = it; errorMsg = null },
            label = {
                Text(if (goal.numericUnit) "Progress Increment (${goal.unitLabel})" else "Contribution (${data.displayCurrency.code})")
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().testTag("log_goal_progress_input"),
            colors = strideTextFieldColors()
        )
        errorMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = StrideColors.AlertCoral) }

        Button(
            onClick = {
                val num = deltaText.toDoubleOrNull()
                if (num == null || num == 0.0) {
                    errorMsg = "Enter a valid non-zero progress amount."
                } else {
                    onSubmit(num)
                    onDismiss()
                }
            },
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_goal_progress_btn"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StrideColors.StrideEmerald, contentColor = StrideColors.AmoledBlack)
        ) {
            Text("Save Progress", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
fun AddPlanToGoalSheetContent(
    goal: LivingGoal,
    onDismiss: () -> Unit,
    onSubmit: (planTitle: String, subplanTitle: String, firstTask: String) -> Unit
) {
    var planTitle by remember { mutableStateOf("") }
    var subplanTitle by remember { mutableStateOf("Action Track") }
    var firstTask by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text("ADD PARALLEL PLAN", style = MaterialTheme.typography.labelSmall, color = StrideColors.StrideEmerald)
                Text(goal.title, style = MaterialTheme.typography.titleLarge, color = StrideColors.TextPrimary)
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = StrideColors.TextSecondary)
            }
        }
        OutlinedTextField(
            value = planTitle,
            onValueChange = { planTitle = it; errorMsg = null },
            label = { Text("Parallel Plan Title") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = strideTextFieldColors()
        )
        OutlinedTextField(
            value = subplanTitle,
            onValueChange = { subplanTitle = it },
            label = { Text("Subplan Track") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = strideTextFieldColors()
        )
        OutlinedTextField(
            value = firstTask,
            onValueChange = { firstTask = it },
            label = { Text("First Checklist Task") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = strideTextFieldColors()
        )
        errorMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = StrideColors.AlertCoral) }

        Button(
            onClick = {
                if (planTitle.isBlank()) {
                    errorMsg = "Plan title is required."
                } else {
                    onSubmit(planTitle, subplanTitle, firstTask)
                    onDismiss()
                }
            },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StrideColors.StrideEmerald, contentColor = StrideColors.AmoledBlack)
        ) {
            Text("Add Parallel Plan", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
fun PillarDiagnosticSheetContent(
    pillar: MomentumPillar,
    onDismiss: () -> Unit,
    onBoostAction: () -> Unit
) {
    val pillColor = when (pillar.statusLabel) {
        "On track" -> StrideColors.StrideEmerald
        "Needs attention" -> StrideColors.WarningAmber
        else -> StrideColors.AlertCoral
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("PILLAR DIAGNOSTIC", style = MaterialTheme.typography.labelSmall, color = pillColor)
                Text(pillar.title, style = MaterialTheme.typography.headlineSmall, color = StrideColors.TextPrimary)
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = StrideColors.TextSecondary)
            }
        }

        LiquidSubCard(modifier = Modifier.fillMaxWidth(), borderColor = pillColor.copy(alpha = 0.4f)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    Text("Actual vs Expected", style = MaterialTheme.typography.labelLarge, color = StrideColors.TextSecondary)
                    StatusPill(text = "${pillar.actualPercent}% / ${pillar.expectedPercent}%", color = pillColor)
                }
                Text(pillar.issueSummary, style = MaterialTheme.typography.bodyMedium, color = StrideColors.TextPrimary)
            }
        }

        LiquidSubCard(modifier = Modifier.fillMaxWidth(), borderColor = StrideColors.StrideEmerald.copy(alpha = 0.35f)) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Text("RECOMMENDED REMEDY", style = MaterialTheme.typography.labelSmall, color = StrideColors.StrideEmerald)
                Text(pillar.remedyAction, style = MaterialTheme.typography.bodyMedium, color = StrideColors.TextPrimary)
            }
        }

        Button(
            onClick = {
                onDismiss()
                onBoostAction()
            },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StrideColors.StrideEmerald, contentColor = StrideColors.AmoledBlack)
        ) {
            Text("Take Action Now", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
fun WeeklyReportSheetContent(
    data: StrideDashboardData,
    onDismiss: () -> Unit,
    onSpeakBriefing: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("2027 LIFE OS BRIEF", style = MaterialTheme.typography.labelSmall, color = StrideColors.StrideEmerald)
                Text("Weekly Executive Review", style = MaterialTheme.typography.headlineSmall, color = StrideColors.TextPrimary)
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = StrideColors.TextSecondary)
            }
        }

        LiquidSubCard(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                SummaryRow("Net Worth (${data.displayCurrency.code})", data.formatMoney(data.netWorthCents), StrideColors.StrideEmerald)
                SummaryRow("Monthly Saved", data.formatMoney(data.monthlySavingsCents), StrideColors.InflowCyan)
                SummaryRow("Monthly Spent", data.formatMoney(data.monthlyExpenseCents), StrideColors.AlertCoral)
                SummaryRow("Overall Life Score", "${data.overallLifeScore}%", StrideColors.StrideMint)
                SummaryRow("Habits Today", "${data.habitsDoneToday} / ${data.habits.size}", StrideColors.StrideEmerald)
            }
        }

        Button(
            onClick = {
                onSpeakBriefing()
                onDismiss()
            },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StrideColors.StrideEmerald, contentColor = StrideColors.AmoledBlack)
        ) {
            Text("Speak Audio Briefing", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
private fun SummaryRow(label: String, value: String, color: Color) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = StrideColors.TextSecondary)
        Text(value, style = MaterialTheme.typography.titleSmall, color = color)
    }
}

@Composable
fun SheetChip(
    label: String,
    selected: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit
) {
    LiquidSubCard(
        modifier = modifier.clickable(onClick = onClick),
        cornerRadius = 12.dp,
        borderColor = if (selected) StrideColors.StrideEmerald else StrideColors.GlassBorderSubtle
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 10.dp, horizontal = 6.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = if (selected) StrideColors.StrideMint else StrideColors.TextSecondary,
                maxLines = 1
            )
        }
    }
}
