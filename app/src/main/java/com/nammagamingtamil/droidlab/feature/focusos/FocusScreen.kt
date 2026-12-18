package com.nammagamingtamil.droidlab.feature.focusos

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.designsystem.LabIcons
import com.nammagamingtamil.droidlab.core.designsystem.LabModuleTab
import com.nammagamingtamil.droidlab.core.designsystem.LabModuleTabBar
import com.nammagamingtamil.droidlab.core.designsystem.LabThemeTokens
import com.nammagamingtamil.droidlab.core.designsystem.moduleAccent
import com.nammagamingtamil.droidlab.core.designsystem.onModuleAccent
import com.nammagamingtamil.droidlab.core.model.Profile
import com.nammagamingtamil.droidlab.feature.notiflow.ui.*
import java.text.DateFormat
import java.util.Date
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class FocusTab(val label: Int) {
    Timer(R.string.fo_focus), Usage(R.string.fo_usage), Profiles(R.string.fo_profiles), History(R.string.fo_history)
}

private val focusTabs = listOf(
    LabModuleTab(FocusTab.Timer, LabIcons.FocusOS, R.string.fo_focus),
    LabModuleTab(FocusTab.Usage, LabIcons.Usage, R.string.fo_usage),
    LabModuleTab(FocusTab.Profiles, LabIcons.Rules, R.string.fo_profiles),
    LabModuleTab(FocusTab.History, LabIcons.History, R.string.fo_history),
)

@Composable
fun FocusSummary(store: FocusStore) {
    val active = observe(store.session).value
    Text(stringResource(when {
        active == null -> R.string.fo_idle
        active.paused -> R.string.fo_paused
        else -> R.string.fo_running
    }), style = MaterialTheme.typography.bodySmall)
}

@Composable
fun FocusScreen(store: FocusStore, base: Profile) {
    var tab by rememberSaveable { mutableStateOf(FocusTab.Timer) }
    val current = observe(store.session)
    val configs = observe(store.configs)
    val history = observe(store.history)
    val messages = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val error = stringResource(R.string.fo_error)
    val run: Run = { operation ->
        scope.launch {
            try { operation() }
            catch (e: kotlinx.coroutines.CancellationException) { throw e }
            catch (_: Exception) { messages.showSnackbar(error) }
        }
    }
    val recovered = observe(store.corruptSessionRecovered)
    val bootNow = remember(store) { store.boot() }
    val activeSession = current.value?.takeIf { it.isActiveAt(SystemClock.elapsedRealtime(), bootNow) }
    val dayKey = rememberDayBoundaryKey()
    val tokens = LabThemeTokens.current
    val colors = MaterialTheme.colorScheme
    val holder = rememberSaveableStateHolder()
    BackHandler(tab != FocusTab.Timer) { tab = FocusTab.Timer }
    MaterialTheme(colorScheme = colors.copy(
        primary = moduleAccent(focusos, tokens.isDark),
        onPrimary = onModuleAccent(focusos, tokens.isDark),
    )) {
        Scaffold(snackbarHost = { SnackbarHost(messages) }, contentWindowInsets = WindowInsets(0, 0, 0, 0)) { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                LabModuleTabBar(
                    module = focusos,
                    tabs = focusTabs,
                    selected = tab,
                    onSelect = { tab = it },
                )
                Column(Modifier.weight(1f).fillMaxWidth().padding(horizontal = 16.dp).padding(top = 8.dp)) {
                    if (recovered.value == true) {
                        Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                stringResource(R.string.fo_recovered_session),
                                modifier = Modifier.weight(1f),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.secondary,
                            )
                            TextButton(onClick = { run { store.dismissCorruptRecovery() } }) {
                                Text(stringResource(android.R.string.ok))
                            }
                        }
                    }
                    if (configs.failed || history.failed || current.failed) Text(error)
                    else if (configs.value == null || history.value == null) CircularProgressIndicator()
                    else holder.SaveableStateProvider(tab.name) {
                        when (tab) {
                            FocusTab.Timer -> TimerView(store, activeSession, base, configs.value.orEmpty(), history.value.orEmpty(), dayKey, run)
                            FocusTab.Usage -> UsageView(store, (activeSession?.effectiveProfile(base) ?: base).let {
                                configs.value.orEmpty()[it] ?: FocusConfig()
                            }, dayKey, run)
                            FocusTab.Profiles -> ProfileView(store, base, configs.value.orEmpty(), run)
                            FocusTab.History -> HistoryView(store, history.value.orEmpty(),
                                focusGoalForView(activeSession, base, base, configs.value.orEmpty()), dayKey, run)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberDayBoundaryKey(): Long {
    val lifecycle = LocalLifecycleOwner.current
    var dayKey by remember { mutableLongStateOf(usageDay()) }
    LaunchedEffect(lifecycle) {
        lifecycle.lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            while (true) {
                dayKey = usageDay()
                delay(nextMidnightDelayMillis(System.currentTimeMillis()))
            }
        }
    }
    return dayKey
}

internal fun focusGoalForView(
    session: FocusSession?,
    base: Profile,
    selected: Profile,
    configs: Map<Profile, FocusConfig>,
): Int {
    val activeProfile = session?.effectiveProfile(base) ?: selected
    return (configs[activeProfile] ?: FocusConfig()).focusGoal
}

@Composable
private fun TimerView(store: FocusStore, session: FocusSession?, base: Profile, configs: Map<Profile, FocusConfig>,
    history: List<FocusRecord>, dayKey: Long, run: Run) {
    var profile by rememberSaveable(base) { mutableStateOf(base) }
    val config = configs[profile] ?: FocusConfig()
    var duration by rememberSaveable(profile, config.duration) { mutableStateOf(config.duration.toString()) }
    var label by rememberSaveable { mutableStateOf("") }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val slices = remember(session) { store.boot() }
    var elapsed by remember(session) { mutableLongStateOf(session?.elapsedAt(SystemClock.elapsedRealtime(), slices) ?: 0) }
    LaunchedEffect(session) {
        if (session == null || session.paused) return@LaunchedEffect
        while (true) {
            elapsed = session.elapsedAt(SystemClock.elapsedRealtime(), slices)
            if (elapsed >= session.total) { run { store.reconcile() }; break }
            delay(1_000)
        }
    }
    Body {
        Panel {
            if (session == null) {
                Text(timeLabel((duration.toIntOrNull()?.coerceIn(1, 720) ?: config.duration) * MINUTE),
                    style = MaterialTheme.typography.displayLarge)
                Menu(stringResource(profile.label), Profile.entries, { stringResource(it.label) }) { profile = it }
                Menu(stringResource(R.string.fo_presets), listOf(25, 45, 60, 90), { stringResource(R.string.fo_min, it) }) {
                    duration = it.toString()
                }
                FieldText(duration, { duration = it.filter(Char::isDigit).take(3) }, R.string.fo_duration)
                FieldText(label, { label = it.take(80) }, R.string.fo_label)
                val minutes = duration.toIntOrNull()?.takeIf { it in 1..720 }
                if (config.rest > 0) Text(stringResource(R.string.fo_pomodoro, config.work, config.rest))
                if (config.dnd && !store.hasDnd()) Text(stringResource(R.string.fo_dnd_missing))
                Button(enabled = minutes != null, onClick = {
                    minutes?.let { run { store.start(base, profile, label, config.copy(duration = it)) } }
                }) { Text(stringResource(R.string.fo_start)) }
            } else {
                Text(stringResource(if (session.paused) R.string.fo_paused else if (session.onBreak(elapsed)) R.string.fo_break else R.string.fo_running))
                Text(timeLabel(session.phaseRemaining(elapsed)), style = MaterialTheme.typography.displayLarge)
                Text(stringResource(session.effectiveProfile(base).label))
                if (session.label.isNotBlank()) Text(session.label)
                Button(onClick = { run { store.pauseResume() } }) {
                    Text(stringResource(if (session.paused) R.string.fo_resume else R.string.fo_pause))
                }
                OutlinedButton(onClick = { run { store.finish() } }) { Text(stringResource(R.string.fo_finish)) }
                TextButton(onClick = { run { store.finish(cancel = true) } }) { Text(stringResource(R.string.nf_cancel)) }
            }
        }
        Text(stringResource(R.string.fo_focus_goal_progress, (history.filter { it.end >= dayKey }.sumOf { it.focused } / MINUTE).toInt(),
            focusGoalForView(session, base, profile, configs)))
        history.firstOrNull()?.let {
            Text(stringResource(if (it.complete) R.string.fo_last_complete else R.string.fo_last_interrupted, (it.focused / MINUTE).toInt()))
        }
        if (Build.VERSION.SDK_INT >= 33) TextButton(onClick = { permission.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
            Text(stringResource(R.string.fo_allow_alerts))
        }
        Text(stringResource(R.string.fo_alert_limit))
    }
}

@Composable
private fun ProfileView(store: FocusStore, base: Profile, configs: Map<Profile, FocusConfig>, run: Run) {
    var profile by rememberSaveable(base) { mutableStateOf(base) }
    val config = configs[profile] ?: FocusConfig()
    var duration by rememberSaveable(profile, config) { mutableStateOf(config.duration.toString()) }
    var work by rememberSaveable(profile, config) { mutableStateOf(config.work.toString()) }
    var rest by rememberSaveable(profile, config) { mutableStateOf(config.rest.toString()) }
    var goal by rememberSaveable(profile, config) { mutableStateOf(config.goal.toString()) }
    var focusGoal by rememberSaveable(profile, config) { mutableStateOf(config.focusGoal.toString()) }
    var apps by rememberSaveable(profile, config) { mutableStateOf(config.distractions.sorted().joinToString(", ")) }
    var dnd by rememberSaveable(profile, config) { mutableStateOf(config.dnd) }
    val context = LocalContext.current
    val saved = listOf(duration, work, rest, goal, focusGoal).map { it.toIntOrNull() ?: -1 }
    val valid = saved[0] in 1..720 && saved[1] in 1..120 && saved[2] in 0..120 && saved[3] in 1..1440 && saved[4] in 1..1440
    Body {
        Menu(stringResource(profile.label), Profile.entries, { stringResource(it.label) }) { profile = it }
        FieldText(duration, { duration = it.take(3) }, R.string.fo_duration)
        FieldText(work, { work = it.take(3) }, R.string.fo_work)
        FieldText(rest, { rest = it.take(3) }, R.string.fo_rest)
        FieldText(focusGoal, { focusGoal = it.take(4) }, R.string.fo_focus_goal)
        FieldText(goal, { goal = it.take(4) }, R.string.fo_goal)
        FieldText(apps, { apps = it.take(2000) }, R.string.fo_distractions)
        Toggle(R.string.fo_dnd, dnd) { dnd = it }
        Text(stringResource(R.string.fo_dnd_explain))
        OutlinedButton(onClick = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }) {
            Text(stringResource(R.string.fo_dnd_access))
        }
        Button(enabled = valid, onClick = {
            val packages = apps.split(',').map(String::trim).filter(String::isNotBlank).toSet()
            run { store.configure(profile, FocusConfig(saved[0], saved[1], saved[2], dnd, saved[3], packages, saved[4])) }
        }) { Text(stringResource(R.string.fo_save)) }
        Text(stringResource(R.string.fo_rule_scope))
    }
}

@Composable
private fun UsageView(store: FocusStore, config: FocusConfig, dayKey: Long, run: Run) {
    val context = LocalContext.current
    val usage = remember(context) { UsageAccess(context) }
    val lifecycle = LocalLifecycleOwner.current
    var request by remember { mutableIntStateOf(0) }
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event -> if (event == Lifecycle.Event.ON_RESUME) request++ }
        lifecycle.lifecycle.addObserver(observer)
        onDispose { lifecycle.lifecycle.removeObserver(observer) }
    }
    var days by rememberSaveable { mutableIntStateOf(1) }
    val limits = observe(store.limits).value.orEmpty()
    var pkg by rememberSaveable { mutableStateOf("") }
    var minutes by rememberSaveable { mutableStateOf("") }
    val granted = remember(request) { usage.granted() }
    val from = remember(days, dayKey) { usageDay(days - 1) }
    val observed by produceState<List<UsageSpan>?>(null, days, from, request, granted) {
        value = null
        value = if (granted) {
            withContext(Dispatchers.IO) {
                runCatching { usage.spans(from, System.currentTimeMillis()) }.getOrNull()
            }
        } else null
    }
    val counts = remember(observed) {
        observed.orEmpty().groupingBy { it.pkg }.fold(0L) { total, span -> total + span.end - span.start }
            .entries.sortedByDescending { it.value }
    }
    val today = dayKey
    val todayTotals = remember(observed, today) {
        observed.orEmpty().groupingBy { it.pkg }.fold(0L) { total, span -> total + (span.end - maxOf(today, span.start)).coerceAtLeast(0) }
    }
    Body {
        if (!granted) {
            Text(stringResource(R.string.fo_usage_intro))
            Button(onClick = { context.startActivity(Intent(Settings.ACTION_USAGE_ACCESS_SETTINGS)) }) {
                Text(stringResource(R.string.fo_usage_access))
            }
        } else {
            Menu(dateLabel(days), listOf(1, 7), { dateLabel(it) }) { days = it }
            TextButton(onClick = { request++ }) { Text(stringResource(R.string.fo_refresh)) }
            Text(stringResource(R.string.fo_usage_note))
            if (observed == null) Text(stringResource(R.string.fo_no_usage))
            else {
                Text(stringResource(R.string.fo_observed, (counts.sumOf { it.value } / MINUTE).toInt()))
                Text(stringResource(R.string.fo_goal_today, (todayTotals.values.sum() / MINUTE).toInt(), config.goal))
                if (days > 1) (6 downTo 0).forEach { offset ->
                    val begin = usageDay(offset)
                    val end = if (offset == 0) System.currentTimeMillis() else usageDay(offset - 1)
                    val duration = observed.orEmpty().sumOf { (minOf(end, it.end) - maxOf(begin, it.start)).coerceAtLeast(0) }
                    Text(stringResource(R.string.fo_date_usage, DateFormat.getDateInstance().format(Date(begin)), (duration / MINUTE).toInt()))
                }
                counts.take(60).forEach { (app, total) ->
                    key(app) {
                        val icon by produceState<androidx.compose.ui.graphics.ImageBitmap?>(null, app) {
                            value = null
                            value = withContext(Dispatchers.IO) {
                                runCatching { context.packageManager.getApplicationIcon(app).toBitmap(48, 48).asImageBitmap() }.getOrNull()
                            }
                        }
                        val appLabel by produceState(app, app) {
                            value = app
                            value = withContext(Dispatchers.IO) { usage.label(app) }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            icon?.let { Image(it, null, Modifier.size(24.dp)) }
                            TextButton(onClick = { pkg = app; minutes = limits[app]?.toString().orEmpty() }) {
                                Text(stringResource(R.string.fo_date_usage, appLabel, (total / MINUTE).toInt()))
                            }
                        }
                        if (app in config.distractions) Text(stringResource(R.string.fo_distraction))
                        val limit = limits[app]
                        if (limit != null && (todayTotals[app] ?: 0) >= limit * MINUTE)
                            Text(stringResource(R.string.fo_limit_warning, appLabel, limit), color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }
        Heading(R.string.fo_limits)
        Text(stringResource(R.string.fo_limit_note))
        if (limits.isNotEmpty()) Menu(stringResource(R.string.fo_choose_limit), limits.keys.sorted(), { it }) {
            pkg = it; minutes = limits[it].toString()
        }
        FieldText(pkg, { pkg = it.take(255) }, R.string.nf_package_field)
        FieldText(minutes, { minutes = it.take(4) }, R.string.fo_limit_minutes)
        val limit = minutes.toIntOrNull()?.takeIf { it in 0..1440 }
        Button(enabled = pkg.isNotBlank() && limit != null, onClick = {
            limit?.let { run { store.limit(pkg.trim(), it) } }
        }) { Text(stringResource(R.string.fo_save)) }
    }
}

@Composable
private fun HistoryView(store: FocusStore, records: List<FocusRecord>, goal: Int, dayKey: Long, run: Run) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    val completed = records.count { it.complete }
    Body {
        Text(stringResource(R.string.fo_focus_goal_progress, (records.filter { it.end >= dayKey }.sumOf { it.focused } / MINUTE).toInt(), goal))
        Text(stringResource(R.string.fo_week_focus, (records.filter { it.end >= usageDay(6) }.sumOf { it.focused } / MINUTE).toInt()))
        Text(stringResource(R.string.fo_history_stats, completed, records.size - completed,
            if (records.isEmpty()) 0 else completed * 100 / records.size))
        if (records.isEmpty()) Text(stringResource(R.string.fo_no_history))
        records.take(100).forEach { item ->
            Panel {
                Text(item.label.ifBlank { stringResource(item.profile.label) })
                Text(DateFormat.getDateTimeInstance().format(Date(item.end)))
                Text(stringResource(if (item.complete) R.string.fo_last_complete else R.string.fo_last_interrupted,
                    (item.focused / MINUTE).toInt()))
            }
        }
        if (records.isNotEmpty()) TextButton(onClick = { confirm = true }) { Text(stringResource(R.string.fo_clear)) }
    }
    if (confirm) Confirm(R.string.fo_clear, R.string.fo_clear_detail, { confirm = false }) {
        confirm = false
        run { store.clearHistory() }
    }
}

private fun timeLabel(ms: Long): String {
    val seconds = (ms + 999) / 1000
    return String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60)
}
