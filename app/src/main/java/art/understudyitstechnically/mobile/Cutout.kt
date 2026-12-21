package art.understudyitstechnically.mobile

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import kotlin.math.roundToInt

private data class LiftProof(val image:Bitmap,val removed:Int,val visible:Int)

@Composable
fun Cutout(source:Bitmap?,enabled:Boolean,apply:(Bitmap)->Unit){
    Text("COLOR LIFT",style=MaterialTheme.typography.titleLarge)
    if(source==null){Text("Import a photo in Studio first.");return}
    Text("Tap a plain background. Pink shows what will disappear. Lower tolerance if the color spreads into your subject.")
    var taps by remember(source){mutableStateOf(emptyList<Int>())}
    var tolerance by remember(source){mutableIntStateOf(24)}
    var original by remember(source){mutableStateOf(false)}
    var proof by remember(source,taps,tolerance){mutableStateOf<LiftProof?>(null)}
    val worker=remember{java.util.concurrent.Executors.newSingleThreadExecutor().asCoroutineDispatcher()}
    DisposableEffect(worker){onDispose{worker.close()}}
    val w=source.width
    val h=source.height
    LaunchedEffect(source,taps,tolerance){
        if(taps.isEmpty())return@LaunchedEffect
        val selected=taps.toIntArray()
        val value=tolerance
        delay(150)
        proof=withContext(worker){
            val pixels=bitmapPixels(source)
            val cut=ColorLift.cut(pixels,w,h,selected,value)
            ensureActive()
            var removed=0
            var visible=0
            for(i in cut.indices){
                if(pixels[i] ushr 24 != 0 && cut[i]==0)removed++
                if(cut[i] ushr 24 != 0)visible++
            }
            LiftProof(Bitmap.createBitmap(cut,w,h,Bitmap.Config.ARGB_8888),removed,visible)
        }
    }
    val result=proof
    val shown=if(original)source else result?.image?:source
    val bitmap=shown.asImageBitmap()
    Canvas(Modifier.fillMaxWidth().height(335.dp).pointerInput(source,enabled){
        if(enabled)detectTapGestures{p->
            val v=RetouchStroke.Viewport(size.width,size.height,w,h,1f,0f,0f)
            if(v.contains(p.x,p.y)&&taps.size<16){
                val x=((p.x-v.left)*w/v.width).toInt().coerceIn(0,w-1)
                val y=((p.y-v.top)*h/v.height).toInt().coerceIn(0,h-1)
                val pos=y*w+x
                if(pos !in taps){taps=taps+pos;original=false}
            }
        }
    }){
        val v=RetouchStroke.Viewport(size.width.roundToInt(),size.height.roundToInt(),w,h,1f,0f,0f)
        drawRect(Color(0xffff3399),Offset(v.left,v.top),androidx.compose.ui.geometry.Size(v.width,v.height))
        drawImage(bitmap,dstOffset=IntOffset(v.left.roundToInt(),v.top.roundToInt()),
            dstSize=IntSize(v.width.roundToInt().coerceAtLeast(1),v.height.roundToInt().coerceAtLeast(1)))
        for(i in taps){
            val point=Offset(v.left+(i%w+.5f)*v.width/w,v.top+(i/w+.5f)*v.height/h)
            drawCircle(Color.Black,5.dp.toPx(),point)
            drawCircle(Color.White,3.dp.toPx(),point)
        }
    }
    Text("Tolerance $tolerance   •   ${taps.size}/16 taps")
    Slider(tolerance.toFloat(),{tolerance=it.roundToInt()},enabled=enabled,valueRange=0f..120f)
    Row{
        TextButton({taps=taps.dropLast(1)},enabled=enabled&&taps.isNotEmpty()){Text("Undo tap")}
        TextButton({taps=emptyList()},enabled=enabled&&taps.isNotEmpty()){Text("Clear")}
        FilterChip(original,{original=!original},label={Text("Original")})
    }
    if(result==null&&taps.isNotEmpty())LinearProgressIndicator(Modifier.fillMaxWidth())
    if(result!=null)Text(when{
        result.visible==0 -> "The entire subject would disappear. Reduce tolerance."
        result.removed==0 -> "Tap an opaque part of the background."
        else -> "${result.removed} pixels selected. The original stays available in Studio."
    })
    Button({if(result!=null)apply(result.image)},Modifier.fillMaxWidth(),
        enabled=enabled&&result!=null&&result.removed>0&&result.visible>0&&!original){Text("Apply cutout")}
    Text("This edits the full source before crop and rotation. Apply before leaving this tool. For complex scenery, try the optional Backstage model.",style=MaterialTheme.typography.bodySmall)
}
