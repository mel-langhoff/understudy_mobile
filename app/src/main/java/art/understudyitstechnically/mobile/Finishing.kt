package art.understudyitstechnically.mobile

import android.graphics.Bitmap
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.*
import java.util.zip.*

private val operations=listOf("Clean speckles","Thicken ink","Thin ink","Erase to white","Fill black")
internal data class PatchEdit(val box:List<Int>,val op:Int,val enabled:Boolean=true)

@Composable
internal fun Finishing(base:Bitmap,preview:Bitmap,initial:List<PatchEdit>,free:Boolean,
                       commit:(Bitmap,List<PatchEdit>)->Unit,busy:(Boolean)->Unit){
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    val w=base.width
    val h=base.height
    var open by remember{mutableStateOf(false)}
    var a by remember{mutableStateOf(Offset.Zero)}
    var z by remember{mutableStateOf(Offset(1f,1f))}
    var status by remember{mutableStateOf("")}
    var op by remember{mutableIntStateOf(0)}
    fun launch(work: suspend ()->Unit){
        busy(true)
        scope.launch(start=CoroutineStart.UNDISPATCHED){
            try{work()}catch(e:CancellationException){throw e}
            catch(e:Exception){status=e.message?:"Finishing failed"}
            finally{busy(false)}
        }
    }
    fun render(next:List<PatchEdit>){
        heatWarning(ctx)?.let{status=it;return}
        launch{
            val result=if(next.isEmpty())base else runInterruptible(Dispatchers.Default){
                val pixels=bitmapPixels(base)
                for(layer in next)if(layer.enabled){
                    val (l,t,r,b)=layer.box
                    Region.apply(pixels,w,l,t,r,b,layer.op)
                }
                Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888)
            }
            commit(result,next)
            status="Preview updated"
        }
    }
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/octet-stream")){uri->
        if(uri!=null)launch{
            withContext(Dispatchers.IO){
                val layers=JSONArray()
                for((i,e) in initial.withIndex()){
                    layers.put(JSONObject().put("name","${i+1} · ${operations[e.op]}").put("box",JSONArray(e.box))
                        .put("operation",operations[e.op]).put("amount",1).put("enabled",e.enabled))
                }
                val session=JSONObject().put("version",1).put("layers",layers)
                ZipOutputStream(requireNotNull(ctx.contentResolver.openOutputStream(uri,"wt")).buffered()).use{zip->
                    zip.putNextEntry(ZipEntry("base.png"))
                    check(base.compress(Bitmap.CompressFormat.PNG,100,zip))
                    zip.closeEntry()
                    zip.putNextEntry(ZipEntry("session.json"))
                    zip.write(session.toString().toByteArray())
                    zip.closeEntry()
                }
            }
            status="Saved for Windows Finishing Room"
        }
    }
    FilterChip(open,{open=!open},enabled=free,label={Text("Finishing Room · ${initial.size} layers")})
    if(!open)return
    Text("Drag a rectangle on the image. The initial selection covers the whole stencil.")
    Box(Modifier.fillMaxWidth().aspectRatio(w.toFloat()/h)){
        Image(preview.asImageBitmap(),"Stencil selection",Modifier.fillMaxSize(),contentScale=ContentScale.FillBounds)
        Canvas(Modifier.fillMaxSize().pointerInput(free){
            if(free)detectDragGestures(onDragStart={p->
                a=Offset((p.x/size.width).coerceIn(0f,1f),(p.y/size.height).coerceIn(0f,1f))
                z=a
            }){change,_->
                change.consume()
                z=Offset((change.position.x/size.width).coerceIn(0f,1f),(change.position.y/size.height).coerceIn(0f,1f))
            }
        }){
            val origin=Offset(minOf(a.x,z.x)*size.width,minOf(a.y,z.y)*size.height)
            val area=Size(kotlin.math.abs(a.x-z.x)*size.width,kotlin.math.abs(a.y-z.y)*size.height)
            drawRect(Color(0x22E00068),origin,area)
            drawRect(Color(0xFFE00068),origin,area,style=Stroke(2.dp.toPx()))
        }
    }
    TextButton({a=Offset.Zero;z=Offset(1f,1f)},enabled=free){Text("Select all")}
    Row(Modifier.horizontalScroll(rememberScrollState())){
        operations.forEachIndexed{i,title->FilterChip(op==i,{op=i},enabled=free,label={Text(title)})}
    }
    Button({
        val l=(minOf(a.x,z.x)*w).toInt().coerceAtMost(w-1)
        val t=(minOf(a.y,z.y)*h).toInt().coerceAtMost(h-1)
        val r=kotlin.math.ceil(maxOf(a.x,z.x)*w).toInt().coerceIn(l+1,w)
        val b=kotlin.math.ceil(maxOf(a.y,z.y)*h).toInt().coerceIn(t+1,h)
        render(initial+PatchEdit(listOf(l,t,r,b),op))
    },enabled=free&&initial.size<12&&a.x!=z.x&&a.y!=z.y){Text("Add layer · ${operations[op]}")}
    initial.forEachIndexed{i,e->
        Row{
            FilterChip(e.enabled,{render(initial.mapIndexed{j,x->if(j==i)x.copy(enabled=!x.enabled) else x})},
                enabled=free,label={Text("${i+1} · ${operations[e.op]}")})
            TextButton({render(initial.filterIndexed{j,_->j!=i})},enabled=free){Text("Remove")}
        }
    }
    if(initial.isNotEmpty()){
        Text("Tap a layer to toggle it. Remove all layers to return to brush editing.")
        OutlinedButton({save.launch("Understudy.finish")},enabled=free){Text("Save editable Windows session")}
    }
    Text(status)
}
