package art.understudyitstechnically.mobile

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONObject

private fun sample(sheet:Bitmap,id:Int):Bitmap {
    if(id==1)return Bitmap.createBitmap(sheet,28,126,241,242)
    val row=if(id<10)(id-2)/4 else 2+(id-10)/6
    val col=if(id<10)2+(id-2)%4 else (id-10)%6
    return Bitmap.createBitmap(sheet,28+125*col,listOf(126,269,411,553,696,838,981,1123,1265,1407)[row],114,116)
}

@Composable
fun CostumeRoom(source:Bitmap?,current:EditSettings,lock:(Boolean)->Unit,send:(Bitmap,String)->Unit){
    val ctx=LocalContext.current
    val scope=rememberCoroutineScope()
    val sheet=remember{ctx.assets.open("banjo.webp").use{requireNotNull(BitmapFactory.decodeStream(it))}}
    val names=remember{ctx.assets.open("costumes.txt").bufferedReader().use{it.readLines()}}
    var query by remember{mutableStateOf("")}
    var page by remember(query){mutableIntStateOf(0)}
    var selected by remember{mutableIntStateOf(1)}
    var stencil by remember{mutableStateOf(true)}
    var threshold by remember{mutableIntStateOf(128)}
    var model by remember{mutableStateOf<IntArray?>(null)}
    var useModel by remember{mutableStateOf(false)}
    var job by remember{mutableStateOf<Job?>(null)}
    var status by remember{mutableStateOf("")}
    val free=job==null
    var cached by remember(source,current){mutableStateOf<Pair<Int,Bitmap>?>(null)}
    var output by remember(source,current,selected,stencil,threshold,useModel,model){mutableStateOf<Bitmap?>(null)}
    val save=rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")){uri->
        val image=output
        if(uri!=null&&image!=null)scope.launch{
            try{withContext(Dispatchers.IO){
                ctx.contentResolver.openOutputStream(uri,"wt")?.use{check(image.compress(Bitmap.CompressFormat.PNG,100,it))}?:error("No destination")
            };status="PNG saved"}catch(e:Exception){status=e.message?:"Save failed"}
        }
    }
    val load=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null)scope.launch{
            try{
                model=withContext(Dispatchers.IO){
                    val buf=ByteArray(131073)
                    val count=ctx.contentResolver.openInputStream(uri)?.use{input->
                        var n=0
                        while(n<buf.size){val got=input.read(buf,n,buf.size-n);if(got<=0)break;n+=got}
                        n
                    }?:error("Cannot open file")
                    require(count<buf.size)
                    val j=JSONObject(String(buf,0,count,Charsets.UTF_8))
                    val lut=j.getJSONArray("lookup")
                    require(j.getInt("version")==1&&lut.length()==256)
                    IntArray(256){i->lut.getInt(i).also{require(it==0||it==255)}}
                }
                useModel=true;status="Rehearsal ink loaded for this session"
            }catch(e:Exception){status="Choose a Windows 3.5 ink-candidate.json under 128 KiB"}
        }
    }
    Text("Banjo, 57 Ways",style=MaterialTheme.typography.titleLarge)
    Text("Style references • Local filters approximate the artwork.")
    OutlinedTextField(query,{query=it.take(50)},enabled=free,label={Text("Search styles")},singleLine=true,modifier=Modifier.fillMaxWidth())
    val ids=(1..57).filter{names[it-1].contains(query,true)||it.toString().padStart(2,'0').contains(query)}
    if(ids.isEmpty())Text("No matching costumes")
    val pages=maxOf(1,(ids.size+5)/6)
    if(pages>1)StylePages(page,pages,free){page=it}
    for(pair in ids.drop(page*6).take(6).chunked(2)){
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            for(id in pair){
                val thumb=remember(id){sample(sheet,id)}
                OutlinedCard(Modifier.weight(1f).clickable(enabled=free){selected=id;status=""}){
                    Image(thumb.asImageBitmap(),names[id-1],Modifier.fillMaxWidth().height(112.dp))
                    Text((if(selected==id)"✓ " else "")+names[id-1],Modifier.padding(6.dp))
                }
            }
            if(pair.size==1)Spacer(Modifier.weight(1f))
        }
    }
    Text(names[selected-1],style=MaterialTheme.typography.titleLarge)
    Image(remember(selected){sample(sheet,selected)}.asImageBitmap(),"Banjo reference",Modifier.fillMaxWidth().height(205.dp))
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        FilterChip(!stencil,{stencil=false},enabled=free,label={Text("Artistic filter")})
        FilterChip(stencil,{stencil=true},enabled=free,label={Text("Stencil")})
    }
    if(stencil){
        if(!useModel){
            Text("Ink cutoff $threshold")
            Slider(threshold.toFloat(),{threshold=it.toInt()},enabled=free,valueRange=1f..254f)
        }
        TextButton({load.launch(arrayOf("*/*"))},enabled=free){Text("Import Rehearsal ink model")}
        if(model!=null)FilterChip(useModel,{useModel=!useModel},enabled=free,label={Text("Learned ink • experimental")})
    }
    if(source==null)Text("Import a photograph in Studio first.")
    if(free)Button({
        val src=source?:return@Button
        val id=selected
        val lookup=if(useModel)model else null
        val mode=stencil
        val cut=threshold
        lock(true);status=""
        job=scope.launch(start=CoroutineStart.LAZY){
            try{
                val art=cached?.takeIf{it.first==id}?.second?:runInterruptible(Dispatchers.Default){
                    val im=alignedPhoto(src,current)
                    try{
                        val p=Wardrobe(im.width,im.height,bitmapPixels(im)).draw(id)
                        Bitmap.createBitmap(p,im.width,im.height,Bitmap.Config.ARGB_8888)
                    }finally{if(im!==src)im.recycle()}
                }
                ensureActive()
                cached=id to art
                output=if(!mode)art else withContext(Dispatchers.Default){
                    Bitmap.createBitmap(Wardrobe.ink(bitmapPixels(art),art.width,art.height,cut,lookup),art.width,art.height,Bitmap.Config.ARGB_8888)
                }
                status="Finished • inspect detail before printing"
            }catch(e:CancellationException){status="Cancelled";throw e}
            catch(e:Exception){status=e.message?:"Render failed"}
            finally{job=null;lock(false)}
        }
        job?.invokeOnCompletion { scope.launch { if(job?.isCompleted==true){job=null;lock(false)} } };job?.start()
    },enabled=source!=null,modifier=Modifier.fillMaxWidth()){Text("Apply to my photo")}
    else{
        LinearProgressIndicator(Modifier.fillMaxWidth())
        OutlinedButton({job?.cancel()}){Text("Cancel")}
    }
    if(status.isNotEmpty())Text(status)
    output?.let{im->
        Image(im.asImageBitmap(),"Your result",Modifier.fillMaxWidth().height(340.dp))
        Button({save.launch(names[selected-1]+(if(stencil)"-stencil" else "-art")+".png")},enabled=free){Text("Save PNG")}
        if(stencil)OutlinedButton({send(im,names[selected-1])},enabled=free){Text("Edit stencil in Studio")}
    }
}
