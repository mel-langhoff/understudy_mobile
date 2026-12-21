package art.understudyitstechnically.mobile

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.withContext

@Composable
fun MaterialPanel(stencil:Bitmap?,inverted:Boolean){
    var material by remember{mutableStateOf(MaterialProof.Material.RUBY)}
    var strength by remember{mutableIntStateOf(85)}
    var menu by remember{mutableStateOf(false)}
    var proof by remember{mutableStateOf<Bitmap?>(null)}
    var failed by remember{mutableStateOf<String?>(null)}
    LaunchedEffect(stencil,inverted,material,strength){
        proof=null;failed=null
        if(stencil==null)return@LaunchedEffect
        try{
            proof=withContext(Dispatchers.Default){
                val factor=minOf(1f,720f/maxOf(stencil.width,stencil.height))
                val small=Bitmap.createScaledBitmap(stencil,maxOf(1,(stencil.width*factor).toInt()),maxOf(1,(stencil.height*factor).toInt()),false)
                try{
                    val p=MaterialProof.proof(bitmapPixels(small),inverted,material,strength)
                    Bitmap.createBitmap(p,small.width,small.height,Bitmap.Config.ARGB_8888)
                }finally{if(small!==stencil)small.recycle()}
            }
        }catch(e:CancellationException){throw e}
        catch(e:Exception){failed=e.message?:"Could not build material preview"}
    }
    Column(verticalArrangement=Arrangement.spacedBy(9.dp)){
        Text("MATERIAL PROOF",color=Color(0xFFFFD36A),style=MaterialTheme.typography.titleLarge)
        Box{
            OutlinedButton({menu=true},Modifier.fillMaxWidth()){Text(material.label)}
            DropdownMenu(menu,{menu=false}){
                MaterialProof.Material.values().forEach{m->
                    DropdownMenuItem(text={Text(m.label)},onClick={material=m;menu=false})
                }
            }
        }
        Text("Mark contrast: $strength%")
        Slider(value=strength.toFloat(),onValueChange={strength=it.toInt()},valueRange=0f..100f,enabled=stencil!=null)
        proof?.let{img->Image(img.asImageBitmap(),"${material.label} proof",Modifier.fillMaxWidth().height(340.dp).background(Color(0xFF110A18)))}
        if(stencil==null)Text("Generate a stencil in Studio to see its material proof.")
        else if(proof==null&&failed==null)LinearProgressIndicator(Modifier.fillMaxWidth())
        failed?.let{Text(it,color=MaterialTheme.colorScheme.error)}
        Text("A flat color simulation for design decisions. Real engraving and woodburning vary with surface, lighting and tool technique. This preview never changes the printable stencil.",style=MaterialTheme.typography.bodySmall)
    }
}
