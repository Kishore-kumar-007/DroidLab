package com.nammagamingtamil.droidlab.feature.filelab

import android.net.Uri
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import android.provider.DocumentsContract.Document
import android.text.format.DateFormat
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.*
import androidx.compose.foundation.lazy.grid.*
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.ui.Alignment
import com.nammagamingtamil.droidlab.core.designsystem.LabIcons
import kotlinx.coroutines.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.nammagamingtamil.droidlab.R

internal data class Location(val uri: Uri, val doc: Doc?)

internal data class Staged(val source: Doc, val files: List<Doc>, val move: Boolean)
private fun canCut(doc: Doc) = doc.supports(Document.FLAG_SUPPORTS_MOVE) ||
    (!doc.directory && doc.supports(Document.FLAG_SUPPORTS_DELETE) && !doc.supports(Document.FLAG_VIRTUAL_DOCUMENT))

internal class ExplorerState {
    var firstVisit=true
    var clip by mutableStateOf<Staged?>(null)
    var recent by mutableStateOf<List<String>>(emptyList())
    val names = mutableStateMapOf<String,String>()
    val positions = object : LinkedHashMap<String,LazyGridState>(32,0.75f,true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String,LazyGridState>?) = size > 32
    }
    var locations by mutableStateOf<List<Location>>(emptyList())
    var trail by mutableStateOf<List<Doc>>(emptyList())
    var entries by mutableStateOf<List<Doc>>(emptyList())
    var selected by mutableStateOf<Set<Uri>>(emptySet())
    var detail by mutableStateOf<Doc?>(null)
}

private enum class Transfer { Copy, Move, Zip }

@OptIn(ExperimentalLayoutApi::class, ExperimentalMaterial3Api::class)
@Composable
internal fun ExplorerScreen(
    model: FileLabModel, busy: Boolean, back: (() -> Unit)?, viewArchive: () -> Unit, viewApk: () -> Unit, apps: () -> Unit, integrity: () -> Unit,
) {
    val state = model.explorer
    val docs = model.documents
    val context = LocalContext.current
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable { mutableStateOf("") }

    var transfer by rememberSaveable { mutableStateOf<Transfer?>(null) }
    var zipName by rememberSaveable { mutableStateOf("") }
    var askZip by rememberSaveable { mutableStateOf(false) }
    var newFolder by rememberSaveable { mutableStateOf(false) }
    var rename by rememberSaveable { mutableStateOf(false) }
    var delete by rememberSaveable { mutableStateOf(false) }
    var forget by rememberSaveable { mutableStateOf<Uri?>(null) }
    val current = state.trail.lastOrNull()
    val selected = remember(state.entries,state.selected) {
        if (state.selected.isEmpty()) emptyList() else state.entries.filter { it.uri in state.selected }
    }

    fun show(trail: List<Doc>) {
        searching=false
        if (trail.isEmpty()) {
            state.firstVisit=false
            state.trail = emptyList()
            state.entries = emptyList()
            state.selected = emptySet()
            state.detail = null
            query = ""
            model.clearMessage()
        } else model.run({ docs.children(trail.last()) }, result = {
            state.trail = trail
            state.entries = it
            state.selected = emptySet()
            state.detail = null
            query = ""
        })
    }

    fun loadLocations() {
        model.run({ p -> docs.locations().map { uri ->
            p(0)
            Location(uri, try { docs.root(uri) } catch (_: java.io.IOException) { null } catch (_: SecurityException) { null })
        } }, result = { places ->
            state.locations=places
            if(state.firstVisit) {
                state.firstVisit=false
                places.singleOrNull()?.doc?.let {show(listOf(it))}
            }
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
            if (action == Transfer.Zip) docs.createZip(files, folder, zipName, progress, model.views.value.first.level)
            else if (action == Transfer.Move && current != null) docs.move(files, current, folder, progress)
            else docs.copy(files, folder, progress)
            current?.let(docs::children).orEmpty()
        }, success = R.string.fl_done, result = { refreshAfter(state.trail, it) })
        transfer = null
    }

    var namedExtraction by rememberSaveable { mutableStateOf(false) }
    fun extract(archive: Doc, target: () -> Doc, name: String? = null, here: Boolean = false) {
        val parent = current ?: return
        val trail = state.trail
        val large = model.archives.large
        model.run({ p ->
            docs.extract(archive.uri, target(), null, p, folderName = name, here = here, large = large)
            docs.children(parent)
        }, success = R.string.fl_done, operation = R.string.fl_extracting,
            result = { refreshAfter(trail, it) })
    }

    val extractDestination = destinationPicker(model) { uri ->
        state.detail?.let { archive -> extract(archive, { docs.root(uri) }) }
    }

    val extractionSource = state.detail
    if (namedExtraction && extractionSource != null && current != null) {
        val stem = extractionSource.name.substringBeforeLast('.').takeIf(::validName) ?: "Archive"
        NameDialog(R.string.fl_extract_named, stem, { namedExtraction = false }) { name ->
            namedExtraction = false
            extract(extractionSource, { current }, name = name)
        }
    }

    val settings by model.views.collectAsStateWithLifecycle()
    val (view, favorites) = settings
    var viewsOpen by rememberSaveable { mutableStateOf(false) }

    var menu by remember { mutableStateOf(false) }
    var emptyFile by rememberSaveable { mutableStateOf(false) }
    val entries = state.entries
    val path = remember(state.trail) { trailKey(state.trail) }
    val visible by key(path,query,view) {
        produceState<List<Doc>?>(null, entries) {
            value = null
            val text = query
            if (text.isNotEmpty()) delay(120)
            value = withContext(Dispatchers.Default) { order(entries,text,view) { ensureActive() } }
        }
    }
    val rows = visible.orEmpty()
    val ready = !busy && visible != null
    fun select(doc: Doc) {
        state.selected = if (doc.uri in state.selected) state.selected - doc.uri else state.selected + doc.uri
    }
    fun inspect(doc: Doc) {
        model.run({ p -> model.apk.inspect(doc.uri,p) }, ioError=R.string.fl_bad_apk,
            operation=R.string.fl_inspecting_apk, result={ model.apkState.inspected=it; viewApk() })
    }
    fun activate(doc: Doc) {
        when {
            state.selected.isNotEmpty() -> select(doc)
            doc.directory -> if (state.trail.none { it.uri == doc.uri }) show(state.trail + doc) else model.message(R.string.fl_io_error)
            doc.supports(Document.FLAG_VIRTUAL_DOCUMENT) -> state.detail = doc
            archiveCandidate(doc) -> model.browse(doc.uri,doc.name,viewArchive)
            apkCandidate(doc) -> inspect(doc)
            else -> shareDocuments(context,model,listOf(doc),open=true,chooser=false)
        }
    }
    fun stage(files: List<Doc>, moving: Boolean) {
        if (current == null) return
        state.clip = Staged(current,files,moving)
        state.selected = emptySet()
        state.detail = null
    }
    fun shortcut(key: String) {
        model.run({
            val trail = docs.resolveTrail(key)
            trail to docs.children(trail.last())
        },result={ refreshAfter(it.first,it.second) })
    }
    fun up() {
        when {
            state.detail != null -> state.detail = null
            state.selected.isNotEmpty() -> state.selected = emptySet()
            searching -> { searching=false; query="" }
            current != null -> show(state.trail.dropLast(1))
            state.clip != null -> state.clip=null
            else -> back?.invoke()
        }
    }
    BackHandler(busy || current != null || state.clip != null || state.detail != null) {
        if (busy) model.cancel() else up()
    }
    LaunchedEffect(path) {
        if (current == null) {
            if (!busy) loadLocations()
        } else {
            state.names.keys.toList().filter { it !in state.recent && it !in favorites }.forEach { state.names.remove(it) }
            state.names[path]=state.trail.joinToString(" / ") { it.name }
            state.recent = (listOf(path) + state.recent).distinct().take(8)
        }
    }
    LifecycleEventEffect(androidx.lifecycle.Lifecycle.Event.ON_RESUME) {
        if (current != null && !model.task.value.busy) {
            model.checkFolder(current)
        }
    }
    if (viewsOpen) ViewDialog(view,{ viewsOpen=false }) { next ->
        state.selected=emptySet()
        model.preference { update(next) }
    }
    LaunchedEffect(current,favorites,state.locations) {
        if (current == null) favorites.forEach { key ->
            val label = withContext(Dispatchers.IO) {
                try { docs.resolveTrail(key).joinToString(" / ") { it.name } } catch (_: Exception) { null }
            }
            state.names[key]=label ?: context.getString(R.string.fl2_missing)
        }
    }
    val writable = current?.supports(Document.FLAG_DIR_SUPPORTS_CREATE) == true
    val clipboard = state.clip
    var create by remember { mutableStateOf(false) }
    var settingsOpen by remember { mutableStateOf(false) }
    var properties by remember { mutableStateOf(false) }
    val archivePicker=documentPicker(model,arrayOf("*/*")) { uri -> model.browse(uri,null,viewArchive) }
    val zipPicker=ExternalZip(model,busy)
    val apkPicker=documentPicker(model,arrayOf("*/*")) { uri ->
        model.run({ p -> model.apk.inspect(uri,p) },ioError=R.string.fl_bad_apk,result={
            model.apkState.inspected=it
            viewApk()
        })
    }
    fun navigate(action:()->Unit) { menu=false; state.detail=null; action() }
    fun options(doc:Doc) { properties=false; state.detail=doc }
    fun paste(folder:Doc,clip:Staged) {
        val trail=state.trail
        state.clip=null
        model.run({ p ->
            if(clip.move) docs.move(clip.files,clip.source,folder,p) else docs.copy(clip.files,folder,p)
            docs.children(folder)
        },success=R.string.fl_done,result={refreshAfter(trail,it)})
    }
    val choosing=selected.isNotEmpty()
    Column(Modifier.fillMaxSize()) {
        if(choosing) {
            Bar(stringResource(R.string.fl_selected,selected.size),{state.selected=emptySet()},selected=true) {
                IconButton({stage(selected,false)},enabled=!busy) { CopyGlyph(stringResource(R.string.fl2_copy)) }
                TextButton({stage(selected,true)},enabled=!busy && selected.all(::canCut)) { Text(stringResource(R.string.fl2_cut)) }
                Tool(Icons.Default.MoreVert,R.string.fb_more,!busy) { menu=true }
            }
        } else {
            Bar(current?.name ?: stringResource(R.string.fb_storage),{if(busy) model.cancel() else up()},
                query=if(searching && current!=null) query else null,edit={query=it}) {
                if(current!=null && !searching) {
                    Tool(Icons.Default.Search,R.string.fl_search,!busy) { searching=true }
                    Tool(LabIcons.Tune,R.string.fl2_view,!busy) { viewsOpen=true }
                }
                Tool(Icons.Default.MoreVert,R.string.fb_more,!busy) { menu=true }
            }
        }
        if(current==null) {
            Rule()
            val roots=state.locations.mapNotNull { it.doc?.uri?.toString() }.toSet()
            LazyColumn {
                item { Caption(stringResource(R.string.fb_folders)) }
                items(state.locations,key={it.uri.toString()}) { location ->
                    val doc=location.doc
                    Line(doc?.name ?: stringResource(R.string.fl_unavailable_location),icon=LabIcons.Folder,
                        enabled=doc!=null && !busy,end={
                            Tool(Icons.Default.Close,R.string.fl_forget,!busy) {forget=location.uri}
                        }) { doc?.let {show(listOf(it))} }
                }
                item {
                    if(state.locations.isEmpty() && !busy) Text(stringResource(R.string.fb_storageinfo),Modifier.padding(18.dp))
                    Entry(R.string.fl_add_location,Icons.Default.Add,!busy,addLocation)
                    Rule()
                }
                fun androidx.compose.foundation.lazy.LazyListScope.shortcuts(title:Int,keys:Collection<String>) {
                    if(keys.isEmpty()) return
                    item { Caption(stringResource(title)) }
                    items(keys.toList(),key={"$title:$it"}) { key ->
                        val valid=key.substringBefore('\n') in roots
                        Line(if(valid) state.names[key] ?: stringResource(R.string.fl2_favorite) else stringResource(R.string.fl2_missing),
                            icon=if(key in favorites) Icons.Default.Star else LabIcons.History,enabled=valid && !busy,
                            end={ if(key in favorites) Tool(Icons.Default.Close,R.string.fb_unpin) {model.preference {toggle(key)}} }) {shortcut(key)}
                    }
                }
                shortcuts(R.string.fb_favorite,favorites)
                shortcuts(R.string.fb_recent,state.recent.filter { it !in favorites && it.substringBefore('\n') in roots })
                item {
                    Rule()
                    Entry(R.string.fb_apps,LabIcons.Devices,!busy,apps)
                    Entry(R.string.fb_settings,Icons.Default.Settings,!busy) {settingsOpen=true}
                }
            }
        } else {
            PathBar(listOf(stringResource(R.string.fb_storage))+state.trail.map { it.name }) { i ->
                if(!busy && i<state.trail.size) show(state.trail.take(i))
            }
            Box(Modifier.weight(1f)) {
                val list=remember(path) { state.positions.getOrPut(path) { LazyGridState() } }
                LaunchedEffect(query,view.sort,view.reverse) { if(query.isNotEmpty()) list.scrollToItem(0) }
                if(visible==null) LinearProgressIndicator(Modifier.fillMaxWidth())
                else LazyVerticalGrid(if(view.layout==Layout.Grid) GridCells.Adaptive(142.dp) else GridCells.Fixed(1),
                    state=list,contentPadding=PaddingValues(bottom=86.dp)) {
                    if(!searching) item(span={ GridItemSpan(maxLineSpan) }) {
                        Parent { if(!busy) show(state.trail.dropLast(1)) }
                    }
                    if(rows.isEmpty() && !busy) item(span={ GridItemSpan(maxLineSpan) }) {
                        Text(stringResource(if(searching) R.string.fl_no_files else R.string.fb_empty),Modifier.padding(20.dp))
                    }
                    items(rows,key={it.uri.toString()}) { doc ->
                        ExplorerTile(doc,model.previews,view,doc.uri in state.selected,ready,
                            {select(doc)},{activate(doc)},{if(choosing) select(doc) else options(doc)},
                            {if(choosing) select(doc) else options(doc)})
                    }
                }
                if(!busy && !choosing && !searching && writable && clipboard==null) {
                    FloatingActionButton({create=true},Modifier.align(Alignment.BottomEnd).padding(18.dp),
                        shape=androidx.compose.foundation.shape.CircleShape,containerColor=MaterialTheme.colorScheme.primary) {
                        Icon(Icons.Default.Add,stringResource(R.string.fb_new))
                    }
                }
            }
            if(clipboard!=null && !busy && !choosing) {
                Rule()
                Row(Modifier.fillMaxWidth().padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically) {
                    Tool(Icons.Default.Close,R.string.fl_cancel) { state.clip=null }
                    Text(stringResource(if(clipboard.move) R.string.fl2_moving else R.string.fl2_copying,
                        clipboard.files.size,clipboard.source.name),Modifier.weight(1f),maxLines=2,
                        overflow=androidx.compose.ui.text.style.TextOverflow.Ellipsis)
                    TextButton({paste(current,clipboard)},enabled=writable && (!clipboard.move || current.uri!=clipboard.source.uri)) {
                        Text(stringResource(R.string.fb_paste))
                    }
                }
            }
        }
    }
    if(create) Panel({create=false}) {
        Entry(R.string.fl_new_folder,LabIcons.Folder) { create=false; newFolder=true }
        Entry(R.string.fl2_newfile,LabIcons.Rules) { create=false; emptyFile=true }
        Entry(R.string.fb_newzip,LabIcons.Archive) { create=false; zipPicker() }
    }
    if(menu) Panel({menu=false}) {
        if(choosing) {
            Entry(R.string.fl2_all,Icons.Default.CheckCircle) {menu=false; state.selected=rows.mapTo(hashSetOf()) {it.uri}}
            if(selected.size==1 && selected.first().supports(Document.FLAG_SUPPORTS_RENAME))
                Entry(R.string.fl_rename,Icons.Default.Edit) {menu=false; rename=true}
            Entry(R.string.fl_create_zip,LabIcons.Archive) {menu=false; askZip=true}
            if(selected.none {it.directory || it.supports(Document.FLAG_VIRTUAL_DOCUMENT)})
                Entry(R.string.fl_share,Icons.Default.Share) {menu=false; shareDocuments(context,model,selected)}
            Entry(R.string.fl_copy_items,LabIcons.Folder) {menu=false; transfer=Transfer.Copy; destination()}
            Entry(R.string.fl_move,LabIcons.Link,selected.all(::canCut)) {menu=false; transfer=Transfer.Move; destination()}
            Entry(R.string.fl_delete,Icons.Default.Delete,selected.all {it.supports(Document.FLAG_SUPPORTS_DELETE)}) {menu=false; delete=true}
        } else {
            if(current!=null) {
                Entry(R.string.fb_storage,LabIcons.Folder) {menu=false; show(emptyList())}
                Entry(if(path in favorites) R.string.fb_unpin else R.string.fb_pinned,Icons.Default.Star) {
                    menu=false; model.preference {toggle(path)}
                }
                Entry(R.string.fl2_all,Icons.Default.CheckCircle,ready && rows.isNotEmpty()) {
                    menu=false; state.selected=rows.mapTo(hashSetOf()) {it.uri}
                }
            }
            Entry(R.string.fl_refresh,Icons.Default.Refresh) {menu=false; model.previews.clear(); if(current==null) loadLocations() else show(state.trail)}
            Rule()
            Entry(R.string.fb_apps,LabIcons.Devices) {navigate(apps)}
            Entry(R.string.fl_open_apk,LabIcons.FileLab) {navigate(apkPicker)}
            Entry(R.string.fl_open_archive,LabIcons.Archive) {navigate(archivePicker)}
            Entry(R.string.fb_newzip,Icons.Default.Add) {navigate(zipPicker)}
            Entry(R.string.fb_verify,LabIcons.Shield) {navigate(integrity)}
            Entry(R.string.fb_settings,Icons.Default.Settings) {menu=false; settingsOpen=true}
        }
    }
    if(settingsOpen) Panel({settingsOpen=false}) {
        Caption(stringResource(R.string.fb_settings))
        Entry(R.string.fl2_view,LabIcons.Tune) {settingsOpen=false; viewsOpen=true}
        ArchiveLimitsButton(model.archives,busy)
        Text(stringResource(R.string.fl2_collision),Modifier.padding(18.dp),style=MaterialTheme.typography.bodySmall)
    }
    val item=state.detail
    if(item!=null && current!=null && !busy) Panel({state.detail=null}) {
        Row(Modifier.padding(horizontal=18.dp,vertical=10.dp),verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(14.dp)) {
            FileGlyph(item.name,item.directory)
            Text(item.name,style=MaterialTheme.typography.titleMedium)
        }
        Rule()
        val readable=!item.directory && !item.supports(Document.FLAG_VIRTUAL_DOCUMENT)
        if(properties) {
            PairLine(R.string.fb_type,item.mime)
            if(!item.directory) PairLine(R.string.fb_size,bytesLabel(item.size))
            PairLine(R.string.fb_date,item.modified?.let {DateFormat.getMediumDateFormat(context).format(java.util.Date(it))} ?: stringResource(R.string.fl_unknown))
            PairLine(R.string.fb_path,state.trail.joinToString(" / ") {it.name})
            if(readable && item.mime.startsWith("text/")) {
                val snippet by produceState<String?>(null,item) {
                    value=withContext(Dispatchers.IO) {
                        try { docs.input(item.uri).use { stream ->
                            val buffer=ByteArray(512)
                            String(buffer,0,stream.read(buffer).coerceAtLeast(0),Charsets.UTF_8)
                        } } catch(_:Exception) { null }
                    }
                }
                snippet?.let { PairLine(R.string.fb_read,it) }
            }
            if(readable) Entry(R.string.fb_verify,LabIcons.Shield) {
                state.detail=null
                model.run({p->hash(docs.input(item.uri),p)},result={
                    model.integrity.first=HashedFile(item.name,it); model.integrity.second=null; integrity()
                })
            }
        } else {
            if(readable && archiveCandidate(item)) {
                Entry(R.string.fl_view_archive,LabIcons.Archive) {state.detail=null; model.browse(item.uri,item.name,viewArchive)}
                Entry(R.string.fl_extract_here,LabIcons.Folder,writable) {extract(item,{current},here=true)}
                Entry(R.string.fl_extract_named,Icons.Default.Add,writable) {namedExtraction=true}
                Entry(R.string.fl_extract_to,LabIcons.Link,true,extractDestination)
                Rule()
            } else if(readable && apkCandidate(item)) {
                Entry(R.string.fl_inspect_apk,LabIcons.FileLab) {state.detail=null; inspect(item)}
            }
            Entry(R.string.fb_select,Icons.Default.CheckCircle) {state.detail=null; select(item)}
            Line(stringResource(R.string.fl2_copy),glyph={CopyGlyph("")}) {stage(listOf(item),false)}
            Line(stringResource(R.string.fl2_cut),enabled=canCut(item),glyph={CutGlyph()}) {stage(listOf(item),true)}
            if(readable) {
                Entry(R.string.fl_share,Icons.Default.Share) {navigate {shareDocuments(context,model,listOf(item))}}
                Entry(R.string.fl2_openwith,LabIcons.QuickAction) {navigate {shareDocuments(context,model,listOf(item),open=true)}}
            }
            Entry(R.string.fl_rename,Icons.Default.Edit,item.supports(Document.FLAG_SUPPORTS_RENAME)) {rename=true}
            Entry(R.string.fl_create_zip,LabIcons.Archive) {state.selected=setOf(item.uri);state.detail=null;askZip=true}
            Entry(R.string.fl2_properties,Icons.Default.Info) {properties=true}
            Entry(R.string.fl_delete,Icons.Default.Delete,item.supports(Document.FLAG_SUPPORTS_DELETE)) {
                state.selected=setOf(item.uri);state.detail=null;delete=true
            }
        }
    }
    if (emptyFile && current != null) NameDialog(R.string.fl2_newfile,"",{emptyFile=false}) { name ->
        emptyFile=false
        model.run({
            val mime=android.webkit.MimeTypeMap.getSingleton().getMimeTypeFromExtension(name.substringAfterLast('.', "").lowercase())
            docs.write(current,name,mime ?: "application/octet-stream",keepBoth=false) {}
            docs.children(current)
        },success=R.string.fl_done,result={refreshAfter(state.trail,it)})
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
            val root = state.locations.firstOrNull { it.uri == uri }?.doc?.uri?.toString()
            model.previews.clear()
            state.clip=null
            if (root != null) {
                model.preference { forget(root) }
                state.recent=state.recent.filterNot { it.substringBefore('\n') == root }
                state.names.keys.toList().filter { it.substringBefore('\n') == root }.forEach { state.names.remove(it) }
            }
            model.run({ p -> docs.forget(uri); docs.locations().map { p(0); Location(it, runCatching { docs.root(it) }.getOrNull()) } },
                result = { state.locations = it })
        }
    }
}

internal fun apkCandidate(doc: Doc): Boolean =
    doc.name.endsWith(".apk", true) || doc.mime == ApkLens.APK_MIME

// This identifies likely actions. The archive reader checks the actual file format.
internal fun archiveCandidate(doc: Doc): Boolean {
    if (apkCandidate(doc) || doc.directory) return false
    val name = nameKey(doc.name)
    return listOf(".zip", ".rar", ".tar", ".tar.gz", ".tgz").any(name::endsWith) ||
        doc.mime in setOf("application/zip", "application/x-zip-compressed", "application/vnd.rar",
            "application/x-rar-compressed", "application/x-rar", "application/x-tar",
            "application/x-compressed-tar")
}
