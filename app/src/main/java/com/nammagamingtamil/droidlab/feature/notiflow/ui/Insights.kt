package com.nammagamingtamil.droidlab.feature.notiflow.ui

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.feature.notiflow.capture.NotiAccess
import com.nammagamingtamil.droidlab.feature.notiflow.data.*
import com.nammagamingtamil.droidlab.feature.notiflow.domain.*
import java.time.Instant
import java.time.ZoneId

@Composable
internal fun Insights(access: NotiAccess) {
    val dao = access.repository.dao
    var days by rememberSaveable { mutableIntStateOf(1) }
    val since = startOfDays(days)
    val data = observe(remember(dao, since) { dao.metrics(since) })
    val apps = observe(remember(dao, since) { dao.appMetrics(since) })
    Body {
        Menu(dateLabel(days), listOf(1, 7), { dateLabel(it) }) { days = it }
        Text(stringResource(R.string.nf_count_policy))
        val metrics = data.value
        when {
            data.failed || apps.failed -> Text(stringResource(R.string.nf_error))
            metrics == null || apps.value == null -> CircularProgressIndicator()
            else -> {
                val result = summarize(metrics)
                Panel {
                    Text(stringResource(R.string.nf_received, result.received))
                    Text(stringResource(R.string.nf_priority_count, result.priority))
                    Text(stringResource(R.string.nf_filtered_count, result.filtered, filteredPercent(result.filtered, result.received)))
                }
                Heading(R.string.nf_apps)
                apps.value.orEmpty().forEach { count ->
                    Text(stringResource(R.string.nf_distribution, count.label, count.count))
                }
                Heading(R.string.nf_hourly)
                val hours = remember(metrics) {
                    val zone = ZoneId.systemDefault()
                    metrics.groupingBy { Instant.ofEpochMilli(it.received).atZone(zone).hour }.eachCount()
                }
                val peak = hours.values.maxOrNull()?.coerceAtLeast(1) ?: 1
                (0..23).forEach { hour ->
                    val count = hours[hour] ?: 0
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(stringResource(R.string.nf_hour, hour, count))
                        LinearProgressIndicator(progress = { count.toFloat() / peak }, modifier = Modifier.weight(1f).padding(top = 10.dp))
                    }
                }
                Heading(R.string.nf_rule_effectiveness)
                metrics.filter { it.ruleId != null }.groupBy { it.ruleId }.values.forEach { matches ->
                    Text(stringResource(R.string.nf_rule_effect, matches.first().ruleName.orEmpty(),
                        matches.size, summarize(matches).filtered))
                }
            }
        }
    }
}

@Composable
internal fun Suggestions(access: NotiAccess, run: Run, messages: SnackbarHostState) {
    val repository = access.repository
    val since = startOfDays(7)
    val patterns = observe(remember(repository, since) { repository.dao.patterns(since) })
    val apps = observe(remember(repository, since) { repository.dao.appMetrics(since) })
    var proposal by remember { mutableStateOf<Rule?>(null) }
    val saved = stringResource(R.string.nf_suggestion_saved)
    Body {
        Text(stringResource(R.string.nf_suggestion_intro))
        if (patterns.failed || apps.failed) Text(stringResource(R.string.nf_error))
        else if (patterns.value == null || apps.value == null) CircularProgressIndicator()
        else {
            val candidates = patterns.value.orEmpty().filter { it.channel.isNotEmpty() }
            val highVolume = apps.value.orEmpty().filter { it.count >= 20 }
            if (candidates.isEmpty() && highVolume.isEmpty()) Text(stringResource(R.string.nf_no_suggestions))
            candidates.forEach { pattern ->
                Panel {
                    Text(stringResource(R.string.nf_pattern, pattern.label, pattern.channel, pattern.count))
                    val name = stringResource(R.string.nf_suggestion_name, pattern.label)
                    TextButton(onClick = {
                        proposal = Rule(name = name, enabled = false, pkg = pattern.pkg, action = Action.Priority,
                            conditions = listOf(Condition(Field.Channel, Operator.Equals, pattern.channel)))
                    }) { Text(stringResource(R.string.nf_create_draft)) }
                }
            }
            highVolume.forEach { app ->
                Panel {
                    Text(stringResource(R.string.nf_volume, app.label, app.count))
                    val name = stringResource(R.string.nf_protect_name, app.label)
                    TextButton(onClick = {
                        proposal = Rule(name = name, enabled = false, pkg = app.pkg, action = Action.Allow, conditions = emptyList())
                    }) { Text(stringResource(R.string.nf_create_draft)) }
                }
            }
        }
    }
    proposal?.let { rule ->
        Confirm(R.string.nf_create_draft, R.string.nf_draft_explain, { proposal = null }) {
            proposal = null
            run { repository.save(rule); messages.showSnackbar(saved) }
        }
    }
}
