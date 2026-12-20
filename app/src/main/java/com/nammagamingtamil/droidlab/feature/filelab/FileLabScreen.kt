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
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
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
import com.nammagamingtamil.droidlab.core.designsystem.LabThemeTokens
import com.nammagamingtamil.droidlab.core.designsystem.moduleAccent
import com.nammagamingtamil.droidlab.core.designsystem.onModuleAccent

private enum class Section { Explorer, Archive, Apps, Inspection, Integrity }

@Composable internal fun FileLabScreen(model:FileLabModel, exit:()->Unit) {
    var page by rememberSaveable { mutableStateOf(Section.Explorer) }
    val task by model.task.collectAsStateWithLifecycle()
    val tokens=LabThemeTokens.current
    val scheme=MaterialTheme.colorScheme
    val holder=rememberSaveableStateHolder()
    fun go(next:Section) {
        model.clearMessage()
        page=next
    }
    val back:()->Unit={ if(page==Section.Explorer) exit() else go(Section.Explorer) }
    DisposableEffect(model) { onDispose { model.archives.large=false } }
    BackHandler { if(task.busy) model.cancel() else back() }
    MaterialTheme(colorScheme=scheme.copy(primary=moduleAccent(filelab,tokens.isDark),onPrimary=onModuleAccent(filelab,tokens.isDark))) {
        Surface(color=scheme.background,contentColor=scheme.onBackground) {
            Column(Modifier.fillMaxSize()) {
                if(task.busy) {
                    LinearProgressIndicator(Modifier.fillMaxWidth())
                    Row(Modifier.padding(start=16.dp),verticalAlignment=Alignment.CenterVertically) {
                        Text(if(task.cancelling) stringResource(R.string.fl_cancelling) else
                            stringResource(R.string.fl_processing,stringResource(task.operation),bytesLabel(task.bytes)),
                            Modifier.weight(1f),style=MaterialTheme.typography.bodySmall)
                        Tool(Icons.Default.Close,R.string.fl_cancel,!task.cancelling,model::cancel)
                    }
                }
                task.message?.let { msg ->
                    if(!task.busy) {
                        Row(Modifier.padding(start=16.dp),verticalAlignment=Alignment.CenterVertically) {
                            Text(stringResource(msg),Modifier.weight(1f),style=MaterialTheme.typography.bodyMedium)
                            Tool(Icons.Default.Close,R.string.fl_cancel,run=model::clearMessage)
                        }
                        if(msg==R.string.fl_done) LaunchedEffect(msg) { kotlinx.coroutines.delay(1800); model.clearMessage() }
                    }
                }
                Box(Modifier.weight(1f)) {
                    holder.SaveableStateProvider(page.name) {
                        when(page) {
                            Section.Explorer -> ExplorerScreen(model,task.busy,back,
                                { go(Section.Archive) },{ go(Section.Inspection) },
                                { model.apkState.inspected=null; go(Section.Apps) },{ go(Section.Integrity) })
                            Section.Archive -> ArchiveScreen(model,task.busy,back)
                            Section.Apps, Section.Inspection -> ApkScreen(model,task.busy,back,page==Section.Inspection)
                            Section.Integrity -> IntegrityScreen(model,task.busy,back)
                        }
                    }
                }
            }
        }
    }
}

@Composable internal fun FilePage(@StringRes title:Int,back:(()->Unit)?,busy:Boolean,content:LazyListScope.()->Unit) {
    Column {
        Bar(stringResource(title),{ if(!busy) back?.invoke() })
        LazyColumn(contentPadding=PaddingValues(16.dp),verticalArrangement=Arrangement.spacedBy(12.dp),content=content)
    }
}

@Composable internal fun FileAction(@StringRes label:Int,enabled:Boolean=true,action:()->Unit) {
    TextButton(action,enabled=enabled) { Text(stringResource(label)) }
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
    Row(Modifier.fillMaxWidth(),verticalAlignment=Alignment.CenterVertically) {
        SelectionContainer(Modifier.weight(1f)) { Text(hash,style=MaterialTheme.typography.bodySmall) }
        IconButton({ clipboard.setText(AnnotatedString(hash)) }) {
            CopyGlyph(stringResource(R.string.fl_copy_hash))
        }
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
    var show by remember { mutableStateOf(false) }
    if(show) Panel({show=false}) {
        Caption(stringResource(R.string.fl_destination))
        choices.forEach { (uri,folder) ->
            Line(folder.name,icon=LabIcons.Folder) {show=false; picked(uri)}
        }
        Rule()
        Entry(R.string.fl_other_folder,Icons.Default.Add) {show=false;systemPicker()}
    }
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

internal fun shareDocuments(context: Context, model: FileLabModel, docs: List<Doc>, open: Boolean = false, chooser: Boolean = true) {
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
    try { context.startActivity(if (chooser) Intent.createChooser(intent, null) else intent) }
    catch (_: android.content.ActivityNotFoundException) { model.message(R.string.fl_no_app) }
    catch (_: SecurityException) { model.message(R.string.fl_access_lost) }
}
