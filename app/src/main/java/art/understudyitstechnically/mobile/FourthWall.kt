package art.understudyitstechnically.mobile

import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

private fun PanePlan.image(layer:Int)=Bitmap.createBitmap(render(layer),width,height,Bitmap.Config.ARGB_8888)

fun exportPanes(plan:PanePlan,paper:Paper,margin:Float,out:OutputStream,wall:WallSettings?=null,progress:(Int)->Unit){
    val stream=object:java.io.FilterOutputStream(out){override fun close(){flush()}}
    ZipOutputStream(stream).use{zip->
        fun entry(name:String,body:()->Unit){zip.putNextEntry(ZipEntry(name));body();zip.closeEntry()}
        if(wall!=null)entry("arrangement.json"){zip.write(wall.json().put("width",plan.width).put("height",plan.height).toString(2).toByteArray())}
        val csv=StringBuilder("pane,ink_pixels,order\r\n")
        for(layer in 0..plan.count){
            val bitmap=plan.image(layer)
            try{
                val n=layer.toString().padStart(2,'0')
                val prefix=if(layer==0)"map" else "pane-"+n
                entry(prefix+".png"){check(bitmap.compress(Bitmap.CompressFormat.PNG,100,zip))}
                if(layer>0){
                    entry(prefix+".pdf"){writePrintPdf(bitmap,paper,margin,true,zip)}
                    csv.append("$n,${plan.totals[layer-1]},front-to-back\r\n")
                    progress(layer)
                }
            }finally{bitmap.recycle()}
        }
        entry("assembly.csv"){zip.write(csv.toString().toByteArray())}
    }
}

@Composable
fun FourthWall(source:Bitmap?,art:Bitmap?,s:EditSettings,paper:Paper,margin:Float,
    change:(WallSettings)->Unit,enabled:Boolean,undoWall:(()->Unit)?,redoWall:(()->Unit)?,
    saveCopy:()->Unit,lock:(Boolean)->Unit){
    if(source==null||art==null){Text("Open a Studio stencil to separate its ink across panes.");return}
    val context=LocalContext.current
    val wall=s.wall
    val count=wall.panes
    val groups=wall.groups
    val reverse=wall.reverse
    var confirmClear by remember{mutableStateOf(false)}
    var layer by remember(count){mutableIntStateOf(0)}
    var angle by remember{mutableFloatStateOf(0f)}
    var base by remember(art,count,groups,reverse){mutableStateOf<PanePlan?>(null)}
    var message by remember{mutableStateOf("")}
    var exporting by remember{mutableStateOf(false)}
    var done by remember{mutableIntStateOf(0)}
    val scope=rememberCoroutineScope()
    LaunchedEffect(art,count,groups,reverse){
        message="Separating ink…"
        delay(180)
        try{
            base=withContext(Dispatchers.Default){
                val aligned=alignedPhoto(source,s)
                try{
                    require(art.width==aligned.width&&art.height==aligned.height)
                    PanePlan(art.width,art.height,bitmapPixels(art),bitmapPixels(aligned),s.invert,count,groups,reverse)
                }finally{if(aligned!==source)aligned.recycle()}
            }
            message=""
        }catch(e:CancellationException){throw e}catch(e:Exception){message=e.message?:"Separation failed"}
    }
    val original=base
    var displayed by remember(original){mutableStateOf<Pair<WallSettings,PanePlan>?>(null)}
    LaunchedEffect(original,wall){
        if(original!=null){
            displayed=wall to withContext(Dispatchers.Default){original.edited(wall.moves)}
        }
    }
    val current=displayed?.second
    val updating=current!=null && displayed?.first!=wall
    val unlocked=enabled&&!exporting&&!updating
    val setup=unlocked&&wall.moves.isEmpty()
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){uri:Uri?->
        if(uri!=null&&current!=null){
            exporting=true;lock(true);done=0
            scope.launch{
                try{
                    val counter=java.util.concurrent.atomic.AtomicInteger()
                    val ticker=launch{while(isActive){done=counter.get();delay(120)}}
                    try{
                        withContext(Dispatchers.IO){
                            context.contentResolver.openOutputStream(uri,"wt")?.use{stream->
                                exportPanes(current,paper,margin,stream,wall){counter.set(it)}
                            }?:error("Cannot open destination")
                        }
                    }finally{ticker.cancel()}
                    message="Saved $count aligned PNGs and PDFs, a map and assembly list."
                }catch(e:CancellationException){throw e}catch(e:Exception){message="Export failed. Discard incomplete ZIP. ${e.message}"}
                finally{exporting=false;lock(false)}
            }
        }
    }
    Text("FOURTH WALL",style=MaterialTheme.typography.headlineSmall,color=MaterialTheme.colorScheme.primary)
    Text("Pane 01 faces you. Photo tones guide placement. Connected mode keeps each continuous stroke together.")
    Text("$count panes • ${paper.label}")
    Slider(count.toFloat(),{change(wall.copy(panes=kotlin.math.round(it).toInt()))},enabled=setup,valueRange=2f..10f,steps=7)
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        FilterChip(groups,{change(wall.copy(groups=!groups))},label={Text("Connected")},enabled=setup)
        FilterChip(reverse,{change(wall.copy(reverse=!reverse))},label={Text("Reverse depth")},enabled=setup)
    }
    Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
        OutlinedButton({undoWall?.invoke()},enabled=unlocked&&undoWall!=null){Text("Undo")}
        OutlinedButton({redoWall?.invoke()},enabled=unlocked&&redoWall!=null){Text("Redo")}
        TextButton({confirmClear=true},enabled=unlocked&&wall.moves.isNotEmpty()){Text("Clear moves")}
    }
    if(confirmClear)AlertDialog(onDismissRequest={confirmClear=false},title={Text("Clear all pane moves?")},
        text={Text("This restores the automatic arrangement. Your stencil stays intact.")},
        confirmButton={TextButton({confirmClear=false;change(wall.copy(moves=emptyList()))}){Text("Clear")}},
        dismissButton={TextButton({confirmClear=false}){Text("Cancel")}})
    if(wall.moves.isNotEmpty())Text("${wall.moves.size} moves • Clear moves to change the automatic layout. Changing filters can change which ink is connected. Recheck the map after edits.")
    if(message.isNotEmpty())Text(message)
    if(updating)Text("Updating arrangement…")
    if(current!=null){
        Text("${current.active()} active • ${count-current.active()} empty. Empty slots stay in the export.")
        Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
            for(i in -1..count)FilterChip(layer==i,{layer=i},leadingIcon={
                if(i>0)Box(Modifier.size(14.dp).background(Color(current.colorFor(i))))
            },label={Text(when(i){-1->"Stack";0->"Map";else->i.toString()})})
        }
        var preview by remember(current,layer){mutableStateOf<Bitmap?>(null)}
        LaunchedEffect(current,layer,angle){
            val selected=layer
            val tilt=angle
            preview=withContext(Dispatchers.Default){
                if(selected>=0){
                    current.image(selected)
                }else{
                    val f=600f/maxOf(current.width,current.height)
                    val w=maxOf(1,(current.width*f).toInt());val h=maxOf(1,(current.height*f).toInt())
                    Bitmap.createBitmap(current.stack(w,h,(tilt*w*.3f).toInt()),w,h,Bitmap.Config.ARGB_8888)
                }
            }
        }
        if(layer>=0)PaneEditor(preview,current,layer,wall,unlocked,change)
        else preview?.let{Image(it.asImageBitmap(),"Stack preview",Modifier.fillMaxWidth().height(280.dp))}
        OutlinedButton(saveCopy,Modifier.fillMaxWidth(),enabled=unlocked){Text("Save project copy")}
        if(layer==-1){Text("Simulated viewing angle");Slider(angle,{angle=it},valueRange=-1f..1f)}
        if(layer>0)Text("Pane $layer • ${current.totals[layer-1]} ink pixels")
        if(s.mode==PrintEngine.Mode.GRAYSCALE)Text("Gray tones are split at 128 before separation.")
        if(exporting)LinearProgressIndicator(progress={done.toFloat()/count},modifier=Modifier.fillMaxWidth())
        Button({picker.launch("Fourth-Wall-$count.zip")},Modifier.fillMaxWidth(),enabled=unlocked&&current.active()>0){
            Text(if(exporting)"Exporting $done / $count" else "Export all panes")
        }
        Text("PDFs use Workshop paper size and alignment marks with a minimum 0.20 inch margin. Print each at 100%.",style=MaterialTheme.typography.bodySmall)
    }
}
