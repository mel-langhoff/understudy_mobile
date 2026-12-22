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
    var reviewing by remember{mutableStateOf(false)}
    val free=job==null&&!reviewing
    val saver=remember{(ctx.getSystemService(android.content.Context.POWER_SERVICE) as android.os.PowerManager).isPowerSaveMode}
    var neural by remember{mutableStateOf(!saver)}
    var strength by remember{mutableIntStateOf(80)}
    var detail by remember{mutableIntStateOf(55)}
    var secondary by remember{mutableIntStateOf(6)}
    var blend by remember{mutableIntStateOf(0)}
    var compare by remember{mutableStateOf(false)}
    val recipe=listOf(neural,strength,detail,secondary,blend)
    var cached by remember(source,current,recipe){mutableStateOf<Pair<Int,Bitmap>?>(null)}
    var profile by remember{mutableIntStateOf(1)}
    var baseOutput by remember(source,current,selected,stencil,threshold,useModel,model,recipe,profile){mutableStateOf<Bitmap?>(null)}
    var marks by remember(baseOutput){mutableStateOf(emptyList<RetouchStroke>())}
    var editing by remember(baseOutput){mutableStateOf(false)}
    val brushed=remember(baseOutput,marks){baseOutput?.let{applyRetouch(it,marks,false)}}
    var layers by remember(brushed){mutableStateOf(emptyList<PatchEdit>())}
    var output by remember(brushed){mutableStateOf(brushed)}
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
    Text("Costume Department",style=MaterialTheme.typography.titleLarge)
    if(saver)Text("Battery Saver • Classic selected initially. Neural remains available.")
    Text("Banjo references • Offline style transfer")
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
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        FilterChip(neural,{neural=true},enabled=free,label={Text("Neural")})
        FilterChip(!neural,{neural=false},enabled=free,label={Text("Classic")})
    }
    if(neural){
        Text("Style strength · $strength%")
        Slider(strength.toFloat(),{strength=it.toInt()},enabled=free,valueRange=0f..100f)
        Text("Protect original edges · $detail%")
        Slider(detail.toFloat(),{detail=it.toInt()},enabled=free,valueRange=0f..100f)
        OutlinedButton({secondary=selected;blend=35},enabled=free){Text("Pin as second style")}
        Text("Blend · ${names[secondary-1]} · $blend%")
        Slider(blend.toFloat(),{blend=it.toInt()},enabled=free,valueRange=0f..100f)
        Text("Pin a style, then choose another tile. Use 0% for a single style. Transparent cutouts stay white.",style=MaterialTheme.typography.bodySmall)
    }
    if(stencil){
        if(!useModel){
            Text("Contour guide")
            listOf("Cutoff only","Portrait • softer","Fur / fine detail").forEachIndexed{i,label->
                FilterChip(profile==i,{profile=i},enabled=free,label={Text(label)})
            }
            Text("Ink cutoff $threshold")
            Slider(threshold.toFloat(),{threshold=it.toInt()},enabled=free,valueRange=1f..254f)
        }
        TextButton({load.launch(arrayOf("*/*"))},enabled=free){Text("Import Rehearsal ink model")}
        if(model!=null)FilterChip(useModel,{useModel=!useModel},enabled=free,label={Text("Learned ink • experimental")})
    }
    if(source==null)Text("Import a photograph in Studio first.")
    if(marks.isNotEmpty()||layers.isNotEmpty())Text("Save or export before changing settings. Changes clear corrections.")
    if(free)Button({
        val src=source?:return@Button
        heatWarning(ctx)?.let{status=it;return@Button}
        val id=selected
        val lookup=if(useModel)model else null
        val mode=stencil
        val cut=threshold
        lock(true);status="Rendering locally…"
        job=scope.launch(start=CoroutineStart.LAZY){
            try{
                val art=cached?.takeIf{it.first==id}?.second?:runInterruptible(Dispatchers.Default){
                    val im=alignedPhoto(src,current)
                    try{
                        if(neural) Muse.paint(ctx,im,id,secondary,blend,strength,detail) else {
                        val p=Wardrobe(im.width,im.height,bitmapPixels(im)).draw(id)
                        Bitmap.createBitmap(p,im.width,im.height,Bitmap.Config.ARGB_8888)
                        }
                    }finally{if(im!==src)im.recycle()}
                }
                ensureActive()
                cached=id to art
                baseOutput=if(!mode)art else withContext(Dispatchers.Default){
                    val aligned=alignedPhoto(src,current)
                    try{
                        val pixels=Apprentice.finish(bitmapPixels(aligned),bitmapPixels(art),art.width,art.height,cut,profile,lookup)
                        Bitmap.createBitmap(pixels,art.width,art.height,Bitmap.Config.ARGB_8888)
                    }finally{if(aligned!==src)aligned.recycle()}
                }
                status="Finished • inspect detail before printing"
            }catch(e:CancellationException){status="Cancelled";throw e}
            catch(e:Exception){status=e.message?:"Render failed"}
            finally{job=null;lock(false)}
        }
        job?.invokeOnCompletion { scope.launch { if(job?.isCompleted==true){job=null;lock(false)} } };job?.start()
    },enabled=source!=null,modifier=Modifier.fillMaxWidth()){Text("Apply to my photo")}
    else if(job!=null){
        LinearProgressIndicator(Modifier.fillMaxWidth())
        OutlinedButton({job?.cancel()}){Text("Cancel")}
    }
    if(status.isNotEmpty())Text(status)
    output?.let{im->
        FilterChip(compare,{compare=!compare},label={Text("Compare with original")})
        if(compare)CompareWipe(source,im,current) else Image(im.asImageBitmap(),"Your result",Modifier.fillMaxWidth().height(340.dp))
        Button({save.launch(names[selected-1]+(if(stencil)"-stencil" else "-art")+".png")},enabled=free){Text("Save PNG")}
        if(stencil&&source!=null){
            Finishing(requireNotNull(brushed),im,layers,free,{image,steps->output=image;layers=steps},{reviewing=it;lock(it)})
            OutlinedButton({editing=true},enabled=free&&layers.isEmpty()){Text("Correct ink before review")}
            if(editing)RetouchDialog(RetouchSession(requireNotNull(baseOutput),marks,false),{editing=false}){marks=it;editing=false}
            cached?.second?.let{raw->
                key(baseOutput){
                    Review(source,current,raw,im,selected,names[selected-1],threshold,useModel,marks.isNotEmpty()||layers.any{it.enabled},
                        "neural=$neural strength=$strength detail=$detail second=$secondary blend=$blend profile=$profile",free,
                        {reviewing=it;lock(it)}){model=it;useModel=true;status="Candidate loaded • tap Apply"}
                }
            }
        }
        if(stencil)OutlinedButton({send(im,names[selected-1])},enabled=free){Text("Edit stencil in Studio")}
    }
}
