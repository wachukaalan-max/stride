package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.model.AlertSeverity
import com.example.model.StrideCurrency
import com.example.model.WealthGraphStyle
import com.example.ui.components.LiquidSubCard
import com.example.ui.components.StatusPill
import com.example.ui.screens.strideTextFieldColors
import com.example.ui.theme.StrideColors
import com.example.viewmodel.StrideDashboardData
import java.util.Locale

@Composable
fun AlertsSheetContent(
    data: StrideDashboardData,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Stride Alerts", style = MaterialTheme.typography.headlineSmall, color = StrideColors.TextPrimary)
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = StrideColors.TextSecondary)
            }
        }

        if (data.alerts.isEmpty()) {
            LiquidSubCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "All systems nominal. No active budget or goal pace warnings.",
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = StrideColors.StrideMint
                )
            }
        } else {
            data.alerts.forEach { alert ->
                val color = when (alert.severity) {
                    AlertSeverity.WARNING -> StrideColors.WarningAmber
                    AlertSeverity.INFO -> StrideColors.InflowCyan
                    AlertSeverity.SUCCESS -> StrideColors.StrideEmerald
                }
                LiquidSubCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = color.copy(alpha = 0.45f)
                ) {
                    Text(
                        text = alert.message,
                        modifier = Modifier.padding(14.dp),
                        style = MaterialTheme.typography.bodyMedium,
                        color = color
                    )
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
    }
}

@Composable
fun SearchStrideSheetContent(
    data: StrideDashboardData,
    onDismiss: () -> Unit,
    onNavigateToTab: (Int) -> Unit
) {
    var query by remember { mutableStateOf("") }
    val q = query.trim()

    val matchingGoals = remember(q, data.goals) {
        if (q.isEmpty()) emptyList() else data.goals.filter {
            it.title.contains(q, ignoreCase = true) || it.category.contains(q, ignoreCase = true)
        }
    }
    val matchingTxs = remember(q, data.transactions) {
        if (q.isEmpty()) emptyList() else data.transactions.filter {
            it.title.contains(q, ignoreCase = true) || it.category.contains(q, ignoreCase = true)
        }
    }
    val matchingHabits = remember(q, data.habits) {
        if (q.isEmpty()) emptyList() else data.habits.filter {
            it.title.contains(q, ignoreCase = true) || it.routine.contains(q, ignoreCase = true)
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Search Stride", style = MaterialTheme.typography.headlineSmall, color = StrideColors.TextPrimary)
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = StrideColors.TextSecondary)
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Search goals, transactions, or habits...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("search_stride_input"),
            colors = strideTextFieldColors()
        )

        if (q.isEmpty()) {
            Text(
                text = "Type to search across your 2027 OS...",
                style = MaterialTheme.typography.bodySmall,
                color = StrideColors.TextMuted
            )
        } else if (matchingGoals.isEmpty() && matchingTxs.isEmpty() && matchingHabits.isEmpty()) {
            Text("No matches found for \"$q\".", style = MaterialTheme.typography.bodyMedium, color = StrideColors.TextSecondary)
        } else {
            matchingGoals.forEach { g ->
                LiquidSubCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onDismiss(); onNavigateToTab(1) }
                ) {
                    Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Goal · ${g.title}", style = MaterialTheme.typography.titleSmall, color = StrideColors.TextPrimary)
                        StatusPill(text = "${g.progressPercent}%", color = StrideColors.StrideEmerald)
                    }
                }
            }
            matchingTxs.forEach { tx ->
                LiquidSubCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onDismiss(); onNavigateToTab(2) }
                ) {
                    Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("${tx.category} · ${tx.title}", style = MaterialTheme.typography.titleSmall, color = StrideColors.TextPrimary)
                        Text(data.formatMoney(tx.amountCents), style = MaterialTheme.typography.titleSmall, color = StrideColors.InflowCyan)
                    }
                }
            }
            matchingHabits.forEach { h ->
                LiquidSubCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onDismiss(); onNavigateToTab(3) }
                ) {
                    Row(modifier = Modifier.padding(12.dp), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text("Habit · ${h.title}", style = MaterialTheme.typography.titleSmall, color = StrideColors.TextPrimary)
                        StatusPill(text = "${h.streak}d", color = StrideColors.WarningAmber)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
    }
}

@Composable
fun GraphSelectorSheetContent(
    currentStyle: WealthGraphStyle,
    onSelectStyle: (WealthGraphStyle) -> Unit,
    onDismiss: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Choose Wealth Graph Design", style = MaterialTheme.typography.headlineSmall, color = StrideColors.TextPrimary)
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = StrideColors.TextSecondary)
            }
        }
        WealthGraphStyle.entries.forEach { style ->
            val selected = style == currentStyle
            LiquidSubCard(
                modifier = Modifier.fillMaxWidth(),
                borderColor = if (selected) StrideColors.StrideEmerald else StrideColors.GlassBorderSubtle,
                onClick = {
                    onSelectStyle(style)
                    onDismiss()
                }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column {
                        Text(style.title, style = MaterialTheme.typography.titleSmall, color = if (selected) StrideColors.StrideMint else StrideColors.TextPrimary)
                        Text(style.subtitle, style = MaterialTheme.typography.bodySmall, color = StrideColors.TextMuted)
                    }
                    if (selected) {
                        StatusPill(text = "Active", color = StrideColors.StrideEmerald)
                    }
                }
            }
        }
        Spacer(modifier = Modifier.height(14.dp))
    }
}

@Composable
fun SettingsSheetContent(
    data: StrideDashboardData,
    isLocalVaultMode: Boolean,
    isRefreshingFx: Boolean,
    onRefreshFx: () -> Unit,
    onSaveSettings: (displayName: String, currency: StrideCurrency, style: WealthGraphStyle) -> Unit,
    onAddAccount: (name: String, type: String, balanceMajor: Double) -> Unit,
    onDeleteAccount: (String) -> Unit,
    onSignOut: () -> Unit,
    onDismiss: () -> Unit
) {
    var displayName by remember { mutableStateOf(data.profile?.displayName ?: "Alan") }
    var selectedCurrency by remember { mutableStateOf(data.displayCurrency) }
    var selectedGraph by remember { mutableStateOf(WealthGraphStyle.fromId(data.profile?.graphStyle)) }

    var showAddAccForm by remember { mutableStateOf(false) }
    var newAccName by remember { mutableStateOf("") }
    var newAccType by remember { mutableStateOf("Mobile Money") }
    var newAccBal by remember { mutableStateOf("") }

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
                    text = if (isLocalVaultMode) "SYSTEM CONTROL · PHONE VAULT (PIN)" else "SYSTEM CONTROL · CLOUD SYNC (GOOGLE)",
                    style = MaterialTheme.typography.labelSmall,
                    color = StrideColors.StrideEmerald
                )
                Text("Stride Settings", style = MaterialTheme.typography.headlineSmall, color = StrideColors.TextPrimary)
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = StrideColors.TextSecondary)
            }
        }

        OutlinedTextField(
            value = displayName,
            onValueChange = { displayName = it },
            label = { Text("Display Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("settings_name_input"),
            colors = strideTextFieldColors()
        )

        // Multi-Currency Switcher + Live FX Refresh
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column {
                Text("Reporting Currency", style = MaterialTheme.typography.titleMedium, color = StrideColors.TextPrimary)
                Text("Rates: ${data.fxRates.sourceLabel}", style = MaterialTheme.typography.bodySmall, color = StrideColors.StrideEmerald)
            }
            LiquidSubCard(
                modifier = Modifier.testTag("settings_refresh_fx_btn"),
                cornerRadius = 10.dp,
                borderColor = StrideColors.StrideEmerald.copy(alpha = 0.45f),
                onClick = onRefreshFx
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    if (isRefreshingFx) {
                        CircularProgressIndicator(modifier = Modifier.size(14.dp), color = StrideColors.StrideEmerald, strokeWidth = 2.dp)
                    } else {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Refresh FX rates", tint = StrideColors.StrideEmerald, modifier = Modifier.size(14.dp))
                    }
                    Text("Refresh FX", style = MaterialTheme.typography.labelMedium, color = StrideColors.StrideEmerald)
                }
            }
        }

        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            StrideCurrency.entries.forEach { cur ->
                val selected = cur == selectedCurrency
                val rate = data.fxRates.ratesFromKes[cur.code] ?: cur.fallbackRateFromKes
                LiquidSubCard(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("settings_currency_${cur.code.lowercase()}")
                        .clickable { selectedCurrency = cur },
                    borderColor = if (selected) StrideColors.StrideEmerald else StrideColors.GlassBorderSubtle
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text("${cur.code} · ${cur.displayName}", style = MaterialTheme.typography.titleSmall, color = if (selected) StrideColors.StrideMint else StrideColors.TextPrimary)
                            if (cur != StrideCurrency.KES) {
                                Text("1 KES = ${String.format(Locale.US, "%.4f", rate)} ${cur.code}", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextMuted)
                            }
                        }
                        StatusPill(text = cur.symbol, color = if (selected) StrideColors.StrideEmerald else StrideColors.TextSecondary)
                    }
                }
            }
        }

        // Graph Styles Selector
        Text("Home Wealth Graph Design", style = MaterialTheme.typography.titleMedium, color = StrideColors.TextPrimary)
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            WealthGraphStyle.entries.chunked(2).forEach { pair ->
                Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    pair.forEach { st ->
                        SheetChip(st.title, selectedGraph == st, Modifier.weight(1f)) { selectedGraph = st }
                    }
                }
            }
        }

        // Accounts Management
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Accounts (${data.accounts.size})", style = MaterialTheme.typography.titleMedium, color = StrideColors.TextPrimary)
            Text(
                text = if (showAddAccForm) "Cancel" else "+ Add Account",
                style = MaterialTheme.typography.labelLarge,
                color = StrideColors.StrideEmerald,
                modifier = Modifier.clickable { showAddAccForm = !showAddAccForm }
            )
        }

        if (showAddAccForm) {
            LiquidSubCard(modifier = Modifier.fillMaxWidth(), borderColor = StrideColors.StrideEmerald.copy(alpha = 0.4f)) {
                Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedTextField(
                        value = newAccName,
                        onValueChange = { newAccName = it },
                        label = { Text("Account Name (e.g. M-PESA, KCB)") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth(),
                        colors = strideTextFieldColors()
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Mobile Money", "Bank Account").forEach { t ->
                            SheetChip(t, newAccType == t, Modifier.weight(1f)) { newAccType = t }
                        }
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Investment", "Cash").forEach { t ->
                            SheetChip(t, newAccType == t, Modifier.weight(1f)) { newAccType = t }
                        }
                    }
                    OutlinedTextField(
                        value = newAccBal,
                        onValueChange = { newAccBal = it },
                        label = { Text("Balance (${selectedCurrency.code})") },
                        singleLine = true,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        modifier = Modifier.fillMaxWidth(),
                        colors = strideTextFieldColors()
                    )
                    Button(
                        onClick = {
                            val bal = newAccBal.toDoubleOrNull() ?: 0.0
                            if (newAccName.isNotBlank()) {
                                onAddAccount(newAccName, newAccType, bal)
                                newAccName = ""
                                newAccBal = ""
                                showAddAccForm = false
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(12.dp),
                        colors = ButtonDefaults.buttonColors(containerColor = StrideColors.StrideEmerald, contentColor = StrideColors.AmoledBlack)
                    ) {
                        Text("Add Account", fontWeight = FontWeight.Bold)
                    }
                }
            }
        }

        data.accounts.forEach { acc ->
            LiquidSubCard(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(acc.name, style = MaterialTheme.typography.titleSmall, color = StrideColors.TextPrimary)
                        Text("${acc.accountType} · ${data.formatMoney(acc.balanceCents)}", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                    }
                    IconButton(onClick = { onDeleteAccount(acc.id) }, modifier = Modifier.size(34.dp)) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete account", tint = StrideColors.TextMuted, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        Button(
            onClick = {
                onSaveSettings(displayName, selectedCurrency, selectedGraph)
                onDismiss()
            },
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_save_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StrideColors.StrideEmerald, contentColor = StrideColors.AmoledBlack)
        ) {
            Text("Save Settings", fontWeight = FontWeight.Bold)
        }

        OutlinedButton(
            onClick = {
                onDismiss()
                onSignOut()
            },
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("settings_sign_out_button"),
            shape = RoundedCornerShape(14.dp),
            border = BorderStroke(1.dp, StrideColors.AlertCoral.copy(alpha = 0.5f))
        ) {
            Icon(Icons.AutoMirrored.Rounded.Logout, contentDescription = null, tint = StrideColors.AlertCoral, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (isLocalVaultMode) "Lock Phone Vault" else "Sign Out of Google",
                color = StrideColors.AlertCoral,
                fontWeight = FontWeight.SemiBold
            )
        }

        Spacer(modifier = Modifier.height(14.dp))
    }
}
