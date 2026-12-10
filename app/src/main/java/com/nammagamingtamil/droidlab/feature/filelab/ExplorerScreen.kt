package com.nammagamingtamil.droidlab.feature.filelab

import android.net.Uri
import android.provider.DocumentsContract.Document
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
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
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.nammagamingtamil.droidlab.R

internal data class Location(val uri: Uri, val doc: Doc?)

internal class ExplorerState {
    var locations by mutableStateOf<List<Location>>(emptyList())
    var trail by mutableStateOf<List<Doc>>(emptyList())
    var entries by mutableStateOf<List<Doc>>(emptyList())
    var selected by mutableStateOf<Set<Uri>>(emptySet())
    var detail by mutableStateOf<Doc?>(null)
}

private enum class FileSort(val label: Int) {
    Name(R.string.fl_sort_name), Size(R.string.fl_sort_size), Modified(R.string.fl_sort_date)
}

private enum class Transfer { Copy, Move, Zip }

@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun ExplorerScreen(model: FileLabModel, busy: Boolean, back: () -> Unit) {
    val state = model.explorer
    val docs = model.documents
    val context = LocalContext.current
    var query by rememberSaveable { mutableStateOf("") }
    var sort by rememberSaveable { mutableStateOf(FileSort.Name) }
    var transfer by rememberSaveable { mutableStateOf<Transfer?>(null) }
    var zipName by rememberSaveable { mutableStateOf("") }
    var askZip by rememberSaveable { mutableStateOf(false) }
    var newFolder by rememberSaveable { mutableStateOf(false) }
    var rename by rememberSaveable { mutableStateOf(false) }
    var delete by rememberSaveable { mutableStateOf(false) }
    var forget by rememberSaveable { mutableStateOf<Uri?>(null) }
    val current = state.trail.lastOrNull()
    val selected = state.entries.filter { it.uri in state.selected }

    fun loadLocations() {
        model.run({ p -> docs.locations().map { uri ->
            p(0)
            Location(uri, try { docs.root(uri) } catch (_: java.io.IOException) { null } catch (_: SecurityException) { null })
        } }, result = { state.locations = it })
    }

    fun show(trail: List<Doc>) {
        if (trail.isEmpty()) {
            state.trail = emptyList()
            state.entries = emptyList()
            state.selected = emptySet()
            state.detail = null
            query = ""
            loadLocations()
        } else model.run({ docs.children(trail.last()) }, result = {
            state.trail = trail
            state.entries = it
            state.selected = emptySet()
            state.detail = null
            query = ""
        })
    }

    fun refreshAfter(trail: List<Doc>, entries: List<Doc>) {
        state.trail = trail
        state.entries = entries
        state.selected = emptySet()
        state.detail = null
    }

    val addLocation = treePicker(model) { uri, flags ->
        model.run({
            val persisted = docs.remember(uri, flags)
            val root = docs.root(uri)
            Triple(persisted, root, docs.children(root))
        }, result = { (persisted, root, items) ->
            refreshAfter(listOf(root), items)
            query = ""
            if (!persisted) model.message(R.string.fl_temporary)
        })
    }

    val destination = destinationPicker(model) { uri ->
        val action = transfer
        val files = selected.toList()
        if (action != null && files.isNotEmpty()) model.run({ progress ->
            val folder = docs.root(uri)
            if (action == Transfer.Zip) docs.createZip(files, folder, zipName, progress)
            else if (action == Transfer.Move && current != null) docs.move(files, current, folder, progress)
            else docs.copy(files, folder, progress)
            current?.let(docs::children).orEmpty()
        }, success = R.string.fl_done, result = { refreshAfter(state.trail, it) })
        transfer = null
    }

    fun up() {
        if (state.detail != null) state.detail = null
        else if (current != null) show(state.trail.dropLast(1))
        else { model.clearMessage(); back() }
    }
    BackHandler(current != null || state.detail != null) { if (busy) model.cancel() else up() }
    LaunchedEffect(Unit) { if (current == null) loadLocations() }

    FilePage(R.string.fl_explorer, { model.clearMessage(); back() }, busy) {
        if (current == null) {
            item {
                Text(stringResource(R.string.fl_locations))
                FileAction(R.string.fl_add_location, !busy, addLocation)
                FileAction(R.string.fl_refresh, !busy, ::loadLocations)
            }
            if (state.locations.isEmpty() && !busy) item { Text(stringResource(R.string.fl_no_locations)) }
            items(state.locations, key = { it.uri.toString() }) { location ->
                val doc = location.doc
                Column {
                    ListItem(headlineContent = { Text(doc?.name ?: stringResource(R.string.fl_unavailable_location)) },
                        trailingContent = { FileAction(R.string.fl_forget, !busy) { forget = location.uri } })
                    if (doc != null) FileAction(R.string.fl_open_folder, !busy) { show(listOf(doc)) }
                }
            }
        } else {
            item {
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FileAction(R.string.fl_locations, !busy) { show(emptyList()) }
                    state.trail.forEachIndexed { index, doc ->
                        TextButton({ show(state.trail.take(index + 1)) }, enabled = !busy && index < state.trail.lastIndex) { Text(doc.name) }
                    }
                }
                val detail = state.detail
                if (detail != null) {
                    Text(detail.name, style = MaterialTheme.typography.titleLarge)
                    Text(stringResource(R.string.fl_file_type, detail.mime))
                    if (!detail.directory) Text(stringResource(R.string.fl_file_size, bytesLabel(detail.size)))
                    val date = detail.modified?.let { DateFormat.getMediumDateFormat(context).format(java.util.Date(it)) }
                        ?: stringResource(R.string.fl_unknown)
                    Text(stringResource(R.string.fl_modified, date))
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        if (!detail.directory && !detail.supports(Document.FLAG_VIRTUAL_DOCUMENT)) {
                            FileAction(R.string.fl_open, !busy) { shareDocuments(context, model, listOf(detail), open = true) }
                            FileAction(R.string.fl_share, !busy) { shareDocuments(context, model, listOf(detail)) }
                        }
                        FileAction(R.string.fl_rename, !busy && detail.supports(Document.FLAG_SUPPORTS_RENAME)) { rename = true }
                        FileAction(R.string.fl_back_to_files, !busy) { state.detail = null }
                    }
                } else {
                    FileSearch(query, !busy) { query = it }
                    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FileAction(R.string.fl_refresh, !busy) { show(state.trail) }
                        FileAction(R.string.fl_new_folder, !busy && current.supports(Document.FLAG_DIR_SUPPORTS_CREATE)) { newFolder = true }
                        TextButton({ sort = FileSort.entries[(sort.ordinal + 1) % FileSort.entries.size] }, enabled = !busy) {
                            Text(stringResource(R.string.fl_sort, stringResource(sort.label)))
                        }
                    }
                    if (selected.isNotEmpty()) {
                        Text(stringResource(R.string.fl_selected, selected.size))
                        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            FileAction(R.string.fl_copy_items, !busy) { transfer = Transfer.Copy; destination() }
                            FileAction(R.string.fl_move, !busy && selected.all { it.supports(Document.FLAG_SUPPORTS_MOVE) }) { transfer = Transfer.Move; destination() }
                            FileAction(R.string.fl_rename, !busy && selected.size == 1 && selected[0].supports(Document.FLAG_SUPPORTS_RENAME)) { rename = true }
                            FileAction(R.string.fl_create_zip, !busy) { askZip = true }
                            FileAction(R.string.fl_share, !busy && selected.none { it.directory || it.supports(Document.FLAG_VIRTUAL_DOCUMENT) }) {
                                shareDocuments(context, model, selected)
                            }
                            FileAction(R.string.fl_delete, !busy && selected.all { it.supports(Document.FLAG_SUPPORTS_DELETE) }) { delete = true }
                            FileAction(R.string.fl_clear, !busy) { state.selected = emptySet() }
                        }
                    }
                }
            }
            if (state.detail == null) {
                val order = when (sort) {
                    FileSort.Name -> compareBy<Doc> { nameKey(it.name) }
                    FileSort.Size -> compareByDescending<Doc> { it.size ?: -1 }
                    FileSort.Modified -> compareByDescending<Doc> { it.modified ?: -1 }
                }
                val visible = state.entries.filter { it.name.contains(query, ignoreCase = true) }
                    .sortedWith(compareByDescending<Doc> { it.directory }.then(order).thenBy { nameKey(it.name) })
                if (visible.isEmpty() && !busy) item { Text(stringResource(R.string.fl_no_files)) }
                items(visible, key = { it.uri.toString() }) { doc ->
                    val checked = doc.uri in state.selected
                    val selectLabel = stringResource(R.string.fl_select_named, doc.name)
                    ListItem(headlineContent = {
                        TextButton(onClick = {
                            if (doc.directory) show(state.trail + doc) else state.detail = doc
                        }, enabled = !busy) { Text(doc.name) }
                    }, supportingContent = { Text(if (doc.directory) stringResource(R.string.fl_folder) else bytesLabel(doc.size)) },
                        leadingContent = {
                            Box(Modifier.size(48.dp).semantics { contentDescription = selectLabel }.toggleable(checked, enabled = !busy, role = Role.Checkbox,
                                onValueChange = { state.selected = if (it) state.selected + doc.uri else state.selected - doc.uri })) {
                                Checkbox(checked, onCheckedChange = null, modifier = Modifier.align(androidx.compose.ui.Alignment.Center),
                                    enabled = !busy)
                            }
                        })
                }
            }
        }
    }

    if (askZip) NameDialog(R.string.fl_create_zip, "archive.zip", { askZip = false }) {
        zipName = if (it.endsWith(".zip", true)) it else "$it.zip"
        askZip = false
        transfer = Transfer.Zip
        destination()
    }
    if (newFolder && current != null) NameDialog(R.string.fl_new_folder, "", { newFolder = false }) { name ->
        newFolder = false
        model.run({ docs.create(current, name, Document.MIME_TYPE_DIR); docs.children(current) },
            success = R.string.fl_done, result = { refreshAfter(state.trail, it) })
    }
    val detail = state.detail ?: selected.singleOrNull()
    if (rename && current != null && detail != null) NameDialog(R.string.fl_rename, detail.name, { rename = false }) { name ->
        rename = false
        model.run({ docs.rename(current, detail, name); docs.children(current) },
            success = R.string.fl_done, result = { refreshAfter(state.trail, it) })
    }
    if (delete && current != null) ConfirmDialog(R.string.fl_delete, stringResource(R.string.fl_delete_confirm, selected.size),
        { delete = false }) {
        delete = false
        model.run({ progress -> docs.delete(selected, progress); docs.children(current) },
            success = R.string.fl_done, result = { refreshAfter(state.trail, it) })
    }
    forget?.let { uri ->
        ConfirmDialog(R.string.fl_forget, stringResource(R.string.fl_forget_confirm), { forget = null }) {
            forget = null
            model.run({ p -> docs.forget(uri); docs.locations().map { p(0); Location(it, runCatching { docs.root(it) }.getOrNull()) } },
                result = { state.locations = it })
        }
    }
}
