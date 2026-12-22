package art.understudyitstechnically.mobile

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject

private data class ImportedTake(
    val source: Bitmap, val raw: Bitmap, val art: Bitmap,
    val artBytes: ByteArray, val meta: JSONObject, val review: JSONObject?,
    val width: Int, val height: Int
)

private fun preview(bytes: ByteArray): Bitmap {
    val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
    require(bounds.outMimeType == "image/png" && bounds.outWidth in 1..8192 &&
        bounds.outHeight in 1..8192 && bounds.outWidth.toLong()*bounds.outHeight <= 32_000_000) {
        "Unsupported PNG dimensions (maximum 32 megapixels)."
    }
    var sample = 1
    while (maxOf(bounds.outWidth, bounds.outHeight) / sample > 3200) sample *= 2
    val options = BitmapFactory.Options().apply { inSampleSize = sample; inPreferredConfig = Bitmap.Config.ARGB_8888 }
    val image = BitmapFactory.decodeByteArray(bytes,0,bytes.size,options) ?: error("Invalid PNG")
    val scale = minOf(1f,1600f/maxOf(image.width,image.height))
    val resized = Bitmap.createScaledBitmap(image,maxOf(1,(image.width*scale).toInt()),maxOf(1,(image.height*scale).toInt()),true)
    if(resized!==image) image.recycle()
    return resized
}

private fun imported(archive: CostumeTake): ImportedTake {
    val meta = JSONObject(archive.get("take.json").toString(Charsets.UTF_8))
    require(meta.optInt("version") == 3 && meta.optString("style").isNotBlank() &&
        meta.optString("mode") in listOf("Artistic","Stencil")) { "Expected a Costume Department 3 or 3.5 take." }
    val review = archive.get("review.json")?.let { JSONObject(it.toString(Charsets.UTF_8)) }
    val artBytes = archive.get("art.png")
    val bounds=BitmapFactory.Options().apply{inJustDecodeBounds=true}
    BitmapFactory.decodeByteArray(artBytes,0,artBytes.size,bounds)
    return ImportedTake(preview(archive.get("source.png")),preview(archive.get("raw.png")),
        preview(artBytes),artBytes,meta,review,bounds.outWidth,bounds.outHeight)
}

/** Desktop FLUX artwork stays offline. Original PNG is copied without any re-encoding. */
@Composable
fun CostumeTransfer(enabled:Boolean, lock:(Boolean)->Unit, onOpen:(Bitmap,String)->Unit) {
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var take by remember{mutableStateOf<ImportedTake?>(null)}
    var busy by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    var comparison by remember{mutableIntStateOf(0)}
    fun work(block:suspend ()->Unit){
        if(busy)return
        busy=true;lock(true);message=""
        scope.launch{
            try{block()}catch(e:CancellationException){throw e}catch(e:Exception){message=e.message?:"Transfer failed"}
            finally{busy=false;lock(false)}
        }
    }
    val open=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null)work{
            val loaded=withContext(Dispatchers.IO){
                context.contentResolver.openInputStream(uri)?.let{imported(CostumeTake.read(it))}
                    ?:error("Cannot open transfer ZIP")
            }
            take=loaded;comparison=0
            message="Windows take imported temporarily. Export or open in Studio to keep it."
        }
    }
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")){uri->
        val selected=take
        if(uri!=null&&selected!=null)work{
            withContext(Dispatchers.IO){
                context.contentResolver.openOutputStream(uri,"wt")?.use{it.write(selected.artBytes)}
                    ?:error("Cannot open destination")
            }
            message="Original Windows artwork exported at full resolution."
        }
    }
    Text("Windows takes",style=MaterialTheme.typography.titleLarge)
    Text("Import a take ZIP from Windows Costume Department 3 or 3.5. Compare and preserve the original artwork. FLUX generation stays on Windows.")
    OutlinedButton({open.launch(arrayOf("application/zip","application/x-zip-compressed","application/octet-stream"))},
        enabled=enabled&&!busy,modifier=Modifier.fillMaxWidth()){Text("Import Windows take")}
    if(busy)LinearProgressIndicator(Modifier.fillMaxWidth())
    if(message.isNotBlank())Text(message)
    take?.let{t->
        Text("${t.meta.optString("style")} · ${t.meta.optString("mode")}",style=MaterialTheme.typography.titleMedium)
        Text("${t.width} × ${t.height} px · Seed ${t.meta.optString("seed","—")}")
        t.review?.optString("decision")?.takeIf{it.isNotBlank()}?.let{Text("Windows review: $it")}
        Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
            FilterChip(comparison==0,{comparison=0},label={Text("Source")})
            FilterChip(comparison==1,{comparison=1},label={Text("Raw")})
        }
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            Column(Modifier.weight(1f)){
                Text(if(comparison==0)"Prepared source" else "Raw artwork")
                Image((if(comparison==0)t.source else t.raw).asImageBitmap(),null,Modifier.fillMaxWidth().height(200.dp))
            }
            Column(Modifier.weight(1f)){
                Text("Finished artwork")
                Image(t.art.asImageBitmap(),"Finished Windows artwork",Modifier.fillMaxWidth().height(200.dp))
            }
        }
        Text("Preview is scaled. Export preserves the original PNG bytes. Opening in Studio uses the mobile working resolution and applies its filters.")
        Button({save.launch("costume-${t.meta.optString("id","take").replace(Regex("[^A-Za-z0-9_-]"),"_").take(80)}.png")},
            enabled=enabled&&!busy,modifier=Modifier.fillMaxWidth()){Text("Export original PNG")}
        OutlinedButton({onOpen(t.art,"Costume ${t.meta.optString("style")}")},enabled=enabled&&!busy,
            modifier=Modifier.fillMaxWidth()){Text("Open artwork in Studio")}
    }
}
