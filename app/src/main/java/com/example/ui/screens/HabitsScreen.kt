package com.example.ui.screens

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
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
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.LocalFireDepartment
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.rememberCoroutineScope
import com.example.data.HabitCoachRecommendation
import com.example.model.HabitAnalyticsSummary
import com.example.model.HabitItem
import com.example.model.UiState
import com.example.ui.components.HabitAnalyticsDashboard
import com.example.ui.components.LiquidGlassCard
import com.example.ui.components.LiquidSubCard
import com.example.ui.components.StatusPill
import com.example.ui.theme.StrideColors
import com.example.viewmodel.StrideDashboardData
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale

@Composable
fun HabitsScreen(
    data: StrideDashboardData,
    coachingState: UiState<HabitCoachRecommendation>?,
    onAddHabit: () -> Unit,
    onToggleHabitToday: (HabitItem) -> Unit,
    onToggleHabitForDate: (HabitItem, String) -> Unit,
    onDeleteHabit: (HabitItem) -> Unit,
    onRequestAiCoaching: (HabitAnalyticsSummary) -> Unit,
    onOpenStrideAiChat: () -> Unit
) {
    var selectedRoutine by remember { mutableStateOf("All") }
    val routines = listOf("All", "Morning", "Evening", "Anytime")

    val filteredHabits = remember(data.habits, selectedRoutine) {
        if (selectedRoutine == "All") data.habits else data.habits.filter { it.routine == selectedRoutine }
    }

    val completionRatio = if (data.habits.isNotEmpty()) {
        data.habitsDoneToday.toFloat() / data.habits.size.toFloat()
    } else 0f

    val last7Days = remember(data.todayIso) { buildPastDaysIso(7) }
    val last14Days = remember(data.todayIso) { buildPastDaysIso(14) }
    val listState = rememberLazyListState()
    val scope = rememberCoroutineScope()

    LazyColumn(
        state = listState,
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
                Column {
                    Text("Daily Habits", style = MaterialTheme.typography.headlineMedium, color = StrideColors.TextPrimary)
                    Text("Consistency compounds into 2027 momentum", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                }
                Button(
                    onClick = onAddHabit,
                    modifier = Modifier
                        .height(44.dp)
                        .testTag("new_habit_button"),
                    shape = RoundedCornerShape(14.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = StrideColors.StrideEmerald,
                        contentColor = StrideColors.AmoledBlack
                    ),
                    contentPadding = PaddingValues(horizontal = 14.dp)
                ) {
                    Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("New Habit", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                }
            }
        }

        // Daily Execution Ring + Best Streak + 7-Day Strip
        item {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth(), highlightBorder = true) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(16.dp)
                        ) {
                            Box(modifier = Modifier.size(76.dp), contentAlignment = Alignment.Center) {
                                Canvas(modifier = Modifier.fillMaxSize()) {
                                    val stroke = Stroke(width = 8.dp.toPx(), cap = StrokeCap.Round)
                                    drawArc(
                                        color = Color.White.copy(alpha = 0.09f),
                                        startAngle = 0f,
                                        sweepAngle = 360f,
                                        useCenter = false,
                                        style = stroke
                                    )
                                    drawArc(
                                        color = StrideColors.StrideEmerald,
                                        startAngle = -90f,
                                        sweepAngle = 360f * completionRatio.coerceIn(0f, 1f),
                                        useCenter = false,
                                        style = stroke
                                    )
                                }
                                Text(
                                    text = "${(completionRatio * 100).toInt()}%",
                                    style = MaterialTheme.typography.titleMedium,
                                    color = StrideColors.StrideEmerald
                                )
                            }

                            Column {
                                Text("DAILY EXECUTION", style = MaterialTheme.typography.labelSmall, color = StrideColors.StrideEmerald)
                                Text(
                                    text = "${data.habitsDoneToday} / ${data.habits.size} Done",
                                    style = MaterialTheme.typography.titleLarge,
                                    color = StrideColors.TextPrimary
                                )
                                Text("Today's completion score", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextMuted)
                            }
                        }

                        LiquidSubCard(cornerRadius = 14.dp, borderColor = StrideColors.WarningAmber.copy(alpha = 0.35f)) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(Icons.Rounded.LocalFireDepartment, contentDescription = null, tint = StrideColors.WarningAmber, modifier = Modifier.size(16.dp))
                                Text("${data.bestStreak}d", style = MaterialTheme.typography.labelLarge, color = StrideColors.WarningAmber)
                            }
                        }
                    }

                    // 7-day calendar strip
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        last7Days.forEach { (dayLabel, dayIso) ->
                            val anyCompleted = data.habits.any { dayIso in it.completedDates }
                            val isToday = dayIso == data.todayIso
                            LiquidSubCard(
                                modifier = Modifier.width(40.dp),
                                cornerRadius = 12.dp,
                                borderColor = if (isToday) StrideColors.StrideEmerald else StrideColors.GlassBorderSubtle
                            ) {
                                Column(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 8.dp),
                                    horizontalAlignment = Alignment.CenterHorizontally,
                                    verticalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = dayLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = if (isToday) StrideColors.StrideEmerald else StrideColors.TextMuted
                                    )
                                    Box(
                                        modifier = Modifier
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(if (anyCompleted) StrideColors.StrideEmerald else Color.White.copy(alpha = 0.14f))
                                    )
                                }
                            }
                        }
                    }

                    // Quick jump to Streak Analytics, Heatmap & Gemini Coach
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        LiquidSubCard(
                            modifier = Modifier.weight(1f),
                            cornerRadius = 12.dp,
                            borderColor = StrideColors.StrideEmerald.copy(alpha = 0.35f),
                            onClick = {
                                scope.launch {
                                    val analyticsIndex = 3 + filteredHabits.size.coerceAtLeast(1)
                                    listState.animateScrollToItem(analyticsIndex)
                                }
                            }
                        ) {
                            Text(
                                text = "Heatmap & Streak Analytics ->",
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                style = MaterialTheme.typography.labelMedium,
                                color = StrideColors.StrideEmerald
                            )
                        }
                    }
                }
            }
        }

        // Routine filter pills
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                routines.forEach { r ->
                    val selected = r == selectedRoutine
                    Box(
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(if (selected) StrideColors.StrideEmerald else StrideColors.SurfaceElevated)
                            .border(
                                1.dp,
                                if (selected) StrideColors.StrideEmerald else StrideColors.GlassBorderSubtle,
                                CircleShape
                            )
                            .clickable { selectedRoutine = r }
                            .padding(horizontal = 14.dp, vertical = 8.dp)
                            .testTag("habit_filter_${r.lowercase()}")
                    ) {
                        Text(
                            text = r,
                            style = MaterialTheme.typography.labelLarge,
                            color = if (selected) StrideColors.AmoledBlack else StrideColors.TextSecondary
                        )
                    }
                }
            }
        }

        if (filteredHabits.isEmpty()) {
            item {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth(), onClick = onAddHabit) {
                    Text(
                        text = if (data.habits.isEmpty()) "+ Create your first daily habit to begin tracking streaks"
                        else "No habits in $selectedRoutine routine yet. Tap to add one.",
                        modifier = Modifier.padding(18.dp),
                        style = MaterialTheme.typography.titleSmall,
                        color = StrideColors.StrideEmerald
                    )
                }
            }
        } else {
            items(filteredHabits, key = { it.id }) { habit ->
                val doneToday = data.todayIso in habit.completedDates
                LiquidGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    onClick = { onToggleHabitToday(habit) }
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                                modifier = Modifier.weight(1f)
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(34.dp)
                                        .clip(CircleShape)
                                        .background(if (doneToday) StrideColors.StrideEmerald else Color.Transparent)
                                        .border(
                                            width = 2.dp,
                                            color = if (doneToday) StrideColors.StrideEmerald else StrideColors.TextMuted,
                                            shape = CircleShape
                                        ),
                                    contentAlignment = Alignment.Center
                                ) {
                                    if (doneToday) {
                                        Icon(Icons.Rounded.Check, contentDescription = "Completed", tint = StrideColors.AmoledBlack, modifier = Modifier.size(18.dp))
                                    }
                                }
                                Column {
                                    Text(habit.title, style = MaterialTheme.typography.titleMedium, color = StrideColors.TextPrimary)
                                    Text("${habit.routine} · ${habit.streak} day streak", style = MaterialTheme.typography.bodySmall, color = StrideColors.TextSecondary)
                                }
                            }
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                StatusPill(
                                    text = if (doneToday) "Done" else "Tap",
                                    color = if (doneToday) StrideColors.StrideEmerald else StrideColors.TextMuted
                                )
                                IconButton(onClick = { onDeleteHabit(habit) }, modifier = Modifier.size(34.dp)) {
                                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete habit", tint = StrideColors.TextMuted, modifier = Modifier.size(16.dp))
                                }
                            }
                        }

                        // 14-day dot matrix
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            last14Days.forEach { (_, iso) ->
                                val hit = iso in habit.completedDates
                                Box(
                                    modifier = Modifier
                                        .size(14.dp)
                                        .clip(RoundedCornerShape(4.dp))
                                        .background(if (hit) StrideColors.StrideEmerald else Color.White.copy(alpha = 0.08f))
                                )
                            }
                        }
                    }
                }
            }
        }

        // Detailed Habit Completion Heatmap, Streak Analytics, Weekly Consistency & Gemini AI Coach
        item(key = "habit_analytics_dashboard") {
            HabitAnalyticsDashboard(
                data = data,
                coachingState = coachingState,
                onToggleHabitForDate = onToggleHabitForDate,
                onRequestAiCoaching = onRequestAiCoaching,
                onOpenStrideAiChat = onOpenStrideAiChat
            )
        }
    }
}

private fun buildPastDaysIso(count: Int): List<Pair<String, String>> {
    val isoFmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    val dayFmt = SimpleDateFormat("EEEEE", Locale.US)
    val cal = Calendar.getInstance()
    cal.add(Calendar.DAY_OF_YEAR, -(count - 1))
    val result = mutableListOf<Pair<String, String>>()
    for (i in 0 until count) {
        val d = cal.time
        result.add(dayFmt.format(d) to isoFmt.format(d))
        cal.add(Calendar.DAY_OF_YEAR, 1)
    }
    return result
}
