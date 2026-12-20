package com.nammagamingtamil.droidlab.feature.filelab

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.*
import androidx.compose.foundation.shape.*
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.*
import com.nammagamingtamil.droidlab.R
import com.nammagamingtamil.droidlab.core.designsystem.LabIcons
import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

internal class ApkState {
    var listed by mutableStateOf<List<AppRow>?>(null)
    var inspected by mutableStateOf<ApkInfo?>(null)
    var selected by mutableStateOf<Set<String>>(emptySet())
    var outputs by mutableStateOf<List<Doc>>(emptyList())
}

@OptIn(ExperimentalFoundationApi::class)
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

    var menu by remember { mutableStateOf(false) }
    var searching by rememberSaveable { mutableStateOf(false) }
    var group by rememberSaveable(info?.app?.packageName) { mutableIntStateOf(0) }
    var part by rememberSaveable(info?.app?.packageName) { mutableIntStateOf(-1) }
    val list=rememberLazyListState()
    fun up() {
        when {
            busy -> model.cancel()
            part>=0 -> part=-1
            group!=0 -> group=0
            fromExplorer -> back?.invoke()
            info!=null -> state.inspected=null
            selecting -> {selecting=false;state.selected=emptySet()}
            searching -> {searching=false;query=""}
            else -> back?.invoke()
        }
    }
    BackHandler { up() }
    LaunchedEffect(info) { if(info==null && state.listed==null && !busy) load() }
    fun export(base:Boolean=false,multiple:Boolean=false) {
        baseOnly=base
        useSelection=multiple
        menu=false
        destination()
    }
    val outputs=state.outputs
    if(outputs.isNotEmpty()) Panel({state.outputs=emptyList()}) {
        Caption(stringResource(R.string.fl_exports,outputs.size))
        outputs.forEach { file ->
            Line(file.name,icon=LabIcons.FileLab) {shareDocuments(context,model,listOf(file),open=true)}
        }
        Entry(R.string.fl_share_exports,Icons.Default.Share) {shareDocuments(context,model,outputs)}
    }
    if(info==null) {
        val visible=remember(state.listed,query,byPackage) {
            state.listed.orEmpty().filter {it.label.contains(query,true) || it.packageName.contains(query,true)}
                .sortedWith(compareBy<AppRow> {nameKey(if(byPackage) it.packageName else it.label)}.thenBy {it.packageName})
        }
        Column {
            Bar(if(selecting) stringResource(R.string.fl_selected,state.selected.size) else stringResource(R.string.fb_apps),
                ::up,selecting,if(searching && !selecting) query else null,{query=it}) {
                if(selecting) {
                    TextButton({export(multiple=true)},enabled=!busy && state.selected.isNotEmpty()) {Text(stringResource(R.string.fb_export))}
                } else if(!searching) Tool(Icons.Default.Search,R.string.fl_search,!busy) {searching=true}
                Tool(Icons.Default.MoreVert,R.string.fb_more,!busy) {menu=true}
            }
            Rule()
            LazyColumn(state=list) {
                if(visible.isEmpty() && !busy) item {Text(stringResource(R.string.fl_no_apps),Modifier.padding(16.dp))}
                items(visible,key={it.packageName}) {app ->
                    val icon by produceState<Bitmap?>(null,app.packageName) {
                        value=withContext(Dispatchers.IO) {model.apk.icon(app.packageName)}
                    }
                    val checked=app.packageName in state.selected
                    fun toggle() {
                        selecting=true
                        state.selected=if(checked) state.selected-app.packageName else state.selected+app.packageName
                        if(state.selected.isEmpty()) selecting=false
                    }
                    Row(Modifier.fillMaxWidth().background(if(checked) MaterialTheme.colorScheme.primary.copy(alpha=.12f) else Color.Transparent)
                        .combinedClickable(enabled=!busy,onLongClick=::toggle,onClick={
                            if(selecting) toggle() else model.run({model.apk.inspect(app.packageName,it)},result={state.inspected=it})
                        }).heightIn(min=64.dp).padding(start=8.dp,end=16.dp),verticalAlignment=Alignment.CenterVertically) {
                        Box(Modifier.size(52.dp).clickable(enabled=!busy,onClick=::toggle),contentAlignment=Alignment.Center) {
                            val bitmap=icon
                            if(checked) Icon(Icons.Default.CheckCircle,stringResource(R.string.fl_clear),tint=MaterialTheme.colorScheme.primary)
                            else if(bitmap!=null) Image(bitmap.asImageBitmap(),stringResource(R.string.fl_select_named,app.label),Modifier.size(36.dp))
                            else FileGlyph("base.apk")
                        }
                        Column(Modifier.weight(1f).padding(6.dp)) {
                            Text(app.label,maxLines=1,overflow=TextOverflow.Ellipsis,fontSize=15.sp,fontWeight=FontWeight.Medium)
                            Text(app.packageName,maxLines=1,overflow=TextOverflow.Ellipsis,style=MaterialTheme.typography.bodySmall,
                                color=MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        app.version?.substringBefore(' ')?.takeIf { it.length<=12 }?.let {Text(it,Modifier.widthIn(max=96.dp),style=MaterialTheme.typography.labelSmall,
                            maxLines=1,overflow=TextOverflow.Ellipsis,color=MaterialTheme.colorScheme.onSurfaceVariant)}
                    }
                    Rule(66)
                }
            }
        }
        if(menu) Panel({menu=false}) {
            Entry(R.string.fl_open_apk,LabIcons.FileLab) {menu=false;external()}
            Entry(R.string.fl_refresh,Icons.Default.Refresh) {menu=false;load()}
            Entry(if(selecting) R.string.fl_clear_selection else R.string.fl_select_apps,Icons.Default.CheckCircle) {
                menu=false;selecting=!selecting;state.selected=emptySet()
            }
            Line(stringResource(R.string.fl_sort,stringResource(if(byPackage) R.string.fl_sort_name else R.string.fl_package)),icon=LabIcons.Tune) {
                menu=false;byPackage=!byPackage
            }
            Text(stringResource(R.string.fl_visibility),Modifier.padding(18.dp),style=MaterialTheme.typography.bodySmall)
        }
        return
    }
    val file=info.files.getOrNull(part)
    val unknown=stringResource(R.string.fl_unknown)
    val sections=listOf(R.string.fl_apk,R.string.fb_details,R.string.fb_permissions,R.string.fb_files,
        R.string.fb_libraries,R.string.fl_signing,R.string.fb_checksums)
    val icons=listOf(LabIcons.FileLab,Icons.Default.Info,LabIcons.Shield,LabIcons.Folder,LabIcons.Rules,LabIcons.CheckCircle,LabIcons.Link)
    val original=info.original?.let {Doc(it,info.app.label,ApkLens.APK_MIME,info.files.firstOrNull()?.size,null,0)}
    val total=bytesLabel(if(info.files.any {it.size==null}) null else info.files.sumOf {it.size?:0L})
    Column {
        Bar(if(file!=null) stringResource(R.string.fb_meta) else stringResource(sections[group]),::up) {
            if(group==0 && info.files.size>1) Tool(Icons.Default.MoreVert,R.string.fb_more,!busy) {menu=true}
        }
        Rule()
        key(group,part) {
            LazyColumn(contentPadding=PaddingValues(bottom=28.dp)) {
                when {
                    file!=null -> {
                        item {
                            Line(file.name,bytesLabel(file.size),LabIcons.FileLab)
                            if(part>0) info.splitNames?.getOrNull(part-1)?.let {PairLine(R.string.fl_name,it)}
                            Rule()
                            val digest=file.sha256
                            if(digest!=null) {
                                Caption(stringResource(R.string.fl_sha256))
                                Box(Modifier.padding(horizontal=18.dp)) {HashValue(digest)}
                            } else if(info.installed) {
                                Entry(R.string.fb_show,LabIcons.Shield,!busy) {
                                    val index=part
                                    model.run({p->model.apk.checksum(info,index,p)},result={value->
                                        state.inspected=info.copy(files=info.files.mapIndexed {i,f->if(i==index) f.copy(sha256=value) else f})
                                    })
                                }
                            } else PairLine(R.string.fl_sha256,unknown)
                        }
                        nativeRows(file)
                    }
                    group==0 -> {
                        item {
                            Row(Modifier.fillMaxWidth().padding(18.dp),verticalAlignment=Alignment.CenterVertically,
                                horizontalArrangement=Arrangement.spacedBy(16.dp)) {
                                info.icon?.let { Image(it.asImageBitmap(),null,Modifier.size(58.dp)) } ?: FileGlyph("base.apk")
                                Column(Modifier.weight(1f)) {
                                    Text(info.app.label,style=MaterialTheme.typography.titleLarge,fontWeight=FontWeight.SemiBold)
                                    if(info.app.label!=info.app.packageName) Text(info.app.packageName,style=MaterialTheme.typography.bodySmall,
                                        color=MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                            PairLine(R.string.fb_version,info.version ?: unknown)
                            PairLine(R.string.fb_size,total)
                            PairLine(R.string.fb_parts,info.splitNames?.size?.toString() ?: unknown)
                            Row(Modifier.padding(horizontal=18.dp,vertical=10.dp),horizontalArrangement=Arrangement.spacedBy(12.dp)) {
                                if(info.installed) Button({export()},Modifier.weight(1f),enabled=!busy,shape=RoundedCornerShape(10.dp)) {
                                    Text(stringResource(if(info.files.size>1) R.string.fb_full else R.string.fl_export_base))
                                }
                                if(original!=null) {
                                    Button({shareDocuments(context,model,listOf(original))},enabled=!busy,shape=RoundedCornerShape(10.dp)) {
                                        Icon(Icons.Default.Share,null,Modifier.size(18.dp)); Spacer(Modifier.width(8.dp)); Text(stringResource(R.string.fl_share))
                                    }
                                    TextButton({shareDocuments(context,model,listOf(original),open=true)},enabled=!busy) {
                                        Text(stringResource(R.string.fl2_openwith))
                                    }
                                }
                            }
                            Rule()
                        }
                        items((1..6).toList()) {i->
                            Line(stringResource(sections[i]),icon=icons[i],end={
                                Row(verticalAlignment=Alignment.CenterVertically) {
                                    if(i==2 || i==3) Text((if(i==2) info.permissions.size else info.files.size).toString(),
                                        modifier=Modifier.padding(end=8.dp),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
                                    Icon(LabIcons.ChevronRight,null,Modifier.size(20.dp))
                                }
                            }) {group=i}
                            Rule(56)
                        }
                        item {Text(stringResource(if(info.installed) R.string.fl_export_context else R.string.fl_external_apk),
                            Modifier.padding(18.dp),style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)}
                    }
                    group==1 -> {
                        item {
                            PairLine(R.string.fb_package,info.app.packageName)
                            PairLine(R.string.fb_version,stringResource(R.string.fl_version,info.version ?: unknown,info.versionCode))
                            Line(stringResource(R.string.fl_sdk,info.minSdk?.toString()?:unknown,info.targetSdk?.toString()?:unknown))
                            Caption(stringResource(R.string.fl_components))
                            if(info.components.isEmpty()) Line(stringResource(R.string.fl_none_reported))
                        }
                        items(info.components) {Line(it.name,stringResource(it.kind))}
                    }
                    group==2 -> {
                        if(info.permissions.isEmpty()) item {Line(stringResource(R.string.fl_none))}
                        items(info.permissions) { permission ->
                            Line(permission.name,stringResource(when(permission.granted) {
                                true->R.string.fl_granted
                                false->R.string.fl_denied
                                null->R.string.fl_unknown
                            }))
                            Rule(18)
                        }
                    }
                    group==5 -> {
                        if(info.signers.isNullOrEmpty()) item {Line(if(info.signers==null) unknown else stringResource(R.string.fl_none))}
                        items(info.signers.orEmpty()) { signer ->
                            Caption(stringResource(if(signer.current) R.string.fl_current_signer else R.string.fl_past_signer))
                            Line(stringResource(R.string.fl_subject,signer.subject?:unknown))
                            Line(stringResource(R.string.fl_issuer,signer.issuer?:unknown))
                            Box(Modifier.padding(horizontal=18.dp)) {HashValue(signer.fingerprint)}
                        }
                    }
                    else -> {
                        itemsIndexed(info.files) { index,apk ->
                            val count=apk.libraries?.values?.sumOf {it.size}
                            val label=if(index==0) apk.name else info.splitNames?.getOrNull(index-1) ?: apk.name
                            Line(label,if(group==4) count?.let {stringResource(R.string.fb_count,it)} ?: unknown else bytesLabel(apk.size),
                                LabIcons.FileLab,end={Icon(LabIcons.ChevronRight,null,Modifier.size(18.dp))}) {part=index}
                            Rule(56)
                        }
                    }
                }
            }
        }
    }
    if(menu) Panel({menu=false}) {
        Entry(R.string.fl_export_split,LabIcons.Archive,!busy) {export()}
        Entry(R.string.fl_export_base_only,LabIcons.FileLab,!busy) {export(true)}
    }
}

private fun LazyListScope.nativeRows(file:ApkFile) {
    item {
        Caption(stringResource(R.string.fb_libraries))
        if(file.libraries.isNullOrEmpty()) Line(stringResource(if(file.libraries==null) R.string.fl_unknown else R.string.fl_none))
    }
    file.libraries.orEmpty().forEach { (abi, libs) ->
        item { Caption(abi) }
        items(libs) { Line(it) }
    }
}
