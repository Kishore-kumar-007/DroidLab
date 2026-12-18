package com.nammagamingtamil.droidlab.feature.filelab

import android.content.ClipData
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract.Document
import android.text.format.Formatter
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.designsystem.LabIcons
import com.nammagamingtamil.droidlab.core.designsystem.LabModuleTab
import com.nammagamingtamil.droidlab.core.designsystem.LabModuleTabBar
import com.nammagamingtamil.droidlab.core.designsystem.LabThemeTokens
import com.nammagamingtamil.droidlab.core.designsystem.moduleAccent
import com.nammagamingtamil.droidlab.core.designsystem.onModuleAccent

private enum class Section(@StringRes val label: Int) {
    Explorer(R.string.fl_explorer), Archives(R.string.fl_archives), Apk(R.string.fl_apk), Integrity(R.string.fl_integrity)
}

private val fileTabs = listOf(
    LabModuleTab(Section.Explorer, LabIcons.Folder, R.string.fl_explorer),
    LabModuleTab(Section.Archives, LabIcons.Archive, R.string.fl_archives),
    LabModuleTab(Section.Apk, LabIcons.FileLab, R.string.fl_apk),
    LabModuleTab(Section.Integrity, LabIcons.Shield, R.string.fl_integrity),
)

@Composable
internal fun FileLabScreen(model: FileLabModel) {
    var section by rememberSaveable { mutableStateOf(Section.Explorer) }
    val task by model.task.collectAsStateWithLifecycle()
    var fromExplorer by rememberSaveable { mutableStateOf(false) }
    val holder = rememberSaveableStateHolder()
    DisposableEffect(model) { onDispose { model.archives.large = false } }
    val back: () -> Unit = {
        section = Section.Explorer
        fromExplorer = false
    }
    BackHandler(section != Section.Explorer || fromExplorer) { if (task.busy) model.cancel() else back() }
    val tokens = LabThemeTokens.current
    val colors = MaterialTheme.colorScheme
    MaterialTheme(colorScheme = colors.copy(
        primary = moduleAccent(filelab, tokens.isDark),
        onPrimary = onModuleAccent(filelab, tokens.isDark),
    )) {
        Column(Modifier.fillMaxSize()) {
            LabModuleTabBar(
                module = filelab,
                tabs = remember(task.busy) { fileTabs.map { it.copy(enabled = !task.busy) } },
                selected = section,
                onSelect = { target ->
                    if (!task.busy) {
                        model.clearMessage()
                        fromExplorer = false
                        section = target
                    }
                },
            )
            if (task.busy) {
                Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(if (task.cancelling) stringResource(R.string.fl_cancelling)
                            else stringResource(R.string.fl_processing, stringResource(task.operation), bytesLabel(task.bytes)),
                            Modifier.weight(1f))
                        TextButton(model::cancel, enabled = !task.cancelling) { Text(stringResource(R.string.fl_cancel)) }
                    }
                }
            }
            task.message?.let {
                val message = it
                if (message != R.string.fl_done || !task.busy) {
                    Text(stringResource(message), Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 6.dp),
                        style = MaterialTheme.typography.bodyMedium)
                }
            }
            Box(Modifier.weight(1f).fillMaxWidth()) {
                holder.SaveableStateProvider(section.name) {
                    when (section) {
                        Section.Explorer -> ExplorerScreen(
                            model = model,
                            busy = task.busy,
                            back = null,
                            viewArchive = { fromExplorer = true; section = Section.Archives },
                            viewApk = { fromExplorer = true; section = Section.Apk },
                        )
                        Section.Archives -> ArchiveScreen(model, task.busy, if (fromExplorer) back else null, fromExplorer)
                        Section.Apk -> ApkScreen(model, task.busy, if (fromExplorer) back else null, fromExplorer)
                        Section.Integrity -> IntegrityScreen(model, task.busy, null)
                    }
                }
            }
        }
    }
}

@Composable
internal fun FilePage(@StringRes title: Int, back: (() -> Unit)?, busy: Boolean, @StringRes backLabel: Int = R.string.fl_filelab_home, content: LazyListScope.() -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(Modifier.widthIn(max = 760.dp).fillMaxWidth(),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                if (back != null) TextButton(back, enabled = !busy) { Text(stringResource(backLabel)) }
                Text(stringResource(title), Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineMedium)
            }
            content()
        }
    }
}

@Composable
internal fun FileAction(@StringRes label: Int, enabled: Boolean = true, action: () -> Unit) {
    OutlinedButton(action, enabled = enabled) { Text(stringResource(label)) }
}

@Composable
internal fun FileSearch(query: String, enabled: Boolean, change: (String) -> Unit) {
    OutlinedTextField(query, change, Modifier.fillMaxWidth(), enabled = enabled,
        label = { Text(stringResource(R.string.fl_search)) }, singleLine = true)
}

@Composable
internal fun bytesLabel(size: Long?): String = size?.let { Formatter.formatFileSize(LocalContext.current, it) }
    ?: stringResource(R.string.fl_unknown)

@Composable
internal fun NameDialog(@StringRes title: Int, initial: String, close: () -> Unit, save: (String) -> Unit) {
    var name by rememberSaveable(initial) { mutableStateOf(initial) }
    AlertDialog(onDismissRequest = close, title = { Text(stringResource(title)) },
        text = { OutlinedTextField(name, { name = it }, singleLine = true, isError = name.isNotEmpty() && !validName(name),
            label = { Text(stringResource(R.string.fl_name)) }) },
        confirmButton = { TextButton({ save(name) }, enabled = validName(name)) { Text(stringResource(R.string.fl_confirm)) } },
        dismissButton = { FileAction(R.string.fl_cancel, action = close) })
}

@Composable
internal fun ConfirmDialog(@StringRes title: Int, message: String, close: () -> Unit, confirm: () -> Unit) {
    AlertDialog(onDismissRequest = close, title = { Text(stringResource(title)) }, text = { Text(message) },
        confirmButton = { TextButton(confirm) { Text(stringResource(R.string.fl_confirm)) } },
        dismissButton = { FileAction(R.string.fl_cancel, action = close) })
}

@Composable
internal fun HashValue(hash: String) {
    val clipboard = LocalClipboardManager.current
    Column {
        SelectionContainer { Text(hash) }
        FileAction(R.string.fl_copy_hash) { clipboard.setText(AnnotatedString(hash)) }
    }
}

@Composable
internal fun treePicker(model: FileLabModel, picked: (Uri, Int) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        if (result.resultCode == android.app.Activity.RESULT_OK) {
            result.data?.let { intent -> intent.data?.let { picked(it, intent.flags) } }
        }
    }
    return {
        try { launcher.launch(Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)) }
        catch (_: android.content.ActivityNotFoundException) { model.message(R.string.fl_no_picker) }
    }
}

@Composable
internal fun destinationPicker(model: FileLabModel, picked: (Uri) -> Unit): () -> Unit {
    val systemPicker = treePicker(model) { uri, _ -> picked(uri) }
    var choices by remember { mutableStateOf<List<Pair<Uri, Doc>>>(emptyList()) }
    var show by rememberSaveable { mutableStateOf(false) }
    if (show) AlertDialog(
        onDismissRequest = { show = false },
        title = { Text(stringResource(R.string.fl_destination)) },
        text = {
            LazyColumn(Modifier.heightIn(max = 240.dp)) {
                items(choices, key = { it.first.toString() }) { (uri, doc) ->
                    TextButton({ show = false; picked(uri) }, modifier = Modifier.fillMaxWidth()) { Text(doc.name) }
                }
            }
        },
        confirmButton = { TextButton({ show = false; systemPicker() }) { Text(stringResource(R.string.fl_other_folder)) } },
        dismissButton = { TextButton({ show = false }) { Text(stringResource(R.string.fl_cancel)) } },
    )
    return {
        model.run({ progress ->
            model.documents.locations(writable = true).mapNotNull { uri ->
                progress(0)
                try {
                    val folder = model.documents.root(uri)
                    if (folder.supports(Document.FLAG_DIR_SUPPORTS_CREATE)) uri to folder else null
                } catch (_: java.io.IOException) { null } catch (_: SecurityException) { null }
            }
        }, result = {
            choices = it
            if (it.isEmpty()) systemPicker() else show = true
        })
    }
}

@Composable
internal fun documentPicker(model: FileLabModel, mime: Array<String>, picked: (Uri) -> Unit): () -> Unit {
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri -> uri?.let(picked) }
    return {
        try { launcher.launch(mime) }
        catch (_: android.content.ActivityNotFoundException) { model.message(R.string.fl_no_picker) }
    }
}

internal fun shareDocuments(context: Context, model: FileLabModel, docs: List<Doc>, open: Boolean = false) {
    if (docs.isEmpty()) return
    val uris = ArrayList(docs.map { it.uri })
    val type = docs.map { it.mime }.distinct().singleOrNull() ?: "*/*"
    val intent = when {
        open -> Intent(Intent.ACTION_VIEW).setDataAndType(uris.first(), type)
        uris.size == 1 -> Intent(Intent.ACTION_SEND).setType(type).putExtra(Intent.EXTRA_STREAM, uris.first())
        else -> Intent(Intent.ACTION_SEND_MULTIPLE).setType(type).putParcelableArrayListExtra(Intent.EXTRA_STREAM, uris)
    }
    intent.clipData = ClipData.newRawUri(null, uris.first()).apply { uris.drop(1).forEach { addItem(ClipData.Item(it)) } }
    intent.addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    try { context.startActivity(Intent.createChooser(intent, null)) }
    catch (_: android.content.ActivityNotFoundException) { model.message(R.string.fl_no_app) }
    catch (_: SecurityException) { model.message(R.string.fl_access_lost) }
}
