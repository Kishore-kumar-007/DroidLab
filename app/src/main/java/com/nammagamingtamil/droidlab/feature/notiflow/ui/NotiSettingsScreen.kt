package com.nammagamingtamil.droidlab.feature.notiflow.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.feature.notiflow.capture.NotiAccess
import com.nammagamingtamil.droidlab.feature.notiflow.data.NotiSettings

@Composable
internal fun NotiSettingsScreen(
    access: NotiAccess,
    settings: NotiSettings,
    run: Run,
    messages: SnackbarHostState,
) {
    val context = LocalContext.current
    val repository = access.repository
    val apps = observe(remember(repository) { repository.dao.apps() }).value.orEmpty()
    var pkg by rememberSaveable { mutableStateOf("") }
    var confirmClear by rememberSaveable { mutableStateOf(false) }
    var confirmAuto by rememberSaveable { mutableStateOf(false) }
    val packageName = pkg.trim()
    Body {
        Heading(R.string.nf_settings)
        Text(stringResource(R.string.nf_privacy))
        Toggle(R.string.nf_capture, settings.capture) { enabled -> run { access.preferences.capture(enabled) } }
        Toggle(R.string.nf_automation, settings.automation) { enabled ->
            if (enabled) confirmAuto = true else run { access.preferences.automation(false) }
        }
        OutlinedButton(onClick = { openAccess(context, access) }) { Text(stringResource(R.string.nf_access)) }
        Heading(R.string.nf_retention)
        Menu(retentionLabel(settings.days), listOf(7, 30, 90, 0), { retentionLabel(it) }) { days ->
            run { access.preferences.retention(days); repository.clean(days) }
        }
        Text(stringResource(R.string.nf_retention_info))
        Heading(R.string.nf_application_privacy)
        FieldText(pkg, { pkg = it.take(256) }, R.string.nf_package_field)
        Menu(stringResource(R.string.nf_pick_app), (apps.map { it.pkg } + settings.excluded + settings.metadata).distinct(),
            { value -> apps.find { it.pkg == value }?.label ?: value }) { pkg = it }
        if (packageName.isNotBlank()) {
            Toggle(R.string.nf_exclude, packageName in settings.excluded) { enabled ->
                run { access.preferences.excluded(packageName, enabled) }
            }
            Toggle(R.string.nf_metadata, packageName in settings.metadata) { enabled ->
                run { access.preferences.metadata(packageName, enabled) }
            }
        }
        Text(stringResource(R.string.nf_app_privacy_info))
        OutlinedButton(onClick = { confirmClear = true }) { Text(stringResource(R.string.nf_clear_history)) }
        NotiIntelligenceSection(
            access = access,
            settings = settings,
            run = run,
            onFeedbackMessage = { msg -> run { messages.showSnackbar(msg) } },
        )
    }
    if (confirmClear) Confirm(R.string.nf_clear_history, R.string.nf_delete_explain, { confirmClear = false }) {
        confirmClear = false
        run { repository.clearHistory() }
    }
    if (confirmAuto) Confirm(R.string.nf_automation, R.string.nf_auto_explain, { confirmAuto = false }) {
        confirmAuto = false
        run { access.preferences.automation(true) }
    }
}

@Composable
private fun retentionLabel(days: Int) = if (days == 0) stringResource(R.string.nf_unlimited) else stringResource(R.string.nf_days, days)

@Composable
internal fun Toggle(label: Int, checked: Boolean, set: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth().heightIn(min = 52.dp).toggleable(checked, role = Role.Switch, onValueChange = set),
        verticalAlignment = Alignment.CenterVertically) {
        Text(stringResource(label), Modifier.weight(1f).padding(end = 8.dp))
        Switch(checked, onCheckedChange = null)
    }
}
