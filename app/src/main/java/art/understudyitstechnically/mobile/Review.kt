package art.understudyitstechnically.mobile

import android.graphics.Bitmap
import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import org.json.*
import java.util.zip.*
import java.security.MessageDigest

fun heatWarning(ctx:Context):String? {
    val power=ctx.getSystemService(Context.POWER_SERVICE) as android.os.PowerManager
    if(android.os.Build.VERSION.SDK_INT>=29 && power.currentThermalStatus>=android.os.PowerManager.THERMAL_STATUS_SEVERE)return "Phone is hot. Let it cool before rendering."
    val info=android.app.ActivityManager.MemoryInfo()
    (ctx.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager).getMemoryInfo(info)
    return if(info.lowMemory)"Low memory. Close other apps and retry." else null
}

private fun fingerprint(im:Bitmap):String {
    val md=MessageDigest.getInstance("SHA-256")
    md.update("${im.width}x${im.height}".toByteArray())
    val row=IntArray(im.width)
    val bytes=java.nio.ByteBuffer.allocate(im.width*4)
    for(y in 0 until im.height){
        im.getPixels(row,0,row.size,0,y,row.size,1)
        bytes.asIntBuffer().put(row)
        md.update(bytes.array())
    }
    return android.util.Base64.encodeToString(md.digest(),android.util.Base64.NO_WRAP)
}

private fun ZipOutputStream.entry(name:String,body:()->Unit){
    putNextEntry(ZipEntry(name))
    body()
    closeEntry()
}

@Composable
fun Review(src:Bitmap,settings:EditSettings,raw:Bitmap,art:Bitmap,id:Int,name:String,cut:Int,learned:Boolean,corrected:Boolean,recipe:String,free:Boolean,lock:(Boolean)->Unit,load:(IntArray)->Unit){
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    val store=remember{ctx.getSharedPreferences("rehearsal40",Context.MODE_PRIVATE)}
    var decision by remember(art){mutableStateOf("")}
    var note by remember{mutableStateOf("")}
    var held by remember{mutableStateOf(false)}
    var message by remember{mutableStateOf("")}
    var working by remember{mutableStateOf(false)}
    var count by remember{mutableIntStateOf(store.all.size)}
    var candidate by remember{mutableStateOf<IntArray?>(null)}
    val ready=free&&!working
    fun work(task:suspend ()->String){
        working=true
        lock(true)
        scope.launch(start=CoroutineStart.UNDISPATCHED){
            try{message=task()}catch(e:CancellationException){throw e}
            catch(e:Exception){message=e.message?:"Review failed"}
            finally{working=false;lock(false)}
        }
    }
    val saveModel=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/json")){uri->
        val lut=candidate
        if(uri!=null&&lut!=null)work{
            withContext(Dispatchers.IO){
                val data=JSONObject().put("version",1).put("lookup",JSONArray(lut.toList())).put("origin","Android 4.0")
                requireNotNull(ctx.contentResolver.openOutputStream(uri,"wt")).use{it.write(data.toString().toByteArray())}
                "Ink lookup saved • import it again in Costume Department"
            }
        }
    }
    val export=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){uri->
        if(uri!=null)work{
            withContext(Dispatchers.IO){
                val source=alignedPhoto(src,settings)
                try{
                    val meta=JSONObject().put("style",name).put("base",id).put("mode","Stencil")
                        .put("threshold",cut).put("recipe",recipe).put("operation",if(learned)"Learned ink" else if(corrected)"Manual correction" else "Mobile")
                    val review=JSONObject().put("decision",decision).put("note",note).put("benchmark",held&&decision=="Approved")
                    ZipOutputStream(requireNotNull(ctx.contentResolver.openOutputStream(uri,"wt")).buffered()).use{zip->
                        zip.setLevel(0)
                        for((key,img) in listOf("source" to source,"raw" to raw,"art" to art)){
                            zip.entry("$key.png"){check(img.compress(Bitmap.CompressFormat.PNG,100,zip))}
                        }
                        zip.entry("take.json"){zip.write(meta.toString().toByteArray())}
                        zip.entry("review.json"){zip.write(review.toString().toByteArray())}
                    }
                }finally{if(source!==src)source.recycle()}
                "Review ZIP saved"
            }
        }
    }
    Text("Rehearsal · $count local photos",style=MaterialTheme.typography.titleLarge)
    Text("Local learning keeps one approved pixel histogram per original. Saving another approval replaces it. ZIPs include your photo.")
    for(d in listOf("Approved","Rework","Rejected"))FilterChip(decision==d,{decision=d},enabled=ready,label={Text(d)})
    OutlinedTextField(note,{note=it.take(500)},enabled=ready,label={Text("Notes or reason")})
    if(decision=="Approved")FilterChip(held,{held=!held},enabled=ready,label={Text("Reserve for benchmark")})
    Button({export.launch("Mobile-take-$id.zip")},enabled=ready&&(decision=="Approved"||decision.isNotEmpty()&&note.isNotBlank())){Text("Export review for Windows")}
    if(decision=="Approved"&&!learned)OutlinedButton({
        work{
            withContext(Dispatchers.Default){
                val row=Apprentice.histogram(bitmapPixels(raw),bitmapPixels(art),art.width,art.height)
                require(row.take(256).sum()>0&&row.drop(256).sum()>0){"Blank stencil"}
                val key=fingerprint(src)
                val item=JSONObject().put("held",held).put("bins",JSONArray(row.toList())).put("raw",fingerprint(raw)).put("target",fingerprint(art))
                for((other,value) in store.all)if(other!=key){
                    val old=JSONObject(value.toString())
                    require(old.getString("target")!=item.getString("target")&&old.getString("raw")!=item.getString("raw")){"Duplicate target or artwork"}
                }
                check(store.edit().putString(key,item.toString()).commit())
            }
            candidate=null;count=store.all.size;"Saved locally"
        }
    },enabled=ready){Text("Save local example")}
    Text("Use two different training photos and a third for benchmarking. Learned takes are excluded.")
    OutlinedButton({
        work{
            val result=withContext(Dispatchers.Default){
                val rows=store.all.values.map{JSONObject(it.toString())}
                fun bins(j:JSONObject)=IntArray(512){j.getJSONArray("bins").getInt(it)}
                val test=rows.filter{it.getBoolean("held")}.map{bins(it)}
                require(test.isNotEmpty()){"Reserve a benchmark first"}
                val lut=Apprentice.train(rows.filterNot{it.getBoolean("held")}.map{bins(it)}.toTypedArray())
                fun score(model:IntArray?)=test.map{Apprentice.overlap(it,model)}.average().toInt()
                lut to "Benchmark ink overlap · cutoff ${score(null)}% · learned ${score(lut)}%"
            }
            candidate=result.first;result.second
        }
    },enabled=ready){Text("Train ink candidate")}
    candidate?.let{lut->
        OutlinedButton({saveModel.launch("ink-candidate.json")},enabled=ready){Text("Save ink lookup")}
        Button({load(lut)},enabled=ready){Text("Try candidate • clears current result")}}
    TextButton({work{
        withContext(Dispatchers.IO){check(store.edit().remove(fingerprint(src)).commit())}
        candidate=null;count=store.all.size;"No example retained for this photo"
    }},enabled=ready&&count>0){Text("Forget this photo’s example")}
    if(message.isNotBlank())Text(message)
}
