package com.nammagamingtamil.droidlab.feature.focusos

import android.Manifest
import android.content.Intent
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.core.graphics.drawable.toBitmap
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.designsystem.*
import com.nammagamingtamil.droidlab.core.model.Profile
import com.nammagamingtamil.droidlab.feature.notiflow.ui.*
import java.text.DateFormat
import java.util.Date
import java.util.UUID
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private enum class FocusTab(val label: Int) {
    Focus(R.string.fo_focus),
    Insights(R.string.fo_insights),
    Limits(R.string.fo_limits),
    Profiles(R.string.fo_profiles),
}

private val focusTabs = listOf(
    LabModuleTab(FocusTab.Focus, LabIcons.FocusOS, R.string.fo_focus),
    LabModuleTab(FocusTab.Insights, LabIcons.Insights, R.string.fo_insights),
    LabModuleTab(FocusTab.Limits, LabIcons.Usage, R.string.fo_limits),
    LabModuleTab(FocusTab.Profiles, LabIcons.Rules, R.string.fo_profiles),
)

@Composable
fun FocusSummary(store: FocusStore) {
    val active = observe(store.session).value
    Text(
        stringResource(
            when {
                active == null -> R.string.fo_idle
                active.paused -> R.string.fo_paused
                else -> R.string.fo_running
            },
        ),
        style = MaterialTheme.typography.bodySmall,
    )
}

@Composable
fun FocusScreen(store: FocusStore, base: Profile) {
    var tab by rememberSaveable { mutableStateOf(FocusTab.Focus) }
    val current = observe(store.session)
    val configs = observe(store.configs)
    val history = observe(store.history)
    val labelsState = observe(store.labels)
    val presetsState = observe(store.presets)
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
    BackHandler(tab != FocusTab.Focus) { tab = FocusTab.Focus }
    MaterialTheme(
        colorScheme = colors.copy(
            primary = moduleAccent(focusos, tokens.isDark),
            onPrimary = onModuleAccent(focusos, tokens.isDark),
        ),
    ) {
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
                            FocusTab.Focus -> FocusTimerTabView(
                                store = store,
                                session = activeSession,
                                base = base,
                                configs = configs.value.orEmpty(),
                                history = history.value.orEmpty(),
                                labels = labelsState.value.orEmpty(),
                                presets = presetsState.value ?: defaultFocusPresets(),
                                dayKey = dayKey,
                                run = run,
                            )
                            FocusTab.Insights -> FocusInsightsView(
                                store = store,
                                records = history.value.orEmpty(),
                                goalMinutes = focusGoalForView(activeSession, base, base, configs.value.orEmpty()),
                                dayKey = dayKey,
                                run = run,
                            )
                            FocusTab.Limits -> UsageView(
                                store = store,
                                config = (activeSession?.effectiveProfile(base) ?: base).let {
                                    configs.value.orEmpty()[it] ?: FocusConfig()
                                },
                                dayKey = dayKey,
                                run = run,
                            )
                            FocusTab.Profiles -> ProfileView(
                                store = store,
                                base = base,
                                configs = configs.value.orEmpty(),
                                labels = labelsState.value.orEmpty(),
                                presets = presetsState.value ?: defaultFocusPresets(),
                                run = run,
                            )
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun FocusTimerTabView(
    store: FocusStore,
    session: FocusSession?,
    base: Profile,
    configs: Map<Profile, FocusConfig>,
    history: List<FocusRecord>,
    labels: List<FocusLabel>,
    presets: List<FocusPreset>,
    dayKey: Long,
    run: Run,
) {
    var profile by rememberSaveable(base) { mutableStateOf(base) }
    val config = configs[profile] ?: FocusConfig()
    var mode by rememberSaveable { mutableStateOf(config.mode) }
    var duration by rememberSaveable { mutableStateOf(config.duration.toString()) }
    var workMinutes by rememberSaveable { mutableIntStateOf(config.work) }
    var shortBreakMinutes by rememberSaveable { mutableIntStateOf(config.rest) }
    var longBreakMinutes by rememberSaveable { mutableIntStateOf(config.longBreak) }
    var roundsBeforeLong by rememberSaveable { mutableIntStateOf(config.roundsBeforeLongBreak) }
    var flowRatio by rememberSaveable { mutableIntStateOf(config.flowBreakRatio) }
    var labelText by rememberSaveable { mutableStateOf("") }
    var selectedColorHex by rememberSaveable { mutableLongStateOf(0L) }
    var immersive by rememberSaveable { mutableStateOf(false) }

    val applyProfileConfig: (Profile) -> Unit = { picked ->
        profile = picked
        val cfg = configs[picked] ?: FocusConfig()
        mode = cfg.mode
        duration = cfg.duration.toString()
        workMinutes = cfg.work
        shortBreakMinutes = cfg.rest
        longBreakMinutes = cfg.longBreak
        roundsBeforeLong = cfg.roundsBeforeLongBreak
        flowRatio = cfg.flowBreakRatio
    }

    val applyPreset: (FocusPreset) -> Unit = { preset ->
        profile = preset.profile
        mode = preset.mode
        duration = preset.durationMinutes.toString()
        workMinutes = preset.workMinutes
        shortBreakMinutes = preset.shortBreakMinutes
        longBreakMinutes = preset.longBreakMinutes
        roundsBeforeLong = preset.roundsBeforeLongBreak
        flowRatio = preset.flowBreakRatio
    }

    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    val slices = remember(session) { store.boot() }
    var elapsed by remember(session) { mutableLongStateOf(session?.elapsedAt(SystemClock.elapsedRealtime(), slices) ?: 0L) }
    LaunchedEffect(session) {
        if (session == null) {
            immersive = false
            return@LaunchedEffect
        }
        elapsed = session.elapsedAt(SystemClock.elapsedRealtime(), slices)
        if (session.paused) return@LaunchedEffect
        while (true) {
            elapsed = session.elapsedAt(SystemClock.elapsedRealtime(), slices)
            if (elapsed >= session.total) {
                run { store.reconcile() }
                break
            }
            delay(1_000L)
        }
    }

    val validDuration = duration.toIntOrNull()?.takeIf { it in 1..720 } ?: config.duration.coerceIn(1, 720)
    val startAction: () -> Unit = {
        val nextCfg = config.copy(
            mode = mode,
            duration = validDuration,
            work = workMinutes.coerceIn(1, 120),
            rest = if (mode == FocusMode.Pomodoro) shortBreakMinutes.coerceIn(0, 120) else 0,
            longBreak = if (mode == FocusMode.Pomodoro) longBreakMinutes.coerceIn(0, 120) else 0,
            roundsBeforeLongBreak = roundsBeforeLong.coerceIn(1, 12),
            flowBreakRatio = if (mode == FocusMode.Flow) flowRatio.coerceIn(0, 20) else 0,
        )
        run { store.start(base, profile, labelText, nextCfg, selectedColorHex) }
    }

    if (immersive && session != null) {
        Dialog(
            onDismissRequest = { immersive = false },
            properties = DialogProperties(usePlatformDefaultWidth = false),
        ) {
            Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                Box(modifier = Modifier.fillMaxSize().padding(20.dp), contentAlignment = Alignment.Center) {
                    FocusTimerHero(
                        session = session,
                        elapsed = elapsed,
                        base = base,
                        idleDurationMinutes = validDuration,
                        idleWorkMinutes = workMinutes.coerceIn(1, 120),
                        idleMode = mode,
                        idleLabel = labelText,
                        idleLabelColorHex = selectedColorHex,
                        hapticsEnabled = config.hapticsEnabled,
                        immersive = true,
                        onToggleImmersive = { immersive = false },
                        onStart = startAction,
                        onPauseResume = { run { store.pauseResume() } },
                        onSkip = { run { store.skipPhase() } },
                        onTakeFlowBreak = { run { store.takeFlowBreak() } },
                        onReset = { run { store.resetSession() } },
                        onFinish = { run { store.finish() } },
                        onCancel = { run { store.finish(cancel = true) } },
                    )
                }
            }
        }
    }

    Body {
        FocusTimerHero(
            session = session,
            elapsed = elapsed,
            base = base,
            idleDurationMinutes = validDuration,
            idleWorkMinutes = workMinutes.coerceIn(1, 120),
            idleMode = mode,
            idleLabel = labelText,
            idleLabelColorHex = selectedColorHex,
            hapticsEnabled = config.hapticsEnabled,
            immersive = false,
            onToggleImmersive = { if (session != null) immersive = true },
            onStart = startAction,
            onPauseResume = { run { store.pauseResume() } },
            onSkip = { run { store.skipPhase() } },
            onTakeFlowBreak = { run { store.takeFlowBreak() } },
            onReset = { run { store.resetSession() } },
            onFinish = { run { store.finish() } },
            onCancel = { run { store.finish(cancel = true) } },
        )

        if (session == null) {
            LabCard {
                LabSegmentedSelector(
                    selected = mode,
                    options = FocusMode.entries,
                    label = { item ->
                        stringResource(
                            when (item) {
                                FocusMode.Pomodoro -> R.string.fo_mode_pomodoro
                                FocusMode.DeepFocus -> R.string.fo_mode_deep
                                FocusMode.Flow -> R.string.fo_mode_flow
                            },
                        )
                    },
                    onSelect = { mode = it },
                )

                Text(stringResource(R.string.fo_quick_presets), style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    presets.forEach { preset ->
                        PresetPill(preset.name) { applyPreset(preset) }
                    }
                }

                Menu(stringResource(profile.label), Profile.entries, { stringResource(it.label) }) { applyProfileConfig(it) }
                if (mode != FocusMode.Flow) {
                    FieldText(duration, { duration = it.filter(Char::isDigit).take(3) }, R.string.fo_duration)
                }

                if (labels.isNotEmpty()) {
                    Text(stringResource(R.string.fo_labels), style = MaterialTheme.typography.labelLarge)
                    FlowRow(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        PresetPill(stringResource(R.string.fo_none), selected = labelText.isBlank() && selectedColorHex == 0L) {
                            labelText = ""
                            selectedColorHex = 0L
                        }
                        labels.forEach { item ->
                            val isSelected = labelText == item.name && selectedColorHex == item.colorHex
                            PresetPill(
                                text = item.name,
                                dotColor = Color(item.colorHex),
                                selected = isSelected,
                            ) {
                                labelText = item.name
                                selectedColorHex = item.colorHex
                            }
                        }
                    }
                }

                FieldText(labelText, { labelText = it.take(80) }, R.string.fo_label)
                if (mode == FocusMode.Pomodoro && shortBreakMinutes > 0) {
                    Text(
                        stringResource(R.string.fo_pomodoro, workMinutes, shortBreakMinutes),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
                if (config.dnd && !store.hasDnd()) {
                    Text(stringResource(R.string.fo_dnd_missing), style = MaterialTheme.typography.bodySmall)
                }
            }
        }

        val todayMin = (history.filter { it.end >= dayKey }.sumOf { it.focused } / MINUTE).toInt()
        Text(
            stringResource(R.string.fo_focus_goal_progress, todayMin, focusGoalForView(session, base, profile, configs)),
            style = MaterialTheme.typography.bodyMedium,
        )
        history.firstOrNull()?.let {
            Text(
                stringResource(if (it.complete) R.string.fo_last_complete else R.string.fo_last_interrupted, (it.focused / MINUTE).toInt()),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        if (Build.VERSION.SDK_INT >= 33) {
            TextButton(onClick = { permission.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                Text(stringResource(R.string.fo_allow_alerts))
            }
        }
        Text(
            stringResource(R.string.fo_alert_limit),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ProfileView(
    store: FocusStore,
    base: Profile,
    configs: Map<Profile, FocusConfig>,
    labels: List<FocusLabel>,
    presets: List<FocusPreset>,
    run: Run,
) {
    var profile by rememberSaveable(base) { mutableStateOf(base) }
    val config = configs[profile] ?: FocusConfig()
    var mode by rememberSaveable(profile, config) { mutableStateOf(config.mode) }
    var duration by rememberSaveable(profile, config) { mutableStateOf(config.duration.toString()) }
    var work by rememberSaveable(profile, config) { mutableStateOf(config.work.toString()) }
    var rest by rememberSaveable(profile, config) { mutableStateOf(config.rest.toString()) }
    var longBreak by rememberSaveable(profile, config) { mutableStateOf(config.longBreak.toString()) }
    var roundsBeforeLong by rememberSaveable(profile, config) { mutableStateOf(config.roundsBeforeLongBreak.toString()) }
    var flowRatio by rememberSaveable(profile, config) { mutableStateOf(config.flowBreakRatio.toString()) }
    var goal by rememberSaveable(profile, config) { mutableStateOf(config.goal.toString()) }
    var focusGoal by rememberSaveable(profile, config) { mutableStateOf(config.focusGoal.toString()) }
    var apps by rememberSaveable(profile, config) { mutableStateOf(config.distractions.sorted().joinToString(", ")) }
    var dnd by rememberSaveable(profile, config) { mutableStateOf(config.dnd) }
    var haptics by rememberSaveable(profile, config) { mutableStateOf(config.hapticsEnabled) }

    var newLabelName by rememberSaveable { mutableStateOf("") }
    var newLabelColor by rememberSaveable { mutableLongStateOf(defaultFocusLabelColors.first()) }
    var newPresetName by rememberSaveable { mutableStateOf("") }

    val context = LocalContext.current
    val saved = listOf(duration, work, rest, longBreak, roundsBeforeLong, flowRatio, goal, focusGoal)
        .map { it.toIntOrNull() ?: -1 }
    val valid = saved[0] in 1..720 &&
        saved[1] in 1..120 &&
        saved[2] in 0..120 &&
        saved[3] in 0..120 &&
        saved[4] in 1..12 &&
        saved[5] in 0..20 &&
        saved[6] in 1..1440 &&
        saved[7] in 1..1440

    Body {
        LabCard {
            Menu(stringResource(profile.label), Profile.entries, { stringResource(it.label) }) { profile = it }
            LabSegmentedSelector(
                selected = mode,
                options = FocusMode.entries,
                label = { item ->
                    stringResource(
                        when (item) {
                            FocusMode.Pomodoro -> R.string.fo_mode_pomodoro
                            FocusMode.DeepFocus -> R.string.fo_mode_deep
                            FocusMode.Flow -> R.string.fo_mode_flow
                        },
                    )
                },
                onSelect = { mode = it },
            )
            FieldText(duration, { duration = it.filter(Char::isDigit).take(3) }, R.string.fo_duration)
            FieldText(work, { work = it.filter(Char::isDigit).take(3) }, R.string.fo_work)
            FieldText(rest, { rest = it.filter(Char::isDigit).take(3) }, R.string.fo_rest)
            FieldText(longBreak, { longBreak = it.filter(Char::isDigit).take(3) }, R.string.fo_long_break)
            FieldText(roundsBeforeLong, { roundsBeforeLong = it.filter(Char::isDigit).take(2) }, R.string.fo_rounds_long_break)
            FieldText(flowRatio, { flowRatio = it.filter(Char::isDigit).take(2) }, R.string.fo_flow_ratio)
            FieldText(focusGoal, { focusGoal = it.filter(Char::isDigit).take(4) }, R.string.fo_focus_goal)
            FieldText(goal, { goal = it.filter(Char::isDigit).take(4) }, R.string.fo_goal)
            FieldText(apps, { apps = it.take(2000) }, R.string.fo_distractions)
            Toggle(R.string.fo_haptics, haptics) { haptics = it }
            Toggle(R.string.fo_dnd, dnd) { dnd = it }
            Text(stringResource(R.string.fo_dnd_explain), style = MaterialTheme.typography.bodySmall)
            OutlinedButton(onClick = { context.startActivity(Intent(Settings.ACTION_NOTIFICATION_POLICY_ACCESS_SETTINGS)) }) {
                Text(stringResource(R.string.fo_dnd_access))
            }
            LabPrimaryButton(
                text = stringResource(R.string.fo_save),
                enabled = valid,
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val packages = apps.split(',').map(String::trim).filter(String::isNotBlank).toSet()
                    run {
                        store.configure(
                            profile,
                            FocusConfig(
                                duration = saved[0],
                                work = saved[1],
                                rest = saved[2],
                                dnd = dnd,
                                goal = saved[6],
                                distractions = packages,
                                focusGoal = saved[7],
                                mode = mode,
                                longBreak = saved[3],
                                roundsBeforeLongBreak = saved[4],
                                flowBreakRatio = saved[5],
                                hapticsEnabled = haptics,
                            ),
                        )
                    }
                },
            )
            Text(stringResource(R.string.fo_rule_scope), style = MaterialTheme.typography.bodySmall)
        }

        LabCard {
            Text(stringResource(R.string.fo_custom_presets), style = MaterialTheme.typography.titleMedium)
            FieldText(newPresetName, { newPresetName = it.take(40) }, R.string.fo_preset_name)
            LabSecondaryButton(
                text = stringResource(R.string.fo_save_preset),
                enabled = valid && newPresetName.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val preset = FocusPreset(
                        id = UUID.randomUUID().toString(),
                        name = newPresetName.trim(),
                        mode = mode,
                        profile = profile,
                        durationMinutes = saved[0],
                        workMinutes = saved[1],
                        shortBreakMinutes = saved[2],
                        longBreakMinutes = saved[3],
                        roundsBeforeLongBreak = saved[4],
                        flowBreakRatio = saved[5],
                    )
                    newPresetName = ""
                    run { store.savePreset(preset) }
                },
            )
            presets.forEach { preset ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(preset.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { run { store.deletePreset(preset.id) } }) {
                        Text(stringResource(R.string.fo_delete))
                    }
                }
            }
        }

        LabCard {
            Text(stringResource(R.string.fo_labels), style = MaterialTheme.typography.titleMedium)
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                defaultFocusLabelColors.forEach { colorHex ->
                    val selected = newLabelColor == colorHex
                    Surface(
                        onClick = { newLabelColor = colorHex },
                        modifier = Modifier.size(48.dp),
                        shape = CircleShape,
                        color = Color(colorHex),
                        border = if (selected) BorderStroke(3.dp, MaterialTheme.colorScheme.onSurface) else null,
                    ) {}
                }
            }
            FieldText(newLabelName, { newLabelName = it.take(40) }, R.string.fo_label_name)
            LabSecondaryButton(
                text = stringResource(R.string.fo_add_label),
                enabled = newLabelName.isNotBlank(),
                modifier = Modifier.fillMaxWidth(),
                onClick = {
                    val label = FocusLabel(UUID.randomUUID().toString(), newLabelName.trim(), newLabelColor)
                    newLabelName = ""
                    run { store.saveLabel(label) }
                },
            )
            labels.forEach { item ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.size(12.dp).clip(CircleShape).background(Color(item.colorHex)))
                    Text(item.name, modifier = Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                    TextButton(onClick = { run { store.deleteLabel(item.id) } }) {
                        Text(stringResource(R.string.fo_delete))
                    }
                }
            }
        }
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
private fun PresetPill(
    text: String,
    dotColor: Color? = null,
    selected: Boolean = false,
    onClick: () -> Unit,
) {
    val tokens = LabThemeTokens.current
    val scheme = MaterialTheme.colorScheme
    Surface(
        onClick = onClick,
        modifier = Modifier.heightIn(min = 48.dp),
        shape = RoundedCornerShape(tokens.badgeCorner),
        color = if (selected) scheme.primaryContainer else tokens.surfaceSubtle,
        contentColor = if (selected) scheme.onPrimaryContainer else scheme.onSurface,
        border = BorderStroke(
            width = if (selected) maxOf(tokens.borderWidth, 1.5.dp) else tokens.borderWidth,
            color = if (selected) scheme.primary else tokens.cardBorder,
        ),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (dotColor != null) {
                Box(Modifier.size(10.dp).clip(CircleShape).background(dotColor))
            }
            Text(text, style = MaterialTheme.typography.labelLarge, maxLines = 1)
        }
    }
}
