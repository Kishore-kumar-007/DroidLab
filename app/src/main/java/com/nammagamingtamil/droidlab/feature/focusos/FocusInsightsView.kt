package com.nammagamingtamil.droidlab.feature.focusos

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.designsystem.*
import com.nammagamingtamil.droidlab.feature.notiflow.ui.*
import java.text.DateFormat
import java.util.Date

@Composable
internal fun FocusInsightsView(
    store: FocusStore,
    records: List<FocusRecord>,
    goalMinutes: Int,
    dayKey: Long,
    run: Run,
) {
    var query by rememberSaveable { mutableStateOf("") }
    var confirmClear by rememberSaveable { mutableStateOf(false) }

    val now = remember(dayKey, records.size) { System.currentTimeMillis() }
    val summary = remember(records, dayKey) { computeFocusSummary(records, now) }
    val weeklyBars = remember(records, dayKey) { computeWeeklyBars(records, now) }
    val heatmap = remember(records, dayKey) { computeActivityHeatmap(records, now, weeks = 12) }
    val labelBreakdown = remember(records, dayKey) { computeLabelBreakdown(records, periodDays = null, nowMillis = now) }
    val filteredRecords = remember(records, query) { filterFocusHistory(records, query) }

    val tokens = LabThemeTokens.current
    val scheme = MaterialTheme.colorScheme
    val goalProgress = (summary.dailyMinutes.toFloat() / goalMinutes.coerceAtLeast(1).toFloat()).coerceIn(0f, 1f)

    Body {
        LabCard {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(
                    text = stringResource(R.string.fo_focus_goal_progress, summary.dailyMinutes, goalMinutes),
                    style = MaterialTheme.typography.titleMedium,
                )
                LabStatusBadge(
                    text = stringResource(R.string.fo_streak_days, summary.currentStreakDays),
                    tone = if (summary.currentStreakDays > 0) LabBadgeTone.Active else LabBadgeTone.Neutral,
                )
            }
            LinearProgressIndicator(
                progress = { goalProgress },
                modifier = Modifier.fillMaxWidth().height(8.dp).clip(RoundedCornerShape(4.dp)),
                color = scheme.primary,
                trackColor = tokens.surfaceSubtle,
            )
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                MetricTile(stringResource(R.string.fo_today), stringResource(R.string.fo_min_short, summary.dailyMinutes), Modifier.weight(1f))
                MetricTile(stringResource(R.string.fo_week), stringResource(R.string.fo_min_short, summary.weeklyMinutes), Modifier.weight(1f))
                MetricTile(stringResource(R.string.fo_month), stringResource(R.string.fo_min_short, summary.monthlyMinutes), Modifier.weight(1f))
            }
            Text(
                text = stringResource(
                    R.string.fo_history_stats,
                    summary.completedCount,
                    summary.interruptedCount,
                    summary.completionRatePercent,
                ),
                style = MaterialTheme.typography.bodySmall,
                color = scheme.onSurfaceVariant,
            )
        }

        LabCard {
            Text(stringResource(R.string.fo_weekly_chart), style = MaterialTheme.typography.titleMedium)
            if (weeklyBars.all { it.minutes == 0 }) {
                Text(
                    text = stringResource(R.string.fo_no_history),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                )
            } else {
                val maxBar = weeklyBars.maxOf { it.minutes }.coerceAtLeast(1)
                Canvas(modifier = Modifier.fillMaxWidth().height(110.dp).padding(vertical = 6.dp)) {
                    val slotWidth = size.width / weeklyBars.size.coerceAtLeast(1)
                    val barWidth = (slotWidth * 0.56f).coerceAtLeast(8.dp.toPx())
                    weeklyBars.forEachIndexed { index, bucket ->
                        val ratio = (bucket.minutes.toFloat() / maxBar.toFloat()).coerceIn(0f, 1f)
                        val minVisible = if (bucket.minutes > 0) 6.dp.toPx() else 2.dp.toPx()
                        val h = maxOf(minVisible, size.height * ratio)
                        val left = index * slotWidth + (slotWidth - barWidth) / 2f
                        val barColor = when {
                            bucket.isToday -> scheme.primary
                            bucket.minutes > 0 -> scheme.primary.copy(alpha = 0.55f)
                            else -> tokens.surfaceSubtle
                        }
                        drawRoundRect(
                            color = barColor,
                            topLeft = Offset(left, size.height - h),
                            size = Size(barWidth, h),
                            cornerRadius = CornerRadius(6.dp.toPx(), 6.dp.toPx()),
                        )
                    }
                }
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                    weeklyBars.forEach { bucket ->
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier.weight(1f),
                        ) {
                            Text(
                                text = bucket.shortLabel,
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = if (bucket.isToday) FontWeight.Bold else FontWeight.Normal,
                                color = if (bucket.isToday) scheme.primary else scheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                            Text(
                                text = stringResource(R.string.fo_min_short, bucket.minutes),
                                style = MaterialTheme.typography.labelSmall,
                                color = scheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                    }
                }
            }
        }

        LabCard {
            Text(stringResource(R.string.fo_activity_heatmap), style = MaterialTheme.typography.titleMedium)
            val cols = heatmap.weeks
            val baseColor = scheme.primary
            val emptyColor = tokens.surfaceSubtle
            Canvas(modifier = Modifier.fillMaxWidth().height(92.dp)) {
                val gap = 3.dp.toPx()
                val cellW = ((size.width - gap * (cols - 1)) / cols).coerceAtLeast(4f)
                val cellH = ((size.height - gap * 6) / 7f).coerceAtLeast(4f)
                val side = minOf(cellW, cellH)
                val totalW = cols * side + (cols - 1) * gap
                val offsetX = ((size.width - totalW) / 2f).coerceAtLeast(0f)
                heatmap.cells.forEachIndexed { idx, cell ->
                    val col = idx / 7
                    val row = idx % 7
                    val x = offsetX + col * (side + gap)
                    val y = row * (side + gap)
                    val cellColor = when {
                        cell.isFuture -> Color.Transparent
                        cell.level == 0 -> emptyColor
                        cell.level == 1 -> baseColor.copy(alpha = 0.28f)
                        cell.level == 2 -> baseColor.copy(alpha = 0.50f)
                        cell.level == 3 -> baseColor.copy(alpha = 0.75f)
                        else -> baseColor
                    }
                    if (!cell.isFuture) {
                        drawRoundRect(
                            color = cellColor,
                            topLeft = Offset(x, y),
                            size = Size(side, side),
                            cornerRadius = CornerRadius(2.dp.toPx(), 2.dp.toPx()),
                        )
                    }
                }
            }
        }

        if (labelBreakdown.isNotEmpty()) {
            LabCard {
                Text(stringResource(R.string.fo_by_label), style = MaterialTheme.typography.titleMedium)
                labelBreakdown.take(8).forEach { item ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Box(
                            modifier = Modifier
                                .size(10.dp)
                                .clip(CircleShape)
                                .background(if (item.colorHex != 0L) Color(item.colorHex) else scheme.primary),
                        )
                        Text(
                            text = item.label.ifBlank { stringResource(R.string.fo_unlabeled) },
                            modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodyMedium,
                        )
                        Text(
                            text = stringResource(R.string.fo_min_short, item.minutes) + " · " + item.sharePercent + "%",
                            style = MaterialTheme.typography.labelMedium,
                            color = scheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }

        FieldText(query, { query = it.take(80) }, R.string.fo_search_history)

        if (records.isEmpty()) {
            Text(stringResource(R.string.fo_no_history), style = MaterialTheme.typography.bodyMedium)
        } else if (filteredRecords.isEmpty()) {
            Text(stringResource(R.string.fo_no_matches), style = MaterialTheme.typography.bodyMedium)
        } else {
            filteredRecords.take(100).forEach { item ->
                val accent = if (item.labelColorHex != 0L) Color(item.labelColorHex) else null
                LabCard(accentColor = accent) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(
                            text = item.label.ifBlank { stringResource(item.profile.label) },
                            style = MaterialTheme.typography.titleSmall,
                            modifier = Modifier.weight(1f),
                        )
                        LabStatusBadge(
                            text = stringResource(
                                when (item.mode) {
                                    FocusMode.Pomodoro -> R.string.fo_mode_pomodoro
                                    FocusMode.DeepFocus -> R.string.fo_mode_deep
                                    FocusMode.Flow -> R.string.fo_mode_flow
                                },
                            ),
                            tone = if (item.complete) LabBadgeTone.Active else LabBadgeTone.Neutral,
                        )
                    }
                    Text(
                        text = DateFormat.getDateTimeInstance().format(Date(item.end)),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                    Text(
                        text = stringResource(
                            if (item.complete) R.string.fo_last_complete else R.string.fo_last_interrupted,
                            (item.focused / MINUTE).toInt(),
                        ),
                        style = MaterialTheme.typography.bodyMedium,
                    )
                }
            }
        }

        if (records.isNotEmpty()) {
            TextButton(onClick = { confirmClear = true }) {
                Text(stringResource(R.string.fo_clear))
            }
        }
    }

    if (confirmClear) {
        Confirm(R.string.fo_clear, R.string.fo_clear_detail, { confirmClear = false }) {
            confirmClear = false
            run { store.clearHistory() }
        }
    }
}

@Composable
private fun MetricTile(title: String, value: String, modifier: Modifier = Modifier) {
    val tokens = LabThemeTokens.current
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(tokens.badgeCorner))
            .background(tokens.surfaceSubtle)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(title, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
    }
}
