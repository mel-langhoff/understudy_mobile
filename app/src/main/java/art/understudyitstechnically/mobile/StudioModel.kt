package art.understudyitstechnically.mobile

import android.graphics.Bitmap
import android.graphics.Matrix
import android.graphics.Canvas
import android.graphics.RectF
import android.graphics.Paint
import android.graphics.Color
import android.graphics.pdf.PdfDocument
import java.io.OutputStream
import org.json.JSONObject

data class EditSettings(
    val mode: PrintEngine.Mode = PrintEngine.Mode.HYBRID,
    val threshold: Int = 128,
    val brightness: Int = 0,
    val contrast: Int = 110,
    val thickness: Int = 0,
    val smooth: Boolean = true,
    val invert: Boolean = false,
    val mirror: Boolean = false,
    val turns: Int = 0,
    val crop: Int = 0,
    val cleanup:Int=0,
    val strokes: List<RetouchStroke> = emptyList(),
    val wall:WallSettings=WallSettings(),
    val shadow:Int=32, val featureSize:Int=7, val technique:Int=0
) {
    fun json() = JSONObject().put("technique",technique).put("mode",mode.name).put("threshold",threshold)
        .put("brightness",brightness).put("contrast",contrast).put("thickness",thickness)
        .put("smooth",smooth).put("invert",invert).put("mirror",mirror).put("turns",turns).put("crop",crop)
        .put("shadow",shadow).put("featureSize",featureSize).put("wall",wall.json()).put("cleanup",cleanup).put("strokes",retouchToJson(strokes))
    companion object {
        fun read(j: JSONObject) = EditSettings(
            mode = runCatching { PrintEngine.Mode.valueOf(j.optString("mode")) }.getOrDefault(PrintEngine.Mode.GLOBAL),
            threshold = j.optInt("threshold",128).coerceIn(0,255),
            brightness = j.optInt("brightness",0).coerceIn(-100,100),
            contrast = j.optInt("contrast",110).coerceIn(25,250),
            thickness = j.optInt("thickness",0).coerceIn(-3,3),
            smooth = j.optBoolean("smooth",true), invert=j.optBoolean("invert"),
            mirror=j.optBoolean("mirror"),turns=j.optInt("turns",0).mod(4),crop=j.optInt("crop",0).coerceIn(0,40),
            cleanup=j.optInt("cleanup",0).coerceIn(0,64),
            technique=j.optInt("technique",0).also{require(it in 0..57)},
            shadow=j.optInt("shadow",32).coerceIn(0,100),featureSize=j.optInt("featureSize",7).coerceIn(2,24),
            wall=WallSettings.read(j.optJSONObject("wall")),
            strokes=retouchFromJson(j.optJSONArray("strokes"))
        )
    }
}

data class StylePreset(val name: String,val description: String,val settings: EditSettings,val family:String="Classics")
val studioStyles = StyleBook.ALL.map{ r ->
    StylePreset(r.name,r.caption,EditSettings(mode=r.mode,threshold=r.threshold,
        contrast=r.contrast,shadow=r.shadow,featureSize=r.scale,cleanup=r.cleanup,
        thickness=r.thickness,smooth=r.smooth),r.family)
}

val babyStyles = Babies.ALL.map{ r ->
    StylePreset(r.name,r.caption,EditSettings(mode=PrintEngine.Mode.GLOBAL,contrast=100,technique=r.number),r.family)
}
fun StylePreset.code():String = if(settings.technique!=0) Babies.ALL[settings.technique-1].code()
    else StyleBook.ALL.first{it.name==name}.number.toString().padStart(2,'0')
fun StylePreset.exportName():String = if(settings.technique!=0) Babies.ALL[settings.technique-1].filename()
    else StyleBook.ALL.first{it.name==name}.filename()
fun StylePreset.matchesQuery(q:String):Boolean = if(settings.technique!=0) Babies.ALL[settings.technique-1].matches(q)
    else StyleBook.ALL.first{it.name==name}.matches(q)

data class Paper(val label: String,val width: Int,val height: Int)
val paperSizes = listOf(Paper("4 × 6 in",4,6),Paper("6 × 4 in",6,4),Paper("8 × 10 in",8,10),Paper("10 × 8 in",10,8),Paper("8 × 14 in",8,14),Paper("14 × 8 in",14,8),Paper("10 × 16 in",10,16),Paper("16 × 10 in",16,10))

fun bitmapPixels(bitmap: Bitmap): IntArray = IntArray(bitmap.width*bitmap.height).also {
    bitmap.getPixels(it,0,bitmap.width,0,0,bitmap.width,bitmap.height)
}
fun alignedPhoto(source: Bitmap, s: EditSettings): Bitmap {
    val dx=(source.width*s.crop/100).coerceAtMost((source.width-1)/2)
    val dy=(source.height*s.crop/100).coerceAtMost((source.height-1)/2)
    val matrix=Matrix().apply { postRotate(s.turns*90f); if(s.mirror)postScale(-1f,1f) }
    return Bitmap.createBitmap(source,dx,dy,source.width-2*dx,source.height-2*dy,matrix,true)
}
fun renderStencil(source: Bitmap,s:EditSettings):Bitmap{
    val rotated=alignedPhoto(source,s)
    val w=rotated.width; val h=rotated.height
    try {
        val pixels=PrintEngine.render(bitmapPixels(rotated),w,h,s.mode,s.threshold,s.brightness,s.contrast,s.thickness,s.smooth,s.invert,s.shadow,s.featureSize,s.technique)
        if(s.cleanup>0 && s.mode!=PrintEngine.Mode.GRAYSCALE && s.mode!=PrintEngine.Mode.STIPPLE){
            val scale=maxOf(source.width,source.height).coerceAtMost(1600)/1600.0
            InkCleanup.clean(pixels,w,h,maxOf(1,Math.round(s.cleanup*scale*scale).toInt()),s.invert)
        }
        val base=Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888)
        val finished=try{applyRetouch(base,s.strokes,s.invert)}catch(e:Throwable){base.recycle();throw e}
        if(finished!==base)base.recycle()
        return finished
    } finally { if(rotated !== source) rotated.recycle() }
}

fun writePrintPdf(bitmap: Bitmap,paper: Paper,margin: Float,registration: Boolean,output: OutputStream) {
    require(margin in 0f..0.5f)
    val w=paper.width*72; val h=paper.height*72
    val effectiveMargin = if(registration) maxOf(margin,0.20f) else margin
    val rect=PrintEngine.fit(bitmap.width,bitmap.height,w.toFloat(),h.toFloat(),effectiveMargin*72)
    val doc=PdfDocument()
    try {
        val page=doc.startPage(PdfDocument.PageInfo.Builder(w,h,1).create())
        val c=page.canvas
        c.drawColor(Color.WHITE)
        c.drawBitmap(bitmap,null,RectF(rect[0],rect[1],rect[2],rect[3]),Paint().apply{isFilterBitmap=false})
        if(registration) {
            val pen=Paint().apply{color=Color.BLACK;strokeWidth=.5f;style=Paint.Style.STROKE}
            for(x in listOf(7f,w-7f))for(y in listOf(7f,h-7f)){
                c.drawCircle(x,y,2.5f,pen)
                c.drawLine(x-4,y,x+4,y,pen);c.drawLine(x,y-4,x,y+4,pen)
            }
        }
        doc.finishPage(page)
        doc.writeTo(output)
    } finally { doc.close() }
}
