package com.example.ui.sheets

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.Logout
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.Wallpaper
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
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.data.AudioRecorderHelper
import com.example.data.LiveWallpaperStyle
import com.example.data.WallpaperPreferenceStore
import com.example.model.AlertSeverity
import com.example.model.StrideCurrency
import com.example.model.UiState
import com.example.model.WealthGraphStyle
import com.example.ui.components.AmoledWavesBackground
import com.example.ui.components.LiquidSubCard
import com.example.ui.components.StatusPill
import com.example.ui.screens.decodeScaledBitmapFromUri
import com.example.ui.screens.strideTextFieldColors
import com.example.ui.theme.StrideColors
import com.example.viewmodel.StrideAiViewModel
import com.example.viewmodel.StrideDashboardData
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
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
    aiViewModel: StrideAiViewModel? = null,
    onDismiss: () -> Unit,
    onNavigateToTab: (Int) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var query by remember { mutableStateOf("") }
    var matchBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var isRecordingAudio by remember { mutableStateOf(false) }
    var audioPermissionNote by remember { mutableStateOf<String?>(null) }
    val recorder = remember { AudioRecorderHelper() }
    var recordJob by remember { mutableStateOf<Job?>(null) }

    val smartSearchState = aiViewModel?.smartSearchState?.collectAsStateWithLifecycle()?.value

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        uri?.let {
            decodeScaledBitmapFromUri(context, it)?.let { bmp ->
                matchBitmap = bmp
                aiViewModel?.runSmartSearch(query.trim(), bmp, null, data)
            }
        }
    }

    val audioPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        if (granted) {
            audioPermissionNote = null
            isRecordingAudio = true
            recordJob = scope.launch {
                runCatching { recorder.startRecording() }.onFailure { isRecordingAudio = false }
            }
        } else {
            audioPermissionNote = "Microphone permission needed for audio similarity match."
        }
    }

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
            Column {
                Text("SMART SEARCH & MATCH", style = MaterialTheme.typography.labelSmall, color = StrideColors.StrideEmerald)
                Text("Search Stride OS", style = MaterialTheme.typography.headlineSmall, color = StrideColors.TextPrimary)
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = StrideColors.TextSecondary)
            }
        }

        OutlinedTextField(
            value = query,
            onValueChange = { query = it },
            placeholder = { Text("Try 'morning energy', 'house savings', or 'coffee'...") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth().testTag("search_stride_input"),
            colors = strideTextFieldColors()
        )

        // Multimodal Similarity Match Controls (Text + Image + Audio)
        if (aiViewModel != null) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Button(
                    onClick = { aiViewModel.runSmartSearch(q, matchBitmap, null, data) },
                    enabled = (q.isNotEmpty() || matchBitmap != null) && smartSearchState !is UiState.Loading,
                    modifier = Modifier.weight(1f).height(44.dp).testTag("smart_match_search_btn"),
                    shape = RoundedCornerShape(12.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StrideColors.StrideEmerald,
                        contentColor = StrideColors.AmoledBlack
                    )
                ) {
                    Icon(Icons.Rounded.Hub, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Smart AI Match", fontWeight = FontWeight.Bold)
                }

                LiquidSubCard(
                    modifier = Modifier.size(44.dp).testTag("smart_match_photo_btn"),
                    cornerRadius = 12.dp,
                    borderColor = StrideColors.InflowCyan.copy(alpha = 0.45f),
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(Icons.Rounded.PhotoLibrary, contentDescription = "Match by image", tint = StrideColors.InflowCyan, modifier = Modifier.size(19.dp))
                    }
                }

                LiquidSubCard(
                    modifier = Modifier.size(44.dp).testTag("smart_match_audio_btn"),
                    cornerRadius = 12.dp,
                    borderColor = if (isRecordingAudio) StrideColors.AlertCoral else StrideColors.StrideMint.copy(alpha = 0.45f),
                    onClick = {
                        if (isRecordingAudio) {
                            val wav = recorder.stopAndBuildWav()
                            recordJob?.cancel()
                            isRecordingAudio = false
                            if (wav.size > 100) {
                                aiViewModel.runSmartSearch(q, matchBitmap, wav, data)
                            }
                        } else {
                            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                            if (granted) {
                                audioPermissionNote = null
                                isRecordingAudio = true
                                recordJob = scope.launch {
                                    runCatching { recorder.startRecording() }.onFailure { isRecordingAudio = false }
                                }
                            } else {
                                audioPermissionLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        }
                    }
                ) {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = if (isRecordingAudio) Icons.Rounded.Stop else Icons.Rounded.Mic,
                            contentDescription = if (isRecordingAudio) "Stop voice match" else "Match by voice",
                            tint = if (isRecordingAudio) StrideColors.AlertCoral else StrideColors.StrideMint,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                }
            }
        }

        audioPermissionNote?.let { note ->
            Text(note, style = MaterialTheme.typography.bodySmall, color = StrideColors.WarningAmber)
        }

        matchBitmap?.let { bmp ->
            LiquidSubCard(modifier = Modifier.fillMaxWidth(), borderColor = StrideColors.InflowCyan.copy(alpha = 0.4f)) {
                Row(
                    modifier = Modifier.fillMaxWidth().padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Image(
                        bitmap = bmp.asImageBitmap(),
                        contentDescription = "Visual match query",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.size(44.dp).clip(RoundedCornerShape(10.dp))
                    )
                    Text("Matching photo against Stride OS", style = MaterialTheme.typography.bodySmall, color = StrideColors.StrideMint, modifier = Modifier.weight(1f))
                    IconButton(onClick = { matchBitmap = null }, modifier = Modifier.size(26.dp)) {
                        Icon(Icons.Rounded.Close, contentDescription = "Clear photo", tint = StrideColors.TextMuted, modifier = Modifier.size(16.dp))
                    }
                }
            }
        }

        // Semantic & Multimodal Smart Match Results
        when (smartSearchState) {
            is UiState.Loading -> {
                LiquidSubCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        CircularProgressIndicator(modifier = Modifier.size(18.dp), color = StrideColors.StrideEmerald, strokeWidth = 2.dp)
                        Text("Computing semantic similarity across goals, spend & habits...", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                    }
                }
            }
            is UiState.Error -> {
                LiquidSubCard(modifier = Modifier.fillMaxWidth(), borderColor = StrideColors.AlertCoral.copy(alpha = 0.45f)) {
                    Text(smartSearchState.message, modifier = Modifier.padding(12.dp), style = MaterialTheme.typography.bodySmall, color = StrideColors.AlertCoral)
                }
            }
            is UiState.Success -> {
                Text("SEMANTIC & MULTIMODAL MATCHES", style = MaterialTheme.typography.labelSmall, color = StrideColors.StrideMint)
                Text(smartSearchState.data.querySummary, style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                smartSearchState.data.matches.forEach { hit ->
                    LiquidSubCard(
                        modifier = Modifier.fillMaxWidth(),
                        borderColor = StrideColors.StrideEmerald.copy(alpha = 0.38f),
                        onClick = {
                            onDismiss()
                            onNavigateToTab(hit.tabIndex)
                        }
                    ) {
                        Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                                Text("${hit.itemKind} · ${hit.title}", style = MaterialTheme.typography.titleSmall, color = StrideColors.TextPrimary, modifier = Modifier.weight(1f))
                                StatusPill(text = "${hit.similarityPercent}% Match", color = StrideColors.StrideEmerald)
                            }
                            if (hit.subtitle.isNotBlank()) {
                                Text(hit.subtitle, style = MaterialTheme.typography.labelSmall, color = StrideColors.TextMuted)
                            }
                            if (hit.matchReason.isNotBlank()) {
                                Text(hit.matchReason, style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                            }
                        }
                    }
                }
            }
            null -> Unit
        }

        if (q.isEmpty() && smartSearchState == null) {
            Text(
                text = "Type a keyword for instant matches, or use Smart AI Match with text, a photo, or voice.",
                style = MaterialTheme.typography.bodySmall,
                color = StrideColors.TextMuted
            )
        } else if (q.isNotEmpty() && (matchingGoals.isNotEmpty() || matchingTxs.isNotEmpty() || matchingHabits.isNotEmpty())) {
            Text("INSTANT KEYWORD MATCHES", style = MaterialTheme.typography.labelSmall, color = StrideColors.TextMuted)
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
fun WallpaperStudioSheetContent(
    onDismiss: () -> Unit
) {
    val context = LocalContext.current
    WallpaperPreferenceStore.ensureInitialized(context)
    val currentStyle by WallpaperPreferenceStore.styleFlow.collectAsStateWithLifecycle()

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
                Icon(Icons.Rounded.Wallpaper, contentDescription = null, tint = StrideColors.StrideEmerald, modifier = Modifier.size(22.dp))
                Column {
                    Text("LIVE BACKGROUNDS", style = MaterialTheme.typography.labelSmall, color = StrideColors.StrideEmerald)
                    Text("Try New Live Wallpaper", style = MaterialTheme.typography.headlineSmall, color = StrideColors.TextPrimary)
                }
            }
            IconButton(onClick = onDismiss) {
                Icon(Icons.Rounded.Close, contentDescription = "Close", tint = StrideColors.TextSecondary)
            }
        }

        Text(
            text = "Tap any live canvas below to preview and apply it instantaneously across your Stride Liquid Glass OS.",
            style = MaterialTheme.typography.bodySmall,
            color = StrideColors.TextSecondary
        )

        LiveWallpaperStyle.entries.forEach { style ->
            val selected = style == currentStyle
            LiquidSubCard(
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("wallpaper_option_${style.id}"),
                cornerRadius = 18.dp,
                borderColor = if (selected) StrideColors.StrideEmerald else StrideColors.GlassBorderSubtle,
                onClick = { WallpaperPreferenceStore.setStyle(context, style) }
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 68.dp, height = 56.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .border(
                                1.dp,
                                if (selected) StrideColors.StrideEmerald else StrideColors.GlassBorderSubtle,
                                RoundedCornerShape(12.dp)
                            )
                    ) {
                        AmoledWavesBackground(
                            modifier = Modifier.fillMaxSize(),
                            overrideStyle = style
                        )
                    }

                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text(
                                text = style.title,
                                style = MaterialTheme.typography.titleSmall,
                                color = if (selected) StrideColors.StrideMint else StrideColors.TextPrimary
                            )
                            StatusPill(
                                text = if (selected) "Active" else style.badge,
                                color = if (selected) StrideColors.StrideEmerald else StrideColors.InflowCyan
                            )
                        }
                        Text(style.subtitle, style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                    }

                    if (selected) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = "Selected wallpaper",
                            tint = StrideColors.StrideEmerald,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))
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

        // Live Wallpaper Selector
        val settingsContext = LocalContext.current
        WallpaperPreferenceStore.ensureInitialized(settingsContext)
        val activeWallpaper by WallpaperPreferenceStore.styleFlow.collectAsStateWithLifecycle()
        Text("Live Wallpaper Background", style = MaterialTheme.typography.titleMedium, color = StrideColors.TextPrimary)
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LiveWallpaperStyle.entries.forEach { wp ->
                val isSelected = activeWallpaper == wp
                LiquidSubCard(
                    modifier = Modifier.width(142.dp),
                    cornerRadius = 14.dp,
                    borderColor = if (isSelected) StrideColors.StrideEmerald else StrideColors.GlassBorderSubtle,
                    onClick = { WallpaperPreferenceStore.setStyle(settingsContext, wp) }
                ) {
                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        StatusPill(
                            text = if (isSelected) "Active" else wp.badge,
                            color = if (isSelected) StrideColors.StrideEmerald else StrideColors.InflowCyan
                        )
                        Text(wp.title, style = MaterialTheme.typography.labelLarge, color = StrideColors.TextPrimary)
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
