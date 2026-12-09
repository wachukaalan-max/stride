package com.example.ui.sheets

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.material.icons.rounded.AccountBalance
import androidx.compose.material.icons.rounded.ArrowOutward
import androidx.compose.material.icons.rounded.CheckBox
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreditCard
import androidx.compose.material.icons.rounded.DocumentScanner
import androidx.compose.material.icons.rounded.Savings
import androidx.compose.material.icons.rounded.Sms
import androidx.compose.material.icons.rounded.SouthWest
import androidx.compose.material.icons.rounded.TrackChanges
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.model.BudgetCategory
import com.example.model.FinancialAccount
import com.example.model.UiState
import com.example.ui.components.LiquidSubCard
import com.example.ui.screens.QuickActionType
import com.example.ui.screens.decodeBitmapFromUri
import com.example.ui.screens.strideTextFieldColors
import com.example.ui.theme.StrideColors
import com.example.viewmodel.StrideAiViewModel
import com.example.viewmodel.StrideDashboardData

@Composable
fun AddTransactionSheetContent(
    data: StrideDashboardData,
    initialType: String,
    prefillMerchant: String = "",
    prefillAmount: String = "",
    prefillCategory: String = "Food",
    aiViewModel: StrideAiViewModel,
    onDismiss: () -> Unit,
    onSubmit: (
        title: String,
        amountMajor: Double,
        txType: String,
        category: String,
        account: FinancialAccount?,
        destinationAccount: FinancialAccount?
    ) -> Unit
) {
    val context = LocalContext.current
    val receiptState by aiViewModel.receiptState.collectAsStateWithLifecycle()

    var txType by remember { mutableStateOf(initialType) }
    var title by remember { mutableStateOf(prefillMerchant) }
    var amountText by remember { mutableStateOf(prefillAmount) }
    var category by remember { mutableStateOf(prefillCategory) }
    var selectedAccount by remember { mutableStateOf(data.accounts.firstOrNull()) }
    var destinationAccount by remember { mutableStateOf(data.accounts.getOrNull(1)) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val receiptPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            decodeBitmapFromUri(context, it)?.let { bmp ->
                aiViewModel.analyzeReceipt(bmp, data.displayCurrency.code)
            }
        }
    }

    LaunchedEffect(receiptState) {
        val state = receiptState
        if (state is UiState.Success) {
            val parsed = state.data
            title = parsed.merchant
            if (parsed.amountMajor > 0.0) {
                amountText = parsed.amountMajor.toString()
            }
            category = parsed.category
            txType = parsed.txType
            aiViewModel.clearReceiptState()
        }
    }

    val categories = listOf("Food", "Transport", "Utilities", "Shopping", "Rent", "Salary", "General")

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
            Column {
                Text("RECORD FLOW", style = MaterialTheme.typography.labelSmall, color = StrideColors.StrideEmerald)
                Text("Log Transaction", style = MaterialTheme.typography.headlineSmall, color = StrideColors.TextPrimary)
            }
            Row(verticalAlignment = Alignment.CenterVertically) {
                LiquidSubCard(
                    modifier = Modifier.testTag("sheet_scan_receipt_btn"),
                    cornerRadius = 12.dp,
                    borderColor = StrideColors.StrideEmerald.copy(alpha = 0.45f),
                    onClick = {
                        receiptPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                    }
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        if (receiptState is UiState.Loading) {
                            CircularProgressIndicator(modifier = Modifier.size(14.dp), color = StrideColors.StrideEmerald, strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Rounded.DocumentScanner, contentDescription = null, tint = StrideColors.StrideEmerald, modifier = Modifier.size(15.dp))
                        }
                        Text("Scan Receipt", style = MaterialTheme.typography.labelMedium, color = StrideColors.StrideEmerald)
                    }
                }
                IconButton(onClick = onDismiss) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = StrideColors.TextSecondary)
                }
            }
        }

        if (receiptState is UiState.Error) {
            Text((receiptState as UiState.Error).message, style = MaterialTheme.typography.bodySmall, color = StrideColors.AlertCoral)
        }

        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SheetChip("Expense", txType == "expense", Modifier.weight(1f)) { txType = "expense" }
            SheetChip("Income", txType == "income", Modifier.weight(1f)) { txType = "income" }
            SheetChip("Save/Move", txType == "savings", Modifier.weight(1f)) { txType = "savings" }
        }

        OutlinedTextField(
            value = title,
            onValueChange = { title = it; errorMsg = null },
            label = { Text("Description / Merchant") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("tx_title_input"),
            colors = strideTextFieldColors()
        )
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it; errorMsg = null },
            label = { Text("Amount (${data.displayCurrency.code})") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth().testTag("tx_amount_input"),
            colors = strideTextFieldColors()
        )

        Text("Category", style = MaterialTheme.typography.labelLarge, color = StrideColors.TextPrimary)
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            categories.take(4).forEach { cat ->
                SheetChip(cat, category == cat, Modifier.weight(1f)) { category = cat }
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            categories.drop(4).forEach { cat ->
                SheetChip(cat, category == cat, Modifier.weight(1f)) { category = cat }
            }
        }

        if (data.accounts.isNotEmpty()) {
            Text(
                text = if (txType == "savings") "Source Account" else "Account",
                style = MaterialTheme.typography.labelLarge,
                color = StrideColors.TextPrimary
            )
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                data.accounts.forEach { acc ->
                    SheetChip(
                        label = "${acc.name} (${data.formatMoney(acc.balanceCents)})",
                        selected = selectedAccount?.id == acc.id,
                        modifier = Modifier.fillMaxWidth()
                    ) { selectedAccount = acc }
                }
            }
        }

        if (txType == "savings" && data.accounts.size >= 2) {
            Text("Destination Account", style = MaterialTheme.typography.labelLarge, color = StrideColors.TextPrimary)
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                data.accounts.filter { it.id != selectedAccount?.id }.forEach { acc ->
                    SheetChip(
                        label = "${acc.name} (${data.formatMoney(acc.balanceCents)})",
                        selected = destinationAccount?.id == acc.id,
                        modifier = Modifier.fillMaxWidth()
                    ) { destinationAccount = acc }
                }
            }
        }

        errorMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = StrideColors.AlertCoral) }

        Button(
            onClick = {
                val amount = amountText.toDoubleOrNull()
                if (title.isBlank() || amount == null || amount <= 0.0) {
                    errorMsg = "Enter a valid title and positive amount."
                } else {
                    onSubmit(title, amount, txType, category, selectedAccount, destinationAccount)
                    onDismiss()
                }
            },
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_transaction_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StrideColors.StrideEmerald, contentColor = StrideColors.AmoledBlack)
        ) {
            Text("Record Transaction", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
fun AddAssetOrDebtSheetContent(
    data: StrideDashboardData,
    isAsset: Boolean,
    onDismiss: () -> Unit,
    onSubmit: (name: String, category: String, amountMajor: Double) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var category by remember { mutableStateOf(if (isAsset) "Investments" else "Loan") }
    var amountText by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    val cats = if (isAsset) listOf("Investments", "Property", "Equipment", "Other")
    else listOf("Loan", "Credit Card", "Mortgage", "Other")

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
            Text(if (isAsset) "Add Asset" else "Add Liability", style = MaterialTheme.typography.headlineSmall, color = StrideColors.TextPrimary)
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = StrideColors.TextSecondary)
            }
        }
        OutlinedTextField(
            value = name,
            onValueChange = { name = it; errorMsg = null },
            label = { Text(if (isAsset) "Asset Name" else "Liability Name") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            colors = strideTextFieldColors()
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            cats.forEach { c ->
                SheetChip(c, category == c, Modifier.weight(1f)) { category = c }
            }
        }
        OutlinedTextField(
            value = amountText,
            onValueChange = { amountText = it; errorMsg = null },
            label = { Text("Value (${data.displayCurrency.code})") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
            colors = strideTextFieldColors()
        )
        errorMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = StrideColors.AlertCoral) }

        Button(
            onClick = {
                val valNum = amountText.toDoubleOrNull()
                if (name.isBlank() || valNum == null || valNum < 0.0) {
                    errorMsg = "Enter a valid name and value."
                } else {
                    onSubmit(name, category, valNum)
                    onDismiss()
                }
            },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StrideColors.StrideEmerald, contentColor = StrideColors.AmoledBlack)
        ) {
            Text(if (isAsset) "Save Asset" else "Save Liability", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
fun UpsertBudgetSheetContent(
    data: StrideDashboardData,
    existing: BudgetCategory?,
    onDismiss: () -> Unit,
    onSubmit: (existingId: String?, category: String, limitMajor: Double) -> Unit
) {
    var category by remember { mutableStateOf(existing?.category ?: "Food") }
    var limitText by remember {
        mutableStateOf(
            if (existing != null) data.toMajorValue(existing.limitCents).toInt().toString() else ""
        )
    }
    var errorMsg by remember { mutableStateOf<String?>(null) }
    val cats = listOf("Food", "Transport", "Utilities", "Shopping", "Rent", "Entertainment")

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
            Text(if (existing == null) "Create Category Budget" else "Update Budget Limit", style = MaterialTheme.typography.headlineSmall, color = StrideColors.TextPrimary)
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = StrideColors.TextSecondary)
            }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            cats.take(3).forEach { c -> SheetChip(c, category == c, Modifier.weight(1f)) { category = c } }
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            cats.drop(3).forEach { c -> SheetChip(c, category == c, Modifier.weight(1f)) { category = c } }
        }
        OutlinedTextField(
            value = limitText,
            onValueChange = { limitText = it; errorMsg = null },
            label = { Text("Monthly Limit (${data.displayCurrency.code})") },
            singleLine = true,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            modifier = Modifier.fillMaxWidth(),
            colors = strideTextFieldColors()
        )
        errorMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = StrideColors.AlertCoral) }

        Button(
            onClick = {
                val limit = limitText.toDoubleOrNull()
                if (limit == null || limit <= 0.0) {
                    errorMsg = "Enter a positive monthly limit."
                } else {
                    onSubmit(existing?.id, category, limit)
                    onDismiss()
                }
            },
            modifier = Modifier.fillMaxWidth().height(48.dp),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StrideColors.StrideEmerald, contentColor = StrideColors.AmoledBlack)
        ) {
            Text("Save Budget", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
fun AddHabitSheetContent(
    onDismiss: () -> Unit,
    onSubmit: (title: String, routine: String) -> Unit
) {
    var title by remember { mutableStateOf("") }
    var routine by remember { mutableStateOf("Morning") }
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
            Text("New Daily Habit", style = MaterialTheme.typography.headlineSmall, color = StrideColors.TextPrimary)
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = StrideColors.TextSecondary)
            }
        }
        OutlinedTextField(
            value = title,
            onValueChange = { title = it; errorMsg = null },
            label = { Text("Habit Name (e.g. Zero impulse spend)") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("habit_title_input"),
            colors = strideTextFieldColors()
        )
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Morning", "Evening", "Anytime").forEach { r ->
                SheetChip(r, routine == r, Modifier.weight(1f)) { routine = r }
            }
        }
        errorMsg?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = StrideColors.AlertCoral) }

        Button(
            onClick = {
                if (title.isBlank()) {
                    errorMsg = "Habit name is required."
                } else {
                    onSubmit(title, routine)
                    onDismiss()
                }
            },
            modifier = Modifier.fillMaxWidth().height(48.dp).testTag("save_habit_button"),
            shape = RoundedCornerShape(14.dp),
            colors = ButtonDefaults.buttonColors(containerColor = StrideColors.StrideEmerald, contentColor = StrideColors.AmoledBlack)
        ) {
            Text("Create Habit", fontWeight = FontWeight.Bold)
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}

@Composable
fun QuickAddMenuSheetContent(
    onDismiss: () -> Unit,
    onAction: (QuickActionType) -> Unit
) {
    val entries = listOf(
        Triple(QuickActionType.SMS_PARSER, "Simulate M-PESA / Bank SMS", Icons.Rounded.Sms to StrideColors.InflowCyan),
        Triple(QuickActionType.ADD_EXPENSE, "Log Expense", Icons.Rounded.ArrowOutward to StrideColors.AlertCoral),
        Triple(QuickActionType.ADD_INCOME, "Log Income", Icons.Rounded.SouthWest to StrideColors.StrideEmerald),
        Triple(QuickActionType.SAVE_MOVE, "Save / Move Funds", Icons.Rounded.Savings to StrideColors.InflowCyan),
        Triple(QuickActionType.NEW_GOAL, "Create 2027 Goal", Icons.Rounded.TrackChanges to StrideColors.StrideEmerald),
        Triple(QuickActionType.LOG_HABIT, "New Daily Habit", Icons.Rounded.CheckBox to StrideColors.StrideEmerald),
        Triple(QuickActionType.ADD_ASSET, "Add Asset", Icons.Rounded.AccountBalance to StrideColors.InflowCyan),
        Triple(QuickActionType.ADD_LIABILITY, "Add Liability", Icons.Rounded.CreditCard to StrideColors.WarningAmber)
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text("Quick Add to Stride", style = MaterialTheme.typography.headlineSmall, color = StrideColors.TextPrimary)
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = StrideColors.TextSecondary)
            }
        }
        entries.forEach { (type, label, iconPair) ->
            LiquidSubCard(
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    onDismiss()
                    onAction(type)
                }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(iconPair.first, contentDescription = null, tint = iconPair.second, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(label, style = MaterialTheme.typography.titleSmall, color = StrideColors.TextPrimary)
                }
            }
        }
        Spacer(modifier = Modifier.height(12.dp))
    }
}
