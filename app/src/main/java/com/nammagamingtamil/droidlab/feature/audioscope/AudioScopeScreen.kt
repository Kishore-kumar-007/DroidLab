package com.nammagamingtamil.droidlab.feature.audioscope

import android.Manifest
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.os.SystemClock
import android.provider.Settings
import android.text.format.DateFormat
import androidx.core.content.ContextCompat
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.repeatOnLifecycle
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.designsystem.LabIcons
import com.nammagamingtamil.droidlab.core.designsystem.LabInfoBanner
import com.nammagamingtamil.droidlab.core.designsystem.LabModuleTab
import com.nammagamingtamil.droidlab.core.designsystem.LabModuleTabBar
import com.nammagamingtamil.droidlab.core.designsystem.LabThemeTokens
import com.nammagamingtamil.droidlab.core.designsystem.moduleAccent
import com.nammagamingtamil.droidlab.core.designsystem.onModuleAccent
import java.util.Date
import kotlinx.coroutines.delay

private enum class AudioTab { Devices, Controls }

private val audioTabs = listOf(
    LabModuleTab(AudioTab.Devices, LabIcons.Devices, R.string.as_tab_devices),
    LabModuleTab(AudioTab.Controls, LabIcons.Tune, R.string.as_tab_controls),
)

internal fun hasAudioNotificationPermission(context: Context): Boolean =
    Build.VERSION.SDK_INT < 33 || ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED

internal fun needsAudioNotificationRationale(sdkInt: Int, granted: Boolean): Boolean = sdkInt >= 33 && !granted

@Composable
internal fun AudioScopeScreen(model: AudioScopeModel) {
    val state by model.state.collectAsStateWithLifecycle()
    val owner = LocalLifecycleOwner.current
    val context = LocalContext.current
    var denied by rememberSaveable { mutableStateOf(false) }
    var notificationsGranted by remember { mutableStateOf(hasAudioNotificationPermission(context)) }
    var notifyDenied by rememberSaveable { mutableStateOf(false) }
    val permission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        denied = !granted
        model.refreshDevices()
    }
    val notifyPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        notificationsGranted = granted
        notifyDenied = !granted
    }
    DisposableEffect(owner, model, context) {
        val observer = LifecycleEventObserver { _, event ->
            when (event) {
                Lifecycle.Event.ON_START -> model.start()
                Lifecycle.Event.ON_RESUME -> {
                    notificationsGranted = hasAudioNotificationPermission(context)
                    if (notificationsGranted) notifyDenied = false
                    if (!context.needsAudioBluetoothPermission()) denied = false
                    model.refreshDevices()
                }
                Lifecycle.Event.ON_STOP -> model.stop()
                else -> Unit
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose {
            owner.lifecycle.removeObserver(observer)
            model.stop()
        }
    }
    var tab by rememberSaveable { mutableStateOf(AudioTab.Devices) }
    val holder = rememberSaveableStateHolder()
    val tokens = LabThemeTokens.current
    val scheme = MaterialTheme.colorScheme
    BackHandler(tab != AudioTab.Devices) { tab = AudioTab.Devices }
    MaterialTheme(colorScheme = scheme.copy(
        primary = moduleAccent(audioscope, tokens.isDark),
        onPrimary = onModuleAccent(audioscope, tokens.isDark),
    )) {
        Column(Modifier.fillMaxSize()) {
            LabModuleTabBar(
                module = audioscope,
                tabs = audioTabs,
                selected = tab,
                onSelect = { tab = it },
            )
            Box(Modifier.weight(1f).fillMaxWidth()) {
                holder.SaveableStateProvider(tab.name) {
                    Column(
                        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp),
                    ) {
                    if (state.permissionNeeded && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        Text(stringResource(R.string.as_permission))
                        Button({ permission.launch(Manifest.permission.BLUETOOTH_CONNECT) }) {
                            Text(stringResource(R.string.as_allow))
                        }
                        if (denied) SettingsLink(R.string.as_app_settings, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.fromParts("package", context.packageName, null)))
                    } else {
                        if (needsAudioNotificationRationale(Build.VERSION.SDK_INT, notificationsGranted)) {
                            OutlinedCard(Modifier.fillMaxWidth()) {
                                Column(Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                    Text(stringResource(R.string.as_notify_rationale), style = MaterialTheme.typography.bodySmall)
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        TextButton({ notifyPermission.launch(Manifest.permission.POST_NOTIFICATIONS) }) {
                                            Text(stringResource(R.string.as_notify_allow))
                                        }
                                        if (notifyDenied) SettingsLink(R.string.as_app_settings, Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                                            Uri.fromParts("package", context.packageName, null)))
                                    }
                                }
                            }
                        }
                        if (!state.bluetoothEnabled) {
                            Text(stringResource(R.string.as_bluetooth_off))
                            SettingsLink(R.string.as_bluetooth_settings, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                        }
                        state.error?.takeUnless { it == AudioError.BluetoothOff }?.let {
                            Text(stringResource(errorText(it)), color = MaterialTheme.colorScheme.error)
                        }
                        when (tab) {
                            AudioTab.Devices -> {
                                Text(stringResource(R.string.as_devices), style = MaterialTheme.typography.titleLarge,
                                    modifier = Modifier.semantics { heading() })
                                if (state.devices.isEmpty() && state.bluetoothEnabled) {
                                    Text(stringResource(R.string.as_no_devices))
                                    SettingsLink(R.string.as_bluetooth_settings, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
                                }
                                for (device in state.devices) {
                                    OutlinedCard(Modifier.fillMaxWidth()) {
                                        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                            Text(device.name, style = MaterialTheme.typography.titleMedium)
                                            Text(stringResource(when (device.audioConnected) {
                                                true -> R.string.as_connected_audio
                                                false -> R.string.as_disconnected_audio
                                                null -> R.string.as_unknown_audio
                                            }))
                                            if (device.supportedCandidate) {
                                                if (state.status !in setOf(AudioLink.Ready, AudioLink.Connecting, AudioLink.Syncing, AudioLink.Reconnecting))
                                                    Button({ model.connect(device); tab = AudioTab.Controls }, enabled = state.bluetoothEnabled) {
                                                        Text(stringResource(R.string.as_connect))
                                                    }
                                            } else Text(stringResource(R.string.as_generic))
                                        }
                                    }
                                }
                                TextButton(model::refreshDevices) { Text(stringResource(R.string.as_refresh_devices)) }
                            }
                            AudioTab.Controls -> {
                                val selected = state.selected
                                if (selected == null) {
                                    LabInfoBanner(
                                        text = stringResource(R.string.as_no_device_selected),
                                        icon = LabIcons.AudioScope,
                                        actionLabel = stringResource(R.string.as_tab_devices),
                                        onAction = { tab = AudioTab.Devices },
                                    )
                                } else {
                                    Text(selected.name, style = MaterialTheme.typography.headlineSmall)
                                    Text(stringResource(statusText(state.status)))
                                    AudioBatteryCard(state.battery, state.status == AudioLink.Ready, model::refresh)
                                    if (state.status == AudioLink.Ready) {
                                        OutlinedButton(model::refresh, enabled = state.busy == null) { Text(stringResource(R.string.as_refresh)) }
                                        AudioSettings(state, model::set)
                                    }
                                    if (state.status in setOf(AudioLink.Connecting, AudioLink.Syncing, AudioLink.Ready, AudioLink.Reconnecting))
                                        TextButton(model::disconnect) { Text(stringResource(R.string.as_disconnect)) }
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
private fun SettingsLink(label: Int, intent: Intent) {
    val context = LocalContext.current
    var available by remember { mutableStateOf(true) }
    if (available) TextButton({
        try { context.startActivity(intent) } catch (_: ActivityNotFoundException) { available = false }
    }) { Text(stringResource(label)) }
}

private fun statusText(status: AudioLink): Int = when (status) {
    AudioLink.Idle -> R.string.as_idle
    AudioLink.Connecting -> R.string.as_connecting
    AudioLink.Syncing -> R.string.as_syncing
    AudioLink.Ready -> R.string.as_ready
    AudioLink.Reconnecting -> R.string.as_reconnecting
    AudioLink.Disconnected -> R.string.as_disconnected
    AudioLink.Unsupported -> R.string.as_unsupported
    AudioLink.Error -> R.string.as_error
}

private fun errorText(error: AudioError): Int = when (error) {
    AudioError.Connection -> R.string.as_err_connection
    AudioError.Timeout -> R.string.as_err_timeout
    AudioError.Rejected -> R.string.as_err_rejected
    AudioError.Unconfirmed -> R.string.as_err_unconfirmed
    AudioError.Permission -> R.string.as_err_permission
    AudioError.BluetoothOff -> R.string.as_bluetooth_off
}

@Composable
private fun AudioBatteryCard(battery: AudioBattery, connected: Boolean, refresh: () -> Unit) {
    val owner = LocalLifecycleOwner.current
    val now by produceState(SystemClock.elapsedRealtime(), battery, owner) {
        owner.lifecycle.repeatOnLifecycle(Lifecycle.State.STARTED) {
            val updates = listOfNotNull(battery.left, battery.right, battery.case)
                .filterNot { it.stale }
                .flatMap { listOf(it.observedAtMillis + 120_000L, it.observedAtMillis + AUDIO_BATTERY_STALE_MS) }
                .distinct()
                .sorted()
            value = SystemClock.elapsedRealtime()
            for (deadline in updates) {
                if (deadline <= value) continue
                delay(deadline - value)
                value = SystemClock.elapsedRealtime()
            }
        }
    }
    val context = LocalContext.current
    var scanGranted by remember { mutableStateOf(hasAudioCaseScanPermission(context)) }
    val scanPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        scanGranted = granted
        if (granted) refresh()
    }
    DisposableEffect(owner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                val nowGranted = hasAudioCaseScanPermission(context)
                if (nowGranted != scanGranted) {
                    scanGranted = nowGranted
                    if (nowGranted) refresh()
                }
            }
        }
        owner.lifecycle.addObserver(observer)
        onDispose { owner.lifecycle.removeObserver(observer) }
    }
    OutlinedCard(Modifier.fillMaxWidth()) {
        Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(stringResource(R.string.as_battery), style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() })
            BatteryRow(R.string.as_left, battery.left, now)
            BatteryRow(R.string.as_right, battery.right, now)
            BatteryRow(R.string.as_case, battery.case, now)
            if (connected && Build.VERSION.SDK_INT >= 31 && !scanGranted &&
                battery.case?.freshness(now) != AudioBatteryFreshness.Live) {
                Text(stringResource(R.string.as_case_scan_info), style = MaterialTheme.typography.bodySmall)
                TextButton({ scanPermission.launch(Manifest.permission.BLUETOOTH_SCAN) }) {
                    Text(stringResource(R.string.as_case_scan_permission))
                }
            }
        }
    }
}

@Composable
private fun BatteryRow(label: Int, level: AudioBatteryLevel?, now: Long) {
    val context = LocalContext.current
    val value = if (level == null) stringResource(R.string.as_unknown) else {
        val percent = stringResource(R.string.as_percentage, level.percent)
        val freshness = level.freshness(now)
        if (freshness == AudioBatteryFreshness.Live) {
            if (level.charging) stringResource(R.string.as_charging, percent) else percent
        } else {
            val elapsed = (now - level.observedAtMillis).coerceAtLeast(0L)
            val whenRead = DateFormat.getTimeFormat(context).format(Date(System.currentTimeMillis() - elapsed))
            stringResource(
                if (freshness == AudioBatteryFreshness.Stale) R.string.as_stale else R.string.as_last_reading,
                percent,
                whenRead,
            )
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(label), Modifier.weight(1f))
        Text(value)
    }
}

@Composable
private fun AudioSettings(state: AudioScopeState, change: (AudioControl, Int) -> Unit) {
    val settings = state.settings
    val enabled = state.busy == null
    var advanced by rememberSaveable(state.selected?.id) { mutableStateOf(false) }
    if (!enabled) Text(stringResource(R.string.as_updating))
    settings[AudioControl.Noise]?.let { current ->
        ModeSelector(R.string.as_noise, current, listOf(R.string.as_noise_normal,
            R.string.as_noise_transparency, R.string.as_noise_anc), enabled) { change(AudioControl.Noise, it) }
    }
    if (settings[AudioControl.Noise] == 2) settings[AudioControl.AncStrength]?.let { current ->
        ModeSelector(R.string.as_strength, current, listOf(R.string.as_light, R.string.as_medium,
            R.string.as_deep, R.string.as_adaptive), enabled) { change(AudioControl.AncStrength, it) }
    }
    settings[AudioControl.Equalizer]?.let { current ->
        ModeSelector(R.string.as_equalizer, current, listOf(R.string.as_natural, R.string.as_bass_boost,
            R.string.as_clear_vocals, R.string.as_clear_bass), enabled) { change(AudioControl.Equalizer, it) }
    }
    for ((control, label) in listOf(AudioControl.Gaming to R.string.as_gaming,
        AudioControl.Spatial to R.string.as_spatial, AudioControl.Dual to R.string.as_dual,
        AudioControl.Voice to R.string.as_voice)) {
        settings[control]?.let { ToggleSetting(label, it, enabled) { value -> change(control, value) } }
    }
    TextButton({ advanced = !advanced }) {
        Text(stringResource(if (advanced) R.string.as_hide_advanced else R.string.as_show_advanced))
    }
    if (advanced) {
        Text(stringResource(R.string.as_model_air7))
        state.firmware?.let { Text(stringResource(R.string.as_firmware, it)) }
        AdvancedAudio(state, change)
        settings[AudioControl.Wear]?.let { ToggleSetting(R.string.as_wear, it, enabled) { v -> change(AudioControl.Wear, v) } }
        settings[AudioControl.Wind]?.let { ToggleSetting(R.string.as_wind, it, enabled) { v -> change(AudioControl.Wind, v) } }
        for ((control, label) in listOf(AudioControl.LeftDouble to R.string.as_left_double,
            AudioControl.RightDouble to R.string.as_right_double, AudioControl.LeftTriple to R.string.as_left_triple,
            AudioControl.RightTriple to R.string.as_right_triple)) {
            val index = settings[control] ?: continue
            val choices = control.tapGesture?.choices ?: continue
            if (index in choices.indices) {
                GestureSelector(label, index, choices, enabled) { change(control, it) }
            }
        }
    }
}

@Composable
private fun AdvancedAudio(state: AudioScopeState, change: (AudioControl, Int) -> Unit) {
    var requestedQuality by remember(state.selected?.id) { mutableStateOf<Int?>(null) }
    Text(stringResource(R.string.as_advanced_audio), style = MaterialTheme.typography.titleMedium,
        modifier = Modifier.semantics { heading() })
    Text(stringResource(R.string.as_model_codecs))
    if (state.supportedCodecs.isNotEmpty()) {
        Text(stringResource(R.string.as_link_codecs, state.supportedCodecs.joinToString { it.displayName }))
    }
    val codec = state.negotiatedCodec?.takeIf { state.selected?.audioConnected == true }
    Text(stringResource(R.string.as_reported_codec, codec?.displayName ?: stringResource(R.string.as_unknown)))
    state.settings[AudioControl.HighQuality]?.let { quality ->
        ToggleSetting(R.string.as_high_quality, quality, state.busy == null) { requestedQuality = it }
        Text(stringResource(R.string.as_quality_explanation))
    }
    Text(stringResource(R.string.as_codec_explanation))
    SettingsLink(R.string.as_bluetooth_settings, Intent(Settings.ACTION_BLUETOOTH_SETTINGS))
    requestedQuality?.let { requested ->
        val incompatibleCodec = requested == 1 && codec?.allowsHighQuality == false
        val guidance = when {
            incompatibleCodec -> R.string.as_quality_incompatible
            requested == 1 && state.settings[AudioControl.Spatial] == 1 -> R.string.as_quality_spatial_warning
            else -> R.string.as_quality_renegotiation
        }
        AlertDialog(
            onDismissRequest = { requestedQuality = null },
            title = { Text(stringResource(R.string.as_high_quality)) },
            text = { Text(stringResource(guidance)) },
            confirmButton = {
                TextButton({
                    requestedQuality = null
                    if (!incompatibleCodec) change(AudioControl.HighQuality, requested)
                }) { Text(stringResource(if (incompatibleCodec) R.string.as_quality_close else R.string.as_quality_apply)) }
            },
            dismissButton = {
                if (!incompatibleCodec) TextButton({ requestedQuality = null }) {
                    Text(stringResource(R.string.as_quality_cancel))
                }
            }
        )
    }
}

private fun actionText(action: AudioGestureAction): Int = when (action) {
    AudioGestureAction.NONE -> R.string.as_tap_none
    AudioGestureAction.PLAY_PAUSE -> R.string.as_tap_play_pause
    AudioGestureAction.PREVIOUS_TRACK -> R.string.as_tap_previous
    AudioGestureAction.NEXT_TRACK -> R.string.as_tap_next
    AudioGestureAction.VOLUME_UP -> R.string.as_tap_up
    AudioGestureAction.VOLUME_DOWN -> R.string.as_tap_down
    AudioGestureAction.GAME_MODE -> R.string.as_gaming
}

@Composable
private fun GestureSelector(label: Int, index: Int, choices: List<AudioGestureAction>, enabled: Boolean,
    onChange: (Int) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton({ expanded = true }, enabled = enabled) {
            Text(stringResource(R.string.as_tap_action, stringResource(label), stringResource(actionText(choices[index]))))
        }
        DropdownMenu(expanded && enabled, onDismissRequest = { expanded = false }) {
            choices.forEachIndexed { i, action ->
                DropdownMenuItem(text = { Text(stringResource(actionText(action))) }, onClick = {
                    expanded = false
                    if (i != index) onChange(i)
                })
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ModeSelector(label: Int, current: Int, options: List<Int>, enabled: Boolean, change: (Int) -> Unit) {
    if (current !in options.indices) return
    Column {
        Text(stringResource(label), style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.semantics { heading() })
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            options.forEachIndexed { index, name ->
                FilterChip(selected = index == current, onClick = { if (index != current) change(index) },
                    label = { Text(stringResource(name)) }, enabled = enabled)
            }
        }
    }
}

@Composable
private fun ToggleSetting(label: Int, current: Int, enabled: Boolean, change: (Int) -> Unit) {
    if (current !in 0..1) return
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).toggleable(current == 1, enabled = enabled,
        role = Role.Switch, onValueChange = { change(if (it) 1 else 0) }),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(stringResource(label), Modifier.weight(1f))
        Switch(checked = current == 1, onCheckedChange = null, enabled = enabled)
    }
}
