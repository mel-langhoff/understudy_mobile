package art.understudyitstechnically.mobile

import android.graphics.Bitmap
import androidx.compose.ui.platform.LocalContext
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/** Style choices never alter final composition or individual touch-ups. */
fun styleForCurrent(style:StylePreset,current:EditSettings):EditSettings=
    style.settings.copy(turns=current.turns,mirror=current.mirror,crop=current.crop,invert=current.invert,strokes=current.strokes,wall=current.wall)

@Composable
fun StyleAuditions(source:Bitmap?,current:EditSettings,enabled:Boolean,lock:(Boolean)->Unit,onSelect:(EditSettings)->Unit){
    val context=LocalContext.current
    val prefs=remember(context){context.getSharedPreferences("banjo-library",Context.MODE_PRIVATE)}
    var stars by remember{mutableStateOf(prefs.getStringSet("stars",emptySet())?.toSet().orEmpty())}
    var babies by remember{mutableStateOf(true)}
    val library=if(babies)babyStyles else studioStyles
    var family by remember(babies){mutableStateOf("All 57")}
    var picks by remember(source,babies){mutableStateOf(emptyList<StylePreset>())}
    var query by remember(babies){mutableStateOf("")}
    val matches=library.filter{style->
        val included=when(family){
            "All 57"->true
            "Picks"->style in picks
            "Favorites"->style.name in stars
            else->style.family==family
        }
        included&&style.matchesQuery(query)
    }
    var page by remember(babies,family,query){mutableIntStateOf(0)}
    val pages=maxOf(1,(matches.size+5)/6)
    val index=page.coerceIn(0,pages-1)
    val choices=matches.drop(index*6).take(6)
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(8.dp)){
        FilterChip(babies,{babies=true},enabled=enabled,label={Text("57 Babies")})
        FilterChip(!babies,{babies=false},enabled=enabled,label={Text("Original 57")})
    }
    Text(if(babies)"57 Babies" else "Banjo, 57 Ways",style=MaterialTheme.typography.titleLarge)
    Text("Star a style to keep it. Export picks before switching collections.")
    if(source!=null)ProofPack(source,current,picks,enabled,lock,library)
    OutlinedTextField(query,{query=it.take(60)},label={Text("Search by number, family or name")},
        singleLine=true,enabled=enabled,modifier=Modifier.fillMaxWidth(),
        trailingIcon={if(query.isNotEmpty())TextButton({query=""},enabled=enabled){Text("Clear")}})
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        for(f in listOf("All 57","Favorites","Picks")+library.map{it.family}.distinct()){
            FilterChip(family==f,{family=f;query=""},enabled=enabled,label={Text(when(f){
                "Favorites"->"★ ${library.count{it.name in stars}} favorites"
                "Picks"->"Picks · ${picks.size}"
                else->f
            })})
        }
    }
    if(choices.isEmpty())Text(when{
        query.isNotEmpty()->"No matches in $family. Clear the search or choose All 57."
        family=="Favorites"->"Tap a star on any style to keep it here."
        else->"Choose All 57 and tap Pick under a preview."
    })
    if(pages>1)StylePages(index,pages,enabled){page=it}
    var previews by remember(choices,source){mutableStateOf(emptyList<Bitmap>())}
    var failure by remember{mutableStateOf<String?>(null)}
    // Ignore unrelated filter slider changes; the presets supply their own tonal settings.
    LaunchedEffect(source,choices,current.turns,current.mirror,current.crop,current.invert,current.strokes){
        previews=emptyList();failure=null
        if(source==null)return@LaunchedEffect
        try{
            previews=withContext(Dispatchers.Default){
                val factor=minOf(1f,480f/maxOf(source.width,source.height))
                val small=Bitmap.createScaledBitmap(source,maxOf(1,(source.width*factor).toInt()),maxOf(1,(source.height*factor).toInt()),true)
                try{
                    choices.map{style->
                        ensureActive()
                        renderStencil(small,styleForCurrent(style,current))
                    }
                }finally{if(small!==source)small.recycle()}
            }
        }catch(e:CancellationException){throw e}
        catch(e:Exception){failure=e.message?:"Preview generation failed"}
    }
    Text("Preview the actual local render before choosing a style.",style=MaterialTheme.typography.bodyMedium)
    if(source==null)Text("Import a photo in Studio to audition these styles.")
    else if(choices.isNotEmpty()&&previews.isEmpty()&&failure==null)LinearProgressIndicator(Modifier.fillMaxWidth())
    failure?.let{Text(it,color=MaterialTheme.colorScheme.error)}
    choices.indices.chunked(2).forEach{pair->
        Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(8.dp)){
            pair.forEach{i->
                val style=choices[i]
                Card(Modifier.weight(1f),shape=RoundedCornerShape(8.dp)){
                    Column(Modifier.padding(8.dp),verticalArrangement=Arrangement.spacedBy(5.dp)){
                        previews.getOrNull(i)?.let{thumb->
                            Image(thumb.asImageBitmap(),descriptionFor(style),Modifier.fillMaxWidth().height(150.dp).background(Color.White))
                        }
                        val number=style.code()
                        val favorite=style.name in stars
                        Text("$number  ${style.name}",color=Color(0xFFFFD36A),style=MaterialTheme.typography.titleSmall)
                        Text("${style.family} · ${style.description}",style=MaterialTheme.typography.bodySmall)
                        TextButton({
                            stars=if(favorite)stars-style.name else stars+style.name
                            prefs.edit().putStringSet("stars",stars.toSet()).apply()
                        },enabled=enabled){Text(if(favorite)"★ Starred" else "☆ Favorite")}
                        val picked=style in picks
                        FilterChip(picked,{picks=if(picked)picks-style else picks+style},
                            enabled=enabled&&source!=null&&(picked||picks.size<6),label={Text(if(picked)"Picked" else "Pick")})
                        OutlinedButton({onSelect(styleForCurrent(style,current))},modifier=Modifier.fillMaxWidth(),enabled=enabled&&source!=null){Text("Use style")}
                    }
                }
            }
            if(pair.size<2)Spacer(Modifier.weight(1f))
        }
    }
    if(pages>1)StylePages(index,pages,enabled){page=it}
    Text("StrokeNet learned from synthetic shapes. Other styles use classic filters. Select a style for full resolution.",style=MaterialTheme.typography.bodySmall)
}
private fun descriptionFor(s:StylePreset)="${s.name} preview"

@Composable
private fun StylePages(index:Int,pages:Int,enabled:Boolean,select:(Int)->Unit){
    Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.SpaceBetween,
        verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
        TextButton({select(index-1)},enabled=enabled&&index>0){Text("Previous")}
        Text("${index+1} / $pages")
        TextButton({select(index+1)},enabled=enabled&&index+1<pages){Text("Next")}
    }
}
