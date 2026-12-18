package com.nammagamingtamil.droidlab.feature.filelab

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.nammagamingtamil.droidlab.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class ApkState {
    var listed by mutableStateOf<List<AppRow>?>(null)
    var inspected by mutableStateOf<ApkInfo?>(null)
    var selected by mutableStateOf<Set<String>>(emptySet())
    var outputs by mutableStateOf<List<Doc>>(emptyList())
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ApkScreen(model: FileLabModel, busy: Boolean, back: (() -> Unit)?, fromExplorer: Boolean = false) {
    val state = model.apkState
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var byPackage by rememberSaveable { mutableStateOf(false) }
    var selecting by rememberSaveable { mutableStateOf(false) }
    var useSelection by rememberSaveable { mutableStateOf(false) }
    var baseOnly by rememberSaveable { mutableStateOf(false) }
    val info = state.inspected

    fun load() {
        model.run(model.apk::apps, result = { apps ->
            state.listed = apps
            state.selected = state.selected.intersect(apps.mapTo(hashSetOf()) { it.packageName })
        })
    }

    val external = documentPicker(model, arrayOf("*/*")) { uri ->
        model.run({ p -> model.apk.inspect(uri, p) }, ioError = R.string.fl_bad_apk, result = { state.inspected = it })
    }
    val destination = destinationPicker(model) { uri ->
        val ids = if (useSelection) state.selected.toList() else listOfNotNull(state.inspected?.app?.packageName)
        val base = baseOnly
        if (ids.isNotEmpty()) {
            state.outputs = emptyList()
            model.run({ progress ->
                val folder = model.documents.root(uri)
                ids.map { model.apk.export(it, folder, base, progress) }
            }, success = R.string.fl_done, result = { state.outputs = it })
        }
    }

    BackHandler(info != null && !fromExplorer) { if (busy) model.cancel() else state.inspected = null }
    LaunchedEffect(info) { if (info == null && state.listed == null && !busy) load() }
    FilePage(R.string.fl_apk, back?.let { { model.clearMessage(); it() } }, busy, if (fromExplorer) R.string.fl_return_explorer else R.string.fl_filelab_home) {
        item {
            if (state.outputs.isNotEmpty()) {
                Text(stringResource(R.string.fl_exports, state.outputs.size))
                FileAction(R.string.fl_share_exports, !busy) { shareDocuments(context, model, state.outputs) }
            }
        }
        if (info == null) {
            item {
                Text(stringResource(R.string.fl_visibility))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FileAction(R.string.fl_open_apk, !busy, external)
                    FileAction(R.string.fl_refresh, !busy, ::load)
                    FileAction(if (selecting) R.string.fl_clear_selection else R.string.fl_select_apps, !busy) {
                        selecting = !selecting
                        state.selected = emptySet()
                    }
                }
                FileSearch(query, !busy) { query = it }
                TextButton({ byPackage = !byPackage }, enabled = !busy) {
                    Text(stringResource(R.string.fl_sort, stringResource(if (byPackage) R.string.fl_package else R.string.fl_sort_name)))
                }
                if (selecting && state.selected.isNotEmpty()) {
                    Text(stringResource(R.string.fl_selected, state.selected.size))
                    FileAction(R.string.fl_export_apps, !busy) { useSelection = true; baseOnly = false; destination() }
                }
            }
            val visible = state.listed.orEmpty().filter {
                it.label.contains(query, true) || it.packageName.contains(query, true)
            }.sortedWith(compareBy<AppRow> { nameKey(if (byPackage) it.packageName else it.label) }.thenBy { it.packageName })
            if (visible.isEmpty() && !busy) item { Text(stringResource(R.string.fl_no_apps)) }
            items(visible, key = { it.packageName }) { app ->
                val icon by produceState<Bitmap?>(null, app.packageName) {
                    value = withContext(Dispatchers.IO) { model.apk.icon(app.packageName) }
                }
                val checked = app.packageName in state.selected
                val label: @Composable () -> Unit = {
                    if (selecting) Text(app.label)
                    else TextButton({ model.run({ model.apk.inspect(app.packageName, it) }, result = { state.inspected = it }) },
                        enabled = !busy) { Text(app.label) }
                }
                ListItem(headlineContent = label, supportingContent = { Text(app.packageName) },
                    modifier = if (selecting) Modifier.toggleable(checked, enabled = !busy, role = Role.Checkbox,
                        onValueChange = { state.selected = if (it) state.selected + app.packageName else state.selected - app.packageName })
                    else Modifier,
                    leadingContent = {
                        if (selecting) Checkbox(checked, onCheckedChange = null, enabled = !busy)
                        icon?.let { Image(it.asImageBitmap(), null, Modifier.size(32.dp)) }
                    })
            }
        } else {
            item {
                if (!fromExplorer) FileAction(R.string.fl_back_to_apps, !busy) { state.inspected = null }
                Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    info.icon?.let { Image(it.asImageBitmap(), null, Modifier.size(40.dp)) }
                    SelectionContainer {
                        Column {
                            Text(info.app.label, style = MaterialTheme.typography.titleLarge)
                            Text(info.app.packageName)
                            val unknown = stringResource(R.string.fl_unknown)
                            Text(stringResource(R.string.fl_version, info.version ?: unknown, info.versionCode))
                            Text(stringResource(R.string.fl_sdk, info.minSdk?.toString() ?: unknown, info.targetSdk?.toString() ?: unknown))
                            val sizes = info.files.map { it.size }
                            Text(stringResource(R.string.fl_apk_total, if (sizes.any { it == null }) unknown else bytesLabel(sizes.filterNotNull().sum())))
                            Text(if (!info.installed) stringResource(R.string.fl_external_apk)
                                else stringResource(R.string.fl_splits, info.splitNames.orEmpty().size))
                        }
                    }
                }
                if (info.installed) {
                    Text(stringResource(R.string.fl_export_context))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (info.files.size > 1) {
                            FileAction(R.string.fl_export_split, !busy) { useSelection = false; baseOnly = false; destination() }
                            FileAction(R.string.fl_export_base_only, !busy) { useSelection = false; baseOnly = true; destination() }
                        } else FileAction(R.string.fl_export_base, !busy) { useSelection = false; baseOnly = false; destination() }
                    }
                }
            }
            items(info.files) { file ->
                Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(if (info.installed) file.name else stringResource(R.string.fl_selected_apk), style = MaterialTheme.typography.titleMedium)
                    Text(stringResource(R.string.fl_file_size, bytesLabel(file.size)))
                    Text(stringResource(R.string.fl_sha256))
                    file.sha256?.let { HashValue(it) } ?: Text(stringResource(R.string.fl_unknown))
                    Text(stringResource(R.string.fl_native))
                    when {
                        file.libraries == null -> Text(stringResource(R.string.fl_unknown))
                        file.libraries.isEmpty() -> Text(stringResource(R.string.fl_none))
                        else -> SelectionContainer {
                            Column { file.libraries.forEach { (abi, names) -> Text("$abi · ${names.joinToString()}") } }
                        }
                    }
                }
            }
            item {
                Text(stringResource(R.string.fl_signing), style = MaterialTheme.typography.titleMedium)
                if (info.signers == null) Text(stringResource(R.string.fl_unknown))
            }
            items(info.signers.orEmpty()) { signer ->
                Text(stringResource(if (signer.current) R.string.fl_current_signer else R.string.fl_past_signer))
                Text(stringResource(R.string.fl_subject, signer.subject ?: stringResource(R.string.fl_unknown)))
                Text(stringResource(R.string.fl_issuer, signer.issuer ?: stringResource(R.string.fl_unknown)))
                Text(stringResource(R.string.fl_sha256))
                HashValue(signer.fingerprint)
            }
            item {
                Text(stringResource(R.string.fl_permissions), style = MaterialTheme.typography.titleMedium)
                if (info.permissions.isEmpty()) Text(stringResource(R.string.fl_none))
            }
            items(info.permissions) { permission ->
                val status = when (permission.granted) {
                    true -> R.string.fl_granted
                    false -> R.string.fl_denied
                    null -> R.string.fl_unknown
                }
                Text(stringResource(R.string.fl_permission_row, permission.name, stringResource(status)))
            }
            item {
                Text(stringResource(R.string.fl_components), style = MaterialTheme.typography.titleMedium)
                if (info.components.isEmpty()) Text(stringResource(R.string.fl_none_reported))
            }
            items(info.components) { component -> Text(stringResource(R.string.fl_component_row, stringResource(component.kind), component.name)) }
        }
    }
}
