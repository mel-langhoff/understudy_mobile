package art.understudyitstechnically.mobile

import android.os.Bundle
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.provider.OpenableColumns
import android.net.Uri
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.animation.core.*
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.asCoroutineDispatcher
import kotlinx.coroutines.withContext
import kotlinx.coroutines.launch
import kotlinx.coroutines.delay
import kotlinx.coroutines.CancellationException
import java.util.Locale

private val gold = Color(0xFFFFD36A)
private val pink:Color @Composable get()=MaterialTheme.colorScheme.secondary
private val dark:Color @Composable get()=MaterialTheme.colorScheme.background

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { UnderstudyRoot() }
    }
}

internal fun loadPhoto(context: Context,uri: Uri): Bitmap =
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver,uri)){decoder,info,_->
        decoder.allocator=ImageDecoder.ALLOCATOR_SOFTWARE
        val factor=minOf(1f,1600f/maxOf(info.size.width,info.size.height))
        decoder.setTargetSize(maxOf(1,(info.size.width*factor).toInt()),maxOf(1,(info.size.height*factor).toInt()))
    }

internal fun photoName(context: Context,uri: Uri): String =
    context.contentResolver.query(uri,arrayOf(OpenableColumns.DISPLAY_NAME),null,null,null)?.use {
        if(it.moveToFirst())it.getString(0)?.substringBeforeLast('.') else null
    }?.takeIf{it.isNotBlank()} ?: "Untitled"

private data class Rendered(val source: Bitmap,val settings: EditSettings,val bitmap: Bitmap,val report: PrintEngine.Report)
private data class PrintRequest(val bitmap: Bitmap,val paper: Paper,val margin: Float,val registration: Boolean)

@Composable
fun Studio() {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    val previewDispatcher=remember{java.util.concurrent.Executors.newSingleThreadExecutor().asCoroutineDispatcher()}
    DisposableEffect(previewDispatcher){onDispose{previewDispatcher.close()}}
    val store=remember(context){ProjectStore(context)}
    val shelf=remember(context){StudioShelf(context)}
    var stars by remember{mutableStateOf(shelf.favorites())}
    var personal by remember{mutableStateOf(shelf.styles())}
    var replacing by remember{mutableStateOf<(() -> Unit)?>(null)}
    var lastSaved by remember{mutableStateOf<List<Any>?>(null)}
    var imageRevision by remember{mutableLongStateOf(0L)}
    var photo by remember{mutableStateOf<Bitmap?>(null)}
    var preCutout by remember{mutableStateOf<Bitmap?>(null)}
    var rendered by remember{mutableStateOf<Rendered?>(null)}
    var settings by remember{mutableStateOf(EditSettings())}
    val undo=remember{mutableStateListOf<EditSettings>()}
    val redo=remember{mutableStateListOf<EditSettings>()}
    var sliderStart by remember{mutableStateOf<EditSettings?>(null)}
    var busy by remember{mutableStateOf(false)}
    var pendingBatch by remember{mutableStateOf(false)}
    var leaveBatch by remember{mutableStateOf<Int?>(null)}
    var batchBusy by remember{mutableStateOf(false)}
    var retouch by remember{mutableStateOf<RetouchSession?>(null)}
    var tab by remember{mutableIntStateOf(0)}
    var message by remember{mutableStateOf("Import a photograph to start.")}
    var name by remember{mutableStateOf("Untitled")}
    var projectId by remember{mutableStateOf<String?>(null)}
    var projects by remember{mutableStateOf(emptyList<SavedProject>())}
    var paper by remember{mutableStateOf(paperSizes.first())}
    var margin by remember{mutableFloatStateOf(.125f)}
    var registration by remember{mutableStateOf(false)}
    var compare by remember{mutableIntStateOf(0)}
    var deleting by remember{mutableStateOf<SavedProject?>(null)}
    var inkColor by remember{mutableStateOf<Int?>(null)}
    var pendingPng by remember{mutableStateOf<Bitmap?>(null)}
    var pendingPdf by remember{mutableStateOf<PrintRequest?>(null)}
    val renderSettings=settings.copy(wall=WallSettings())
    var renderFailed by remember(photo,renderSettings){mutableStateOf(false)}
    var retry by remember{mutableIntStateOf(0)}
    fun snapshot():List<Any> = listOf(imageRevision,settings,name,paper,margin,registration)
    val dirty=photo!=null&&lastSaved!=snapshot()
    fun replaceSafely(action:()->Unit){if(dirty)replacing=action else action()}
    val result=rendered?.takeIf{it.source===photo&&it.settings==renderSettings}
    val editable=photo!=null&&!busy&&!batchBusy
    val geometryEditable=editable&&settings.strokes.isEmpty()&&settings.wall.moves.isEmpty()
    fun update(s:EditSettings){
        if(s==settings)return
        undo.add(settings);if(undo.size>40)undo.removeAt(0)
        redo.clear();settings=s
    }
    fun slide(s:EditSettings){if(sliderStart==null)sliderStart=settings;settings=s}
    fun finishSlide(){
        sliderStart?.let{if(it!=settings){undo.add(it);if(undo.size>40)undo.removeAt(0);redo.clear()}}
        sliderStart=null
    }
    fun restore(p:OpenProject){
        photo=p.photo;preCutout=p.originalBeforeCutout;settings=p.settings;name=p.info.name;projectId=p.info.id.takeIf{it.isNotBlank()}
        paper=p.paper;margin=p.margin;registration=p.registration;imageRevision++;lastSaved=if(projectId==null)null else snapshot();undo.clear();redo.clear();sliderStart=null;tab=0
    }
    fun task(label:String,block:suspend ()->Unit){
        if(busy)return
        busy=true;message=label
        scope.launch{
            try{block()}catch(e:CancellationException){throw e}catch(e:Exception){message=e.message?:"Operation failed."}
            finally{busy=false}
        }
    }
    fun refresh(){task("Reading projects…"){projects=withContext(Dispatchers.IO){store.list()};message="Local projects: ${projects.size}"}}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null)task("Opening photo…"){
            val loaded=withContext(Dispatchers.IO){loadPhoto(context,uri) to photoName(context,uri)}
            photo=loaded.first;imageRevision++;lastSaved=null;name=loaded.second;preCutout=null;projectId=null;settings=EditSettings()
            undo.clear();redo.clear();sliderStart=null;tab=0;message="Photo loaded locally."
        }
    }
    val pngPicker=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")){uri->
        val bitmap=pendingPng;pendingPng=null
        val rgb=inkColor;inkColor=null
        val inverted=settings.invert
        if(uri!=null&&bitmap!=null)task("Exporting PNG…"){
            withContext(Dispatchers.IO){
                val image=if(rgb==null)bitmap else{
                    val pixels=bitmapPixels(bitmap)
                    StudioFilters.transparentInk(pixels,inverted,rgb)
                    Bitmap.createBitmap(pixels,bitmap.width,bitmap.height,Bitmap.Config.ARGB_8888)
                }
                try{
                    context.contentResolver.openOutputStream(uri,"wt")?.use{check(image.compress(Bitmap.CompressFormat.PNG,100,it))}
                        ?:error("Cannot open destination")
                }finally{if(image!==bitmap)image.recycle()}
            };message="PNG exported."
        }
    }
    val pdfPicker=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/pdf")){uri->
        val request=pendingPdf;pendingPdf=null
        if(uri!=null&&request!=null)task("Making print-ready PDF…"){
            withContext(Dispatchers.IO){
                context.contentResolver.openOutputStream(uri)?.use{writePrintPdf(request.bitmap,request.paper,request.margin,request.registration,it)}
                    ?:error("Cannot open destination")
            };message="PDF exported. Print at actual size (100%)."
        }
    }
    LaunchedEffect(photo,renderSettings,retry){
        renderFailed=false
        val source=photo?:run{rendered=null;return@LaunchedEffect}
        if(rendered?.source!==source)rendered=null
        val current=renderSettings
        delay(130)
        try{
            rendered=withContext(previewDispatcher){
                ensureActive()
                val bitmap=renderStencil(source,current)
                ensureActive()
                Rendered(source,current,bitmap,PrintEngine.inspect(bitmapPixels(bitmap),bitmap.width,bitmap.height,current.invert))
            }
        }catch(e:CancellationException){throw e}catch(e:Exception){rendered=null;renderFailed=true;message="Preview failed: ${e.message}"}
    }
    fun save(copy:Boolean){
        val image=photo?:return;val s=settings;val title=name.ifBlank{"Untitled"};val id=if(copy)null else projectId
        val targetPaper=paper;val targetMargin=margin;val marks=registration;val before=preCutout
        task("Saving project…"){
            val saved=withContext(Dispatchers.IO){store.save(id,title,image,s,targetPaper,targetMargin,marks,before)}
            projects=withContext(Dispatchers.IO){store.list()}
            projectId=saved.id;name=saved.name;lastSaved=listOf(imageRevision,s,saved.name,targetPaper,targetMargin,marks);message="Saved locally: ${saved.name}"
        }
    }
    fun exportPng(){
        val bitmap=result?.bitmap?:return
        pendingPng=bitmap;pngPicker.launch("${name.ifBlank{"understudy"}}-stencil.png")
    }
    val theatre=LocalPalace.current
    val switchTheme=LocalSwitch.current
    var menuOpen by remember{mutableStateOf(false)}
    val tabs=listOf("Studio","Costume Department","Director","Workshop","Gallery","Backstage","Batch","Materials","Fourth Wall","Trials","Color Lift")
    val pageScroll=rememberScrollState()
    LaunchedEffect(tab){pageScroll.scrollTo(0)}
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(dark,if(theatre)Color(0xFF104659) else Color(0xFF3A1045),dark)))
        .safeDrawingPadding().verticalScroll(pageScroll).padding(12.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
        Row(verticalAlignment=Alignment.CenterVertically,horizontalArrangement=Arrangement.spacedBy(10.dp)){
            if(theatre)PalaceFan() else Image(painterResource(R.drawable.foreman_art),"Understudy George Foreman",Modifier.size(82.dp).clip(RoundedCornerShape(12.dp)).border(2.dp,gold,RoundedCornerShape(12.dp)))
            Column(Modifier.weight(1f)){
                Text("UNDERSTUDY",color=gold,fontSize=26.sp,fontWeight=FontWeight.Black)
                Text("Technically Art.",color=pink,fontSize=18.sp,fontWeight=FontWeight.Bold)
                Text(if(theatre)"ELECTRIC PALACE  /  4.1 BETA" else "GEORGE FOREMAN  /  4.1 BETA",color=Color.White,fontSize=11.sp)
            }
        }
        if(theatre)HorizontalDivider(color=gold) else GoldChain()
        fun go(i:Int){
            if(tab==6&&i!=6&&pendingBatch)leaveBatch=i else{tab=i;if(i==4&&!busy)refresh()}
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
            Box{
                OutlinedButton({menuOpen=true},enabled=!busy&&!batchBusy){Text("All tools ▾")}
                DropdownMenu(menuOpen,{menuOpen=false}){
                    tabs.forEachIndexed{i,t->DropdownMenuItem(text={Text(t)},onClick={menuOpen=false;go(i)})}
                }
            }
            TextButton(switchTheme,enabled=!busy&&!batchBusy){Text(if(theatre)"Use George Foreman" else "Use Electric Palace")}
        }
        val tabScroll=rememberScrollState()
        LaunchedEffect(tab){if(tab==0)tabScroll.scrollTo(0)}
        Row(Modifier.horizontalScroll(tabScroll),horizontalArrangement=Arrangement.spacedBy(7.dp)){
            tabs.forEachIndexed{i,t->FilterChip(selected=tab==i,onClick={go(i)},enabled=!busy&&!batchBusy,label={Text(t,fontWeight=FontWeight.Bold)},colors=FilterChipDefaults.filterChipColors(selectedContainerColor=if(theatre)Color(0xFF006860) else Color(0xFFB10D6A),selectedLabelColor=Color.White))}
        }
        if(busy||photo!=null&&result==null&&!renderFailed){if(theatre)LinearProgressIndicator(Modifier.fillMaxWidth()) else {ChromeSpinner();GrillzProgress()}}
        if(renderFailed)OutlinedButton({retry++},enabled=!busy){Text("Retry preview")}
        Text(message,color=MaterialTheme.colorScheme.onSurface,fontSize=13.sp)
        when(tab){
            0 -> {
                IcedButton({replaceSafely{picker.launch(arrayOf("image/*"))}},modifier=Modifier.fillMaxWidth(),enabled=!busy){Text("IMPORT PHOTO",fontWeight=FontWeight.Black)}
                if(photo!=null)Row(verticalAlignment=Alignment.CenterVertically){
                    Text(name+(if(dirty)" • Unsaved" else " • Saved"),Modifier.weight(1f))
                    TextButton({save(false)},enabled=editable&&dirty){Text("Save")}
                }
                Row(verticalAlignment=Alignment.CenterVertically){
                    Text(if(photo==null)"No photograph" else "${photo!!.width} × ${photo!!.height} px",Modifier.weight(1f),color=gold)
                    FilterChip(selected=compare!=2,onClick={compare=(compare+1)%3},label={Text(listOf("Show wipe","Stencil only","Side by side")[compare])})
                }
                if(compare==1)CompareWipe(photo,result?.bitmap,settings)
                else if(compare==0)Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    Artwork("ORIGINAL",photo,Modifier.weight(1f))
                    Artwork("STENCIL",result?.bitmap,Modifier.weight(1f))
                }else Artwork("STENCIL",result?.bitmap,Modifier.fillMaxWidth(),height=360)
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                    IcedButton({update(styleForCurrent(studioStyles.first{it.name=="Stage door"},settings))},enabled=editable){Text("Portrait")}
                    OutlinedButton({tab=1},enabled=editable){Text("Costume Department")}
                    OutlinedButton({tab=10},enabled=editable){Text("Color Lift")}
                    OutlinedButton({tab=5},enabled=editable){Text("Backstage")}
                }
                Section("EDITING"){
                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        IcedButton({update(settings.copy(turns=(settings.turns+1)%4))},Modifier.weight(1f),geometryEditable){Text("Rotate")}
                        IcedButton({update(settings.copy(mirror=!settings.mirror))},Modifier.weight(1f),geometryEditable){Text("Mirror")}
                        IcedButton({update(settings.copy(invert=!settings.invert))},Modifier.weight(1f),editable){Text("Invert")}
                    }
                    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                        OutlinedButton({if(undo.isNotEmpty()){redo.add(settings);settings=undo.removeAt(undo.lastIndex)}},Modifier.weight(1f),enabled=editable&&undo.isNotEmpty()){Text("Undo")}
                        OutlinedButton({if(redo.isNotEmpty()){undo.add(settings);settings=redo.removeAt(redo.lastIndex)}},Modifier.weight(1f),enabled=editable&&redo.isNotEmpty()){Text("Redo")}
                        OutlinedButton({update(EditSettings(turns=settings.turns,crop=settings.crop,mirror=settings.mirror,strokes=settings.strokes,wall=settings.wall))},Modifier.weight(1f),enabled=editable){Text("Reset")}
                    }
                    var modes by remember{mutableStateOf(false)}
                    Box {
                        OutlinedButton({modes=true},Modifier.fillMaxWidth(),enabled=editable){Text(if(settings.technique>0)"${Babies.ALL[settings.technique-1].code()} · ${Babies.ALL[settings.technique-1].name}  ▾" else "Mode: ${settings.mode.name.lowercase().replaceFirstChar{it.uppercase()}}  ▾")}
                        DropdownMenu(expanded=modes,onDismissRequest={modes=false}){
                            DropdownMenuItem(text={Text("Browse Costume Department")},onClick={modes=false;tab=1})
                            PrintEngine.Mode.values().forEach{mode->DropdownMenuItem(text={Text(mode.name.lowercase().replaceFirstChar{it.uppercase()})},onClick={update(settings.copy(mode=mode,technique=0));modes=false})}
                        }
                    }
                    EditSlider("Threshold / detail",settings.threshold,0..255,editable&&settings.mode!=PrintEngine.Mode.GRAYSCALE,{slide(settings.copy(threshold=it))},::finishSlide)
                    if(StudioFilters.supports(settings.mode)){
                        val dots=settings.mode==PrintEngine.Mode.HALFTONE||settings.mode==PrintEngine.Mode.POINTILLISM
                        EditSlider(if(dots)"Dot size" else "Shadow fill",settings.shadow,0..100,editable,{slide(settings.copy(shadow=it))},::finishSlide)
                        EditSlider(if(dots)"Dot spacing" else "Detail scale",settings.featureSize,2..24,editable,{slide(settings.copy(featureSize=it))},::finishSlide)
                    }
                    EditSlider("Brightness",settings.brightness,-100..100,editable,{slide(settings.copy(brightness=it))},::finishSlide)
                    EditSlider("Contrast",settings.contrast,25..250,editable,{slide(settings.copy(contrast=it))},::finishSlide)
                    EditSlider("Line thickness",settings.thickness,-3..3,editable&&settings.mode!=PrintEngine.Mode.GRAYSCALE,{slide(settings.copy(thickness=it))},::finishSlide)
                    EditSlider("Crop from each edge (%)",settings.crop,0..40,geometryEditable,{slide(settings.copy(crop=it))},::finishSlide)
                    if(settings.mode!=PrintEngine.Mode.GRAYSCALE&&settings.mode!=PrintEngine.Mode.STIPPLE){
                        EditSlider("Remove isolated specks",settings.cleanup,0..64,editable,{slide(settings.copy(cleanup=it))},::finishSlide)
                        if(settings.cleanup>0)Text("Check pupils and tiny highlights. Undo if a detail disappears.",fontSize=12.sp)
                    }
                    Toggle("Smooth detail",settings.smooth,editable){update(settings.copy(smooth=it))}
                    IcedButton({
                        val src=photo
                        val s=settings
                        if(src!=null)task("Opening touch-up canvas…"){
                            val base=withContext(Dispatchers.Default){renderStencil(src,s.copy(strokes=emptyList()))}
                            retouch=RetouchSession(base,s.strokes,s.invert)
                            message="Touch-up canvas ready."
                        }
                    },Modifier.fillMaxWidth(),enabled=result!=null&&editable){Text("TOUCH UP WITH BRUSH")}
                    if(settings.wall.moves.isNotEmpty())Text("Fourth Wall moves lock crop, mirror and rotation. Clear moves in Fourth Wall to unlock.",fontSize=12.sp)
                    if(settings.strokes.isNotEmpty()){
                        Text("${settings.strokes.size} individual marks. Crop, rotate and mirror are locked until touch-ups are removed.",fontSize=12.sp)
                        OutlinedButton({update(settings.copy(strokes=emptyList()))},enabled=editable){Text("Clear touch-ups")}
                    }
                    if(preCutout!=null)OutlinedButton({photo=preCutout;imageRevision++;preCutout=null;message="Original background restored."},enabled=!busy){Text("Restore background")}
                }
                IcedButton(::exportPng,Modifier.fillMaxWidth(),enabled=result!=null&&!busy){Text("EXPORT PNG",fontWeight=FontWeight.Bold)}
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    OutlinedButton({tab=3},Modifier.weight(1f),enabled=result!=null&&!busy){Text("Print / PDF")}
                    OutlinedButton({tab=4;refresh()},Modifier.weight(1f),enabled=!busy){Text("Gallery")}
                }
                Text("On-device editing • no uploads",color=gold,fontSize=12.sp)
            }
            1 -> Section("THE COSTUME DEPARTMENT"){
                var room by remember { mutableIntStateOf(0) }
                Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    FilterChip(room==0,{room=0},enabled=!busy&&!batchBusy,label={Text("Banjo")})
                    FilterChip(room==1,{room=1},enabled=!busy&&!batchBusy,label={Text("Quick filters")})
                    FilterChip(room==2,{room=2},enabled=!busy&&!batchBusy,label={Text("Windows takes")})
                }
                if(room==0){
                    CostumeRoom(photo,settings,{batchBusy=it}){image,title->
                        replaceSafely{
                            photo=image;imageRevision++;lastSaved=null;name=title;preCutout=null;projectId=null
                            settings=EditSettings(mode=PrintEngine.Mode.GLOBAL,contrast=100,smooth=false)
                            undo.clear();redo.clear();sliderStart=null;tab=0
                            message="Stencil opened as a new source. Save a copy."
                        }
                    }
                }else if(room==2){
                    CostumeTransfer(!busy&&!batchBusy,{batchBusy=it}){image,title->
                        replaceSafely{
                            photo=image;imageRevision++;lastSaved=null;name=title;preCutout=null;projectId=null
                            settings=EditSettings(mode=PrintEngine.Mode.GLOBAL,contrast=100,smooth=false)
                            undo.clear();redo.clear();sliderStart=null;tab=0
                            message="Windows artwork opened as a new Studio source."
                        }
                    }
                }else{
                    StyleAuditions(photo,settings,editable,{batchBusy=it}){selected->update(selected);tab=0}
                    MyStyles(shelf,personal,settings,editable,{personal=shelf.styles()}){chosen->update(chosen);tab=0}
                }

            }
            2 -> Section("THE DIRECTOR"){
                val report=result?.report
                if(report==null)Text("Import a photo and wait for the stencil preview.")
                else{
                    Text(report.verdict,color=gold,fontSize=23.sp,fontWeight=FontWeight.Black)
                    Metric("Two-tone purity",report.purity)
                    Metric("Foreground coverage",report.coverage)
                    Metric("Canvas utilization",report.bounds)
                    Metric("Edge density",report.density)
                    if(report.notes.isEmpty())Text("No heuristic warnings.")
                    else report.notes.forEach{Text("• $it",color=Color(0xFFFFBADC))}
                    Artwork("EVALUATED STENCIL",result?.bitmap,Modifier.fillMaxWidth(),height=240)
                    Text("These checks measure pixels, not identity or artistic merit. A standing ovation is not proof of likeness.",fontSize=12.sp)
                }
            }
            3 -> Section("WORKSHOP / PRINT"){
                var choosing by remember{mutableStateOf(false)}
                Box{
                    IcedButton({choosing=true},Modifier.fillMaxWidth(),enabled=!busy){Text("Paper: ${paper.label}  ▾")}
                    DropdownMenu(choosing,{choosing=false}){
                        paperSizes.forEach{p->DropdownMenuItem(text={Text(p.label)},onClick={paper=p;choosing=false})}
                    }
                }
                EditSlider("Margin (1/8 inch units)",(margin*8).toInt(),0..4,!busy,{margin=it/8f},{})
                Toggle("Alignment marks",registration,!busy){registration=it}
                Text("PDF page: ${paper.width*72} × ${paper.height*72} points. Artwork fits inside without stretching.")
                if(registration&&margin<.20f)Text("Alignment marks reserve at least 0.20 in around artwork.",color=gold,fontSize=12.sp)
                result?.bitmap?.let{art->
                    val m=if(registration)maxOf(.2f,margin) else margin
                    val dpi=InkCleanup.effectiveDpi(art.width,art.height,paper.width.toFloat(),paper.height.toFloat(),m)
                    Text(String.format(Locale.ROOT,"Artwork %.2f × %.2f in  •  %.0f pixels/in",art.width/dpi,art.height/dpi,dpi),color=gold)
                    if(dpi<150)Text("Low resolution at this size. Check fine lines before printing.",fontSize=12.sp)
                }
                Artwork("PRINT ARTWORK",result?.bitmap,Modifier.fillMaxWidth(),height=240)
                IcedButton({
                    result?.let{pendingPdf=PrintRequest(it.bitmap,paper,margin,registration);pdfPicker.launch("${name.ifBlank{"understudy"}}-${paper.width}x${paper.height}.pdf")}
                },Modifier.fillMaxWidth(),result!=null&&!busy){Text("EXPORT PRINT PDF")}
                IcedButton(::exportPng,Modifier.fillMaxWidth(),result!=null&&!busy){Text("EXPORT PNG")}
                Text("Transparent PNG • choose ink")
                Row(Modifier.horizontalScroll(rememberScrollState())){
                    for((label,rgb) in listOf("Black" to 0,"Plum" to 0x670064,"White" to 0xffffff,"Pink" to 0xff1493)){
                        TextButton({
                            pendingPng=result?.bitmap;inkColor=rgb
                            pngPicker.launch("${name.ifBlank{"understudy"}}-$label.png")
                        },enabled=result!=null&&!busy){Text(label)}
                    }
                }
                Text("Choose Actual size / 100% in the print dialog. Physical dimensions depend on printer support.",fontSize=12.sp)
            }
            4 -> Section("PROJECT GALLERY"){
                OutlinedTextField(name,{name=it.take(100)},label={Text("Project name")},singleLine=true,enabled=!busy,modifier=Modifier.fillMaxWidth())
                Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                    IcedButton({save(false)},Modifier.weight(1f),editable){Text("Save")}
                    IcedButton({save(true)},Modifier.weight(1f),editable){Text("Save copy")}
                }
                OutlinedButton({replaceSafely{task("Looking for previous beta project…"){
                    val old=withContext(Dispatchers.IO){store.legacy()}
                    if(old==null)message="No previous beta project found." else{restore(old);message="Recovered previous beta project. Save it to the new library."}
                }}},enabled=!busy){Text("Recover 0.2 project")}
                OutlinedButton(::refresh,enabled=!busy){Text("Refresh list")}
                GalleryShelf(shelf,projects,stars,!busy,
                    onStars={ids->stars=ids;shelf.saveStars(ids)},
                    onOpen={p->replaceSafely{task("Opening project…"){
                        restore(withContext(Dispatchers.IO){store.open(p.id)})
                        message="Opened ${p.name}"
                    }}},
                    onDelete={p->deleting=p})
            }
            5 -> BackstagePanel(photo,busy,{work->
                task("Processing locally…"){
                    val source=photo?:error("Import a photo first.")
                    val cutout=work(source)
                    if(preCutout==null)preCutout=source
                    photo=cutout;imageRevision++;tab=0;message="Background removed locally. Recheck the stencil."
                }
            },{message=it})
            6 -> BatchPanel(settings,personal,{pendingBatch=it}){batchBusy=it}
            7 -> MaterialPanel(result?.bitmap,settings.invert)
            8 -> Section("Pane planner"){FourthWall(photo,result?.bitmap,settings,paper,margin,
                    change={update(settings.copy(wall=it))},enabled=editable,
                    undoWall=if(undo.lastOrNull()?.wall?.let{it!=settings.wall}==true) ({
                        redo.add(settings);settings=undo.removeAt(undo.lastIndex)
                    }) else null,
                    redoWall=if(redo.lastOrNull()?.wall?.let{it!=settings.wall}==true) ({
                        undo.add(settings);settings=redo.removeAt(redo.lastIndex)
                    }) else null,
                    saveCopy={save(true)}){batchBusy=it}}
            10 -> Section("BACKGROUND"){
                var painting by remember(photo){mutableStateOf(false)}
                OutlinedButton({painting=true},enabled=editable&&photo!=null){Text("Paint background mask")}
                if(painting)photo?.let{base->
                    val original=preCutout?:base
                    RetouchDialog(RetouchSession(base,emptyList(),false,true),{painting=false}){marks->
                        painting=false
                        if(marks.isNotEmpty())task("Applying mask…"){
                            val masked=kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default){paintMask(base,original,marks)}
                            preCutout=original;photo=masked;imageRevision++;tab=0
                        }
                    }
                }
                Cutout(photo,editable){cut->
                    if(preCutout==null)preCutout=photo
                    photo=cut;imageRevision++;tab=0;message="Background lifted. Restore background in Studio to start over."
                }
            }
            9 -> Section("MODEL TRIALS"){ModelTrials(photo,settings){update(it);tab=0}}
        }
        if(theatre)HorizontalDivider(color=gold) else GoldChain()
        Text("LOCAL STUDIO  •  NO ACCOUNT  •  NO NETWORK REQUIRED",color=gold,fontSize=10.sp)
    }
    leaveBatch?.let{destination->
        AlertDialog(onDismissRequest={leaveBatch=null},title={Text("Leave without saving the ZIP?")},
            text={Text("The temporary batch will be discarded.")},
            confirmButton={TextButton({leaveBatch=null;pendingBatch=false;tab=destination;if(destination==4)refresh()}){Text("Discard and leave")}},
            dismissButton={TextButton({leaveBatch=null}){Text("Stay in Batch")}})
    }
    retouch?.let{session->
        RetouchDialog(session,{retouch=null},{marks->
            update(settings.copy(strokes=marks.toList()));retouch=null;message="Touch-ups applied. Undo is available in Studio."
        })
    }
    replacing?.let{action->
        AlertDialog(onDismissRequest={replacing=null},title={Text("Unsaved changes")},
            text={Text("Opening another photo or project will replace your current edits.")},
            confirmButton={TextButton({replacing=null;action()}){Text("Continue")}},
            dismissButton={TextButton({replacing=null;tab=4;refresh()}){Text("Go to Gallery to save")}})
    }
    deleting?.let{p->
        AlertDialog(onDismissRequest={deleting=null},title={Text("Delete ${p.name}?")},text={Text("This deletes its saved local project, not exported files.")},confirmButton={TextButton({
            deleting=null;task("Deleting project…"){withContext(Dispatchers.IO){store.delete(p.id)};stars=stars-p.id;shelf.saveStars(stars);if(projectId==p.id){projectId=null;lastSaved=null};projects=withContext(Dispatchers.IO){store.list()};message="Deleted ${p.name}."}
        }){Text("Delete")}},dismissButton={TextButton({deleting=null}){Text("Cancel")}})
    }
}

@Composable
private fun Section(title:String,content:@Composable ColumnScope.()->Unit){
    Column(Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surface).border(1.dp,gold,RoundedCornerShape(12.dp)).padding(12.dp),verticalArrangement=Arrangement.spacedBy(7.dp)){
        Text(title,color=gold,fontWeight=FontWeight.Black,fontSize=15.sp)
        content()
    }
}

@Composable
private fun Artwork(label:String,bitmap:Bitmap?,modifier:Modifier=Modifier,height:Int=210){
    Column(modifier.clip(RoundedCornerShape(10.dp)).border(2.dp,gold,RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.background).padding(6.dp),horizontalAlignment=Alignment.CenterHorizontally){
        Text(label,color=gold,fontSize=12.sp,fontWeight=FontWeight.Black)
        Box(Modifier.fillMaxWidth().height(height.dp),contentAlignment=Alignment.Center){
            if(bitmap!=null)Image(bitmap.asImageBitmap(),label,Modifier.fillMaxSize())
            else Text("Waiting for artwork",color=Color(0xFFBD9ECA),fontSize=11.sp)
        }
    }
}
@Composable
private fun EditSlider(label:String,value:Int,range:IntRange,enabled:Boolean,onChange:(Int)->Unit,finished:()->Unit){
    Row{Text(label,color=gold,modifier=Modifier.weight(1f));Text(value.toString(),color=Color.White)}
    Slider(value=value.toFloat(),onValueChange={onChange(it.toInt())},onValueChangeFinished=finished,
        valueRange=range.first.toFloat()..range.last.toFloat(),enabled=enabled,
        colors=SliderDefaults.colors(thumbColor=Color(0xFFFFE8FA),activeTrackColor=pink,inactiveTrackColor=Color(0xFF806020)))
}
@Composable
private fun Toggle(label:String,checked:Boolean,enabled:Boolean,onChange:(Boolean)->Unit){
    Row(verticalAlignment=Alignment.CenterVertically){Checkbox(checked,onCheckedChange=onChange,enabled=enabled);Text(label)}
}
@Composable
private fun Metric(label:String,value:Double){
    Row{Text(label,Modifier.weight(1f));Text(String.format(Locale.ROOT,"%.1f%%",value),color=gold,fontWeight=FontWeight.Bold)}
    LinearProgressIndicator(progress={ (value/100).toFloat().coerceIn(0f,1f) },modifier=Modifier.fillMaxWidth(),color=pink)
}

@Composable
private fun IcedButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    if(LocalPalace.current){
        Button(onClick=onClick,enabled=enabled,modifier=modifier,shape=RoundedCornerShape(3.dp),content=content)
        return
    }
    val shape = RoundedCornerShape(10.dp)
    Button(onClick = onClick, enabled = enabled, modifier = modifier.clip(shape).background(Brush.verticalGradient(listOf(Color(0xFFFFF0A1), Color(0xFFC28A18), Color(0xFFFFE8A0), Color(0xFFAC7010)))).border(1.dp, Color(0xFFFFE8A0), shape), shape = shape, colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color(0xFF321600), disabledContainerColor = Color(0xCC211328), disabledContentColor = Color(0xFFB9A9B9)), content = content)
}

@Composable
private fun GoldChain() {
    Canvas(Modifier.fillMaxWidth().height(15.dp)) {
        val step = 13.dp.toPx()
        val count = (size.width / step).toInt()
        for (i in 0 until count) {
            val x = step * (i + 0.5f)
            val y = size.height / 2
            val r = step * 0.43f
            val gem = Path().apply { moveTo(x, y-r); lineTo(x+r,y); lineTo(x,y+r); lineTo(x-r,y); close() }
            drawPath(gem, if (i % 2 == 0) Color(0xFFFFD36A) else Color(0xFFFFE8FA))
            drawLine(Color.White, Offset(x-r/2,y), Offset(x,y-r/2), strokeWidth = 1.dp.toPx())
        }
    }
}


@Composable
private fun ChromeSpinner() {
    val transition = rememberInfiniteTransition(label = "chrome")
    val angle by transition.animateFloat(0f, 360f, infiniteRepeatable(tween(2400, easing = LinearEasing)), label = "spin")
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
        Canvas(Modifier.size(48.dp)) {
            val r = size.minDimension / 2f
            drawCircle(Color(0xFF100818), r)
            drawCircle(Color(0xFFD4AF37), r * .94f, style = Stroke(2.dp.toPx()))
            rotate(angle) {
                for (i in 0 until 8) rotate(i * 45f) {
                    drawLine(Brush.linearGradient(listOf(Color.White, Color(0xFF737986), Color(0xFFE7EAF0))), center, Offset(center.x, center.y-r*.78f), strokeWidth = 5.dp.toPx())
                }
            }
            drawCircle(Color(0xFFFF39A8), r*.24f)
            drawCircle(Color.White, r*.10f)
        }
        Spacer(Modifier.width(12.dp))
        Text("✦  ICED OUT & OFFLINE  ✦", color = Color(0xFFFFD36A), fontWeight = FontWeight.Bold, fontSize = 12.sp)
    }
}

@Composable
private fun GrillzProgress() {
    val transition = rememberInfiniteTransition(label = "grillz")
    val phase by transition.animateFloat(0f, 8f, infiniteRepeatable(tween(1100, easing = LinearEasing)), label = "shine")
    Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
        Canvas(Modifier.width(160.dp).height(30.dp)) {
            val w = size.width / 8f
            for (i in 0 until 8) {
                val active = i == phase.toInt() % 8
                drawRoundRect(Brush.verticalGradient(listOf(if (active) Color.White else Color(0xFFFFE59A), Color(0xFFB47A13))), topLeft = Offset(i*w+2.dp.toPx(), 2.dp.toPx()), size = androidx.compose.ui.geometry.Size(w-4.dp.toPx(), size.height-4.dp.toPx()), cornerRadius = androidx.compose.ui.geometry.CornerRadius(5.dp.toPx()))
            }
        }
        Text("Working locally…", color = Color(0xFFFFD36A))
    }
}
