package art.understudyitstechnically.mobile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.*
import org.json.JSONObject
import java.io.File
import java.util.zip.ZipFile

fun EditSettings.recipe() = copy(turns=0,mirror=false,crop=0,strokes=emptyList(),wall=WallSettings())

class StudioShelf(context:Context) {
    private val prefs=context.getSharedPreferences("studio-shelf",Context.MODE_PRIVATE)
    private val folder=File(context.filesDir,"projects-v03")
    fun favorites()=prefs.getStringSet("favorites",emptySet())?.toSet().orEmpty()
    fun saveStars(ids:Set<String>)=prefs.edit().putStringSet("favorites",ids.toSet()).apply()
    fun styles()=prefs.all.mapNotNull{(k,v)->
        if(!k.startsWith("style/")||v !is String)null else runCatching{
            StylePreset(k.removePrefix("style/"),"My style",EditSettings.read(JSONObject(v)).recipe())
        }.getOrNull()
    }.sortedBy{it.name.lowercase()}
    fun saveStyle(name:String,s:EditSettings){
        require(name.isNotBlank()&&name.length<=48)
        prefs.edit().putString("style/"+name.trim(),s.recipe().json().toString()).apply()
    }
    fun removeStyle(name:String)=prefs.edit().remove("style/"+name).apply()

    // Only decode a sampled working image. The original-before-cutout can stay on disk.
    fun thumbnail(project:SavedProject):Bitmap {
        require(java.util.UUID.fromString(project.id).toString()==project.id)
        return ZipFile(File(folder,project.id+".usproj")).use{zip->
            val meta=zip.getInputStream(requireNotNull(zip.getEntry("project.json"))).bufferedReader().use{JSONObject(it.readText())}
            val settings=EditSettings.read(meta.getJSONObject("settings"))
            val png=requireNotNull(zip.getEntry("photo.png"))
            val options=BitmapFactory.Options().apply{inJustDecodeBounds=true}
            zip.getInputStream(png).use{BitmapFactory.decodeStream(it,null,options)}
            require(options.outWidth in 1..2000&&options.outHeight in 1..2000)
            options.inJustDecodeBounds=false
            while(maxOf(options.outWidth,options.outHeight)/options.inSampleSize.coerceAtLeast(1)>320)
                options.inSampleSize=options.inSampleSize.coerceAtLeast(1)*2
            val photo=zip.getInputStream(png).use{BitmapFactory.decodeStream(it,null,options)}?:error("Unreadable photo")
            try{renderStencil(photo,settings)}finally{photo.recycle()}
        }
    }
}

@Composable
fun GalleryShelf(shelf:StudioShelf,projects:List<SavedProject>,stars:Set<String>,enabled:Boolean,
                 onStars:(Set<String>)->Unit,onOpen:(SavedProject)->Unit,onDelete:(SavedProject)->Unit){
    var query by remember{mutableStateOf("")}
    var onlyStars by remember{mutableStateOf(false)}
    var byName by remember{mutableStateOf(false)}
    var page by remember(query,onlyStars,byName){mutableIntStateOf(0)}
    val matches=projects.filter{(!onlyStars||it.id in stars)&&it.name.contains(query.trim(),ignoreCase=true)}
    val sorted=if(byName)matches.sortedBy{it.name.lowercase()} else matches.sortedByDescending{it.updated}
    val last=((sorted.size-1)/6).coerceAtLeast(0)
    val index=page.coerceIn(0,last)
    val visible=sorted.drop(index*6).take(6)
    var images by remember(visible){mutableStateOf<Map<String,Bitmap?>>(emptyMap())}
    LaunchedEffect(visible,enabled){
        if(enabled)for(project in visible){
            if(project.id in images)continue
            val img=withContext(Dispatchers.IO){try{shelf.thumbnail(project)}catch(e:Exception){null}}
            images=images+(project.id to img)
        }
    }
    OutlinedTextField(query,{query=it},label={Text("Find a project")},modifier=Modifier.fillMaxWidth(),singleLine=true)
    Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
        FilterChip(selected=onlyStars,onClick={onlyStars=!onlyStars},label={Text("★ Favorites")})
        FilterChip(selected=byName,onClick={byName=!byName},label={Text(if(byName)"A–Z" else "Recent first")})
    }
    if(matches.isEmpty())Text(if(projects.isEmpty())"Save your first project to see it here." else "No matching projects.")
    visible.forEach{p->
        key(p.id){
            Card(Modifier.fillMaxWidth()){
                Row(Modifier.padding(10.dp),horizontalArrangement=Arrangement.spacedBy(10.dp)){
                    val thumb=images[p.id]
                    Box(Modifier.width(90.dp).height(112.dp)){
                        if(thumb!=null)Image(thumb.asImageBitmap(),p.name,Modifier.fillMaxSize())
                        else if(images.containsKey(p.id))Text("Preview unavailable")
                        else CircularProgressIndicator(Modifier.size(24.dp))
                    }
                    Column(Modifier.weight(1f)){
                        Text(p.name,style=MaterialTheme.typography.titleMedium)
                        Text(java.text.DateFormat.getDateTimeInstance(java.text.DateFormat.SHORT,java.text.DateFormat.SHORT).format(java.util.Date(p.updated)),style=MaterialTheme.typography.bodySmall)
                        TextButton({onStars(if(p.id in stars)stars-p.id else stars+p.id)},enabled=enabled){
                            Text(if(p.id in stars)"★ Unfavorite" else "☆ Favorite")
                        }
                        Row{
                            TextButton({onOpen(p)},enabled=enabled){Text("Open")}
                            TextButton({onDelete(p)},enabled=enabled){Text("Delete")}
                        }
                    }
                }
            }
        }
    }
    if(last>0)Row{
        TextButton({page=index-1},enabled=index>0){Text("Previous")}
        Text("${index+1} / ${last+1}",Modifier.padding(vertical=12.dp))
        TextButton({page=index+1},enabled=index<last){Text("Next")}
    }
}

@Composable
fun MyStyles(shelf:StudioShelf,styles:List<StylePreset>,current:EditSettings,enabled:Boolean,
             refresh:()->Unit,apply:(EditSettings)->Unit){
    var title by remember{mutableStateOf("")}
    var remove by remember{mutableStateOf<String?>(null)}
    var feedback by remember{mutableStateOf("")}
    Text("MY STYLES",style=MaterialTheme.typography.titleMedium)
    OutlinedTextField(title,{title=it.take(48)},singleLine=true,label={Text("Name this filter")},modifier=Modifier.fillMaxWidth())
    val duplicate=styles.any{it.name.equals(title.trim(),true)}
    Button({
        shelf.saveStyle(title,current)
        feedback="Saved "+title.trim()
        title="";refresh()
    },enabled=enabled&&title.isNotBlank()&&!duplicate,modifier=Modifier.fillMaxWidth()){Text("Save current filter")}
    if(duplicate)Text("Choose a different name to keep the existing style.")
    else if(feedback.isNotEmpty())Text(feedback)
    Text("Saved filters include inversion. Your crop, rotation, mirror and brush marks stay with each photo.",style=MaterialTheme.typography.bodySmall)
    styles.forEach{s->
        Row(Modifier.fillMaxWidth()){
            OutlinedButton({apply(s.settings.copy(crop=current.crop,turns=current.turns,mirror=current.mirror,strokes=current.strokes,wall=current.wall))},Modifier.weight(1f),enabled=enabled){Text(s.name)}
            TextButton({remove=s.name}){Text("Delete")}
        }
    }
    remove?.let{n->AlertDialog(onDismissRequest={remove=null},title={Text("Delete style “$n”?")},
        text={Text("Saved projects keep their settings.")},confirmButton={TextButton({shelf.removeStyle(n);remove=null;refresh();feedback=""}){Text("Delete")}},
        dismissButton={TextButton({remove=null}){Text("Cancel")}})}
}
