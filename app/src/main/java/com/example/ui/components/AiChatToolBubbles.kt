package com.example.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Hub
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.example.model.UiState
import com.example.ui.theme.StrideColors
import com.example.viewmodel.ChatToolItem

@Composable
fun AssistantDecisionBubble(tool: ChatToolItem.DecisionResult) {
    val bubbleShape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp, bottomStart = 4.dp, bottomEnd = 20.dp)
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(0.94f),
            cornerRadius = 20.dp,
            highlightBorder = true
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Checklist, contentDescription = null, tint = StrideColors.WarningAmber, modifier = Modifier.size(16.dp))
                        Text("GEMINI · SORT, SCORE & DECIDE", style = MaterialTheme.typography.labelSmall, color = StrideColors.WarningAmber)
                    }
                }

                when (val state = tool.state) {
                    is UiState.Loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = StrideColors.WarningAmber, strokeWidth = 2.dp)
                            Text("Running calibrated decision & rubric scoring...", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                        }
                    }

                    is UiState.Error -> {
                        Text(state.message, style = MaterialTheme.typography.bodySmall, color = StrideColors.AlertCoral)
                    }

                    is UiState.Success -> {
                        val res = state.data
                        val verdictColor = when (res.verdict) {
                            "YES" -> StrideColors.StrideEmerald
                            "NO" -> StrideColors.AlertCoral
                            else -> StrideColors.WarningAmber
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Box(
                                    modifier = Modifier
                                        .clip(CircleShape)
                                        .background(verdictColor.copy(alpha = 0.2f))
                                        .border(1.dp, verdictColor, CircleShape)
                                        .padding(horizontal = 12.dp, vertical = 5.dp)
                                ) {
                                    Text(
                                        text = "VERDICT: ${res.verdict}",
                                        style = MaterialTheme.typography.labelLarge,
                                        fontWeight = FontWeight.ExtraBold,
                                        color = verdictColor
                                    )
                                }
                                StatusPill(text = res.category, color = StrideColors.InflowCyan)
                            }
                            Text(
                                text = "${res.rubricScore}/100",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = verdictColor
                            )
                        }

                        Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                Text("Confidence ${res.confidencePercent}%", style = MaterialTheme.typography.labelSmall, color = StrideColors.TextMuted)
                                Text("Rubric Alignment", style = MaterialTheme.typography.labelSmall, color = StrideColors.TextMuted)
                            }
                            LinearProgressIndicator(
                                progress = { (res.rubricScore / 100f).coerceIn(0f, 1f) },
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(7.dp)
                                    .clip(CircleShape),
                                color = verdictColor,
                                trackColor = StrideColors.SurfaceElevated
                            )
                        }

                        Text(res.rationale, style = MaterialTheme.typography.bodyMedium, color = StrideColors.TextPrimary)

                        if (res.criteria.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                res.criteria.forEach { crit ->
                                    LiquidSubCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 12.dp) {
                                        Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                                                Text(crit.criterion, style = MaterialTheme.typography.labelMedium, color = StrideColors.TextPrimary)
                                                Text("${crit.scoreOutOf10}/10", style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = StrideColors.StrideMint)
                                            }
                                            if (crit.note.isNotBlank()) {
                                                Text(crit.note, style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                                            }
                                        }
                                    }
                                }
                            }
                        }

                        LiquidSubCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 12.dp,
                            borderColor = StrideColors.StrideEmerald.copy(alpha = 0.45f)
                        ) {
                            Text(
                                text = "Next Step: ${res.nextAction}",
                                modifier = Modifier.padding(10.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = StrideColors.StrideMint
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AssistantSortScoreBubble(tool: ChatToolItem.SortScoreResult) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(0.94f),
            cornerRadius = 20.dp,
            highlightBorder = true
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Checklist, contentDescription = null, tint = StrideColors.StrideEmerald, modifier = Modifier.size(16.dp))
                    Text("GEMINI · PRIORITY SORT & SCORE (${tool.focusArea.uppercase()})", style = MaterialTheme.typography.labelSmall, color = StrideColors.StrideEmerald)
                }

                when (val state = tool.state) {
                    is UiState.Loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = StrideColors.StrideEmerald, strokeWidth = 2.dp)
                            Text("Categorizing & scoring your items...", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                        }
                    }

                    is UiState.Error -> {
                        Text(state.message, style = MaterialTheme.typography.bodySmall, color = StrideColors.AlertCoral)
                    }

                    is UiState.Success -> {
                        Text(state.data.headline, style = MaterialTheme.typography.titleSmall, color = StrideColors.TextPrimary)
                        state.data.items.forEachIndexed { idx, item ->
                            val tierColor = when {
                                item.priorityTier.startsWith("P1") -> StrideColors.AlertCoral
                                item.priorityTier.startsWith("P2") -> StrideColors.StrideEmerald
                                item.priorityTier.startsWith("P3") -> StrideColors.InflowCyan
                                else -> StrideColors.TextMuted
                            }
                            LiquidSubCard(
                                modifier = Modifier.fillMaxWidth(),
                                cornerRadius = 14.dp,
                                borderColor = tierColor.copy(alpha = 0.35f)
                            ) {
                                Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth(),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Text(
                                            text = "${idx + 1}. ${item.title}",
                                            style = MaterialTheme.typography.titleSmall,
                                            color = StrideColors.TextPrimary,
                                            modifier = Modifier.weight(1f)
                                        )
                                        StatusPill(text = "${item.scorePercent}%", color = tierColor)
                                    }
                                    Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                        StatusPill(text = item.priorityTier, color = tierColor)
                                        StatusPill(text = item.assignedCategory, color = StrideColors.StrideMint)
                                    }
                                    if (item.reason.isNotBlank()) {
                                        Text(item.reason, style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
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

@Composable
fun AssistantDocumentBubble(
    tool: ChatToolItem.DocumentResult,
    onAskFollowUp: (String) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(0.94f),
            cornerRadius = 20.dp,
            highlightBorder = true
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        Icon(Icons.Rounded.Description, contentDescription = null, tint = StrideColors.InflowCyan, modifier = Modifier.size(16.dp))
                        Text("GEMINI · DOCUMENT INTELLIGENCE", style = MaterialTheme.typography.labelSmall, color = StrideColors.InflowCyan)
                    }
                    StatusPill(text = tool.formatLabel, color = StrideColors.StrideMint)
                }

                when (val state = tool.state) {
                    is UiState.Loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = StrideColors.InflowCyan, strokeWidth = 2.dp)
                            Text("Summarizing & extracting ${tool.fileName}...", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                        }
                    }

                    is UiState.Error -> {
                        Text(state.message, style = MaterialTheme.typography.bodySmall, color = StrideColors.AlertCoral)
                    }

                    is UiState.Success -> {
                        val doc = state.data
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(doc.fileName, style = MaterialTheme.typography.titleSmall, color = StrideColors.TextPrimary, modifier = Modifier.weight(1f))
                            StatusPill(text = doc.documentType, color = StrideColors.InflowCyan)
                        }

                        Text(doc.summary, style = MaterialTheme.typography.bodyMedium, color = StrideColors.TextPrimary)

                        if (doc.keyPoints.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("KEY POINTS", style = MaterialTheme.typography.labelSmall, color = StrideColors.StrideEmerald)
                                doc.keyPoints.forEach { pt ->
                                    Text("• $pt", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                                }
                            }
                        }

                        if (doc.structuredData.isNotEmpty()) {
                            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("EXTRACTED STRUCTURED DATA", style = MaterialTheme.typography.labelSmall, color = StrideColors.InflowCyan)
                                doc.structuredData.forEach { field ->
                                    LiquidSubCard(modifier = Modifier.fillMaxWidth(), cornerRadius = 10.dp) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 10.dp, vertical = 7.dp),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(field.label, style = MaterialTheme.typography.labelMedium, color = StrideColors.TextMuted, modifier = Modifier.weight(1f))
                                            Text(field.value, style = MaterialTheme.typography.labelMedium, fontWeight = FontWeight.Bold, color = StrideColors.TextPrimary)
                                        }
                                    }
                                }
                            }
                        }

                        LiquidSubCard(
                            modifier = Modifier.fillMaxWidth(),
                            cornerRadius = 12.dp,
                            borderColor = StrideColors.StrideEmerald.copy(alpha = 0.4f)
                        ) {
                            Text(
                                text = "Stride Action: ${doc.suggestedAction}",
                                modifier = Modifier.padding(10.dp),
                                style = MaterialTheme.typography.bodySmall,
                                color = StrideColors.StrideMint
                            )
                        }

                        Button(
                            onClick = { onAskFollowUp("What risks, hidden fees, or key action items stand out in ${doc.fileName}?") },
                            shape = RoundedCornerShape(12.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = StrideColors.InflowCyan,
                                contentColor = StrideColors.AmoledBlack
                            )
                        ) {
                            Icon(Icons.Rounded.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.size(6.dp))
                            Text("Ask Follow-Up on File", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun AssistantSmartMatchBubble(
    tool: ChatToolItem.SmartMatchResult,
    onNavigateToTab: (Int) -> Unit
) {
    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Start) {
        LiquidGlassCard(
            modifier = Modifier.fillMaxWidth(0.94f),
            cornerRadius = 20.dp,
            highlightBorder = true
        ) {
            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Icon(Icons.Rounded.Hub, contentDescription = null, tint = StrideColors.StrideMint, modifier = Modifier.size(16.dp))
                    Text("GEMINI · SMART SEARCH & MATCH", style = MaterialTheme.typography.labelSmall, color = StrideColors.StrideMint)
                }

                when (val state = tool.state) {
                    is UiState.Loading -> {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), color = StrideColors.StrideMint, strokeWidth = 2.dp)
                            Text("Computing semantic similarity matches...", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                        }
                    }

                    is UiState.Error -> {
                        Text(state.message, style = MaterialTheme.typography.bodySmall, color = StrideColors.AlertCoral)
                    }

                    is UiState.Success -> {
                        Text(state.data.querySummary, style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                        if (state.data.matches.isEmpty()) {
                            Text("No close semantic matches found yet in your Stride OS.", style = MaterialTheme.typography.bodyMedium, color = StrideColors.TextPrimary)
                        } else {
                            state.data.matches.forEach { hit ->
                                val accent = when (hit.itemKind) {
                                    "Goal" -> StrideColors.StrideEmerald
                                    "Habit" -> StrideColors.WarningAmber
                                    "Budget" -> StrideColors.AccentViolet
                                    else -> StrideColors.InflowCyan
                                }
                                LiquidSubCard(
                                    modifier = Modifier.fillMaxWidth(),
                                    cornerRadius = 14.dp,
                                    borderColor = accent.copy(alpha = 0.35f),
                                    onClick = { onNavigateToTab(hit.tabIndex) }
                                ) {
                                    Column(modifier = Modifier.padding(10.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Text(
                                                text = "${hit.itemKind} · ${hit.title}",
                                                style = MaterialTheme.typography.titleSmall,
                                                color = StrideColors.TextPrimary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            StatusPill(text = "${hit.similarityPercent}% Match", color = accent)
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
                    }
                }
            }
        }
    }
}
