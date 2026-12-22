package art.understudyitstechnically.mobile

import android.graphics.Bitmap
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.pdf.PdfDocument
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.*
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.OutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipOutputStream

/** Render one full image at a time. Only small copies are drawn into the PDF. */
suspend fun makeProofPack(source:Bitmap,current:EditSettings,styles:List<StylePreset>,output:OutputStream,
                          progress:suspend (Int)->Unit){
    require(styles.size in 1..57 && styles.distinct().size==styles.size)
    val babies=styles.first().settings.technique!=0
    require(styles.all{(it.settings.technique!=0)==babies})
    val recipes=JSONArray()
    ZipOutputStream(output.buffered()).use{zip->
        val doc=PdfDocument()
        try{
            val pages=styles.chunked(6)
            pages.forEachIndexed{pageIndex,group->
                val page=doc.startPage(PdfDocument.PageInfo.Builder(612,792,pageIndex+1).create())
                try{
                    val c=page.canvas
                    val label=Paint(Paint.ANTI_ALIAS_FLAG).apply{textSize=16f;isFakeBoldText=true}
                    c.drawText(if(babies)"UNDERSTUDY    /    COSTUME / ENGRAVING PLATES" else "UNDERSTUDY    /    COSTUME / CLASSIC FILTERS",24f,32f,label)
                    label.textSize=10f
                    c.drawText("Page ${pageIndex+1} of ${pages.size}    •    Style proofs    •    Use Workshop for actual-size printing.",24f,49f,label)
                    group.forEachIndexed{i,style->
                        currentCoroutineContext().ensureActive()
                        val entry=style
                        val settings=styleForCurrent(style,current)
                        val image=renderStencil(source,settings)
                        try{
                            zip.putNextEntry(ZipEntry(entry.exportName()))
                            check(image.compress(Bitmap.CompressFormat.PNG,100,zip))
                            zip.closeEntry()
                            val report=PrintEngine.inspect(bitmapPixels(image),image.width,image.height,settings.invert)
                            recipes.put(JSONObject().put("file",entry.exportName()).put("style",style.name)
                                .put("code",entry.code()).put("collection",if(babies)"engraving-plates" else "classic-filters")
                                .put("number",entry.code().removePrefix("B").toInt()).put("family",entry.family)
                                .put("inkPercent",report.coverage).put("filter",settings.recipe().json()))
                            val x=24f+i%2*286f
                            val y=64f+i/2*238f
                            val scale=minOf(272f/image.width,204f/image.height)
                            val dx=(272f-image.width*scale)/2
                            val dy=(204f-image.height*scale)/2
                            val thumb=Bitmap.createScaledBitmap(image,maxOf(1,(image.width*scale*1.5f).toInt()),
                                maxOf(1,(image.height*scale*1.5f).toInt()),true)
                            c.drawBitmap(thumb,null,RectF(x+dx,y+dy,x+272f-dx,y+204f-dy),Paint(Paint.FILTER_BITMAP_FLAG))
                            c.drawText("${entry.code()}   ${style.name}   /   ${report.coverage.toInt()}% ink",x,y+219f,label)
                        }finally{image.recycle()}
                        progress(pageIndex*6+i+1)
                    }
                }finally{doc.finishPage(page)}
            }
            currentCoroutineContext().ensureActive()
            zip.putNextEntry(ZipEntry("proofs.pdf"));doc.writeTo(zip);zip.closeEntry()
            zip.putNextEntry(ZipEntry("filters.json"));zip.write(recipes.toString(2).toByteArray());zip.closeEntry()
        }finally{doc.close()}
    }
}

@Composable
fun ProofPack(source:Bitmap,current:EditSettings,styles:List<StylePreset>,enabled:Boolean,lock:(Boolean)->Unit,library:List<StylePreset>){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var status by remember(source){mutableStateOf("")}
    var running by remember{mutableStateOf<Job?>(null)}
    var done by remember{mutableIntStateOf(0)}
    var count by remember{mutableIntStateOf(0)}
    var pending by remember{mutableStateOf<File?>(null)}
    var saving by remember{mutableStateOf(false)}
    DisposableEffect(Unit){onDispose{pending?.delete()}}
    fun finish(){pending?.delete();pending=null;saving=false;running=null;lock(false)}
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("application/zip")){uri->
        val file=pending
        if(uri==null||file==null){status="Save cancelled.";finish()}
        else{
            saving=true
            scope.launch{
                try{
                    withContext(Dispatchers.IO){
                        context.contentResolver.openOutputStream(uri,"wt")?.use{out->file.inputStream().use{it.copyTo(out)}}
                            ?:error("Cannot open destination")
                    }
                    status="Saved $count PNGs, a comparison PDF and filter settings."
                }catch(e:CancellationException){throw e}
                catch(e:Exception){status="Could not save ZIP. Discard any partial copy. ${e.message}"}
                finally{finish()}
            }
        }
    }
    fun start(selected:List<StylePreset>){
        if(running!=null||pending!=null||selected.isEmpty())return
        count=selected.size;done=0;lock(true);status="Preparing $count styles…"
        running=scope.launch(start=CoroutineStart.LAZY){
            var handedOff=false
            var temp:File?=null
            try{
                val file=File.createTempFile("style-proofs-",".zip",context.cacheDir)
                temp=file
                val started=android.os.SystemClock.elapsedRealtime()
                withContext(Dispatchers.IO){
                    file.outputStream().use{out->
                        makeProofPack(source,current,selected,out){n->
                            withContext(Dispatchers.Main){
                                done=n
                                val eta=(android.os.SystemClock.elapsedRealtime()-started)*(count-n)/n/1000
                                status=if(n==count)"Finishing PDF…" else "$n / $count   •   ${selected[n-1].name}   •   ~${eta}s left"
                            }
                        }
                    }
                }
                ensureActive()
                pending=file;saving=true;status="Choose where to save."
                save.launch(if(selected.first().settings.technique!=0)"Costume-Plates-$count.zip" else "Costume-Classic-$count.zip")
                handedOff=true
            }catch(e:CancellationException){status="Cancelled. Temporary files removed.";throw e}
            catch(e:Exception){status="Export stopped. ${e.message}"}
            finally{
                if(!handedOff){temp?.delete();finish()}
            }
        }
        running?.start()
    }
    Button({start(library)},Modifier.fillMaxWidth(),enabled=enabled&&running==null){Text("Export all 57 styles")}
    if(styles.isNotEmpty())OutlinedButton({start(styles)},Modifier.fillMaxWidth(),enabled=enabled&&running==null){
        Text("Export picks  ·  ${styles.size}/6")
    }
    if(running!=null){
        LinearProgressIndicator(progress={done.toFloat()/count.coerceAtLeast(1)},modifier=Modifier.fillMaxWidth())
        if(!saving)TextButton({running?.cancel()}){Text("Cancel export")}
    }
    if(status.isNotEmpty())Text(status)
}
