package art.understudyitstechnically.mobile

import android.content.Context
import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import kotlin.math.*

val LocalPalace=staticCompositionLocalOf{false}
val LocalSwitch=staticCompositionLocalOf<()->Unit>{{}}
@Composable fun UnderstudyRoot(){
    val context=LocalContext.current
    val prefs=remember{context.getSharedPreferences("appearance",Context.MODE_PRIVATE)}
    var theatre by remember{mutableStateOf(prefs.getBoolean("theatre",true))}
    val change:()->Unit={theatre=!theatre;prefs.edit().putBoolean("theatre",theatre).apply()}
    val scheme=if(theatre)darkColorScheme(primary=Color(0xFFFFD477),onPrimary=Color(0xFF081522),
        secondary=Color(0xFF52EADD),background=Color(0xFF06121C),surface=Color(0xFF0A2835),
        surfaceVariant=Color(0xFF113C47),onSurface=Color(0xFFFFF6DA),onSurfaceVariant=Color(0xFFBCE4E9))
    else darkColorScheme(primary=Color(0xFFFFD36A),onPrimary=Color.Black,secondary=Color(0xFFFF39A8),
        background=Color(0xFF160B24),surface=Color(0xFF291338),onSurface=Color(0xFFFFEEFA))
    CompositionLocalProvider(LocalPalace provides theatre,LocalSwitch provides change){
        MaterialTheme(colorScheme=scheme){Studio()}
    }
}
@Composable fun PalaceFan(){
    Canvas(Modifier.size(72.dp)){
        val origin=Offset(size.width/2,size.height*.88f)
        val gold=Color(0xFFFFD477)
        for(i in -6..6){
            val a=i*PI/15
            val r=size.width*(.8f-abs(i)*.052f)
            val end=Offset(origin.x+sin(a).toFloat()*r,origin.y-cos(a).toFloat()*r)
            drawLine(if(i%2==0)gold else Color(0xFF52EADD),origin,end,2.dp.toPx())
            drawCircle(gold,2.dp.toPx(),end)
        }
        drawLine(gold,Offset(size.width*.2f,origin.y),Offset(size.width*.8f,origin.y),3.dp.toPx())
    }
}
private data class Trial(val name:String,val art:Bitmap,val ms:Long,val report:PrintEngine.Report,val settings:EditSettings)
@Composable fun ModelTrials(photo:Bitmap?,current:EditSettings,choose:(EditSettings)->Unit){
    Text("Filter comparison",style=MaterialTheme.typography.titleLarge)
    Text("Compare the same photo at up to 640 px. Times include rendering on this device. Coverage measures ink, not likeness.")
    if(photo==null){Text("Import a photo in Studio first.");return}
    var trials by remember(photo,current){mutableStateOf(emptyList<Trial>())}
    var failure by remember{mutableStateOf("")}
    LaunchedEffect(photo,current){
        try{
            trials=withContext(Dispatchers.Default){
                val factor=minOf(1f,640f/max(photo.width,photo.height))
                val small=Bitmap.createScaledBitmap(photo,max(1,(photo.width*factor).toInt()),max(1,(photo.height*factor).toInt()),true)
                try{
                    listOf(PrintEngine.Mode.STROKENET,PrintEngine.Mode.HYBRID,PrintEngine.Mode.GLOBAL).map{mode->
                        ensureActive()
                        val s=current.copy(technique=0,mode=mode,threshold=128,contrast=100,brightness=0,smooth=true,cleanup=0,thickness=0)
                        val start=System.nanoTime()
                        val image=renderStencil(small,s)
                        val elapsed=(System.nanoTime()-start)/1000000
                        Trial(mode.name,image,elapsed,PrintEngine.inspect(bitmapPixels(image),image.width,image.height,s.invert),s)
                    }
                }finally{if(small!==photo)small.recycle()}
            }
        }catch(e:CancellationException){throw e}catch(e:Exception){failure=e.message?:"Could not run comparison"}
    }
    if(failure.isNotEmpty())Text(failure)
    else if(trials.isEmpty())LinearProgressIndicator(Modifier.fillMaxWidth())
    for(t in trials){
        Text("${t.name}  ·  ${t.ms} ms  ·  ${t.report.coverage.roundToInt()}% ink",color=MaterialTheme.colorScheme.primary)
        Image(t.art.asImageBitmap(),t.name,Modifier.fillMaxWidth().height(230.dp))
        OutlinedButton({choose(t.settings)},Modifier.fillMaxWidth()){Text("Use ${t.name}")}
    }
    Text("StrokeNet uses a small neural network trained on synthetic shapes. It has no face recognition or generative model. Selecting a trial resets tone and cleanup settings while preserving composition and hand edits.")
}
