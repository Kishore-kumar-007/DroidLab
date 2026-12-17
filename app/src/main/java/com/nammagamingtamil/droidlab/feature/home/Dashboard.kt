package com.nammagamingtamil.droidlab.feature.home

import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import android.provider.DocumentsContract
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.app.LabApplication
import com.nammagamingtamil.droidlab.core.designsystem.ComponentPolicy
import com.nammagamingtamil.droidlab.core.designsystem.LabBadgeTone
import com.nammagamingtamil.droidlab.core.designsystem.LabCard
import com.nammagamingtamil.droidlab.core.designsystem.LabCompactAction
import com.nammagamingtamil.droidlab.core.designsystem.LabIconBox
import com.nammagamingtamil.droidlab.core.designsystem.LabIcons
import com.nammagamingtamil.droidlab.core.designsystem.LabInfoBanner
import com.nammagamingtamil.droidlab.core.designsystem.LabSectionHeader
import com.nammagamingtamil.droidlab.core.designsystem.LabSegmentedSelector
import com.nammagamingtamil.droidlab.core.designsystem.LabStatusBadge
import com.nammagamingtamil.droidlab.core.designsystem.LabThemeTokens
import com.nammagamingtamil.droidlab.core.designsystem.Page
import com.nammagamingtamil.droidlab.core.designsystem.moduleAccent
import com.nammagamingtamil.droidlab.core.designsystem.moduleBadgeContainer
import com.nammagamingtamil.droidlab.core.model.Choices
import com.nammagamingtamil.droidlab.core.model.LabModule
import com.nammagamingtamil.droidlab.core.model.Profile
import com.nammagamingtamil.droidlab.feature.archlink.ArchLinkService
import com.nammagamingtamil.droidlab.feature.archlink.ArchStatus
import com.nammagamingtamil.droidlab.feature.archlink.ArchViewState
import com.nammagamingtamil.droidlab.feature.archlink.archlink
import com.nammagamingtamil.droidlab.feature.audioscope.AudioLink
import com.nammagamingtamil.droidlab.feature.audioscope.AudioScopeState
import com.nammagamingtamil.droidlab.feature.audioscope.audioscope
import com.nammagamingtamil.droidlab.feature.filelab.filelab
import com.nammagamingtamil.droidlab.feature.focusos.FocusSession
import com.nammagamingtamil.droidlab.feature.focusos.FocusStore
import com.nammagamingtamil.droidlab.feature.focusos.FocusSummary
import com.nammagamingtamil.droidlab.feature.focusos.focusos
import com.nammagamingtamil.droidlab.feature.notiflow.capture.NotiAccess
import com.nammagamingtamil.droidlab.feature.notiflow.data.NotiSettings
import com.nammagamingtamil.droidlab.feature.notiflow.notiflow
import com.nammagamingtamil.droidlab.feature.notiflow.ui.DashboardNotiSummary
import com.nammagamingtamil.droidlab.feature.systemlab.systemlab
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/** Explicit user-initiated quick actions available from passive Dashboard module cards. */
internal enum class QuickActionKind {
    None,
    GrantNotiAccess,
    ToggleNotiCapture,
    ToggleFocusPause,
    OpenRoute,
    StartArchLink,
    StopArchLink,
}

/** Passive status badge and quick-action descriptor for a Dashboard module card. */
internal data class PassiveModuleUi(
    @StringRes val badgeTextRes: Int,
    val badgeArg1: Int? = null,
    val badgeArg2: Int? = null,
    val badgeArgStr: String? = null,
    val tone: LabBadgeTone,
    val quickAction: QuickActionKind,
    @StringRes val quickActionLabelRes: Int? = null,
)

private data class PassiveBatterySnapshot(
    val percent: Int?,
    val isCharging: Boolean,
)

/** Returns the responsive Dashboard module grid column count for [maxWidthDp]. */
internal fun dashboardGridColumns(maxWidthDp: Float): Int =
    ComponentPolicy.columnsForWidth(maxWidthDp)

/** Maps passive [ArchViewState] and service active state to a Dashboard status badge and Start/Stop action. */
internal fun mapArchLinkPassiveUi(state: ArchViewState, serviceActive: Boolean): PassiveModuleUi {
    val pairedCount = state.devices.count { it.paired }
    val reachableCount = state.devices.count { it.reachable }
    val quickAction = if (serviceActive) QuickActionKind.StopArchLink else QuickActionKind.StartArchLink
    val actionLabel = if (serviceActive) R.string.ds_al_stop else R.string.ds_al_start

    return when (state.status) {
        ArchStatus.Off -> PassiveModuleUi(
            badgeTextRes = R.string.ds_al_off,
            tone = LabBadgeTone.Neutral,
            quickAction = quickAction,
            quickActionLabelRes = actionLabel,
        )
        ArchStatus.Starting -> PassiveModuleUi(
            badgeTextRes = R.string.ds_al_starting,
            tone = LabBadgeTone.Accent,
            quickAction = quickAction,
            quickActionLabelRes = actionLabel,
        )
        ArchStatus.Running -> if (pairedCount > 0 || reachableCount > 0) {
            PassiveModuleUi(
                badgeTextRes = R.string.ds_al_running_peers,
                badgeArg1 = pairedCount,
                badgeArg2 = reachableCount,
                tone = if (reachableCount > 0) LabBadgeTone.Active else LabBadgeTone.Accent,
                quickAction = quickAction,
                quickActionLabelRes = actionLabel,
            )
        } else {
            PassiveModuleUi(
                badgeTextRes = R.string.ds_al_running_idle,
                tone = LabBadgeTone.Accent,
                quickAction = quickAction,
                quickActionLabelRes = actionLabel,
            )
        }
        ArchStatus.NoNetwork -> PassiveModuleUi(
            badgeTextRes = R.string.ds_al_no_network,
            tone = LabBadgeTone.Warning,
            quickAction = quickAction,
            quickActionLabelRes = actionLabel,
        )
        ArchStatus.Failed -> PassiveModuleUi(
            badgeTextRes = R.string.ds_al_failed,
            tone = LabBadgeTone.Error,
            quickAction = quickAction,
            quickActionLabelRes = actionLabel,
        )
    }
}

/** Maps passive [AudioScopeState] to a Dashboard status badge and safe route-open action. */
internal fun mapAudioScopePassiveUi(state: AudioScopeState): PassiveModuleUi {
    if (state.permissionNeeded) {
        return PassiveModuleUi(
            badgeTextRes = R.string.ds_as_permission,
            tone = LabBadgeTone.Warning,
            quickAction = QuickActionKind.OpenRoute,
            quickActionLabelRes = R.string.ds_as_open,
        )
    }
    return when (state.status) {
        AudioLink.Ready -> {
            val deviceLabel = state.selected?.name?.takeIf { it.isNotBlank() }
                ?: state.selected?.id?.takeIf { it.isNotBlank() }
            if (deviceLabel != null) {
                PassiveModuleUi(
                    badgeTextRes = R.string.ds_as_connected,
                    badgeArgStr = deviceLabel,
                    tone = LabBadgeTone.Active,
                    quickAction = QuickActionKind.OpenRoute,
                    quickActionLabelRes = R.string.ds_as_open,
                )
            } else {
                PassiveModuleUi(
                    badgeTextRes = R.string.ds_as_idle,
                    tone = LabBadgeTone.Active,
                    quickAction = QuickActionKind.OpenRoute,
                    quickActionLabelRes = R.string.ds_as_open,
                )
            }
        }
        AudioLink.Connecting, AudioLink.Syncing, AudioLink.Reconnecting -> PassiveModuleUi(
            badgeTextRes = R.string.ds_as_connecting,
            tone = LabBadgeTone.Accent,
            quickAction = QuickActionKind.OpenRoute,
            quickActionLabelRes = R.string.ds_as_open,
        )
        AudioLink.Disconnected, AudioLink.Unsupported -> PassiveModuleUi(
            badgeTextRes = R.string.ds_as_disconnected,
            tone = LabBadgeTone.Neutral,
            quickAction = QuickActionKind.OpenRoute,
            quickActionLabelRes = R.string.ds_as_open,
        )
        AudioLink.Error -> PassiveModuleUi(
            badgeTextRes = R.string.ds_as_disconnected,
            tone = LabBadgeTone.Error,
            quickAction = QuickActionKind.OpenRoute,
            quickActionLabelRes = R.string.ds_as_open,
        )
        AudioLink.Idle -> PassiveModuleUi(
            badgeTextRes = R.string.ds_as_idle,
            tone = LabBadgeTone.Neutral,
            quickAction = QuickActionKind.OpenRoute,
            quickActionLabelRes = R.string.ds_as_open,
        )
    }
}

/** Maps persisted SAF tree URI count to a passive FileLab Dashboard status badge. */
internal fun mapFileLabPassiveUi(authorizedTreeCount: Int): PassiveModuleUi =
    if (authorizedTreeCount > 0) {
        PassiveModuleUi(
            badgeTextRes = R.string.ds_fl_folders_count,
            badgeArg1 = authorizedTreeCount,
            tone = LabBadgeTone.Active,
            quickAction = QuickActionKind.OpenRoute,
            quickActionLabelRes = R.string.ds_fl_open,
        )
    } else {
        PassiveModuleUi(
            badgeTextRes = R.string.ds_fl_no_folders,
            tone = LabBadgeTone.Neutral,
            quickAction = QuickActionKind.OpenRoute,
            quickActionLabelRes = R.string.ds_fl_open,
        )
    }

/** Maps one-shot sticky battery telemetry to a passive SystemLab Dashboard status badge. */
internal fun mapSystemLabPassiveUi(batteryPercent: Int?, isCharging: Boolean): PassiveModuleUi {
    val validPercent = batteryPercent?.takeIf { it in 0..100 }
    return when {
        validPercent == null -> PassiveModuleUi(
            badgeTextRes = R.string.ds_battery_unavailable,
            tone = LabBadgeTone.Neutral,
            quickAction = QuickActionKind.OpenRoute,
            quickActionLabelRes = R.string.ds_sl_inspect,
        )
        isCharging -> PassiveModuleUi(
            badgeTextRes = R.string.ds_battery_charging,
            badgeArg1 = validPercent,
            tone = LabBadgeTone.Active,
            quickAction = QuickActionKind.OpenRoute,
            quickActionLabelRes = R.string.ds_sl_inspect,
        )
        else -> PassiveModuleUi(
            badgeTextRes = R.string.ds_battery_level,
            badgeArg1 = validPercent,
            tone = if (validPercent <= 15) LabBadgeTone.Warning else LabBadgeTone.Neutral,
            quickAction = QuickActionKind.OpenRoute,
            quickActionLabelRes = R.string.ds_sl_inspect,
        )
    }
}

/** Maps passive NotiFlow permission and capture preference to a safe Dashboard quick action. */
internal fun mapNotiFlowQuickAction(
    permissionGranted: Boolean,
    captureEnabled: Boolean?,
): QuickActionKind = when {
    !permissionGranted -> QuickActionKind.GrantNotiAccess
    captureEnabled == null -> QuickActionKind.None
    else -> QuickActionKind.ToggleNotiCapture
}

/** Maps passive FocusOS session state to a safe Dashboard quick action. */
internal fun mapFocusOsQuickAction(
    hasActiveSession: Boolean,
): QuickActionKind =
    if (hasActiveSession) QuickActionKind.ToggleFocusPause else QuickActionKind.OpenRoute

private fun readStickyBatterySnapshot(context: Context): PassiveBatterySnapshot {
    val intent = runCatching {
        context.registerReceiver(null, IntentFilter(Intent.ACTION_BATTERY_CHANGED))
    }.getOrNull() ?: return PassiveBatterySnapshot(percent = null, isCharging = false)
    val level = intent.getIntExtra(BatteryManager.EXTRA_LEVEL, -1)
    val scale = intent.getIntExtra(BatteryManager.EXTRA_SCALE, -1)
    val percent = if (scale > 0 && level in 0..scale) (100L * level / scale).toInt() else null
    val status = intent.getIntExtra(BatteryManager.EXTRA_STATUS, BatteryManager.BATTERY_STATUS_UNKNOWN)
    val isCharging = status == BatteryManager.BATTERY_STATUS_CHARGING
    return PassiveBatterySnapshot(percent = percent, isCharging = isCharging)
}

private fun readAuthorizedTreeCount(context: Context): Int = runCatching {
    context.contentResolver.persistedUriPermissions.count {
        it.isReadPermission && DocumentsContract.isTreeUri(it.uri)
    }
}.getOrDefault(0)

/**
 * Passive-first Dashboard displaying local Profile selection, device summary strip, and visible module cards.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Dashboard(
    choices: Choices,
    select: (Profile) -> Unit,
    noti: NotiAccess,
    focus: FocusStore,
    open: (String) -> Unit,
) {
    val context = LocalContext.current
    val tokens = LabThemeTokens.current
    val scheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val lifecycleOwner = LocalLifecycleOwner.current
    var resumeTick by remember { mutableIntStateOf(0) }

    DisposableEffect(lifecycleOwner) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) resumeTick++
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    val batterySnapshot = remember(context, resumeTick) { readStickyBatterySnapshot(context) }
    val authorizedTreeCount = remember(context, resumeTick) { readAuthorizedTreeCount(context) }
    val archState by ArchLinkService.state.collectAsStateWithLifecycle()
    val archServiceActive = remember(archState, resumeTick) { ArchLinkService.active != null }
    val audioStateFlow = remember(context) {
        (context.applicationContext as? LabApplication)?.audioScope?.state
            ?: MutableStateFlow(AudioScopeState())
    }
    val audioState by audioStateFlow.collectAsStateWithLifecycle()

    val notiPermission by noti.permission.collectAsStateWithLifecycle()
    val notiSettings by remember(noti) {
        noti.preferences.settings
            .map<NotiSettings, NotiSettings?> { it }
            .catch { emit(null) }
    }.collectAsStateWithLifecycle(initialValue = null)
    val focusSession by remember(focus) {
        focus.session
            .map<FocusSession?, FocusSession?> { it }
            .catch { emit(null) }
    }.collectAsStateWithLifecycle(initialValue = null)

    val batteryUi = remember(batterySnapshot) {
        mapSystemLabPassiveUi(batterySnapshot.percent, batterySnapshot.isCharging)
    }
    val archUi = remember(archState, archServiceActive) {
        mapArchLinkPassiveUi(archState, archServiceActive)
    }
    val audioUi = remember(audioState) {
        mapAudioScopePassiveUi(audioState)
    }
    val fileLabUi = remember(authorizedTreeCount) {
        mapFileLabPassiveUi(authorizedTreeCount)
    }

    Page(R.string.home, showHeader = false) {
        LabCard(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(tokens.spacingMd),
            ) {
                LabIconBox(
                    icon = LabIcons.QuickAction,
                    tint = scheme.onPrimaryContainer,
                    containerColor = scheme.primaryContainer,
                )
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    Text(
                        text = stringResource(R.string.profile),
                        modifier = Modifier.semantics { heading() },
                        style = MaterialTheme.typography.titleMedium,
                        color = scheme.onSurface,
                    )
                    Text(
                        text = stringResource(R.string.ds_profile_local_only),
                        style = MaterialTheme.typography.bodySmall,
                        color = scheme.onSurfaceVariant,
                    )
                }
                LabStatusBadge(
                    text = stringResource(choices.profile.label),
                    tone = LabBadgeTone.Accent,
                )
            }
            LabSegmentedSelector(
                selected = choices.profile,
                options = Profile.entries,
                label = { stringResource(it.label) },
                onSelect = select,
            )
        }

        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(tokens.spacingSm),
            verticalArrangement = Arrangement.spacedBy(tokens.spacingSm),
        ) {
            LabStatusBadge(
                text = formatPassiveBadge(batteryUi),
                tone = batteryUi.tone,
                icon = LabIcons.SystemLab,
            )
            if (choices.hidden.isNotEmpty()) {
                LabStatusBadge(
                    text = stringResource(R.string.ds_hidden_count, choices.hidden.size),
                    tone = LabBadgeTone.Neutral,
                )
            }
        }

        LabSectionHeader(R.string.shortcuts)

        if (choices.visibleModules.isEmpty()) {
            LabInfoBanner(
                text = stringResource(R.string.empty),
                icon = LabIcons.Palette,
                tone = LabBadgeTone.Neutral,
                actionLabel = stringResource(R.string.ds_open_settings),
                onAction = { open("Settings") },
            )
        } else {
            BoxWithConstraints(modifier = Modifier.fillMaxWidth()) {
                val columns = dashboardGridColumns(maxWidth.value)
                Column(verticalArrangement = Arrangement.spacedBy(tokens.spacingMd)) {
                    choices.visibleModules.chunked(columns).forEach { group ->
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(tokens.spacingMd),
                        ) {
                            group.forEach { module ->
                                ModuleShortcutCard(
                                    module = module,
                                    noti = noti,
                                    notiPermission = notiPermission,
                                    notiCaptureEnabled = notiSettings?.capture,
                                    onToggleNotiCapture = { enabled ->
                                        scope.launch {
                                            try {
                                                noti.preferences.capture(enabled)
                                            } catch (e: CancellationException) {
                                                throw e
                                            } catch (_: Exception) {
                                                // Preferences flow preserves prior value on write error.
                                            }
                                        }
                                    },
                                    onOpenNotiAccess = {
                                        runCatching { context.startActivity(noti.settingsIntent()) }
                                    },
                                    focus = focus,
                                    focusHasSession = focusSession != null,
                                    focusPaused = focusSession?.paused == true,
                                    onToggleFocusPause = {
                                        scope.launch {
                                            try {
                                                focus.pauseResume()
                                            } catch (e: CancellationException) {
                                                throw e
                                            } catch (_: Exception) {
                                                // Ignore transient DataStore write failure in passive card trigger.
                                            }
                                        }
                                    },
                                    archUi = archUi,
                                    onStartArchLink = { ArchLinkService.start(context) },
                                    onStopArchLink = { ArchLinkService.stop(context) },
                                    audioUi = audioUi,
                                    fileLabUi = fileLabUi,
                                    systemLabUi = batteryUi,
                                    onOpenRoute = { open(module.route) },
                                    modifier = Modifier.weight(1f),
                                )
                            }
                            if (group.size < columns) {
                                Spacer(Modifier.weight(1f))
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ModuleShortcutCard(
    module: LabModule,
    noti: NotiAccess,
    notiPermission: Boolean,
    notiCaptureEnabled: Boolean?,
    onToggleNotiCapture: (Boolean) -> Unit,
    onOpenNotiAccess: () -> Unit,
    focus: FocusStore,
    focusHasSession: Boolean,
    focusPaused: Boolean,
    onToggleFocusPause: () -> Unit,
    archUi: PassiveModuleUi,
    onStartArchLink: () -> Unit,
    onStopArchLink: () -> Unit,
    audioUi: PassiveModuleUi,
    fileLabUi: PassiveModuleUi,
    systemLabUi: PassiveModuleUi,
    onOpenRoute: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tokens = LabThemeTokens.current
    val scheme = MaterialTheme.colorScheme
    val accent = moduleAccent(module, tokens.isDark)
    val container = moduleBadgeContainer(module, tokens.isDark)

    val passiveUi = when (module) {
        archlink -> archUi
        audioscope -> audioUi
        filelab -> fileLabUi
        systemlab -> systemLabUi
        else -> null
    }

    LabCard(
        modifier = modifier,
        onClick = onOpenRoute,
        accentColor = accent,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(tokens.spacingMd),
        ) {
            LabIconBox(
                icon = LabIcons.moduleIcon(module.id),
                tint = accent,
                containerColor = container,
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(
                    text = stringResource(module.name),
                    style = MaterialTheme.typography.titleMedium,
                    color = scheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(module.category),
                    style = MaterialTheme.typography.bodySmall,
                    color = scheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Icon(
                imageVector = LabIcons.ChevronRight,
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = scheme.onSurfaceVariant,
            )
        }

        when {
            module == notiflow -> {
                DashboardNotiSummary(noti)
                val notiAction = mapNotiFlowQuickAction(notiPermission, notiCaptureEnabled)
                when (notiAction) {
                    QuickActionKind.GrantNotiAccess -> QuickActionFooter(
                        label = stringResource(R.string.ds_nf_grant),
                        icon = LabIcons.Shield,
                        tone = LabBadgeTone.Warning,
                        accentColor = null,
                        onClick = onOpenNotiAccess,
                    )
                    QuickActionKind.ToggleNotiCapture -> {
                        val capturing = notiCaptureEnabled == true
                        QuickActionFooter(
                            label = stringResource(
                                if (capturing) R.string.ds_nf_pause_capture else R.string.ds_nf_resume_capture,
                            ),
                            icon = if (capturing) LabIcons.Pause else LabIcons.Play,
                            tone = LabBadgeTone.Accent,
                            accentColor = accent,
                            onClick = { onToggleNotiCapture(!capturing) },
                        )
                    }
                    else -> Unit
                }
            }
            module == focusos -> {
                CompositionLocalProvider(LocalContentColor provides scheme.onSurfaceVariant) {
                    FocusSummary(focus)
                }
                when (mapFocusOsQuickAction(focusHasSession)) {
                    QuickActionKind.ToggleFocusPause -> QuickActionFooter(
                        label = stringResource(if (focusPaused) R.string.ds_fo_resume else R.string.ds_fo_pause),
                        icon = if (focusPaused) LabIcons.Play else LabIcons.Pause,
                        tone = LabBadgeTone.Accent,
                        accentColor = accent,
                        onClick = onToggleFocusPause,
                    )
                    QuickActionKind.OpenRoute -> QuickActionFooter(
                        label = stringResource(R.string.ds_fo_open_timer),
                        icon = LabIcons.Play,
                        tone = LabBadgeTone.Accent,
                        accentColor = accent,
                        onClick = onOpenRoute,
                    )
                    else -> Unit
                }
            }
            passiveUi != null -> {
                LabStatusBadge(
                    text = formatPassiveBadge(passiveUi),
                    tone = passiveUi.tone,
                    icon = if (module == archlink) LabIcons.Link else null,
                )
                when (passiveUi.quickAction) {
                    QuickActionKind.StartArchLink -> QuickActionFooter(
                        label = stringResource(passiveUi.quickActionLabelRes ?: R.string.ds_al_start),
                        icon = LabIcons.Play,
                        tone = LabBadgeTone.Accent,
                        accentColor = accent,
                        onClick = onStartArchLink,
                    )
                    QuickActionKind.StopArchLink -> QuickActionFooter(
                        label = stringResource(passiveUi.quickActionLabelRes ?: R.string.ds_al_stop),
                        icon = LabIcons.Pause,
                        tone = LabBadgeTone.Neutral,
                        accentColor = null,
                        onClick = onStopArchLink,
                    )
                    QuickActionKind.OpenRoute -> QuickActionFooter(
                        label = stringResource(passiveUi.quickActionLabelRes ?: R.string.ds_as_open),
                        icon = null,
                        tone = LabBadgeTone.Accent,
                        accentColor = accent,
                        onClick = onOpenRoute,
                    )
                    else -> Unit
                }
            }
        }
    }
}

@Composable
private fun QuickActionFooter(
    label: String,
    icon: ImageVector?,
    tone: LabBadgeTone,
    accentColor: Color?,
    onClick: () -> Unit,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End,
    ) {
        LabCompactAction(
            text = label,
            onClick = onClick,
            icon = icon,
            tone = tone,
            accentColor = accentColor,
        )
    }
}

@Composable
private fun formatPassiveBadge(ui: PassiveModuleUi): String = when {
    ui.badgeArg1 != null && ui.badgeArg2 != null ->
        stringResource(ui.badgeTextRes, ui.badgeArg1, ui.badgeArg2)
    ui.badgeArg1 != null ->
        stringResource(ui.badgeTextRes, ui.badgeArg1)
    ui.badgeArgStr != null ->
        stringResource(ui.badgeTextRes, ui.badgeArgStr)
    else ->
        stringResource(ui.badgeTextRes)
}
