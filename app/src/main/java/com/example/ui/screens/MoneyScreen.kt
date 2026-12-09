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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccountBalanceWallet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.SouthWest
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.model.AssetItem
import com.example.model.BudgetCategory
import com.example.model.LiabilityItem
import com.example.model.LivingGoal
import com.example.model.SurplusAllocationStrategy
import com.example.model.WealthGraphStyle
import com.example.ui.charts.WealthFlowChart
import androidx.compose.material.icons.rounded.Sms
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidSubCard
import com.example.ui.components.SavingsGoalTrackerCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.StrideColors
import com.example.viewmodel.StrideDashboardData
import java.util.Locale

@Composable
fun MoneyScreen(
    data: StrideDashboardData,
    onManageAccountsInSettings: () -> Unit,
    onAddTransaction: (String) -> Unit,
    onScanReceipt: () -> Unit,
    onOpenSmsParser: () -> Unit,
    onAddOrEditBudget: (BudgetCategory?) -> Unit,
    onAddAsset: () -> Unit,
    onDeleteAsset: (AssetItem) -> Unit,
    onAddLiability: () -> Unit,
    onDeleteLiability: (LiabilityItem) -> Unit,
    onDepositToGoal: (LivingGoal) -> Unit,
    onCreateSavingsGoal: () -> Unit,
    onUpdateSavingsRules: (Boolean, Int, SurplusAllocationStrategy, String?) -> Unit,
    onAllocateSurplusNow: () -> Unit
) {
    var selectedSegment by remember { mutableIntStateOf(0) }
    val segments = listOf("Overview", "Budgets", "Net Worth")

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 104.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(
                            text = "Money & Wealth",
                            style = MaterialTheme.typography.headlineMedium,
                            color = StrideColors.TextPrimary
                        )
                        Text(
                            text = "Reporting in ${data.displayCurrency.code} (${data.fxRates.sourceLabel})",
                            style = MaterialTheme.typography.bodySmall,
                            color = StrideColors.StrideEmerald
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        LiquidSubCard(
                            modifier = Modifier.testTag("money_sms_parser_btn"),
                            cornerRadius = 12.dp,
                            borderColor = StrideColors.InflowCyan.copy(alpha = 0.45f),
                            onClick = onOpenSmsParser
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Sms,
                                    contentDescription = "SMS parser",
                                    tint = StrideColors.InflowCyan,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "SMS Alert",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = StrideColors.InflowCyan
                                )
                            }
                        }

                        LiquidSubCard(
                            modifier = Modifier.testTag("money_scan_receipt_btn"),
                            cornerRadius = 12.dp,
                            borderColor = StrideColors.StrideEmerald.copy(alpha = 0.45f),
                            onClick = onScanReceipt
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 9.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.DocumentScanner,
                                    contentDescription = "Scan receipt",
                                    tint = StrideColors.StrideEmerald,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Receipt",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = StrideColors.StrideEmerald
                                )
                            }
                        }
                    }
                }

                // Segmented Pill Switcher
                LiquidGlassCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 16.dp) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(5.dp),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        segments.forEachIndexed { idx, title ->
                            val selected = selectedSegment == idx
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(if (selected) StrideColors.StrideEmerald else Color.Transparent)
                                    .clickable { selectedSegment = idx }
                                    .padding(vertical = 10.dp)
                                    .testTag("money_segment_${title.lowercase().replace(" ", "_")}"),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = title,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) StrideColors.AmoledBlack else StrideColors.TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        when (selectedSegment) {
            0 -> {
                // ACCOUNTS CAROUSEL
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text("Accounts (${data.accounts.size})", style = MaterialTheme.typography.titleMedium, color = StrideColors.TextPrimary)
                            Text(
                                text = "Manage in Settings ->",
                                style = MaterialTheme.typography.labelLarge,
                                color = StrideColors.StrideEmerald,
                                modifier = Modifier.clickable(onClick = onManageAccountsInSettings)
                            )
                        }

                        if (data.accounts.isEmpty()) {
                            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), onClick = onManageAccountsInSettings) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.AccountBalanceWallet,
                                            contentDescription = null,
                                            tint = StrideColors.StrideEmerald
                                        )
                                        Column {
                                            Text("No accounts yet", style = MaterialTheme.typography.titleSmall, color = StrideColors.TextPrimary)
                                            Text("Add M-PESA, bank, or cash wallet", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                                        }
                                    }
                                    StatusPill(text = "+ Add", color = StrideColors.StrideEmerald)
                                }
                            }
                        } else {
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(data.accounts, key = { it.id }) { acc ->
                                    val sharePct = if (data.totalLiquidCashCents > 0L) {
                                        ((acc.balanceCents * 100.0) / data.totalLiquidCashCents).toInt().coerceIn(0, 100)
                                    } else 0
                                    LiquidGlassCard(
                                        modifier = Modifier.width(204.dp),
                                        cornerRadius = 18.dp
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
                                                Text(
                                                    text = acc.accountType.uppercase(),
                                                    style = MaterialTheme.typography.labelSmall,
                                                    color = StrideColors.TextMuted
                                                )
                                                StatusPill(text = "$sharePct%", color = StrideColors.StrideEmerald)
                                            }
                                            Text(
                                                text = acc.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                color = StrideColors.TextPrimary,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = data.formatMoney(acc.balanceCents),
                                                style = MaterialTheme.typography.titleLarge,
                                                color = StrideColors.StrideMint
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                // MONTHLY CASHFLOW STACKED BAR + SAVINGS RATE
                item {
                    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Monthly Cashflow", style = MaterialTheme.typography.titleMedium, color = StrideColors.TextPrimary)
                                StatusPill(
                                    text = "${String.format(Locale.US, "%.1f", data.savingsRatePercent)}% Saved",
                                    color = StrideColors.StrideEmerald
                                )
                            }

                            val totalFlow = (data.monthlyIncomeCents + data.monthlyExpenseCents + data.monthlySavingsCents)
                                .coerceAtLeast(1L).toFloat()
                            val incFrac = (data.monthlyIncomeCents / totalFlow).coerceIn(0f, 1f)
                            val savFrac = (data.monthlySavingsCents / totalFlow).coerceIn(0f, 1f)
                            val expFrac = (data.monthlyExpenseCents / totalFlow).coerceIn(0f, 1f)

                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(12.dp)
                                    .clip(CircleShape)
                                    .background(Color.White.copy(alpha = 0.08f))
                            ) {
                                if (incFrac > 0f) {
                                    Box(modifier = Modifier.weight(incFrac).fillMaxHeight().background(StrideColors.StrideEmerald))
                                }
                                if (savFrac > 0f) {
                                    Box(modifier = Modifier.weight(savFrac).fillMaxHeight().background(StrideColors.InflowCyan))
                                }
                                if (expFrac > 0f) {
                                    Box(modifier = Modifier.weight(expFrac).fillMaxHeight().background(StrideColors.AlertCoral))
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text("Income", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextMuted)
                                    Text(data.formatMoney(data.monthlyIncomeCents), style = MaterialTheme.typography.titleSmall, color = StrideColors.StrideEmerald)
                                }
                                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Saved", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextMuted)
                                    Text(data.formatMoney(data.monthlySavingsCents), style = MaterialTheme.typography.titleSmall, color = StrideColors.InflowCyan)
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text("Expenses", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextMuted)
                                    Text(data.formatMoney(data.monthlyExpenseCents), style = MaterialTheme.typography.titleSmall, color = StrideColors.AlertCoral)
                                }
                            }
                        }
                    }
                }

                // RECENT TRANSACTIONS
                item {
                    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text("Recent Transactions", style = MaterialTheme.typography.titleMedium, color = StrideColors.TextPrimary)
                                Text(
                                    text = "+ Log",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = StrideColors.StrideEmerald,
                                    modifier = Modifier.clickable { onAddTransaction("expense") }
                                )
                            }

                            if (data.transactions.isEmpty()) {
                                LiquidSubCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    onClick = { onAddTransaction("expense") }
                                ) {
                                    Text(
                                        text = "+ Log your first expense, income, or transfer",
                                        modifier = Modifier.padding(14.dp),
                                        style = MaterialTheme.typography.titleSmall,
                                        color = StrideColors.StrideEmerald
                                    )
                                }
                            } else {
                                data.transactions.take(15).forEach { tx ->
                                    val (icon, tint, sign) = when (tx.txType) {
                                        "income" -> Triple(Icons.Rounded.SouthWest, StrideColors.StrideEmerald, "+")
                                        "savings" -> Triple(Icons.Rounded.Savings, StrideColors.InflowCyan, "")
                                        else -> Triple(Icons.Rounded.ArrowOutward, StrideColors.AlertCoral, "-")
                                    }
                                    LiquidSubCard(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Row(
                                                verticalAlignment = Alignment.CenterVertically,
                                                horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                modifier = Modifier.weight(1f)
                                            ) {
                                                Box(
                                                    modifier = Modifier
                                                        .size(36.dp)
                                                        .clip(CircleShape)
                                                        .background(tint.copy(alpha = 0.14f)),
                                                    contentAlignment = Alignment.Center
                                                ) {
                                                    Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(16.dp))
                                                }
                                                Column {
                                                    Text(
                                                        text = tx.title,
                                                        style = MaterialTheme.typography.titleSmall,
                                                        color = StrideColors.TextPrimary,
                                                        maxLines = 1,
                                                        overflow = TextOverflow.Ellipsis
                                                    )
                                                    Text(
                                                        text = "${tx.category} · ${tx.dateIso}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = StrideColors.TextMuted
                                                    )
                                                }
                                            }
                                            Text(
                                                text = "$sign${data.formatMoney(tx.amountCents)}",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = tint
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            1 -> {
                // BUDGETS TAB
                item {
                    val totalLimit = data.budgets.sumOf { it.limitCents }
                    val totalSpent = data.budgets.sumOf { data.budgetSpendByCategory[it.category] ?: 0L }
                    val remaining = (totalLimit - totalSpent).coerceAtLeast(0L)

                    LiquidGlassCard(modifier = Modifier.fillMaxWidth(), highlightBorder = true) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column {
                                    Text("MONTHLY BUDGET REMAINING", style = MaterialTheme.typography.labelSmall, color = StrideColors.StrideEmerald)
                                    Text(data.formatMoney(remaining), style = MaterialTheme.typography.headlineLarge, color = StrideColors.TextPrimary)
                                }
                                Button(
                                    onClick = { onAddOrEditBudget(null) },
                                    modifier = Modifier.testTag("add_budget_button"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = StrideColors.StrideEmerald,
                                        contentColor = StrideColors.AmoledBlack
                                    )
                                ) {
                                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(4.dp))
                                    Text("Add Budget", fontWeight = FontWeight.Bold)
                                }
                            }
                            Text(
                                text = "Spent ${data.formatMoney(totalSpent)} of ${data.formatMoney(totalLimit)} allocated",
                                style = MaterialTheme.typography.bodySmall,
                                color = StrideColors.TextSecondary
                            )
                        }
                    }
                }

                item {
                    SavingsGoalTrackerCard(
                        data = data,
                        onDepositToGoal = onDepositToGoal,
                        onCreateSavingsGoal = onCreateSavingsGoal,
                        onCreateBudget = { onAddOrEditBudget(null) },
                        onUpdateAutomationRules = onUpdateSavingsRules,
                        onAllocateSurplusNow = onAllocateSurplusNow
                    )
                }

                if (data.budgets.isEmpty()) {
                    item {
                        LiquidGlassCard(modifier = Modifier.fillMaxWidth(), onClick = { onAddOrEditBudget(null) }) {
                            Text(
                                text = "+ Set your first monthly category budget (Food, Transport, Rent...)",
                                modifier = Modifier.padding(18.dp),
                                style = MaterialTheme.typography.titleSmall,
                                color = StrideColors.StrideEmerald
                            )
                        }
                    }
                } else {
                    items(data.budgets, key = { it.id }) { budget ->
                        val spent = data.budgetSpendByCategory[budget.category] ?: 0L
                        val pct = if (budget.limitCents > 0L) ((spent * 100L) / budget.limitCents).toInt() else 0
                        val color = when {
                            pct >= 100 -> StrideColors.AlertCoral
                            pct >= 80 -> StrideColors.WarningAmber
                            else -> StrideColors.StrideEmerald
                        }
                        LiquidGlassCard(
                            modifier = Modifier.fillMaxWidth(),
                            onClick = { onAddOrEditBudget(budget) }
                        ) {
                            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(budget.category, style = MaterialTheme.typography.titleMedium, color = StrideColors.TextPrimary)
                                    StatusPill(text = "$pct%", color = color)
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(8.dp)
                                        .clip(CircleShape)
                                        .background(Color.White.copy(alpha = 0.08f))
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth((pct / 100f).coerceIn(0f, 1f))
                                            .fillMaxHeight()
                                            .clip(CircleShape)
                                            .background(color)
                                    )
                                }
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text("Spent: ${data.formatMoney(spent)}", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                                    Text("Limit: ${data.formatMoney(budget.limitCents)} (Tap to edit)", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextMuted)
                                }
                            }
                        }
                    }
                }
            }

            else -> {
                // NET WORTH TAB
                item {
                    LiquidGlassCard(modifier = Modifier.fillMaxWidth(), highlightBorder = true) {
                        Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text("CALCULATED NET WORTH", style = MaterialTheme.typography.labelSmall, color = StrideColors.StrideEmerald)
                            Text(data.formatMoney(data.netWorthCents), style = MaterialTheme.typography.displaySmall, color = StrideColors.TextPrimary)
                            WealthFlowChart(data = data, style = WealthGraphStyle.WAVE_OVERLAP)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Button(
                                    onClick = onAddAsset,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("networth_add_asset_btn"),
                                    shape = RoundedCornerShape(14.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = StrideColors.StrideEmerald,
                                        contentColor = StrideColors.AmoledBlack
                                    )
                                ) {
                                    Text("+ Asset", fontWeight = FontWeight.Bold)
                                }
                                LiquidSubCard(
                                    modifier = Modifier
                                        .weight(1f)
                                        .height(40.dp)
                                        .testTag("networth_add_debt_btn"),
                                    cornerRadius = 14.dp,
                                    borderColor = StrideColors.AlertCoral.copy(alpha = 0.45f),
                                    onClick = onAddLiability
                                ) {
                                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                                        Text("+ Liability", style = MaterialTheme.typography.labelLarge, color = StrideColors.AlertCoral)
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Assets (${data.assets.size})", style = MaterialTheme.typography.titleMedium, color = StrideColors.TextPrimary)
                                Text(data.formatMoney(data.totalAssetsCents), style = MaterialTheme.typography.titleSmall, color = StrideColors.StrideEmerald)
                            }
                            if (data.assets.isEmpty()) {
                                Text(
                                    text = "Liquid accounts count toward total assets. Add physical assets, stocks, or property above.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StrideColors.TextMuted
                                )
                            } else {
                                data.assets.forEach { asset ->
                                    LiquidSubCard(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(asset.name, style = MaterialTheme.typography.titleSmall, color = StrideColors.TextPrimary)
                                                Text(asset.category, style = MaterialTheme.typography.bodySmall, color = StrideColors.TextMuted)
                                            }
                                            Text(data.formatMoney(asset.valueCents), style = MaterialTheme.typography.titleSmall, color = StrideColors.StrideEmerald)
                                            IconButton(onClick = { onDeleteAsset(asset) }, modifier = Modifier.size(32.dp)) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete asset", tint = StrideColors.TextMuted, modifier = Modifier.size(16.dp))
                                            }
                                        }
                                    }
                                }
                            }
                        }
                    }
                }

                item {
                    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text("Liabilities (${data.liabilities.size})", style = MaterialTheme.typography.titleMedium, color = StrideColors.TextPrimary)
                                Text(data.formatMoney(data.totalLiabilitiesCents), style = MaterialTheme.typography.titleSmall, color = StrideColors.AlertCoral)
                            }
                            if (data.liabilities.isEmpty()) {
                                Text(
                                    text = "No debts or liabilities recorded.",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = StrideColors.TextMuted
                                )
                            } else {
                                data.liabilities.forEach { debt ->
                                    LiquidSubCard(modifier = Modifier.fillMaxWidth()) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(12.dp),
                                            verticalAlignment = Alignment.CenterVertically,
                                            horizontalArrangement = Arrangement.SpaceBetween
                                        ) {
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(debt.name, style = MaterialTheme.typography.titleSmall, color = StrideColors.TextPrimary)
                                                Text(debt.category, style = MaterialTheme.typography.bodySmall, color = StrideColors.TextMuted)
                                            }
                                            Text(data.formatMoney(debt.balanceCents), style = MaterialTheme.typography.titleSmall, color = StrideColors.AlertCoral)
                                            IconButton(onClick = { onDeleteLiability(debt) }, modifier = Modifier.size(32.dp)) {
                                                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete liability", tint = StrideColors.TextMuted, modifier = Modifier.size(16.dp))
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
