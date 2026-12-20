package com.nammagamingtamil.droidlab.feature.filelab

import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Alignment
import com.nammagamingtamil.droidlab.core.designsystem.LabIcons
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

@Composable internal fun ExternalZip(model:FileLabModel,busy:Boolean):()->Unit {
    val state=model.archives
    val docs=model.documents
    var naming by rememberSaveable { mutableStateOf(false) }
    var zipName by rememberSaveable { mutableStateOf("") }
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
            docs.write(docs.root(uri), name, "application/zip", checkpoint = { p(0) }) { writeZip(it, sources, p, model.views.value.first.level) }
        }, success = R.string.fl_done, result = { state.lastOutput = it })
        state.inputs = emptyList()
    }
    if (naming) NameDialog(R.string.fl_create_zip, "archive.zip", { naming = false; state.inputs = emptyList() }) {
        zipName = if (it.endsWith(".zip", true)) it else "$it.zip"
        naming = false
        createDestination()
    }
    val context=LocalContext.current
    state.lastOutput?.let { output ->
        Panel({state.lastOutput=null}) {
            PairLine(R.string.fl_name,output.name)
            Entry(R.string.fl_share_zip,Icons.Default.Share,!busy) {shareDocuments(context,model,listOf(output))}
        }
    }
    return {
        try { inputPicker.launch(arrayOf("*/*")) }
        catch (_:android.content.ActivityNotFoundException) { model.message(R.string.fl_no_picker) }
    }
}
@Composable internal fun ArchiveScreen(model:FileLabModel,busy:Boolean,back:()->Unit) {
    val state=model.archives
    val docs=model.documents
    val uri=state.archive
    if(uri==null) { LaunchedEffect(Unit) {back()}; return }
    val scope=rememberCoroutineScope()
    val context=LocalContext.current
    val title=state.title ?: stringResource(R.string.fb_archive)
    val parent=model.explorer.trail.lastOrNull()?.takeIf { model.explorer.entries.any { it.uri==uri } }
    val writable=parent?.supports(android.provider.DocumentsContract.Document.FLAG_DIR_SUPPORTS_CREATE)==true
    val nodes=remember(state.entries,state.directory) { archiveChildren(state.entries,state.directory) }
    var menu by remember {mutableStateOf(false)}
    var properties by remember {mutableStateOf(false)}
    var naming by rememberSaveable {mutableStateOf(false)}
    var target by remember {mutableStateOf<ArchiveNode?>(null)}
    var search by rememberSaveable {mutableStateOf<String?>(null)}
    val selected=state.selected
    fun up() {
        when {
            busy -> model.cancel()
            selected.isNotEmpty() -> state.selected=emptySet()
            search!=null -> search=null
            state.directory.isNotEmpty() -> state.directory=state.directory.substringBeforeLast('/',"")
            else -> back()
        }
    }
    BackHandler { up() }
    fun extract(destination:()->Doc, here:Boolean=false, name:String?=null) {
        menu=false
        val large=state.large
        model.run({p ->
            docs.extract(uri,destination(),selected.takeIf { it.isNotEmpty() },p,folderName=name,here=here,large=large)
            parent?.let(docs::children)
        },success=R.string.fl_done,operation=R.string.fl_extracting,result={ refreshed ->
            state.selected=emptySet()
            if(refreshed!=null && model.explorer.trail.lastOrNull()==parent) model.explorer.entries=refreshed
        })
    }
    val choose=destinationPicker(model) { dest -> extract({docs.root(dest)}) }
    fun preview(entry:ArchiveItem) {
        val large=state.large
        model.run({p->docs.previewEntry(uri,entry.name,p,large)},operation=R.string.fl_preparing_preview,
            result={ if(scope.isActive) shareDocuments(context,model,listOf(it),open=true) })
    }
    val path=state.directory.split('/').filter(String::isNotEmpty)
    val choices=remember(nodes,search) { nodes.filter {it.label.contains(search.orEmpty(),true)} }
    val holder=androidx.compose.runtime.saveable.rememberSaveableStateHolder()
    Column(Modifier.fillMaxSize()) {
        Bar(if(selected.isEmpty()) title else stringResource(R.string.fl_selected,selected.size),::up,selected.isNotEmpty(),
            if(selected.isEmpty()) search else null,{search=it}) {
            if(selected.isEmpty() && search==null) Tool(Icons.Default.Search,R.string.fl_search,!busy) {search=""}
            Tool(Icons.Default.MoreVert,R.string.fb_more,!busy) {menu=true}
        }
        PathBar(listOf(parent?.name ?: stringResource(R.string.fb_root),title)+path) { index ->
            if(!busy) {
                search=null
                if(index==0) back() else state.directory=path.take(index-1).joinToString("/")
            }
        }
        Box(Modifier.weight(1f)) {
            holder.SaveableStateProvider(state.directory) {
                LazyColumn {
                    item { Parent {if(!busy) {search=null;if(path.isEmpty()) back() else state.directory=path.dropLast(1).joinToString("/")}} }
                    if(choices.isEmpty()) item { Text(stringResource(R.string.fl_empty_archive_folder),Modifier.padding(18.dp)) }
                    items(choices,key={it.path}) { node ->
                        val entry=node.entry
                        fun enter() { state.directory=node.path; search=null }
                        fun toggle() {
                            if(entry==null) enter() else state.selected=node.select(selected,entry.name !in selected)
                        }
                        FileRow(node.label,if(entry==null) stringResource(R.string.fl_folder) else bytesLabel(entry.size.takeIf {it>=0}),
                            entry==null,entry?.name in selected,!busy,Layout.Compact,::toggle,{
                                when {
                                    entry==null -> enter()
                                    selected.isNotEmpty() -> toggle()
                                    previewable(entry) -> preview(entry)
                                    else -> target=node
                                }
                            },{target=node},::toggle)
                    }
                }
            }
        }
        Rule()
        Row(Modifier.fillMaxWidth().padding(horizontal=16.dp,vertical=8.dp),verticalAlignment=Alignment.CenterVertically) {
            Text(stringResource(R.string.fl_entries,state.entries.size),Modifier.weight(1f),color=MaterialTheme.colorScheme.onSurfaceVariant)
            Button(choose,enabled=!busy && state.entries.isNotEmpty(),shape=RoundedCornerShape(10.dp)) {
                Text(stringResource(if(selected.isEmpty()) R.string.fb_extract else R.string.fl_extract_selected))
            }
        }
    }
    if(menu) Panel({menu=false}) {
        if(parent!=null) {
            Entry(R.string.fl_extract_here,LabIcons.Folder,writable) {extract({parent},here=true)}
            Entry(R.string.fl_extract_named,Icons.Default.Add,writable) {menu=false;naming=true}
        }
        Entry(R.string.fl_extract_to,LabIcons.Link) {menu=false;choose()}
        Entry(R.string.fl2_all,Icons.Default.CheckCircle) {menu=false;state.selected=selected+choices.mapNotNull {it.entry?.name}}
        Rule()
        Entry(R.string.fl_test_archive,LabIcons.Shield) {
            menu=false
            val large=state.large
            model.run({p->docs.testArchive(uri,p,large)},success=R.string.fl_integrity_passed,operation=R.string.fl_testing)
        }
        Entry(R.string.fl2_properties,Icons.Default.Info) {menu=false;properties=true}
    }
    if(naming && parent!=null) NameDialog(R.string.fl_extract_named,title.substringBeforeLast('.').takeIf(::validName)?:"Archive",{naming=false}) {
        naming=false;extract({parent},name=it)
    }
    if(properties) Panel({properties=false}) {
        PairLine(R.string.fl_name,title)
        PairLine(R.string.fb_entries,state.entries.size.toString())
        PairLine(R.string.fb_size,bytesLabel(model.explorer.entries.firstOrNull {it.uri==uri}?.size))
    }
    target?.let { node ->
        Panel({target=null}) {
            PairLine(R.string.fb_path,node.path)
            node.entry?.let { entry ->
                PairLine(R.string.fb_size,bytesLabel(entry.size.takeIf {it>=0}))
                if(previewable(entry)) Entry(R.string.fl_preview,LabIcons.QuickAction) {target=null;preview(entry)}
                Entry(R.string.fb_select,Icons.Default.CheckCircle) {
                    state.selected=node.select(selected,entry.name !in selected);target=null
                }
            }
        }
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
