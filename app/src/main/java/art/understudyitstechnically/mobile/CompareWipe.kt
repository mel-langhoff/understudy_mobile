package art.understudyitstechnically.mobile

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.unit.*
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.roundToInt

/** Use the same crop, rotation and reflection as the working stencil. */
@Composable
fun CompareWipe(source:Bitmap?,art:Bitmap?,settings:EditSettings){
    var split by remember{mutableFloatStateOf(.5f)}
    var aligned by remember(source,settings.crop,settings.turns,settings.mirror){mutableStateOf<Bitmap?>(null)}
    LaunchedEffect(source,settings.crop,settings.turns,settings.mirror){
        if(source!=null)aligned=withContext(Dispatchers.Default){alignedPhoto(source,settings)}
    }
    val original=aligned
    if(original!=null&&art!=null&&original.width==art.width&&original.height==art.height){
        val a=original.asImageBitmap()
        val b=art.asImageBitmap()
        Canvas(Modifier.fillMaxWidth().height(340.dp)){
            val factor=minOf(size.width/a.width,size.height/a.height)
            val dest=IntSize((factor*a.width).roundToInt().coerceAtLeast(1),(factor*a.height).roundToInt().coerceAtLeast(1))
            val start=IntOffset(((size.width-dest.width)/2).roundToInt(),((size.height-dest.height)/2).roundToInt())
            val x=start.x+split*dest.width
            drawImage(b,dstOffset=start,dstSize=dest)
            clipRect(right=x){drawImage(a,dstOffset=start,dstSize=dest)}
            if(split>0f&&split<1f)drawLine(Color(0xffffb729),Offset(x,start.y.toFloat()),Offset(x,(start.y+dest.height).toFloat()),2.dp.toPx())
        }
    }else Box(Modifier.fillMaxWidth().height(340.dp)){LinearProgressIndicator(Modifier.fillMaxWidth())}
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween){
        TextButton({split=0f}){Text("Stencil")}
        TextButton({split=.5f}){Text("Half")}
        TextButton({split=1f}){Text("Photo")}
    }
    Slider(split,{split=it},Modifier.fillMaxWidth())
}
