package com.nammagamingtamil.droidlab.feature.filelab

import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.activity.compose.BackHandler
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
import kotlinx.coroutines.isActive

internal class ArchiveState {
    var archive by mutableStateOf<Uri?>(null)
    var title by mutableStateOf<String?>(null)
    var entries by mutableStateOf<List<ArchiveItem>>(emptyList())
    var selected by mutableStateOf<Set<String>>(emptySet())
    var inputs by mutableStateOf<List<Uri>>(emptyList())
    var lastOutput by mutableStateOf<Doc?>(null)
    var directory by mutableStateOf("")
    var large by mutableStateOf(false)

    fun open(uri: Uri, name: String?, items: List<ArchiveItem>) {
        archive = uri
        title = name
        entries = items
        selected = emptySet()
        directory = ""
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ArchiveScreen(model: FileLabModel, busy: Boolean, back: (() -> Unit)?, fromExplorer: Boolean = false) {
    val state = model.archives
    val docs = model.documents
    val context = LocalContext.current
    val screenScope = rememberCoroutineScope()
    var selective by rememberSaveable(state.archive) { mutableStateOf(false) }
    var naming by rememberSaveable { mutableStateOf(false) }
    var zipName by rememberSaveable { mutableStateOf("") }
    val archivePicker = documentPicker(model, arrayOf("*/*")) { uri -> model.browse(uri) }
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
        val large = state.large
        if (archive != null) model.run({ p -> docs.extract(archive, docs.root(uri), entries, p, large = large) },
            success = R.string.fl_done, operation = R.string.fl_extracting)
    }
    val archive = state.archive
    val nodes = remember(state.entries, state.directory) {
        archiveChildren(state.entries, state.directory)
    }
    BackHandler(state.directory.isNotEmpty() && archive != null) {
        if (busy) model.cancel() else state.directory = state.directory.substringBeforeLast('/', "")
    }
    FilePage(R.string.fl_archives, back?.let { { model.clearMessage(); it() } }, busy,
        if (fromExplorer) R.string.fl_return_explorer else R.string.fl_filelab_home) {
        item {
            if (archive == null) Text(stringResource(R.string.fl_archive_intro))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FileAction(R.string.fl_open_archive, !busy, archivePicker)
                FileAction(R.string.fl_create_zip, !busy) {
                    try { inputPicker.launch(arrayOf("*/*")) }
                    catch (_: android.content.ActivityNotFoundException) { model.message(R.string.fl_no_picker) }
                }
                ArchiveLimitsButton(state, busy)
            }
            state.lastOutput?.let { doc ->
                Text(doc.name)
                FileAction(R.string.fl_share_zip, !busy) { shareDocuments(context, model, listOf(doc)) }
            }
        }
        if (archive != null) {
            item {
                Text(state.title ?: stringResource(R.string.fl_archives), style = MaterialTheme.typography.titleLarge)
                Text(stringResource(R.string.fl_entries, state.entries.size))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FileAction(if (selective) R.string.fl_extract_selected else R.string.fl_extract_all,
                        !busy && state.entries.isNotEmpty() && (!selective || state.selected.isNotEmpty()), extractDestination)
                    FileAction(if (selective) R.string.fl_all_entries else R.string.fl_select_entries, !busy) {
                        selective = !selective
                        if (!selective) state.selected = emptySet()
                    }
                    FileAction(R.string.fl_test_archive, !busy) {
                        val large = state.large
                        model.run({ p -> docs.testArchive(archive, p, large) },
                            success = R.string.fl_integrity_passed, operation = R.string.fl_testing)
                    }
                }
                if (selective) Text(stringResource(R.string.fl_selected, state.selected.size))
                if (state.directory.isNotEmpty()) {
                    Text(state.directory)
                    FileAction(R.string.fl_parent_folder, !busy) {
                        state.directory = state.directory.substringBeforeLast('/', "")
                    }
                }
                if (nodes.isEmpty()) Text(stringResource(R.string.fl_empty_archive_folder))
            }
            items(nodes, key = { it.path }) { node ->
                val entry = node.entry
                if (entry == null) {
                    ListItem(headlineContent = {
                        TextButton({ state.directory = node.path }, enabled = !busy) { Text(node.label) }
                    }, supportingContent = { Text(stringResource(R.string.fl_folder)) })
                } else {
                    val selected = entry.name in state.selected
                    ListItem(headlineContent = { Text(node.label) },
                        supportingContent = { Text(bytesLabel(entry.size.takeIf { it >= 0 })) },
                        modifier = if (selective) Modifier.toggleable(selected, enabled = !busy, role = Role.Checkbox) {
                            state.selected = node.select(state.selected, it)
                        } else Modifier,
                        leadingContent = if (selective) ({ Checkbox(selected, onCheckedChange = null, enabled = !busy) }) else null,
                        trailingContent = if (!selective && previewable(entry)) ({
                            FileAction(R.string.fl_preview, !busy) {
                                val large = state.large
                                model.run({ p -> docs.previewEntry(archive, entry.name, p, large) },
                                    operation = R.string.fl_preparing_preview, result = { doc ->
                                        if (screenScope.isActive) shareDocuments(context, model, listOf(doc), open = true)
                                    })
                            }
                        }) else null)
                }
            }
        }
    }
    if (naming) NameDialog(R.string.fl_create_zip, "archive.zip", { naming = false; state.inputs = emptyList() }) {
        zipName = if (it.endsWith(".zip", true)) it else "$it.zip"
        naming = false
        createDestination()
    }
}

private fun previewable(entry: ArchiveItem): Boolean {
    if (entry.size > PREVIEW_LIMIT) return false
    val extension = nameKey(entry.name.substringAfterLast('.', ""))
    val mime = MimeTypeMap.getSingleton().getMimeTypeFromExtension(extension) ?: return false
    return safePreviewMime(mime)
}

@Composable
internal fun ArchiveLimitsButton(state: ArchiveState, busy: Boolean) {
    var confirm by rememberSaveable { mutableStateOf(false) }
    FileAction(if (state.large) R.string.fl_standard_limits else R.string.fl_large_limits, !busy) {
        if (state.large) state.large = false else confirm = true
    }
    if (confirm) ConfirmDialog(R.string.fl_large_limits, stringResource(R.string.fl_large_confirm),
        { confirm = false }) {
        state.large = true
        confirm = false
    }
}
