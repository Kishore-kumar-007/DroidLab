package com.nammagamingtamil.droidlab.feature.notiflow.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.designsystem.LabBadgeTone
import com.nammagamingtamil.droidlab.core.designsystem.LabCompactAction
import com.nammagamingtamil.droidlab.core.designsystem.LabIcons
import com.nammagamingtamil.droidlab.core.designsystem.LabModuleTab
import com.nammagamingtamil.droidlab.core.designsystem.LabModuleTabBar
import com.nammagamingtamil.droidlab.core.designsystem.LabStatusBadge
import com.nammagamingtamil.droidlab.core.designsystem.LabThemeTokens
import com.nammagamingtamil.droidlab.core.designsystem.moduleAccent
import com.nammagamingtamil.droidlab.core.designsystem.onModuleAccent
import com.nammagamingtamil.droidlab.feature.notiflow.capture.NotiAccess
import com.nammagamingtamil.droidlab.feature.notiflow.data.NotiSettings
import com.nammagamingtamil.droidlab.feature.notiflow.domain.*
import com.nammagamingtamil.droidlab.feature.notiflow.notiflow
import java.time.LocalDate
import java.time.ZoneId
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

private enum class Screen(@StringRes val title: Int) {
    Inbox(R.string.nf_inbox), Rules(R.string.nf_rules), Insights(R.string.nf_insights),
    Suggestions(R.string.nf_suggestions), Settings(R.string.nf_settings)
}

private val notiTabs = listOf(
    LabModuleTab(Screen.Inbox, LabIcons.Inbox, R.string.nf_inbox),
    LabModuleTab(Screen.Rules, LabIcons.Rules, R.string.nf_rules),
    LabModuleTab(Screen.Insights, LabIcons.Insights, R.string.nf_insights),
    LabModuleTab(Screen.Suggestions, LabIcons.Suggestions, R.string.nf_suggestions),
)

@Composable
fun NotiScreen(access: NotiAccess, onBack: () -> Unit) {
    val context = LocalContext.current
    var selected by rememberSaveable { mutableStateOf(Screen.Inbox) }
    val permission by access.permission.collectAsStateWithLifecycle()
    val connected by access.connected.collectAsStateWithLifecycle()
    val captureError by access.captureError.collectAsStateWithLifecycle()
    val settingsFlow = remember(access) { access.preferences.settings }
    val settings = observe(settingsFlow)
    val messages = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val failure = stringResource(R.string.nf_error)
    val run: Run = { operation ->
        scope.launch {
            try { operation() }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { messages.showSnackbar(failure) }
        }
    }
    val back = {
        if (selected == Screen.Inbox) onBack() else selected = Screen.Inbox
    }
    BackHandler(onBack = back)
    val holder = rememberSaveableStateHolder()
    val tokens = LabThemeTokens.current
    val colors = MaterialTheme.colorScheme
    val accent = moduleAccent(notiflow, tokens.isDark)
    val onAccent = onModuleAccent(notiflow, tokens.isDark)
    MaterialTheme(colorScheme = colors.copy(primary = accent, onPrimary = onAccent)) {
        Scaffold(snackbarHost = { SnackbarHost(messages) }, contentWindowInsets = WindowInsets(0, 0, 0, 0)) { padding ->
            Column(Modifier.padding(padding).fillMaxSize()) {
                LabModuleTabBar(
                    module = notiflow,
                    tabs = notiTabs,
                    selected = selected,
                    onSelect = { selected = it },
                )
                Column(Modifier.weight(1f).fillMaxWidth().widthIn(max = 860.dp).padding(horizontal = 16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        val badgeTone = when {
                            captureError -> LabBadgeTone.Error
                            !permission -> LabBadgeTone.Warning
                            settings.value?.capture == true && connected -> LabBadgeTone.Active
                            else -> LabBadgeTone.Neutral
                        }
                        LabStatusBadge(
                            text = stringResource(status(offer = permission, connected = connected, settings = settings.value, error = captureError)),
                            tone = badgeTone,
                            modifier = Modifier.weight(1f, fill = false),
                        )
                        Spacer(Modifier.weight(1f))
                        if (!permission) {
                            LabCompactAction(
                                text = stringResource(R.string.nf_access),
                                onClick = { openAccess(context, access) },
                                tone = LabBadgeTone.Warning,
                            )
                        }
                        LabCompactAction(
                            text = stringResource(R.string.settings),
                            icon = LabIcons.Tune,
                            onClick = {
                                selected = if (selected == Screen.Settings) Screen.Inbox else Screen.Settings
                            },
                            tone = if (selected == Screen.Settings) LabBadgeTone.Accent else LabBadgeTone.Neutral,
                            accentColor = accent,
                        )
                    }
                    when {
                        settings.failed -> Text(stringResource(R.string.nf_error))
                        settings.value == null -> CircularProgressIndicator()
                        else -> holder.SaveableStateProvider(selected.name) {
                            val prefs = checkNotNull(settings.value)
                            when (selected) {
                                Screen.Inbox -> Inbox(access, prefs, permission, connected, run, messages)
                                Screen.Rules -> RulesScreen(access, prefs, run, messages)
                                Screen.Insights -> Insights(access)
                                Screen.Suggestions -> Suggestions(access, run, messages)
                                Screen.Settings -> NotiSettingsScreen(access, prefs, run, messages)
                            }
                        }
                    }
                }
            }
        }
    }
}

internal fun openAccess(context: Context, access: NotiAccess) {
    runCatching { context.startActivity(access.settingsIntent()) }
}

internal fun status(offer: Boolean, connected: Boolean, settings: NotiSettings?, error: Boolean = false) = when {
    settings == null -> R.string.nf_loading
    !offer -> R.string.nf_permission
    error -> R.string.nf_capture_error
    !settings.capture -> R.string.nf_off
    !connected -> R.string.nf_disconnected
    else -> R.string.nf_connected
}

@Composable
fun DashboardNotiSummary(access: NotiAccess) {
    val permission by access.permission.collectAsStateWithLifecycle()
    val connected by access.connected.collectAsStateWithLifecycle()
    val fault by access.captureError.collectAsStateWithLifecycle()
    val settings = observe(remember(access) { access.preferences.settings })
    val since = startOfDays(1)
    val liveCapture = permission && connected && settings.value?.capture == true && !fault
    val summaries = remember(access, since, liveCapture) {
        if (liveCapture) access.repository.summaries(since) else flowOf(null)
    }
    val summary = observe(summaries)
    val value = summary.value
    Text(when {
        summary.failed || settings.failed -> stringResource(R.string.nf_error)
        liveCapture && value != null -> stringResource(R.string.nf_dashboard, value.received, value.priority)
        liveCapture -> stringResource(R.string.nf_loading)
        else -> stringResource(status(permission, connected, settings.value, fault))
    }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

internal typealias Run = (suspend () -> Unit) -> Unit
internal data class Loaded<T>(val value: T? = null, val failed: Boolean = false)

@Composable
internal fun <T> observe(flow: Flow<T>): Loaded<T> {
    var attempt by remember(flow) { mutableIntStateOf(0) }
    val resultFlow = remember(flow, attempt) {
        kotlinx.coroutines.flow.flow {
            try { flow.collect { emit(Loaded(it)) } }
            catch (e: CancellationException) { throw e }
            catch (_: Exception) { emit(Loaded<T>(failed = true)) }
        }
    }
    val result by resultFlow.collectAsStateWithLifecycle(Loaded())
    LaunchedEffect(result.failed, attempt) {
        if (result.failed && attempt < 3) {
            kotlinx.coroutines.delay(2_000L * (1 shl attempt))
            attempt++
        }
    }
    return result
}

@Composable
internal fun <T> Menu(label: String, values: List<T>, text: @Composable (T) -> String, choose: (T) -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        OutlinedButton(onClick = { expanded = true }) { Text(label) }
        DropdownMenu(expanded, { expanded = false }) {
            values.forEach { value ->
                DropdownMenuItem(text = { Text(text(value)) }, onClick = { expanded = false; choose(value) })
            }
        }
    }
}

@Composable
internal fun Body(content: @Composable ColumnScope.() -> Unit) {
    Column(Modifier.fillMaxWidth().verticalScroll(rememberScrollState()).padding(bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp), content = content)
}

@Composable
internal fun Panel(content: @Composable ColumnScope.() -> Unit) {
    Surface(shape = MaterialTheme.shapes.medium, modifier = Modifier.fillMaxWidth()) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp), content = content)
    }
}

@Composable
internal fun Heading(@StringRes title: Int) {
    Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.titleMedium)
}

@Composable
internal fun categoryLabel(category: Category) = stringResource(when (category) {
    Category.Priority -> R.string.nf_priority
    Category.Personal -> R.string.nf_personal
    Category.Work -> R.string.nf_work
    Category.Promotions -> R.string.nf_promotions
    Category.Media -> R.string.nf_media
    Category.System -> R.string.system
    Category.Unknown -> R.string.nf_uncategorized
})

@Composable
internal fun actionLabel(action: Action) = stringResource(when (action) {
    Action.Allow -> R.string.nf_allow
    Action.Priority -> R.string.nf_priority
    Action.Categorize -> R.string.nf_assign
    Action.Dismiss -> R.string.nf_dismiss
    Action.Snooze -> R.string.nf_snooze
})

internal fun startOfDays(days: Int): Long {
    val zone = ZoneId.systemDefault()
    return LocalDate.now(zone).minusDays(days.toLong() - 1).atStartOfDay(zone).toInstant().toEpochMilli()
}
