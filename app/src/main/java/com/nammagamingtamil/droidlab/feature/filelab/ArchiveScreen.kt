package com.nammagamingtamil.droidlab.feature.filelab

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.nammagamingtamil.droidlab.R

internal class ArchiveState {
    var archive by mutableStateOf<Uri?>(null)
    var title by mutableStateOf<String?>(null)
    var entries by mutableStateOf<List<ArchiveItem>>(emptyList())
    var selected by mutableStateOf<Set<String>>(emptySet())
    var inputs by mutableStateOf<List<Uri>>(emptyList())
    var lastOutput by mutableStateOf<Doc?>(null)
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ArchiveScreen(model: FileLabModel, busy: Boolean, back: () -> Unit) {
    val state = model.archives
    val docs = model.documents
    val context = LocalContext.current
    var selective by rememberSaveable { mutableStateOf(false) }
    var naming by rememberSaveable { mutableStateOf(false) }
    var zipName by rememberSaveable { mutableStateOf("") }
    val archivePicker = documentPicker(model, arrayOf("*/*")) { uri ->
        model.run({ p -> docs.displayName(uri) to docs.archiveEntries(uri, p) },
            ioError = R.string.fl_bad_archive, result = { (name, entries) ->
                state.archive = uri
                state.title = name
                state.entries = entries
                state.selected = emptySet()
            })
    }
    val inputPicker = rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()) { uris ->
        if (uris.isNotEmpty()) {
            state.inputs = uris.distinct()
            naming = true
        }
    }
    val createDestination = destinationPicker(model) { uri ->
        val inputs = state.inputs
        val name = zipName
        if (inputs.isNotEmpty()) model.run({ p ->
            val names = mutableSetOf<String>()
            val sources = inputs.mapIndexed { index, input ->
                p(0)
                val preferred = docs.displayName(input)?.takeIf(::validName) ?: "file-${index + 1}"
                val distinct = freeName(preferred, names)
                names += distinct
                ZipSource(distinct) { docs.input(input) }
            }
            docs.write(docs.root(uri), name, "application/zip", checkpoint = { p(0) }) { writeZip(it, sources, p) }
        }, success = R.string.fl_done, result = { state.lastOutput = it })
        state.inputs = emptyList()
    }
    val extractDestination = destinationPicker(model) { uri ->
        val archive = state.archive
        val entries = if (selective) state.selected else null
        if (archive != null) model.run({ p -> docs.extract(archive, docs.root(uri), entries, p) },
            success = R.string.fl_done)
    }
    FilePage(R.string.fl_archives, { model.clearMessage(); back() }, busy) {
        item {
            Text(stringResource(R.string.fl_zip_intro))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FileAction(R.string.fl_open_zip, !busy, archivePicker)
                FileAction(R.string.fl_create_zip, !busy) {
                    try { inputPicker.launch(arrayOf("*/*")) }
                    catch (_: android.content.ActivityNotFoundException) { model.message(R.string.fl_no_picker) }
                }
            }
            state.lastOutput?.let { doc ->
                Text(doc.name)
                FileAction(R.string.fl_share_zip, !busy) { shareDocuments(context, model, listOf(doc)) }
            }
        }
        if (state.archive != null) {
            item {
                Text(state.title ?: stringResource(R.string.fl_archives), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.fl_entries, state.entries.size))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FileAction(if (selective) R.string.fl_extract_selected else R.string.fl_extract_all,
                        !busy && state.entries.isNotEmpty() && (!selective || state.selected.isNotEmpty()), extractDestination)
                    FileAction(if (selective) R.string.fl_all_entries else R.string.fl_select_entries, !busy) { selective = !selective }
                }
                if (selective) Text(stringResource(R.string.fl_select_entries_hint))
            }
            items(state.entries, key = { it.name }) { entry ->
                val selected = entry.name in state.selected
                ListItem(headlineContent = { Text(entry.name) },
                    supportingContent = { Text(if (entry.directory) stringResource(R.string.fl_folder) else bytesLabel(entry.size)) },
                    modifier = if (selective) Modifier.toggleable(selected, enabled = !busy && !entry.directory,
                        role = Role.Checkbox) { state.selected = if (it) state.selected + entry.name else state.selected - entry.name }
                    else Modifier,
                    leadingContent = if (selective && !entry.directory) ({ Checkbox(selected, onCheckedChange = null, enabled = !busy) }) else null)
            }
        }
    }
    if (naming) NameDialog(R.string.fl_create_zip, "archive.zip", { naming = false; state.inputs = emptyList() }) {
        zipName = if (it.endsWith(".zip", true)) it else "$it.zip"
        naming = false
        createDestination()
    }
}
