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

import androidx.compose.ui.geometry.*
import androidx.compose.ui.semantics.*
import androidx.compose.ui.focus.*
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.drawscope.Stroke

@Composable internal fun Tool(icon: ImageVector, label: Int, enabled: Boolean = true, run: () -> Unit) {
    IconButton(run, enabled=enabled) { Icon(icon, stringResource(label), Modifier.size(22.dp)) }
}

@Composable internal fun Bar(title: String, back: () -> Unit, selected: Boolean=false,
    query: String?=null, edit: (String)->Unit={}, actions: @Composable RowScope.()->Unit={}) {
    val colors=MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().background(if(selected) colors.primary.copy(alpha=.13f) else colors.background)
        .heightIn(min=54.dp).padding(horizontal=4.dp), verticalAlignment=Alignment.CenterVertically) {
        Tool(if(selected || query!=null) Icons.Default.Close else Icons.AutoMirrored.Filled.ArrowBack,R.string.back,run=back)
        if(query==null) Text(title,Modifier.weight(1f).semantics { heading() },fontSize=19.sp,
            fontWeight=FontWeight.SemiBold,maxLines=1,overflow=TextOverflow.Ellipsis)
        else {
            val focus=remember { FocusRequester() }
            BasicTextField(query,edit,Modifier.weight(1f).focusRequester(focus).heightIn(min=48.dp),
                textStyle=MaterialTheme.typography.bodyLarge.copy(color=colors.onBackground),singleLine=true,
                cursorBrush=SolidColor(colors.primary),decorationBox={ input ->
                    Box(contentAlignment=Alignment.CenterStart) {
                        if(query.isEmpty()) Text(stringResource(R.string.fl_search),color=colors.onSurfaceVariant)
                        input()
                    }
                })
            LaunchedEffect(Unit) { focus.requestFocus() }
        }
        actions()
    }
}

@Composable internal fun Rule(indent: Int=0) {
    HorizontalDivider(Modifier.padding(start=indent.dp),thickness=0.5.dp,color=MaterialTheme.colorScheme.onSurface.copy(alpha=.105f))
}

@Composable internal fun Caption(label: String) {
    Text(label, Modifier.padding(start=18.dp,top=18.dp,bottom=6.dp),style=MaterialTheme.typography.labelLarge,
        fontWeight=FontWeight.SemiBold,color=MaterialTheme.colorScheme.primary)
}

@Composable internal fun Line(title:String, note:String?=null, icon:ImageVector?=null,
    enabled:Boolean=true, glyph:(@Composable ()->Unit)?=null, end:(@Composable ()->Unit)?=null, run:(()->Unit)?=null) {
    Row(Modifier.fillMaxWidth().then(if(run==null) Modifier else Modifier.clickable(enabled=enabled,onClick=run))
        .heightIn(min=if(note==null) 50.dp else 62.dp).padding(horizontal=18.dp, vertical=5.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(16.dp)) {
        if(glyph!=null) glyph() else if(icon!=null) Icon(icon,null,Modifier.size(22.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
        Column(Modifier.weight(1f)) {
            Text(title,fontSize=15.sp,color=LocalContentColor.current.copy(alpha=if(enabled) 1f else .48f))
            if(note!=null) Text(note,style=MaterialTheme.typography.bodySmall,color=MaterialTheme.colorScheme.onSurfaceVariant)
        }
        end?.invoke()
    }
}

@Composable internal fun Entry(label:Int, icon:ImageVector?=null, enabled:Boolean=true, run:()->Unit) =
    Line(stringResource(label),icon=icon,enabled=enabled,run=run)

@Composable internal fun PairLine(label:Int,value:String) {
    Row(Modifier.fillMaxWidth().padding(horizontal=18.dp,vertical=9.dp),horizontalArrangement=Arrangement.spacedBy(14.dp)) {
        Text(stringResource(label),Modifier.weight(.36f),style=MaterialTheme.typography.bodyMedium,color=MaterialTheme.colorScheme.onSurfaceVariant)
        androidx.compose.foundation.text.selection.SelectionContainer(Modifier.weight(.64f)) {
            Text(value,style=MaterialTheme.typography.bodyMedium)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun Panel(close:()->Unit, body:@Composable ColumnScope.()->Unit) {
    ModalBottomSheet(onDismissRequest=close,sheetState=rememberModalBottomSheetState(skipPartiallyExpanded=true),
        shape=RoundedCornerShape(topStart=20.dp,topEnd=20.dp),containerColor=MaterialTheme.colorScheme.surface) {
        Column(Modifier.verticalScroll(rememberScrollState()).navigationBarsPadding().padding(bottom=16.dp),content=body)
    }
}

@Composable internal fun PathBar(parts:List<String>, pick:(Int)->Unit) {
    val scroll=rememberScrollState()
    LaunchedEffect(parts,scroll.maxValue) { scroll.scrollTo(scroll.maxValue) }
    Row(Modifier.fillMaxWidth().horizontalScroll(scroll).padding(horizontal=8.dp),verticalAlignment=Alignment.CenterVertically) {
        parts.forEachIndexed { i, part ->
            if(i>0) Icon(LabIcons.ChevronRight,null,Modifier.size(14.dp),tint=MaterialTheme.colorScheme.onSurfaceVariant)
            Box(Modifier.clickable { pick(i) }.heightIn(min=48.dp).padding(horizontal=9.dp),contentAlignment=Alignment.Center) {
                Text(part,fontSize=13.sp,maxLines=1,color=if(i==parts.lastIndex) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
    Rule()
}

@Composable internal fun Parent(up:()->Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick=up).heightIn(min=48.dp).padding(horizontal=20.dp),
        verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(18.dp)) {
        Icon(Icons.Default.KeyboardArrowUp,null,Modifier.size(26.dp),tint=MaterialTheme.colorScheme.primary)
        Text(stringResource(R.string.fl_parent_folder),fontSize=14.sp,color=MaterialTheme.colorScheme.onSurfaceVariant)
    }
    Rule(66)
}

@Composable internal fun FileGlyph(name:String,folder:Boolean=false) {
    if(folder) {
        Canvas(Modifier.size(36.dp)) {
            val u=size.width/36
            val flap=Path().apply {
                moveTo(1*u,11*u); quadraticBezierTo(1*u,6*u,5*u,6*u); lineTo(14*u,6*u)
                lineTo(18*u,10*u); lineTo(31*u,10*u); quadraticBezierTo(35*u,10*u,35*u,14*u)
                lineTo(35*u,23*u); lineTo(u,23*u); close()
            }
            drawPath(flap,Color(0xffd6812d))
            drawRoundRect(Brush.verticalGradient(listOf(Color(0xffffd47d),Color(0xffffad47))),
                Offset(u,12*u),Size(34*u,19*u),CornerRadius(3*u))
        }
        return
    }
    val ext=name.substringAfterLast('.', "").take(4).uppercase()
    val archive=ext in listOf("ZIP","RAR","TGZ","TAR","GZ")
    val ink=when {
        archive -> Color(0xff8965d2)
        ext=="PDF" -> Color(0xffd64951)
        ext=="APK" -> Color(0xff228861)
        ext in listOf("MP3","FLAC","WAV") -> Color(0xffb44985)
        else -> Color(0xff397cb7)
    }
    Box(Modifier.size(36.dp),contentAlignment=Alignment.Center) {
        Canvas(Modifier.fillMaxSize()) {
            val u=size.width/36
            drawPath(Path().apply {
                moveTo(6*u,4*u); quadraticBezierTo(6*u,u,9*u,u); lineTo(22*u,u)
                lineTo(30*u,9*u); lineTo(30*u,32*u); quadraticBezierTo(30*u,35*u,27*u,35*u)
                lineTo(9*u,35*u); quadraticBezierTo(6*u,35*u,6*u,32*u); close()
            },ink)
            drawPath(Path().apply { moveTo(22*u,u);lineTo(22*u,9*u);lineTo(30*u,9*u);close() },Color.White.copy(.55f))
            if(archive) repeat(5) { i -> drawRect(Color.White,Offset((14+i%2*3)*u,(2+i*3)*u),Size(3*u,3*u)) }
            else repeat(2) { i -> drawLine(Color.White.copy(.75f),Offset(10*u,(12+i*4)*u),Offset(23*u,(12+i*4)*u),1.4f*u) }
        }
        Text(ext.ifEmpty{"•"},Modifier.padding(top=14.dp),fontSize=9.sp,lineHeight=11.sp,fontWeight=FontWeight.Bold,color=Color.White)
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable internal fun FileRow(name:String,note:String,folder:Boolean,checked:Boolean,enabled:Boolean,
    layout:Layout,select:()->Unit,open:()->Unit,more:()->Unit, longPress:()->Unit=more, image:android.graphics.Bitmap?=null) {
    val colors=MaterialTheme.colorScheme
    val grid=layout==Layout.Grid
    val target=Modifier.fillMaxWidth().background(if(checked) colors.primary.copy(alpha=.13f) else Color.Transparent)
        .combinedClickable(enabled=enabled,onClick=open,onLongClick=longPress)
    val icon=@Composable {
        val selectionLabel=stringResource(R.string.fl_select_named,name)
        Box(Modifier.size(if(grid) 72.dp else 52.dp).semantics { contentDescription=selectionLabel; selected=checked }
            .clickable(enabled=enabled,onClickLabel=stringResource(R.string.fl_select_named,name),onClick=select),
            contentAlignment=Alignment.Center) {
            if(checked) Icon(Icons.Default.CheckCircle,null,Modifier.size(30.dp),tint=colors.primary)
            else if(image!=null) Image(image.asImageBitmap(),null,Modifier.size(if(grid) 68.dp else 36.dp).clip(RoundedCornerShape(5.dp)),
                contentScale=androidx.compose.ui.layout.ContentScale.Crop)
            else FileGlyph(name,folder)
        }
    }
    val label=@Composable {
        Column(Modifier.padding(vertical=6.dp)) {
            Text(name,fontSize=15.sp,lineHeight=20.sp,fontWeight=FontWeight.Medium,maxLines=if(androidx.compose.ui.platform.LocalDensity.current.fontScale>1.25f) 4 else if(layout==Layout.Compact) 1 else 2,overflow=TextOverflow.Ellipsis)
            Text(note,fontSize=12.sp,lineHeight=17.sp,maxLines=1,overflow=TextOverflow.Ellipsis,color=colors.onSurfaceVariant)
        }
    }
    val menu=@Composable {
        IconButton(more,enabled=enabled) {
            Icon(Icons.Default.MoreVert,stringResource(R.string.fl2_more,name),tint=colors.onSurfaceVariant,modifier=Modifier.size(19.dp))
        }
    }
    if(grid) Column(target.padding(8.dp)) {
        Row(verticalAlignment=Alignment.CenterVertically) { Box(Modifier.weight(1f)){ icon() }; menu() }
        label()
    } else Column {
        Row(target.heightIn(min=if(layout==Layout.Compact) 56.dp else 72.dp).padding(start=8.dp,end=2.dp),
            verticalAlignment=Alignment.CenterVertically) {
            icon()
            Box(Modifier.weight(1f).padding(start=7.dp)) { label() }
            menu()
        }
        Rule(67)
    }
}

@Composable internal fun ExplorerTile(doc:Doc, previews:FilePreviews, view:ViewOptions, selected:Boolean,
    enabled:Boolean,select:()->Unit,open:()->Unit,more:()->Unit,longPress:()->Unit) {
    val art by produceState<android.graphics.Bitmap?>(null,doc,view.quality) {
        value=null
        value=previews.load(doc,view.quality)
    }
    val date=doc.modified?.let { remember(it) { java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM).format(java.util.Date(it)) } }
    val note=listOfNotNull(if(!doc.directory) bytesLabel(doc.size) else null,date).joinToString("  ·  ")
    FileRow(doc.name,note.ifBlank { stringResource(R.string.fl_folder) },doc.directory,selected,enabled,view.layout,select,open,more,longPress,art)
}

@Composable internal fun CopyGlyph(label:String) {
    val ink=LocalContentColor.current
    Canvas(Modifier.size(22.dp).semantics { contentDescription=label }) {
        val u=size.width/22
        drawRoundRect(ink,Offset(7*u,7*u),Size(12*u,13*u),CornerRadius(2*u),style=Stroke(1.7f*u))
        drawPath(Path().apply { moveTo(14*u,4*u); lineTo(14*u,2*u); lineTo(2*u,2*u); lineTo(2*u,15*u); lineTo(4*u,15*u) },
            ink,style=Stroke(1.7f*u))
    }
}

@Composable internal fun ViewDialog(view:ViewOptions, close:()->Unit, change:(ViewOptions)->Unit) {
    Panel(close) {
        @Composable fun options(labels:List<Int>, selected:Int, choose:(Int)->Unit) {
            Row(Modifier.fillMaxWidth().padding(horizontal=14.dp,vertical=4.dp)
                .clip(RoundedCornerShape(9.dp)).background(MaterialTheme.colorScheme.onSurface.copy(alpha=.055f))) {
                labels.forEachIndexed { i,label ->
                    val active=i==selected
                    Box(Modifier.weight(1f).semantics { this.selected=active }
                        .background(if(active) MaterialTheme.colorScheme.primary.copy(alpha=.16f) else Color.Transparent)
                        .clickable { choose(i) }.heightIn(min=48.dp).padding(4.dp),contentAlignment=Alignment.Center) {
                        Text(stringResource(label),fontSize=13.sp,lineHeight=16.sp,
                            textAlign=androidx.compose.ui.text.style.TextAlign.Center,
                            color=if(active) MaterialTheme.colorScheme.primary else LocalContentColor.current)
                    }
                }
            }
        }
        Caption(stringResource(R.string.fl2_sort))
        options(listOf(R.string.fl_sort_name,R.string.fl2_type,R.string.fl_sort_size,R.string.fb_date),view.sort.ordinal) {
            change(view.copy(sort=FileSort.entries[it]))
        }
        options(listOf(R.string.fb_asc,R.string.fb_desc),if(view.reverse) 1 else 0) { change(view.copy(reverse=it==1)) }
        Line(stringResource(R.string.fl2_folders),end={Switch(view.folders,null)}) {change(view.copy(folders=!view.folders))}
        Line(stringResource(R.string.fl2_hidden),end={Switch(view.hidden,null)}) {change(view.copy(hidden=!view.hidden))}
        Rule()
        Caption(stringResource(R.string.fl2_layout))
        options(listOf(R.string.fl2_compact,R.string.fl2_comfortable,R.string.fl2_grid),view.layout.ordinal) {
            change(view.copy(layout=Layout.entries[it]))
        }
        Caption(stringResource(R.string.fl2_thumb))
        options(listOf(R.string.fb_off,R.string.fl2_economy,R.string.fl2_detail),view.quality.ordinal) {
            change(view.copy(quality=Quality.entries[it]))
        }
        Caption(stringResource(R.string.fl2_zip))
        options(listOf(R.string.fl2_quick,R.string.fl2_balanced,R.string.fl2_small),listOf(1,6,9).indexOf(view.level)) {
            change(view.copy(level=listOf(1,6,9)[it]))
        }
        TextButton(close,Modifier.align(Alignment.End).padding(horizontal=16.dp)) {Text(stringResource(android.R.string.ok))}
    }
}

@Composable internal fun CutGlyph() {
    val ink=LocalContentColor.current
    Canvas(Modifier.size(22.dp)) {
        val u=size.width/22
        for(y in listOf(5,17)) {
            drawCircle(ink,3.4f*u,Offset(5*u,y*u),style=Stroke(1.7f*u))
            drawLine(ink,Offset(7.5f*u,(if(y==5) 7.5f else 14.5f)*u),
                Offset(20*u,(if(y==5) 19 else 3)*u),1.8f*u,StrokeCap.Round)
        }
    }
}
