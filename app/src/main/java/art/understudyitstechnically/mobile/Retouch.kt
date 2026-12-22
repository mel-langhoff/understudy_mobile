package art.understudyitstechnically.mobile

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.view.MotionEvent
import android.view.View
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import org.json.JSONArray
import org.json.JSONObject
import kotlin.math.abs

fun retouchToJson(strokes:List<RetouchStroke>):JSONArray=JSONArray().apply{
    require(strokes.size<=RetouchStroke.MAX_STROKES)
    for(s in strokes)put(JSONObject().put("ink",s.ink).put("width",s.width)
        .put("points",JSONArray().apply{for(v in s.points())put(v)}))
}
fun retouchFromJson(arr:JSONArray?):List<RetouchStroke>{
    if(arr==null)return emptyList()
    require(arr.length()<=RetouchStroke.MAX_STROKES){"Too many touch-up strokes"}
    return List(arr.length()){i->
        val s=arr.getJSONObject(i);val pts=s.getJSONArray("points")
        require(pts.length()<=RetouchStroke.MAX_POINTS*2)
        RetouchStroke(s.getBoolean("ink"),s.getInt("width"),IntArray(pts.length()){pts.getInt(it)})
    }
}

private fun drawStroke(c:Canvas,s:RetouchStroke,w:Int,h:Int,inverted:Boolean,paint:Paint){
    paint.color=s.color(inverted)
    paint.isAntiAlias=false
    paint.strokeWidth=s.diameter(w,h)
    paint.strokeJoin=Paint.Join.ROUND;paint.strokeCap=Paint.Cap.ROUND
    if(s.count()==1){
        paint.style=Paint.Style.FILL
        c.drawCircle(s.px(0,w)+.5f,s.py(0,h)+.5f,paint.strokeWidth/2f,paint)
    }else{
        paint.style=Paint.Style.STROKE
        val path=Path().apply{
            moveTo(s.px(0,w)+.5f,s.py(0,h)+.5f)
            for(i in 1 until s.count())lineTo(s.px(i,w)+.5f,s.py(i,h)+.5f)
        }
        c.drawPath(path,paint)
    }
}
fun applyRetouch(bitmap:Bitmap,strokes:List<RetouchStroke>,inverted:Boolean):Bitmap{
    if(strokes.isEmpty())return bitmap
    val edited=bitmap.copy(Bitmap.Config.ARGB_8888,true)?:error("Cannot allocate retouch canvas")
    val canvas=Canvas(edited);val paint=Paint()
    for(s in strokes)drawStroke(canvas,s,edited.width,edited.height,inverted,paint)
    return edited
}

data class RetouchSession(val base:Bitmap,val initial:List<RetouchStroke>,val inverted:Boolean,val masking:Boolean=false)

/** Explicit Draw / Erase / Pan modes. Draw uses final-canvas normalized coordinates. */
private class RetouchView(context:Context):View(context){
    private var source:Bitmap?=null
    private var composed:Bitmap?=null
    private var strokes:List<RetouchStroke> = emptyList()
    private var mode=0
    private var brush=80
    private var inverted=false
    private var zoom=1f
    private var panX=0f;private var panY=0f
    private var lastX=0f;private var lastY=0f
    private var pointerId=-1
    private var pending=mutableListOf<Int>()
    private var commit:(RetouchStroke)->Unit={}
    private val imagePaint=Paint().apply{isFilterBitmap=false}
    private val brushPaint=Paint()
    private fun viewport():RetouchStroke.Viewport?{
        val b=source?:return null
        if(width<=0||height<=0)return null
        return RetouchStroke.Viewport(width,height,b.width,b.height,zoom,panX,panY)
    }
    fun configure(bitmap:Bitmap,marks:List<RetouchStroke>,inv:Boolean,tool:Int,size:Int,magnification:Float,onCommit:(RetouchStroke)->Unit){
        if(source!==bitmap||strokes!=marks||inverted!=inv){
            if(composed!==source)composed?.recycle()
            if(source!==bitmap){panX=0f;panY=0f}
            source=bitmap;strokes=marks;inverted=inv
            composed=applyRetouch(bitmap,marks,inv)
        }
        if(mode!=tool||brush!=size||zoom!=magnification){pending.clear();pointerId=-1}
        mode=tool;brush=size;zoom=magnification;commit=onCommit
        viewport()?.let{panX=it.panX;panY=it.panY}
        invalidate()
    }
    override fun onDraw(canvas:Canvas){
        super.onDraw(canvas)
        canvas.drawColor(0xff17101e.toInt())
        val b=composed?:return
        val v=viewport()?:return
        canvas.save()
        canvas.clipRect(v.left,v.top,v.left+v.width,v.top+v.height)
        canvas.drawBitmap(b,null,RectF(v.left,v.top,v.left+v.width,v.top+v.height),imagePaint)
        if(pending.isNotEmpty()){
            canvas.translate(v.left,v.top)
            canvas.scale(v.width/b.width,v.height/b.height)
            drawStroke(canvas,RetouchStroke(mode==0,brush,pending.toIntArray()),b.width,b.height,inverted,brushPaint)
        }
        canvas.restore()
    }
    private fun addPoint(x:Float,y:Float,v:RetouchStroke.Viewport){
        val nx=v.normalizedX(x);val ny=v.normalizedY(y)
        if(pending.size>=RetouchStroke.MAX_POINTS*2){
            // Decimate older samples while retaining start and current endpoint.
            val reduced=mutableListOf<Int>()
            for(i in 0 until pending.size-2 step 4){reduced.add(pending[i]);reduced.add(pending[i+1])}
            reduced.add(pending[pending.size-2]);reduced.add(pending.last());pending=reduced
        }
        if(pending.size>=2&&abs(pending[pending.size-2]-nx)+abs(pending.last()-ny)<3)return
        pending.add(nx);pending.add(ny)
    }
    var reportZoom:(Float)->Unit={}
    private val pinch=android.view.ScaleGestureDetector(context,object:android.view.ScaleGestureDetector.SimpleOnScaleGestureListener(){
        override fun onScale(detector:android.view.ScaleGestureDetector):Boolean{
            zoom=(zoom*detector.scaleFactor).coerceIn(1f,8f)
            reportZoom(zoom)
            invalidate()
            return true
        }
    })
    override fun onTouchEvent(event:MotionEvent):Boolean{
        pinch.onTouchEvent(event)
        val v=viewport()?:return false
        when(event.actionMasked){
            MotionEvent.ACTION_DOWN->{
                if(mode!=2&&(!v.contains(event.x,event.y)||strokes.size>=RetouchStroke.MAX_STROKES))return false
                parent.requestDisallowInterceptTouchEvent(true)
                pointerId=event.getPointerId(0);lastX=event.x;lastY=event.y
                pending.clear()
                if(mode!=2)addPoint(event.x,event.y,v)
                invalidate();return true
            }
            MotionEvent.ACTION_POINTER_DOWN->{
                // Explicitly cancel incomplete marks on a second finger.
                pending.clear();pointerId=-1;invalidate();return true
            }
            MotionEvent.ACTION_MOVE->{
                val i=event.findPointerIndex(pointerId)
                if(i<0)return true
                val x=event.getX(i);val y=event.getY(i)
                if(mode==2){
                    val n=RetouchStroke.Viewport(width,height,source!!.width,source!!.height,zoom,panX+x-lastX,panY+y-lastY)
                    panX=n.panX;panY=n.panY
                }else{
                    for(j in 0 until event.historySize)addPoint(event.getHistoricalX(i,j),event.getHistoricalY(i,j),v)
                    addPoint(x,y,v)
                }
                lastX=x;lastY=y;invalidate();return true
            }
            MotionEvent.ACTION_UP->{
                if(pointerId>=0&&mode!=2&&pending.isNotEmpty()){
                    addPoint(event.x,event.y,v)
                    val s=RetouchStroke(mode==0,brush,pending.toIntArray())
                    pending.clear();pointerId=-1;commit(s)
                }
                pending.clear();pointerId=-1
                parent.requestDisallowInterceptTouchEvent(false);performClick();invalidate();return true
            }
            MotionEvent.ACTION_CANCEL->{
                pending.clear();pointerId=-1;parent.requestDisallowInterceptTouchEvent(false);invalidate();return true
            }
        }
        return true
    }
    override fun performClick():Boolean{super.performClick();return true}
    override fun onDetachedFromWindow(){
        if(composed!==source)composed?.recycle()
        composed=null;source=null;pending.clear()
        super.onDetachedFromWindow()
    }
}

@Composable
fun RetouchDialog(session:RetouchSession,onDismiss:()->Unit,onApply:(List<RetouchStroke>)->Unit){
    var marks by remember(session){mutableStateOf(session.initial)}
    var undone by remember(session){mutableStateOf(emptyList<RetouchStroke>())}
    var mode by remember{mutableIntStateOf(0)}
    var size by remember{mutableIntStateOf(80)}
    var zoom by remember{mutableFloatStateOf(1f)}
    var confirm by remember{mutableStateOf(false)}
    fun discard(){if(marks==session.initial)onDismiss() else confirm=true}
    Dialog(onDismissRequest={discard()},properties=DialogProperties(usePlatformDefaultWidth=false)){
        Column(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background).safeDrawingPadding().padding(12.dp),verticalArrangement=Arrangement.spacedBy(6.dp)){
            Text("TOUCH-UP STUDIO",color=Color(0xFFFFD36A),style=MaterialTheme.typography.titleLarge)
            Row(Modifier.fillMaxWidth(),horizontalArrangement=Arrangement.spacedBy(6.dp)){
                (if(session.masking)listOf("Keep","Cut","Pan") else listOf("Ink","Erase","Pan")).forEachIndexed{i,label->
                    FilterChip(selected=mode==i,onClick={mode=i},label={Text(label)},modifier=Modifier.weight(1f))
                }
            }
            AndroidView(factory={RetouchView(it)},modifier=Modifier.fillMaxWidth().weight(1f),update={view->
                view.reportZoom={zoom=it}
                view.configure(session.base,marks,session.inverted,mode,size,zoom){stroke->
                    if(marks.size<RetouchStroke.MAX_STROKES){marks=marks+stroke;undone=emptyList()}
                }
            })
            Text(if(session.masking)"Black restores original pixels • white removes • pinch to zoom" else if(mode==2)"Drag to move the enlarged artwork" else if(marks.size==RetouchStroke.MAX_STROKES)"Stroke limit reached; undo or clear a mark" else "Draw directly on the stencil • ${marks.size}/${RetouchStroke.MAX_STROKES} marks")
            Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                Text("Brush",Modifier.width(65.dp))
                Slider(value=size.toFloat(),onValueChange={size=it.toInt()},valueRange=10f..1500f,modifier=Modifier.weight(1f),enabled=mode!=2)
                Text("${size/100f}%")
            }
            Row(verticalAlignment=androidx.compose.ui.Alignment.CenterVertically){
                Text("Zoom",Modifier.width(65.dp))
                Slider(value=zoom,onValueChange={zoom=it},valueRange=1f..8f,modifier=Modifier.weight(1f))
                Text(String.format(java.util.Locale.ROOT,"%.1f×",zoom))
            }
            Row(horizontalArrangement=Arrangement.spacedBy(6.dp)){
                OutlinedButton({if(marks.isNotEmpty()){undone=undone+marks.last();marks=marks.dropLast(1)}},Modifier.weight(1f),enabled=marks.isNotEmpty()){Text("Undo")}
                OutlinedButton({if(undone.isNotEmpty()){marks=marks+undone.last();undone=undone.dropLast(1)}},Modifier.weight(1f),enabled=undone.isNotEmpty()){Text("Redo")}
                OutlinedButton({marks=emptyList();undone=emptyList()},Modifier.weight(1f),enabled=marks.isNotEmpty()){Text("Clear")}
            }
            Row(horizontalArrangement=Arrangement.spacedBy(8.dp)){
                OutlinedButton({discard()},Modifier.weight(1f)){Text("Cancel")}
                Button({onApply(marks)},Modifier.weight(1f)){Text("Apply")}
            }
        }
    }
    if(confirm)AlertDialog(onDismissRequest={confirm=false},title={Text("Discard touch-ups?")},text={Text("Your changes in this editing session won't be applied.")},confirmButton={TextButton({confirm=false;onDismiss()}){Text("Discard")}},dismissButton={TextButton({confirm=false}){Text("Keep editing")}})
}

fun paintMask(current:Bitmap,original:Bitmap,marks:List<RetouchStroke>):Bitmap{
    val layer=Bitmap.createBitmap(current.width,current.height,Bitmap.Config.ARGB_8888)
    val c=Canvas(layer)
    val paint=Paint()
    for(s in marks)drawStroke(c,s,current.width,current.height,false,paint)
    val mask=bitmapPixels(layer)
    layer.recycle()
    val src=bitmapPixels(original)
    val out=bitmapPixels(current)
    for(i in mask.indices)when(mask[i]){
        -1->out[i]=0
        android.graphics.Color.BLACK->out[i]=src[i]
    }
    return Bitmap.createBitmap(out,current.width,current.height,Bitmap.Config.ARGB_8888)
}
