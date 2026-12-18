package com.nammagamingtamil.droidlab.feature.notiflow.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.designsystem.*
import com.nammagamingtamil.droidlab.feature.notiflow.capture.*
import com.nammagamingtamil.droidlab.feature.notiflow.data.*
import com.nammagamingtamil.droidlab.feature.notiflow.domain.*
import java.text.DateFormat
import java.util.Date
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private enum class Filter(val label: Int) {
    All(R.string.nf_all), Priority(R.string.nf_priority), Filtered(R.string.nf_filtered),
    Unread(R.string.nf_unread), Pinned(R.string.nf_pinned)
}

@Composable
internal fun Inbox(access: NotiAccess, settings: NotiSettings, permission: Boolean, connected: Boolean,
    run: Run, messages: SnackbarHostState) {
    var query by rememberSaveable { mutableStateOf("") }
    var pkg by rememberSaveable { mutableStateOf("") }
    var days by rememberSaveable { mutableIntStateOf(0) }
    var filter by rememberSaveable { mutableStateOf(Filter.All) }
    var archived by rememberSaveable { mutableStateOf(false) }
    var showFilters by rememberSaveable { mutableStateOf(false) }
    var limit by rememberSaveable(query, pkg, days, filter, archived) { mutableIntStateOf(40) }
    val dao = access.repository.dao
    val since = if (days == 0) 0L else startOfDays(days)
    val flow = remember(dao, query, pkg, since, filter, archived, limit) {
        dao.inbox(query.trim(), pkg, since, filter.ordinal, archived, limit)
    }
    val history = observe(flow)
    val apps = observe(remember(dao) { dao.apps() }).value.orEmpty()
    val live by access.live.collectAsStateWithLifecycle()
    val entries = history.value.orEmpty()
    val context = LocalContext.current
    val requested = stringResource(R.string.nf_requested)
    val unavailable = stringResource(R.string.nf_unavailable)
    val groups = remember(entries) {
        entries.groupBy { entry ->
            if (!entry.conversation.isNullOrBlank() && entry.groupKey != null) {
                "${entry.pkg}|${entry.groupKey}|${entry.conversation}"
            } else entry.id
        }
    }
    LazyColumn(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(8.dp),
        contentPadding = PaddingValues(bottom = 20.dp)) {
        if (!permission || !settings.capture || !connected) item {
            Panel {
                Heading(R.string.nf_onboarding)
                Text(stringResource(R.string.nf_intro))
                if (!permission) Button(onClick = { openAccess(context, access) }) { Text(stringResource(R.string.nf_access)) }
                if (!settings.capture) OutlinedButton(onClick = { run { access.preferences.capture(true) } }) {
                    Text(stringResource(R.string.nf_enable_capture))
                }
            }
        }
        item {
            OutlinedTextField(query, { query = it.take(160) }, Modifier.fillMaxWidth(), singleLine = true,
                label = { Text(stringResource(R.string.nf_search)) })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Menu(stringResource(filter.label), Filter.entries, { stringResource(it.label) }) { filter = it }
                TextButton(onClick = { showFilters = !showFilters }) { Text(stringResource(R.string.nf_filters)) }
            }
            if (showFilters) {
                Menu(apps.find { it.pkg == pkg }?.label ?: pkg.ifEmpty { stringResource(R.string.nf_all_apps) },
                    listOf("") + apps.map { it.pkg }, { app -> apps.find { it.pkg == app }?.label
                        ?: stringResource(R.string.nf_all_apps) }) { pkg = it }
                Menu(dateLabel(days), listOf(0, 1, 7), { dateLabel(it) }) { days = it }
                TextButton(onClick = { archived = !archived }) {
                    Text(stringResource(if (archived) R.string.nf_show_inbox else R.string.nf_show_archive))
                }
            }
        }
        if (history.failed) item { Text(stringResource(R.string.nf_error)) }
        else if (history.value == null) item { CircularProgressIndicator() }
        else if (entries.isEmpty()) item { Text(stringResource(R.string.nf_empty)) }
        groups.forEach { (groupId, members) ->
            if (members.size > 1) item(key = "group:$groupId") {
                Text(stringResource(R.string.nf_group, members.first().conversation.orEmpty(), members.size),
                    style = MaterialTheme.typography.titleSmall, modifier = Modifier.padding(top = 4.dp))
            }
            items(members, key = { it.id }) { entry ->
                EntryCard(entry, live[entry.id], access, settings, run, messages) { sent ->
                    run { messages.showSnackbar(if (sent) requested else unavailable) }
                }
            }
        }
        if (entries.size >= limit) item {
            OutlinedButton(onClick = { limit += 40 }) { Text(stringResource(R.string.nf_more)) }
        }
    }
}

@Composable
private fun EntryCard(
    entry: Entry,
    live: ActiveActions?,
    access: NotiAccess,
    settings: NotiSettings,
    run: Run,
    messages: SnackbarHostState,
    report: (Boolean) -> Unit,
) {
    var expanded by rememberSaveable(entry.id) { mutableStateOf(false) }
    var confirmDelete by rememberSaveable(entry.id) { mutableStateOf(false) }
    var custom by rememberSaveable(entry.id) { mutableStateOf(false) }
    var minutes by rememberSaveable(entry.id) { mutableStateOf("") }
    val repository = access.repository
    val openError = stringResource(R.string.nf_open_error)
    val openFallback = stringResource(R.string.nf_open_fallback)
    val context = LocalContext.current
    val icon by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, entry.pkg) {
        value = withContext(Dispatchers.IO) {
            runCatching { context.packageManager.getApplicationIcon(entry.pkg).toBitmap(64, 64).asImageBitmap() }.getOrNull()
        }
    }
    val title = entry.title.ifBlank { entry.label }
    val time = remember(entry.posted) { DateFormat.getDateTimeInstance(DateFormat.SHORT, DateFormat.SHORT).format(Date(entry.posted)) }
    Panel {
        TextButton(onClick = { expanded = !expanded }, modifier = Modifier.fillMaxWidth()) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                icon?.let { Image(it, contentDescription = null, modifier = Modifier.size(24.dp)) }
                Column(Modifier.weight(1f)) {
                    Text(title, fontWeight = if (entry.read) FontWeight.Normal else FontWeight.Bold,
                        maxLines = if (expanded) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis)
                    Text(stringResource(R.string.nf_entry_meta, entry.label, time),
                        style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
                Text(stringResource(if (expanded) R.string.nf_less else R.string.nf_details))
            }
        }
        Text(categoryLabel(entry.category), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
        if (entry.body.isNotBlank()) Text(entry.body, maxLines = if (expanded) Int.MAX_VALUE else 2, overflow = TextOverflow.Ellipsis)
        if (expanded) {
            if (entry.expanded.isNotBlank()) Text(entry.expanded)
            if (entry.body.isBlank() && entry.expanded.isBlank()) Text(stringResource(R.string.nf_no_content))
            if (entry.imported) Text(stringResource(R.string.nf_imported))
            if (entry.summary) Text(stringResource(R.string.nf_summary))
            Text(stringResource(when {
                live != null -> R.string.nf_active
                entry.state == "dismissed" -> R.string.nf_dismissed
                entry.state == "removed" -> R.string.nf_removed
                else -> R.string.nf_not_live
            }))
            entry.ruleName?.let { Text(stringResource(R.string.nf_match, it)) }
            if (entry.outcome != "none") Text(stringResource(when (entry.outcome) {
                "dismissed" -> R.string.nf_confirmed_dismiss
                "snoozed" -> R.string.nf_confirmed_snooze
                "pending" -> R.string.nf_pending
                "protected" -> R.string.nf_protected
                "applied" -> R.string.nf_applied
                "blocked" -> R.string.nf_blocked
                "failed" -> R.string.nf_unavailable
                else -> R.string.nf_unconfirmed
            }))
            val commands = listOf(
                if (entry.read) R.string.nf_mark_unread else R.string.nf_mark_read,
                if (entry.pinned) R.string.nf_unpin else R.string.nf_pin,
                if (entry.archived) R.string.nf_unarchive else R.string.nf_archive,
                R.string.nf_delete_entry,
            )
            Menu(stringResource(R.string.nf_history_actions), commands, { stringResource(it) }) { command ->
                when (command) {
                    R.string.nf_delete_entry -> confirmDelete = true
                    R.string.nf_mark_read, R.string.nf_mark_unread -> run { repository.change(entry.id) { it.copy(read = !it.read) } }
                    R.string.nf_pin, R.string.nf_unpin -> run { repository.change(entry.id) { it.copy(pinned = !it.pinned) } }
                    else -> run { repository.change(entry.id) { it.copy(archived = !it.archived) } }
                }
            }
            val keepToast = stringResource(R.string.nf_intel_feedback_keep)
            val notIntToast = stringResource(R.string.nf_intel_feedback_dismiss)
            val undoToast = stringResource(R.string.nf_intel_feedback_undo)
            val draftSavedToast = stringResource(R.string.nf_intel_draft_saved)
            val resolvedNotice = remember(entry, settings.techTopics, settings.unwantedTopics) {
                enrichNotice(entry.notice(), settings.topicConfig())
            }
            if (resolvedNotice.origin != NotificationOrigin.Unknown || resolvedNotice.topics.isNotEmpty()) {
                FlowRowActions {
                    if (resolvedNotice.origin != NotificationOrigin.Unknown) {
                        LabStatusBadge(
                            text = stringResource(R.string.nf_intel_origin, originLabel(resolvedNotice.origin)),
                            tone = LabBadgeTone.Neutral,
                        )
                    }
                    if (resolvedNotice.topics.isNotEmpty()) {
                        LabStatusBadge(
                            text = stringResource(R.string.nf_intel_topics, resolvedNotice.topics.sorted().joinToString(", ")),
                            tone = LabBadgeTone.Neutral,
                        )
                    }
                }
            }
            val explanation = entry.decisionReason.ifBlank {
                evaluateDetailed(resolvedNotice, emptyList(), java.time.LocalTime.NOON, settings.topicConfig()).explanation
            }
            if (explanation.isNotBlank()) {
                Text(
                    text = stringResource(R.string.nf_intel_why, explanation),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            val suggestedEnum = entry.suggestedCategory
                ?.let { name -> Category.entries.firstOrNull { it.name == name } }
                ?.takeIf { !entry.manualCategory && it != entry.category }
            if (suggestedEnum != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = androidx.compose.ui.Alignment.CenterVertically,
                ) {
                    Text(
                        text = stringResource(R.string.nf_intel_suggested_cat, categoryLabel(suggestedEnum)),
                        modifier = Modifier.weight(1f),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                    )
                    LabCompactAction(
                        text = stringResource(R.string.nf_intel_accept),
                        onClick = { run { access.recordCategoryOverride(entry, suggestedEnum, settings) } },
                        tone = LabBadgeTone.Accent,
                    )
                }
            }
            Menu(stringResource(R.string.nf_change_category, categoryLabel(entry.category)), Category.entries, { categoryLabel(it) }) { category ->
                run { access.recordCategoryOverride(entry, category, settings) }
            }
            if (!entry.critical && entry.pkg !in settings.excluded && entry.pkg !in settings.metadata) {
                val isKeep = entry.interestPrediction == InterestDecision.Keep.name
                val isNotInterested = entry.interestPrediction == InterestDecision.NotInterested.name
                FlowRowActions {
                    LabCompactAction(
                        text = stringResource(R.string.nf_intel_keep),
                        onClick = {
                            val next = if (isKeep) InterestDecision.Neutral else InterestDecision.Keep
                            run {
                                access.recordInterestFeedback(entry, next, settings)
                                messages.showSnackbar(if (next == InterestDecision.Neutral) undoToast else keepToast)
                            }
                        },
                        tone = if (isKeep) LabBadgeTone.Active else LabBadgeTone.Neutral,
                    )
                    LabCompactAction(
                        text = stringResource(R.string.nf_intel_not_interested),
                        onClick = {
                            val next = if (isNotInterested) InterestDecision.Neutral else InterestDecision.NotInterested
                            run {
                                access.recordInterestFeedback(entry, next, settings)
                                messages.showSnackbar(if (next == InterestDecision.Neutral) undoToast else notIntToast)
                            }
                        },
                        tone = if (isNotInterested) LabBadgeTone.Warning else LabBadgeTone.Neutral,
                    )
                    LabCompactAction(
                        text = stringResource(R.string.nf_intel_draft_rule),
                        onClick = {
                            val targetConditions = when {
                                entry.channel.isNotBlank() -> listOf(Condition(Field.Channel, Operator.Equals, entry.channel))
                                resolvedNotice.topics.isNotEmpty() -> listOf(Condition(Field.Topic, Operator.Equals, resolvedNotice.topics.first()))
                                entry.title.isNotBlank() -> listOf(Condition(Field.Title, Operator.Contains, entry.title.take(48)))
                                else -> emptyList()
                            }
                            val draftAction = if (isNotInterested) Action.Dismiss else if (isKeep) Action.Allow else Action.Categorize
                            val draftRule = Rule(
                                name = "${entry.label} · ${entry.channel.ifBlank { entry.title.take(24) }}".trim(' ', '·'),
                                enabled = false,
                                pkg = entry.pkg,
                                conditions = targetConditions,
                                action = draftAction,
                                category = entry.category,
                            )
                            run {
                                repository.save(draftRule)
                                messages.showSnackbar(draftSavedToast)
                            }
                        },
                        tone = LabBadgeTone.Accent,
                    )
                }
            }
            TextButton(onClick = {
                val activity = context.hostActivity()
                when (if (activity != null) access.open(activity, entry) else OpenOutcome.Unavailable) {
                    OpenOutcome.OpenedNotification, OpenOutcome.OpenedApp ->
                        run { repository.change(entry.id) { it.copy(read = true) } }
                    OpenOutcome.OpenedAppFallback -> run {
                        repository.change(entry.id) { it.copy(read = true) }
                        messages.showSnackbar(openFallback)
                    }
                    OpenOutcome.Unavailable -> run { messages.showSnackbar(openError) }
                }
            }) { Text(stringResource(if (live?.open == true) R.string.nf_open_notification else R.string.nf_open_app)) }
            if (live?.clearable == true && !entry.critical) {
                OutlinedButton(onClick = { report(access.request(entry, Action.Dismiss, 0)) }) {
                    Text(stringResource(R.string.nf_dismiss))
                }
                Menu(stringResource(R.string.nf_snooze), listOf(15, 30, 60, 0), {
                    if (it == 0) stringResource(R.string.nf_custom) else stringResource(R.string.nf_minutes, it)
                }) { duration ->
                    if (duration == 0) custom = true else report(access.request(entry, Action.Snooze, duration))
                }
            }
        }
    }
    if (confirmDelete) Confirm(R.string.nf_delete_entry, R.string.nf_delete_explain, { confirmDelete = false }) {
        confirmDelete = false
        run { repository.removeHistory(entry.id) }
    }
    if (custom) {
        val duration = minutes.toIntOrNull()?.takeIf { it in 1..1440 }
        AlertDialog(onDismissRequest = { custom = false }, title = { Text(stringResource(R.string.nf_custom)) },
            text = { OutlinedTextField(minutes, { minutes = it.filter(Char::isDigit).take(4) }, singleLine = true,
                label = { Text(stringResource(R.string.nf_duration)) }) },
            confirmButton = { TextButton(enabled = duration != null, onClick = {
                custom = false
                duration?.let { report(access.request(entry, Action.Snooze, it)) }
            }) { Text(stringResource(R.string.nf_snooze)) } },
            dismissButton = { TextButton(onClick = { custom = false }) { Text(stringResource(R.string.nf_cancel)) } })
    }
}

@Composable
internal fun dateLabel(days: Int) = stringResource(when (days) {
    0 -> R.string.nf_any_date
    1 -> R.string.nf_today
    else -> R.string.nf_week
})

@Composable
internal fun Confirm(title: Int, detail: Int, close: () -> Unit, confirm: () -> Unit) {
    AlertDialog(onDismissRequest = close, title = { Text(stringResource(title)) },
        text = { Text(stringResource(detail)) },
        confirmButton = { TextButton(onClick = confirm) { Text(stringResource(R.string.nf_confirm)) } },
        dismissButton = { TextButton(onClick = close) { Text(stringResource(R.string.nf_cancel)) } })
}

private tailrec fun android.content.Context.hostActivity(): android.app.Activity? = when (this) {
    is android.app.Activity -> this
    is android.content.ContextWrapper -> baseContext.hostActivity()
    else -> null
}
