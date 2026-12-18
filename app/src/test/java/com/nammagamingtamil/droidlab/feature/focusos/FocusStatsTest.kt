package com.nammagamingtamil.droidlab.feature.focusos

import com.nammagamingtamil.droidlab.core.model.Profile
import java.time.LocalDate
import java.time.ZoneId
import org.junit.Assert.*
import org.junit.Test

class FocusStatsTest {
    private val zone = ZoneId.of("Asia/Kolkata")

    @Test fun emptyHistoryReturnsHonestZeroMetrics() {
        val now = LocalDate.of(2026, 12, 18).atTime(14, 0).atZone(zone).toInstant().toEpochMilli()
        val summary = computeFocusSummary(emptyList(), now, zone)
        assertEquals(0, summary.dailyMinutes)
        assertEquals(0, summary.weeklyMinutes)
        assertEquals(0, summary.monthlyMinutes)
        assertEquals(0, summary.completedCount)
        assertEquals(0, summary.interruptedCount)
        assertEquals(0, summary.completionRatePercent)
        assertEquals(0, summary.currentStreakDays)

        val bars = computeWeeklyBars(emptyList(), now, zone)
        assertEquals(7, bars.size)
        assertTrue(bars.all { it.minutes == 0 && it.sessions == 0 })
        assertTrue(bars.last().isToday)

        val heatmap = computeActivityHeatmap(emptyList(), now, weeks = 12, zone = zone)
        assertEquals(84, heatmap.cells.size)
        assertTrue(heatmap.cells.all { it.minutes == 0 && it.level == 0 })

        assertTrue(computeLabelBreakdown(emptyList(), periodDays = null, nowMillis = now, zone = zone).isEmpty())
    }

    @Test fun aggregatesDailyWeeklyMonthlyStreakLabelsHeatmapAndSearchAccurately() {
        val today = LocalDate.of(2026, 12, 18)
        val now = today.atTime(20, 0).atZone(zone).toInstant().toEpochMilli()
        fun ts(dayOffset: Long, hour: Int = 12): Long =
            today.minusDays(dayOffset).atTime(hour, 0).atZone(zone).toInstant().toEpochMilli()

        val records = listOf(
            FocusRecord("1", "Kotlin", Profile.Coding, ts(0), 50 * MINUTE, true, FocusMode.DeepFocus, 0xFF34D399L),
            FocusRecord("2", "Kotlin", Profile.Coding, ts(0, 15), 25 * MINUTE, false, FocusMode.Pomodoro, 0xFF34D399L),
            FocusRecord("3", "Reading", Profile.Exam, ts(1), 40 * MINUTE, true, FocusMode.Flow, 0xFF818CF8L),
            FocusRecord("4", "", Profile.Normal, ts(2), 20 * MINUTE, true, FocusMode.Pomodoro, 0L),
            FocusRecord("5", "OldStudy", Profile.Exam, ts(10), 60 * MINUTE, true, FocusMode.DeepFocus, 0xFFFBBF24L),
            FocusRecord("6", "LastMonth", Profile.Sleep, ts(40), 90 * MINUTE, true, FocusMode.DeepFocus, 0L),
        )

        val summary = computeFocusSummary(records, now, zone)
        assertEquals(75, summary.dailyMinutes)
        assertEquals(135, summary.weeklyMinutes) // today + day-1 + day-2
        assertEquals(195, summary.monthlyMinutes) // + day-10 (day-40 excluded from 30d window)
        assertEquals(5, summary.completedCount)
        assertEquals(1, summary.interruptedCount)
        assertEquals(83, summary.completionRatePercent)
        assertEquals(3, summary.currentStreakDays) // day 0, -1, -2 continuous

        val bars = computeWeeklyBars(records, now, zone)
        assertEquals(75, bars[6].minutes)
        assertEquals(2, bars[6].sessions)
        assertEquals(40, bars[5].minutes)
        assertEquals(20, bars[4].minutes)
        assertEquals(0, bars[3].minutes)

        val labels = computeLabelBreakdown(records, periodDays = 7, nowMillis = now, zone = zone)
        assertEquals(3, labels.size)
        assertEquals("Kotlin", labels[0].label)
        assertEquals(75, labels[0].minutes)
        assertEquals(0xFF34D399L, labels[0].colorHex)
        assertEquals(56, labels[0].sharePercent) // 75 / 135 = 55.5 -> 56

        val heatmap = computeActivityHeatmap(records, now, weeks = 12, zone = zone)
        val todayCell = heatmap.cells.first { it.date == today }
        assertEquals(75, todayCell.minutes)
        assertTrue(todayCell.level >= 2)
        assertEquals(0, heatmap.cells.count { it.date.isAfter(today) && !it.isFuture })

        assertEquals(2, filterFocusHistory(records, "kot").size)
        assertEquals(2, filterFocusHistory(records, "exam").size)
        assertEquals(6, filterFocusHistory(records, "").size)
    }
}
