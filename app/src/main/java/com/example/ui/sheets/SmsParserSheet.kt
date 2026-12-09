package com.example.ui.sheets

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoFixHigh
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Sms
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
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.data.CurrencyFormatter
import com.example.data.ParsedSmsTransaction
import com.example.data.SmsTransactionParser
import com.example.model.FinancialAccount
import com.example.ui.components.LiquidSubCard
import com.example.ui.components.StatusPill
import com.example.ui.screens.strideTextFieldColors
import com.example.ui.theme.StrideColors
import com.example.viewmodel.StrideDashboardData

@Composable
fun SmsParserSheetContent(
    data: StrideDashboardData,
    onDismiss: () -> Unit,
    onAutoLogBatch: (List<ParsedSmsTransaction>, FinancialAccount?) -> Unit
) {
    var smsInput by remember {
        mutableStateOf(SmsTransactionParser.sampleSmsAlerts.first().body)
    }
    var sampleIndex by remember { mutableIntStateOf(0) }
    var selectedAccount by remember { mutableStateOf<FinancialAccount?>(null) }
    var categoryOverrides by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    val parsedList = remember(smsInput, categoryOverrides) {
        val blocks = smsInput
            .split(Regex("""\n\s*\n+|\n"""))
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        SmsTransactionParser.parseBatch(blocks).map { item ->
            val override = categoryOverrides[item.referenceCode]
            if (override != null) item.copy(category = override) else item
        }
    }

    val categories = listOf("Food", "Transport", "Utilities", "Shopping", "Entertainment", "Rent", "Salary", "Savings", "General")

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
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Sms, contentDescription = null, tint = StrideColors.StrideEmerald, modifier = Modifier.size(22.dp))
                Column {
                    Text("AUTOMATED LEDGER PARSER", style = MaterialTheme.typography.labelSmall, color = StrideColors.StrideEmerald)
                    Text("M-PESA & Bank SMS Simulator", style = MaterialTheme.typography.titleLarge, color = StrideColors.TextPrimary)
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = StrideColors.TextSecondary)
            }
        }

        Text(
            text = "Simulate incoming M-PESA or bank SMS alerts (or paste alerts below) to automatically extract, categorize, and add transactions to your ledger.",
            style = MaterialTheme.typography.bodySmall,
            color = StrideColors.TextSecondary
        )

        // Simulator Quick Triggers
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = {
                    sampleIndex = (sampleIndex + 1) % SmsTransactionParser.sampleSmsAlerts.size
                    smsInput = SmsTransactionParser.sampleSmsAlerts[sampleIndex].body
                    categoryOverrides = emptyMap()
                },
                modifier = Modifier.weight(1f).testTag("sms_next_sample_btn"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, StrideColors.StrideEmerald.copy(alpha = 0.5f))
            ) {
                Text("Next Alert", color = StrideColors.StrideEmerald, fontWeight = FontWeight.SemiBold)
            }

            OutlinedButton(
                onClick = {
                    smsInput = SmsTransactionParser.sampleSmsAlerts.take(5).joinToString("\n") { it.body }
                    categoryOverrides = emptyMap()
                },
                modifier = Modifier.weight(1f).testTag("sms_load_batch_btn"),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, StrideColors.InflowCyan.copy(alpha = 0.5f))
            ) {
                Text("Simulate 5 Alerts", color = StrideColors.InflowCyan, fontWeight = FontWeight.SemiBold)
            }
        }

        // Sample template chips
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            SmsTransactionParser.sampleSmsAlerts.forEach { tpl ->
                Box(
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(StrideColors.SurfaceElevated)
                        .clickable {
                            smsInput = tpl.body
                            categoryOverrides = emptyMap()
                        }
                        .padding(horizontal = 12.dp, vertical = 7.dp)
                ) {
                    Text(tpl.label, style = MaterialTheme.typography.labelMedium, color = StrideColors.TextSecondary)
                }
            }
        }

        OutlinedTextField(
            value = smsInput,
            onValueChange = { smsInput = it },
            label = { Text("Mock SMS Alert Payload (one per line)") },
            modifier = Modifier
                .fillMaxWidth()
                .testTag("sms_raw_input"),
            minLines = 3,
            maxLines = 6,
            colors = strideTextFieldColors()
        )

        if (data.accounts.isNotEmpty()) {
            Text("Target Account (Auto-matched if unset)", style = MaterialTheme.typography.labelLarge, color = StrideColors.TextPrimary)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                SheetChip("Auto-Match", selectedAccount == null) { selectedAccount = null }
                data.accounts.forEach { acc ->
                    SheetChip(acc.name, selectedAccount?.id == acc.id) { selectedAccount = acc }
                }
            }
        }

        Text(
            text = "PARSED PREVIEW (${parsedList.size} DETECTED)",
            style = MaterialTheme.typography.labelSmall,
            color = StrideColors.StrideMint
        )

        if (parsedList.isEmpty()) {
            LiquidSubCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "No valid currency alerts detected yet. Tap 'Next Alert' or 'Simulate 5 Alerts' above.",
                    modifier = Modifier.padding(14.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = StrideColors.TextMuted
                )
            }
        } else {
            parsedList.forEach { item ->
                val kesCents = CurrencyFormatter.convertMajorToKesCents(
                    item.amountMajor,
                    item.currency,
                    data.fxRates.ratesFromKes
                )
                val (typeColor, prefix) = when (item.txType) {
                    "income" -> StrideColors.StrideEmerald to "+"
                    "savings" -> StrideColors.InflowCyan to ""
                    else -> StrideColors.AlertCoral to "-"
                }
                LiquidSubCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = typeColor.copy(alpha = 0.35f)
                ) {
                    Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("${item.provider} · Ref ${item.referenceCode}", style = MaterialTheme.typography.labelSmall, color = StrideColors.TextMuted)
                                Text(item.merchantTitle, style = MaterialTheme.typography.titleSmall, color = StrideColors.TextPrimary)
                            }
                            Text(
                                text = "$prefix${data.formatMoney(kesCents)}",
                                style = MaterialTheme.typography.titleMedium,
                                color = typeColor
                            )
                        }

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            StatusPill(text = item.txType.uppercase(), color = typeColor)
                            categories.forEach { cat ->
                                val active = item.category == cat
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(if (active) StrideColors.StrideEmerald else StrideColors.SurfaceElevated)
                                        .clickable {
                                            categoryOverrides = categoryOverrides + (item.referenceCode to cat)
                                        }
                                        .padding(horizontal = 10.dp, vertical = 4.dp)
                                ) {
                                    Text(
                                        text = cat,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (active) StrideColors.AmoledBlack else StrideColors.TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        Button(
            onClick = {
                onAutoLogBatch(parsedList, selectedAccount)
                onDismiss()
            },
            enabled = parsedList.isNotEmpty(),
            modifier = Modifier
                .fillMaxWidth()
                .height(50.dp)
                .testTag("sms_auto_log_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(
                containerColor = StrideColors.StrideEmerald,
                contentColor = StrideColors.AmoledBlack
            )
        ) {
            Icon(Icons.Rounded.AutoFixHigh, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = if (parsedList.size <= 1) "Auto-Add Parsed Transaction" else "Auto-Add ${parsedList.size} Parsed Transactions",
                fontWeight = FontWeight.ExtraBold
            )
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}
