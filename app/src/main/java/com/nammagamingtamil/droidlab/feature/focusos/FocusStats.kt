package com.nammagamingtamil.droidlab.feature.focusos

import java.time.DayOfWeek
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.math.roundToInt

data class FocusSummaryStats(
    val dailyMinutes: Int,
    val weeklyMinutes: Int,
    val monthlyMinutes: Int,
    val completedCount: Int,
    val interruptedCount: Int,
    val completionRatePercent: Int,
    val currentStreakDays: Int,
)

data class DayFocusBucket(
    val date: LocalDate,
    val shortLabel: String,
    val minutes: Int,
    val sessions: Int,
    val isToday: Boolean,
)

data class HeatmapCell(
    val date: LocalDate,
    val minutes: Int,
    val sessions: Int,
    val level: Int,
    val isFuture: Boolean,
)

data class ActivityHeatmap(
    val cells: List<HeatmapCell>,
    val weeks: Int,
    val maxMinutes: Int,
)

data class LabelStat(
    val label: String,
    val colorHex: Long,
    val minutes: Int,
    val sessions: Int,
    val sharePercent: Int,
)

internal fun localDateOf(epochMillis: Long, zone: ZoneId): LocalDate =
    Instant.ofEpochMilli(epochMillis).atZone(zone).toLocalDate()

fun computeFocusSummary(
    records: List<FocusRecord>,
    nowMillis: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
): FocusSummaryStats {
    if (records.isEmpty()) {
        return FocusSummaryStats(0, 0, 0, 0, 0, 0, 0)
    }
    val today = localDateOf(nowMillis, zone)
    val dayStart = dayBoundary(today, zone)
    val weekStart = dayBoundary(today.minusDays(6), zone)
    val monthStart = dayBoundary(today.minusDays(29), zone)

    var dailyMs = 0L
    var weeklyMs = 0L
    var monthlyMs = 0L
    var completed = 0
    val minutesByDay = mutableMapOf<LocalDate, Int>()

    for (r in records) {
        if (r.complete) completed++
        val focused = r.focused.coerceAtLeast(0L)
        if (r.end >= dayStart) dailyMs += focused
        if (r.end >= weekStart) weeklyMs += focused
        if (r.end >= monthStart) monthlyMs += focused
        val mins = (focused / MINUTE).toInt()
        if (mins > 0) {
            val d = localDateOf(r.end, zone)
            minutesByDay[d] = (minutesByDay[d] ?: 0) + mins
        }
    }

    var streak = 0
    var cursor = if ((minutesByDay[today] ?: 0) > 0) today else today.minusDays(1)
    while ((minutesByDay[cursor] ?: 0) > 0) {
        streak++
        cursor = cursor.minusDays(1)
    }

    val total = records.size
    val rate = ((completed * 100.0) / total).roundToInt().coerceIn(0, 100)
    return FocusSummaryStats(
        dailyMinutes = (dailyMs / MINUTE).toInt(),
        weeklyMinutes = (weeklyMs / MINUTE).toInt(),
        monthlyMinutes = (monthlyMs / MINUTE).toInt(),
        completedCount = completed,
        interruptedCount = total - completed,
        completionRatePercent = rate,
        currentStreakDays = streak,
    )
}

fun computeWeeklyBars(
    records: List<FocusRecord>,
    nowMillis: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
    locale: Locale = Locale.getDefault(),
): List<DayFocusBucket> {
    val today = localDateOf(nowMillis, zone)
    val byDate = mutableMapOf<LocalDate, Pair<Long, Int>>()
    val weekStart = dayBoundary(today.minusDays(6), zone)
    for (r in records) {
        if (r.end >= weekStart) {
            val d = localDateOf(r.end, zone)
            val prev = byDate[d] ?: (0L to 0)
            byDate[d] = (prev.first + r.focused.coerceAtLeast(0L)) to (prev.second + 1)
        }
    }
    return (6 downTo 0).map { offset ->
        val date = today.minusDays(offset.toLong())
        val (ms, count) = byDate[date] ?: (0L to 0)
        DayFocusBucket(
            date = date,
            shortLabel = date.dayOfWeek.getDisplayName(TextStyle.SHORT, locale),
            minutes = (ms / MINUTE).toInt(),
            sessions = count,
            isToday = offset == 0,
        )
    }
}

fun computeActivityHeatmap(
    records: List<FocusRecord>,
    nowMillis: Long = System.currentTimeMillis(),
    weeks: Int = 12,
    zone: ZoneId = ZoneId.systemDefault(),
): ActivityHeatmap {
    val safeWeeks = weeks.coerceIn(1, 52)
    val today = localDateOf(nowMillis, zone)
    val gridEnd = today.with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY))
    val gridStart = gridEnd.minusWeeks(safeWeeks.toLong()).plusDays(1)
    val rangeStartMs = dayBoundary(gridStart, zone)

    val byDate = mutableMapOf<LocalDate, Pair<Long, Int>>()
    for (r in records) {
        if (r.end >= rangeStartMs) {
            val d = localDateOf(r.end, zone)
            val prev = byDate[d] ?: (0L to 0)
            byDate[d] = (prev.first + r.focused.coerceAtLeast(0L)) to (prev.second + 1)
        }
    }

    val raw = buildList {
        var cur = gridStart
        val totalDays = safeWeeks * 7
        repeat(totalDays) {
            val isFuture = cur.isAfter(today)
            val (ms, count) = if (isFuture) (0L to 0) else (byDate[cur] ?: (0L to 0))
            add(Triple(cur, (ms / MINUTE).toInt(), count))
            cur = cur.plusDays(1)
        }
    }
    val maxMins = raw.maxOfOrNull { it.second } ?: 0
    val cells = raw.map { (date, mins, count) ->
        val isFuture = date.isAfter(today)
        val level = when {
            isFuture || mins <= 0 || maxMins <= 0 -> 0
            mins * 4 >= maxMins * 3 -> 4
            mins * 2 >= maxMins -> 3
            mins * 4 >= maxMins -> 2
            else -> 1
        }
        HeatmapCell(date, mins, count, level, isFuture)
    }
    return ActivityHeatmap(cells = cells, weeks = safeWeeks, maxMinutes = maxMins)
}

fun computeLabelBreakdown(
    records: List<FocusRecord>,
    periodDays: Int? = null,
    nowMillis: Long = System.currentTimeMillis(),
    zone: ZoneId = ZoneId.systemDefault(),
): List<LabelStat> {
    val minEnd = periodDays?.let {
        val today = localDateOf(nowMillis, zone)
        dayBoundary(today.minusDays((it - 1).coerceAtLeast(0).toLong()), zone)
    } ?: Long.MIN_VALUE

    val filtered = records.filter { it.end >= minEnd && it.focused > 0L }
    if (filtered.isEmpty()) return emptyList()

    val grouped = filtered.groupBy { it.label.trim() }
    val rawTotals = grouped.mapValues { (_, list) ->
        val ms = list.sumOf { it.focused.coerceAtLeast(0L) }
        val color = list.firstOrNull { it.labelColorHex != 0L }?.labelColorHex ?: 0L
        Triple((ms / MINUTE).toInt(), list.size, color)
    }
    val grandMinutes = rawTotals.values.sumOf { it.first }.coerceAtLeast(1)

    return rawTotals.entries
        .map { (name, data) ->
            val (mins, sessions, color) = data
            val share = ((mins * 100.0) / grandMinutes).roundToInt().coerceIn(0, 100)
            LabelStat(label = name, colorHex = color, minutes = mins, sessions = sessions, sharePercent = share)
        }
        .filter { it.minutes > 0 }
        .sortedByDescending { it.minutes }
}

fun filterFocusHistory(records: List<FocusRecord>, query: String): List<FocusRecord> {
    val q = query.trim()
    if (q.isEmpty()) return records
    return records.filter { item ->
        item.label.contains(q, ignoreCase = true) ||
            item.profile.name.contains(q, ignoreCase = true) ||
            item.mode.name.contains(q, ignoreCase = true)
    }
}
