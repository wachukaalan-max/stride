package com.example.model

import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Locale
import kotlin.math.roundToInt

data class HabitHeatmapDay(
    val dateIso: String,
    val dayOfMonth: String,
    val monthShort: String,
    val weekdayShort: String,
    val completedCount: Int,
    val totalHabits: Int,
    val intensity: Float,
    val isToday: Boolean,
    val isFuture: Boolean,
    val completedHabitIds: Set<String>
)

data class HabitWeeklyConsistency(
    val weekLabel: String,
    val rangeLabel: String,
    val completedChecks: Int,
    val expectedChecks: Int,
    val percent: Int
)

data class HabitRoutineStat(
    val routine: String,
    val habitCount: Int,
    val weeklyRatePercent: Int
)

data class HabitAnalyticsSummary(
    val heatmapWeeks: List<List<HabitHeatmapDay>>,
    val currentActiveStreakDays: Int,
    val longestStreakDays: Int,
    val perfectDaysCount: Int,
    val totalCheckIns90d: Int,
    val thisWeekScorePercent: Int,
    val lastWeekScorePercent: Int,
    val weeklyTrendDelta: Int,
    val weeklyConsistency: List<HabitWeeklyConsistency>,
    val routineStats: List<HabitRoutineStat>
) {
    fun toAiContextString(habits: List<HabitItem>): String {
        val sb = StringBuilder()
        sb.appendLine("Habit Analytics Summary:")
        sb.appendLine("- Tracked Habits (${habits.size}):")
        habits.forEach { h ->
            sb.appendLine("  * ${h.title} [${h.routine}] — current streak: ${h.streak}d, recent 30d check-ins: ${h.completedDates.size}")
        }
        sb.appendLine("- Current Overall Active Day Streak: $currentActiveStreakDays days")
        sb.appendLine("- Longest Streak: $longestStreakDays days")
        sb.appendLine("- Perfect Days (100% completion, last 10 weeks): $perfectDaysCount")
        sb.appendLine("- Weekly Consistency Scores:")
        weeklyConsistency.forEach { w ->
            sb.appendLine("  * ${w.weekLabel} (${w.rangeLabel}): ${w.percent}% (${w.completedChecks}/${w.expectedChecks} check-ins)")
        }
        sb.appendLine("- Routine Breakdown (last 7 days):")
        routineStats.forEach { r ->
            sb.appendLine("  * ${r.routine}: ${r.habitCount} habits, ${r.weeklyRatePercent}% completion")
        }
        return sb.toString()
    }
}

object HabitAnalyticsCalculator {

    private fun parseIsoToCalendar(iso: String): Calendar {
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        val cal = Calendar.getInstance()
        val parsed = runCatching { fmt.parse(iso) }.getOrNull()
        if (parsed != null) {
            cal.time = parsed
        }
        cal.set(Calendar.HOUR_OF_DAY, 0)
        cal.set(Calendar.MINUTE, 0)
        cal.set(Calendar.SECOND, 0)
        cal.set(Calendar.MILLISECOND, 0)
        return cal
    }

    private fun formatIso(cal: Calendar): String =
        SimpleDateFormat("yyyy-MM-dd", Locale.US).format(cal.time)

    fun computeConsecutiveStreak(completedDates: Collection<String>, referenceTodayIso: String): Long {
        if (completedDates.isEmpty()) return 0L
        val dateSet = completedDates.toHashSet()
        val cal = parseIsoToCalendar(referenceTodayIso)

        // If today isn't done yet, check starting from yesterday so active streaks don't reset mid-day
        if (formatIso(cal) !in dateSet) {
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        var streak = 0L
        while (formatIso(cal) in dateSet && streak < 3650L) {
            streak++
            cal.add(Calendar.DAY_OF_YEAR, -1)
        }
        return streak
    }

    fun computeLongestRun(completedDates: Collection<String>): Int {
        if (completedDates.isEmpty()) return 0
        val sorted = completedDates.distinct().sorted()
        val fmt = SimpleDateFormat("yyyy-MM-dd", Locale.US)
        var best = 1
        var run = 1
        for (i in 1 until sorted.size) {
            val prev = runCatching { fmt.parse(sorted[i - 1])?.time }.getOrNull() ?: continue
            val curr = runCatching { fmt.parse(sorted[i])?.time }.getOrNull() ?: continue
            val diffDays = ((curr - prev) / (24L * 60L * 60L * 1000L)).toInt()
            if (diffDays == 1) {
                run++
                if (run > best) best = run
            } else if (diffDays > 1) {
                run = 1
            }
        }
        return best
    }

    fun calculate(
        habits: List<HabitItem>,
        todayIso: String,
        selectedHabitId: String? = null,
        weekCount: Int = 10
    ): HabitAnalyticsSummary {
        val scopedHabits = if (selectedHabitId.isNullOrBlank()) {
            habits
        } else {
            habits.filter { it.id == selectedHabitId }
        }

        val todayCal = parseIsoToCalendar(todayIso)
        // Align Monday-Sunday grid so the rightmost column is the current week containing today
        val dayOfWeekMon0 = (todayCal.get(Calendar.DAY_OF_WEEK) + 5) % 7 // Mon=0 .. Sun=6
        val currentWeekMonday = (todayCal.clone() as Calendar).apply {
            add(Calendar.DAY_OF_YEAR, -dayOfWeekMon0)
        }
        val gridStart = (currentWeekMonday.clone() as Calendar).apply {
            add(Calendar.WEEK_OF_YEAR, -(weekCount - 1))
        }

        val dayFmt = SimpleDateFormat("d", Locale.US)
        val monthFmt = SimpleDateFormat("MMM", Locale.US)
        val weekdayFmt = SimpleDateFormat("EEE", Locale.US)
        val rangeFmt = SimpleDateFormat("MMM d", Locale.US)

        val dateSetsByHabitId = scopedHabits.associate { it.id to it.completedDates.toHashSet() }
        val totalScoped = scopedHabits.size

        val weeks = mutableListOf<List<HabitHeatmapDay>>()
        val cursor = gridStart.clone() as Calendar

        var perfectDays = 0
        var totalCheckIns = 0
        val allActiveDates = mutableSetOf<String>()

        for (w in 0 until weekCount) {
            val col = mutableListOf<HabitHeatmapDay>()
            for (d in 0 until 7) {
                val iso = formatIso(cursor)
                val isFuture = cursor.after(todayCal)
                val doneIds = if (isFuture) {
                    emptySet()
                } else {
                    dateSetsByHabitId.filterValues { iso in it }.keys
                }
                val doneCount = doneIds.size
                val intensity = if (!isFuture && totalScoped > 0) {
                    (doneCount.toFloat() / totalScoped.toFloat()).coerceIn(0f, 1f)
                } else 0f

                if (!isFuture) {
                    totalCheckIns += doneCount
                    if (doneCount > 0) allActiveDates.add(iso)
                    if (totalScoped > 0 && doneCount == totalScoped) perfectDays++
                }

                col.add(
                    HabitHeatmapDay(
                        dateIso = iso,
                        dayOfMonth = dayFmt.format(cursor.time),
                        monthShort = monthFmt.format(cursor.time),
                        weekdayShort = weekdayFmt.format(cursor.time),
                        completedCount = doneCount,
                        totalHabits = totalScoped,
                        intensity = intensity,
                        isToday = iso == todayIso,
                        isFuture = isFuture,
                        completedHabitIds = doneIds
                    )
                )
                cursor.add(Calendar.DAY_OF_YEAR, 1)
            }
            weeks.add(col)
        }

        // Also include any older completed dates inside 90d stored on habits
        val allStoredDates = scopedHabits.flatMap { it.completedDates }.toSet()
        val currentStreak = computeConsecutiveStreak(allStoredDates, todayIso).toInt()
        val longestHistoryRun = maxOf(
            computeLongestRun(allStoredDates),
            scopedHabits.maxOfOrNull { it.streak.toInt() } ?: 0,
            currentStreak
        )

        // Weekly consistency scores for the last 5 weeks
        val recentWeeks = weeks.takeLast(5)
        val weeklyScores = recentWeeks.mapIndexed { idx, days ->
            val validDays = days.filterNot { it.isFuture }
            val completed = validDays.sumOf { it.completedCount }
            val expected = validDays.size * totalScoped
            val pct = if (expected > 0) ((completed * 100f) / expected).roundToInt().coerceIn(0, 100) else 0
            val label = when (idx) {
                recentWeeks.lastIndex -> "This Wk"
                recentWeeks.lastIndex - 1 -> "Last Wk"
                else -> "W-${recentWeeks.lastIndex - idx}"
            }
            val startCal = parseIsoToCalendar(days.first().dateIso)
            HabitWeeklyConsistency(
                weekLabel = label,
                rangeLabel = rangeFmt.format(startCal.time),
                completedChecks = completed,
                expectedChecks = expected,
                percent = pct
            )
        }

        val thisWeekPct = weeklyScores.lastOrNull()?.percent ?: 0
        val lastWeekPct = weeklyScores.getOrNull(weeklyScores.lastIndex - 1)?.percent ?: 0

        // Last 7 days routine breakdown
        val past7Isos = (0 until 7).map { offset ->
            (todayCal.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -offset) }.let(::formatIso)
        }
        val routineOrder = listOf("Morning", "Evening", "Anytime")
        val routineStats = routineOrder.mapNotNull { r ->
            val group = habits.filter { it.routine == r }
            if (group.isEmpty()) null
            else {
                val hits = group.sumOf { h -> past7Isos.count { it in h.completedDates } }
                val possible = group.size * 7
                val pct = if (possible > 0) ((hits * 100f) / possible).roundToInt().coerceIn(0, 100) else 0
                HabitRoutineStat(routine = r, habitCount = group.size, weeklyRatePercent = pct)
            }
        }

        return HabitAnalyticsSummary(
            heatmapWeeks = weeks,
            currentActiveStreakDays = currentStreak,
            longestStreakDays = longestHistoryRun,
            perfectDaysCount = perfectDays,
            totalCheckIns90d = scopedHabits.sumOf { it.completedDates.size }.coerceAtLeast(totalCheckIns),
            thisWeekScorePercent = thisWeekPct,
            lastWeekScorePercent = lastWeekPct,
            weeklyTrendDelta = thisWeekPct - lastWeekPct,
            weeklyConsistency = weeklyScores,
            routineStats = routineStats
        )
    }
}
