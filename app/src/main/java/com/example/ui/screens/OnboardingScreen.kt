package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.systemBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.example.data.FxRatesSnapshot
import com.example.model.StrideCurrency
import com.example.ui.components.AmoledWavesBackground
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidSubCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.StrideColors

@Composable
fun OnboardingScreen(
    defaultName: String,
    fxRates: FxRatesSnapshot,
    onComplete: (
        displayName: String,
        currency: StrideCurrency,
        accountName: String?,
        accountType: String,
        accountBalanceMajor: Double,
        goalTitle: String?,
        goalTargetMajor: Double,
        habitTitle: String?,
        habitRoutine: String
    ) -> Unit
) {
    var step by remember { mutableIntStateOf(0) }
    var displayName by remember { mutableStateOf(defaultName.ifBlank { "Alan" }) }
    var selectedCurrency by remember { mutableStateOf(StrideCurrency.KES) }
    var accountName by remember { mutableStateOf("") }
    var accountType by remember { mutableStateOf("Mobile Money") }
    var accountBalanceText by remember { mutableStateOf("") }
    var goalTitle by remember { mutableStateOf("") }
    var goalTargetText by remember { mutableStateOf("") }
    var habitTitle by remember { mutableStateOf("") }
    var habitRoutine by remember { mutableStateOf("Morning") }

    val accountTypes = listOf("Mobile Money", "Bank Account", "Investment", "Cash")
    val routines = listOf("Morning", "Evening", "Anytime")

    Box(modifier = Modifier.fillMaxSize()) {
        AmoledWavesBackground()

        Column(
            modifier = Modifier
                .fillMaxSize()
                .systemBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 20.dp),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = "STRIDE · SETUP ${step + 1} OF 3",
                        style = MaterialTheme.typography.labelMedium,
                        color = StrideColors.StrideEmerald
                    )
                    Text(
                        text = when (step) {
                            0 -> "Identity & Currency"
                            1 -> "First Liquid Account"
                            else -> "First 2027 Goal & Habit"
                        },
                        style = MaterialTheme.typography.headlineMedium,
                        color = StrideColors.TextPrimary
                    )
                }
                TextButton(
                    onClick = {
                        onComplete(
                            displayName.ifBlank { "Alan" },
                            selectedCurrency,
                            null,
                            accountType,
                            0.0,
                            null,
                            0.0,
                            null,
                            habitRoutine
                        )
                    },
                    modifier = Modifier.testTag("onboarding_skip_button")
                ) {
                    Text("Skip Setup", color = StrideColors.TextSecondary)
                }
            }

            // Step indicator bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                for (i in 0..2) {
                    LiquidSubCard(
                        modifier = Modifier
                            .weight(1f)
                            .height(6.dp),
                        cornerRadius = 99.dp,
                        borderColor = if (i <= step) StrideColors.StrideEmerald else StrideColors.GlassBorderSubtle
                    ) {
                        if (i <= step) {
                            Box(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(0.dp)
                            ) {
                                androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
                                    drawRect(StrideColors.StrideEmerald)
                                }
                            }
                        }
                    }
                }
            }

            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), highlightBorder = true) {
                Column(
                    modifier = Modifier.padding(20.dp),
                    verticalArrangement = Arrangement.spacedBy(16.dp)
                ) {
                    when (step) {
                        0 -> {
                            Text(
                                text = "Choose your display name and live reporting currency. You can switch currencies anytime in Settings.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = StrideColors.TextSecondary
                            )
                            OutlinedTextField(
                                value = displayName,
                                onValueChange = { displayName = it },
                                label = { Text("Display Name") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("onboarding_name_input"),
                                colors = strideTextFieldColors()
                            )

                            Text(
                                text = "Primary Currency (${fxRates.sourceLabel})",
                                style = MaterialTheme.typography.titleSmall,
                                color = StrideColors.TextPrimary
                            )
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                StrideCurrency.entries.forEach { currency ->
                                    val selected = currency == selectedCurrency
                                    LiquidSubCard(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .clickable { selectedCurrency = currency },
                                        borderColor = if (selected) StrideColors.StrideEmerald else StrideColors.GlassBorderSubtle
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(14.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Column {
                                                Text(
                                                    text = "${currency.code} · ${currency.displayName}",
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = if (selected) StrideColors.StrideMint else StrideColors.TextPrimary
                                                )
                                                val rate = fxRates.ratesFromKes[currency.code] ?: currency.fallbackRateFromKes
                                                if (currency != StrideCurrency.KES) {
                                                    Text(
                                                        text = "1 KES ≈ ${String.format(java.util.Locale.US, "%.4f", rate)} ${currency.code}",
                                                        style = MaterialTheme.typography.bodySmall,
                                                        color = StrideColors.TextMuted
                                                    )
                                                }
                                            }
                                            StatusPill(
                                                text = currency.symbol,
                                                color = if (selected) StrideColors.StrideEmerald else StrideColors.TextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }

                        1 -> {
                            Text(
                                text = "Add your starting wallet, bank, or investment account (optional). Leave blank to start with an empty dashboard.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = StrideColors.TextSecondary
                            )
                            OutlinedTextField(
                                value = accountName,
                                onValueChange = { accountName = it },
                                label = { Text("Account Name (e.g. M-PESA, KCB, Monzo)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = strideTextFieldColors()
                            )
                            Text("Account Type", style = MaterialTheme.typography.titleSmall, color = StrideColors.TextPrimary)
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                accountTypes.take(2).forEach { t ->
                                    SelectableTypeChip(t, accountType == t, Modifier.weight(1f)) { accountType = t }
                                }
                            }
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                accountTypes.drop(2).forEach { t ->
                                    SelectableTypeChip(t, accountType == t, Modifier.weight(1f)) { accountType = t }
                                }
                            }
                            OutlinedTextField(
                                value = accountBalanceText,
                                onValueChange = { accountBalanceText = it },
                                label = { Text("Starting Balance (${selectedCurrency.code})") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth(),
                                colors = strideTextFieldColors()
                            )
                        }

                        else -> {
                            Text(
                                text = "Optionally seed your first 2027 Living Goal and daily Habit so your Momentum score wakes up immediately.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = StrideColors.TextSecondary
                            )
                            OutlinedTextField(
                                value = goalTitle,
                                onValueChange = { goalTitle = it },
                                label = { Text("First 2027 Goal (Optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = strideTextFieldColors()
                            )
                            OutlinedTextField(
                                value = goalTargetText,
                                onValueChange = { goalTargetText = it },
                                label = { Text("Target Amount (${selectedCurrency.code})") },
                                singleLine = true,
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                                modifier = Modifier.fillMaxWidth(),
                                colors = strideTextFieldColors()
                            )
                            OutlinedTextField(
                                value = habitTitle,
                                onValueChange = { habitTitle = it },
                                label = { Text("First Daily Habit (Optional)") },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth(),
                                colors = strideTextFieldColors()
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                routines.forEach { r ->
                                    SelectableTypeChip(r, habitRoutine == r, Modifier.weight(1f)) { habitRoutine = r }
                                }
                            }
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (step > 0) {
                    OutlinedButton(
                        onClick = { step -= 1 },
                        modifier = Modifier
                            .weight(1f)
                            .height(52.dp),
                        shape = RoundedCornerShape(16.dp),
                        border = BorderStroke(1.dp, StrideColors.GlassBorderTop)
                    ) {
                        Text("Back", color = StrideColors.TextPrimary)
                    }
                }
                Button(
                    onClick = {
                        if (step < 2) {
                            step += 1
                        } else {
                            onComplete(
                                displayName.ifBlank { "Alan" },
                                selectedCurrency,
                                accountName.takeIf { it.isNotBlank() },
                                accountType,
                                accountBalanceText.toDoubleOrNull() ?: 0.0,
                                goalTitle.takeIf { it.isNotBlank() },
                                goalTargetText.toDoubleOrNull() ?: 0.0,
                                habitTitle.takeIf { it.isNotBlank() },
                                habitRoutine
                            )
                        }
                    },
                    modifier = Modifier
                        .weight(1f)
                        .height(52.dp)
                        .testTag("onboarding_continue_button"),
                    shape = RoundedCornerShape(16.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StrideColors.StrideEmerald,
                        contentColor = StrideColors.AmoledBlack
                    )
                ) {
                    Text(
                        text = if (step < 2) "Continue ->" else "Launch Stride",
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
    }
}

@Composable
private fun SelectableTypeChip(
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
                .padding(vertical = 12.dp, horizontal = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = if (selected) StrideColors.StrideMint else StrideColors.TextSecondary
            )
        }
    }
}

@Composable
fun strideTextFieldColors() = OutlinedTextFieldDefaults.colors(
    focusedBorderColor = StrideColors.StrideEmerald,
    unfocusedBorderColor = StrideColors.GlassBorderTop,
    focusedLabelColor = StrideColors.StrideEmerald,
    unfocusedLabelColor = StrideColors.TextSecondary,
    focusedTextColor = StrideColors.TextPrimary,
    unfocusedTextColor = StrideColors.TextPrimary,
    cursorColor = StrideColors.StrideEmerald
)
