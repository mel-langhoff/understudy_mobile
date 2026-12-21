package art.understudyitstechnically.mobile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.AtomicFile
import java.io.File
import java.util.UUID
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream
import org.json.JSONObject

data class SavedProject(val id: String,val name: String,val updated: Long)
data class OpenProject(val info: SavedProject,val photo: Bitmap,val settings: EditSettings,
                       val paper: Paper,val margin: Float,val registration: Boolean,val originalBeforeCutout: Bitmap? = null)

class ProjectStore(private val context: Context) {
    private val folder = File(context.filesDir,"projects-v03").apply { mkdirs() }
    private fun file(id: String): File {
        require(runCatching{UUID.fromString(id).toString()==id}.getOrDefault(false))
        return File(folder,"$id.usproj")
    }
    private fun info(id: String,j: JSONObject) = SavedProject(id,j.getString("name"),j.getLong("updated"))
    private fun entryBytes(zip: ZipInputStream,limit: Int): ByteArray {
        val out=java.io.ByteArrayOutputStream()
        val buf=ByteArray(8192)
        var n=zip.read(buf)
        while(n>=0){if(out.size()+n>limit)error("Project entry is too large");out.write(buf,0,n);n=zip.read(buf)}
        return out.toByteArray()
    }
    fun save(id: String?,name: String,photo: Bitmap,settings: EditSettings,paper: Paper,margin: Float,registration: Boolean,originalBeforeCutout: Bitmap? = null): SavedProject {
        val key=id?:UUID.randomUUID().toString()
        require(name.isNotBlank())
        val meta=JSONObject().put("format",if(settings.technique!=0)8 else if(StudioFilters.supports(settings.mode)||settings.shadow!=32||settings.featureSize!=7)7 else if(settings.wall.moves.any{it.tool!=PaneEdit.Tool.BOX})6 else if(settings.wall!=WallSettings())5 else if(settings.mode==PrintEngine.Mode.STROKENET)4 else if(settings.cleanup>0)3 else if(settings.strokes.isEmpty())1 else 2).put("name",name.take(100)).put("updated",System.currentTimeMillis())
            .put("settings",settings.json()).put("paper",paper.label).put("margin",margin.toDouble()).put("registration",registration)
        val atomic=AtomicFile(file(key))
        val stream=atomic.startWrite()
        try {
            // ZipOutputStream must finish, but AtomicFile owns the underlying stream.
            val nonClosing=object: java.io.FilterOutputStream(stream){override fun close(){flush()}}
            ZipOutputStream(nonClosing).use { zip ->
                zip.putNextEntry(ZipEntry("project.json"));zip.write(meta.toString().toByteArray(Charsets.UTF_8));zip.closeEntry()
                zip.putNextEntry(ZipEntry("photo.png"));check(photo.compress(Bitmap.CompressFormat.PNG,100,zip));zip.closeEntry()
                if(originalBeforeCutout!=null){
                    zip.putNextEntry(ZipEntry("source.png"));check(originalBeforeCutout.compress(Bitmap.CompressFormat.PNG,100,zip));zip.closeEntry()
                }
            }
            atomic.finishWrite(stream)
        }catch(e:Throwable){atomic.failWrite(stream);throw e}
        return info(key,meta)
    }
    fun list(): List<SavedProject> = folder.listFiles().orEmpty().filter{it.extension=="usproj"}
        .mapNotNull { f -> runCatching {
            ZipInputStream(AtomicFile(f).openRead()).use{zip->
                check(zip.nextEntry?.name=="project.json")
                info(f.nameWithoutExtension,JSONObject(String(entryBytes(zip,2*1024*1024),Charsets.UTF_8)))
            }
        }.getOrNull() }.sortedByDescending{it.updated}
    fun open(id: String): OpenProject = ZipInputStream(AtomicFile(file(id)).openRead()).use{zip->
        check(zip.nextEntry?.name=="project.json")
        val j=JSONObject(String(entryBytes(zip,2*1024*1024),Charsets.UTF_8))
        check(j.optInt("format") in 1..8){"Unsupported project version"}
        check(zip.nextEntry?.name=="photo.png")
        val image=decodePhoto(zip)
        val original=if(zip.nextEntry?.name=="source.png")decodePhoto(zip) else null
        OpenProject(info(id,j),image,EditSettings.read(j.getJSONObject("settings")),
            paperSizes.firstOrNull{it.label==j.optString("paper")}?:paperSizes.first(),
            j.optDouble("margin",.125).toFloat().takeIf{it in 0f..0.5f}?:.125f,j.optBoolean("registration"),original)
    }
    private fun decodePhoto(zip:ZipInputStream):Bitmap{
        val bytes=entryBytes(zip,32*1024*1024)
        val options=BitmapFactory.Options().apply{inJustDecodeBounds=true}
        BitmapFactory.decodeByteArray(bytes,0,bytes.size,options)
        check(options.outWidth in 1..2000&&options.outHeight in 1..2000)
        return BitmapFactory.decodeByteArray(bytes,0,bytes.size)?:error("Invalid project image")
    }
    fun delete(id: String) { AtomicFile(file(id)).delete() }
    fun legacy(): OpenProject? {
        val photo=BitmapFactory.decodeFile(File(context.filesDir,"studio-photo.png").path)?:return null
        val prefs=context.getSharedPreferences("studio",Context.MODE_PRIVATE)
        val settings=EditSettings(mode=PrintEngine.Mode.GLOBAL,threshold=prefs.getFloat("threshold",128f).toInt().coerceIn(0,255),
            contrast=100,smooth=false,invert=prefs.getBoolean("invert",false),mirror=prefs.getBoolean("mirror",false),turns=prefs.getInt("turns",0).mod(4))
        return OpenProject(SavedProject("","Recovered project",0),photo,settings,paperSizes.first(),.125f,false)
    }
}
