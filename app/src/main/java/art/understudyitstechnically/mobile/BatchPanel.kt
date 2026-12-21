package art.understudyitstechnically.mobile

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import java.io.File
import java.util.Locale
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

data class BatchOutcome(val file:File,val success:Int,val failures:Int)
private data class BatchRow(val name:String,val entry:String,val report:PrintEngine.Report?,val error:String)
private fun csvRow(row:BatchRow):String{
    fun cell(s:String)=BatchNames.csv(s)
    fun metric(value:Double?)=value?.let{String.format(Locale.ROOT,"%.2f",it)}?:""
    val r=row.report
    return listOf(cell(row.name),cell(row.entry),cell(if(r==null)"FAILED" else "OK"),metric(r?.purity),metric(r?.coverage),metric(r?.bounds),metric(r?.density),cell(r?.verdict?:""),cell(row.error)).joinToString(",")+"\r\n"
}
suspend fun runBatch(context:Context,uris:List<Uri>,settings:EditSettings,onProgress:suspend (done:Int,message:String)->Unit):BatchOutcome{
    require(uris.size in 1..30){"Select 1–30 photos"}
    // Different source photos have no shared composition or manual strokes.
    val recipe=settings.recipe()
    val file=withContext(Dispatchers.IO){File.createTempFile("batch-",".zip",context.cacheDir)}
    try{
      return withContext(Dispatchers.IO){
        val rows=mutableListOf<BatchRow>()
        ZipOutputStream(file.outputStream().buffered()).use{zip->
            uris.forEachIndexed{i,uri->
                ensureActive()
                val title=runCatching{photoName(context,uri)}.getOrDefault("photo")
                onProgress(i,"Processing ${i+1}/${uris.size}: $title")
                var src:Bitmap?=null
                var rendered:Bitmap?=null
                var report:PrintEngine.Report?=null
                var error=""
                try{
                    src=loadPhoto(context,uri)
                    rendered=renderStencil(src,recipe)
                    report=PrintEngine.inspect(bitmapPixels(rendered),rendered.width,rendered.height,recipe.invert)
                }catch(e:CancellationException){
                    if(rendered!==src)rendered?.recycle();src?.recycle();throw e
                }catch(e:Exception){error=e.message?.take(240)?:"Could not process photo"}
                try{
                    ensureActive()
                    if(report!=null&&rendered!=null){
                        val entry=BatchNames.entry(i,title)
                        // An I/O failure aborts the archive; never report a partial PNG as success.
                        zip.putNextEntry(ZipEntry(entry))
                        check(rendered.compress(Bitmap.CompressFormat.PNG,100,zip)){"Could not write image"}
                        zip.closeEntry()
                        rows.add(BatchRow(title,entry,report,""))
                    }else rows.add(BatchRow(title,"",null,error.ifBlank{"Could not render photo"}))
                }finally{if(rendered!==src)rendered?.recycle();src?.recycle()}
                onProgress(i+1,"Completed ${i+1}/${uris.size}")
            }
            ensureActive()
            zip.putNextEntry(ZipEntry("director-report.csv"))
            val header="source,output,status,purity_percent,ink_percent,utilization_percent,edge_percent,verdict,error\r\n"
            zip.write(header.toByteArray(Charsets.UTF_8))
            for(row in rows)zip.write(csvRow(row).toByteArray(Charsets.UTF_8))
            zip.closeEntry()
        }
        ensureActive()
        BatchOutcome(file,rows.count{it.report!=null},rows.count{it.report==null})
      }
    }catch(e:Throwable){file.delete();throw e}
}
@Composable
fun BatchPanel(settings:EditSettings,personal:List<StylePreset>,onPending:(Boolean)->Unit,onActive:(Boolean)->Unit){
    val choices=babyStyles.map{it.copy(name=it.code()+" · "+it.name)}+studioStyles+personal.map{it.copy(name="My style · "+it.name)}
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var photos by remember{mutableStateOf(emptyList<Uri>())}
    var selection by remember{mutableIntStateOf(-1)}
    var progress by remember{mutableIntStateOf(0)}
    var status by remember{mutableStateOf("Select photos from your device.")}
    var outcome by remember{mutableStateOf<BatchOutcome?>(null)}
    var job by remember{mutableStateOf<Job?>(null)}
    var exported by remember{mutableStateOf(false)}
    var working by remember{mutableStateOf(false)}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenMultipleDocuments()){uris->
        if(uris.isNotEmpty()&&!working){
            if(uris.size>30)status="Choose at most 30 photos."
            else{
                outcome?.file?.delete();outcome=null;photos=uris.distinct();progress=0
                status="${photos.size} photos selected."
            }
        }
    }
    val exporter=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){uri->
        val done=outcome
        if(uri!=null&&done!=null&&!working){
            working=true;onActive(true)
            job=scope.launch{
                try{
                    status="Writing ZIP…"
                    withContext(Dispatchers.IO){
                        context.contentResolver.openOutputStream(uri,"wt")?.use{dst->done.file.inputStream().use{it.copyTo(dst)}}
                            ?:error("Cannot open destination")
                    }
                    exported=true;onPending(false);status="Exported ${done.success} stencil(s) and Director report."
                }catch(e:CancellationException){throw e}
                catch(e:Exception){status="ZIP export failed: ${e.message}. Destination may be incomplete."}
                finally{working=false;onActive(false)}
            }
        }
    }
    // Cleanup cache when the user deliberately leaves this page. Active jobs lock tabs.
    DisposableEffect(Unit){onDispose{job?.cancel();outcome?.file?.delete();onActive(false)}}
    Column(verticalArrangement=Arrangement.spacedBy(8.dp)){
        Text("BATCH STUDIO",color=Color(0xFFFFD36A),style=MaterialTheme.typography.titleLarge)
        Text("Apply a local style to up to 30 photos. The ZIP includes each stencil plus its Director evaluation.")
        Button({picker.launch(arrayOf("image/*"))},Modifier.fillMaxWidth(),enabled=!working&&(outcome==null||exported)){Text("SELECT PHOTOS (${photos.size})")}
        var menu by remember{mutableStateOf(false)}
        Box{
            OutlinedButton({menu=true},Modifier.fillMaxWidth(),enabled=!working){
                Text(if(selection<0)"Use current Studio filter" else choices[selection].name)
            }
            DropdownMenu(menu,{menu=false}){
                DropdownMenuItem(text={Text("Current Studio filter")},onClick={selection=-1;menu=false})
                choices.forEachIndexed{i,s->DropdownMenuItem(text={Text(s.name)},onClick={selection=i;menu=false})}
            }
        }
        Text("Crop, mirror, rotation and manual touch-ups are not copied to unrelated photos.",style=MaterialTheme.typography.bodySmall)
        Button({
            outcome?.file?.delete();outcome=null;exported=false;progress=0;working=true;onActive(true)
            val recipe=if(selection<0)settings else choices[selection].settings
            val inputs=photos.toList()
            job=scope.launch{
                try{
                    outcome=runBatch(context,inputs,recipe){count,label->withContext(Dispatchers.Main){progress=count;status=label}}
                    onPending(true);status="Batch complete. ${outcome?.success} succeeded, ${outcome?.failures} failed."
                }catch(e:CancellationException){status="Batch cancelled. No partial archive retained.";throw e}
                catch(e:Exception){status=e.message?:"Batch failed"}
                finally{working=false;onActive(false)}
            }
        },Modifier.fillMaxWidth(),enabled=photos.isNotEmpty()&&!working&&(outcome==null||exported)){Text("GENERATE BATCH")}
        if(working&&outcome==null){
            LinearProgressIndicator(progress={progress.toFloat()/photos.size.coerceAtLeast(1)},modifier=Modifier.fillMaxWidth())
            Text("$progress / ${photos.size} complete")
            OutlinedButton({job?.cancel()},Modifier.fillMaxWidth()){Text("Cancel after current operation")}
        }else if(working)LinearProgressIndicator(Modifier.fillMaxWidth())
        Text(status)
        outcome?.let{finished->
            Button({exporter.launch("Understudy-batch.zip")},Modifier.fillMaxWidth(),enabled=!working){Text("SAVE ZIP")}
            Text("${finished.success} successful • ${finished.failures} failed.",style=MaterialTheme.typography.bodySmall)
            if(!exported){
                Text("Save the ZIP before leaving Batch. Leaving discards this temporary file.")
                TextButton({finished.file.delete();outcome=null;onPending(false);status="Temporary archive discarded."},enabled=!working){Text("Discard ZIP")}
            }
        }
    }
}
