package art.understudyitstechnically.mobile

import android.graphics.Bitmap
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.*
import kotlinx.coroutines.*
import kotlin.math.roundToInt

private data class ProofImage(val count:Int,val image:ImageBitmap)

@Composable
fun PaneEditor(preview:Bitmap?,plan:PanePlan,layer:Int,wall:WallSettings,enabled:Boolean,change:(WallSettings)->Unit){
    var tool by remember{mutableStateOf(PaneEdit.Tool.BOX)}
    var points by remember(plan,layer,tool){mutableStateOf(emptyList<Pair<Int,Int>>())}
    var target by remember(layer,plan.count){mutableIntStateOf(if(layer==1)plan.count else 1)}
    var zoom by remember(plan.width,plan.height){mutableFloatStateOf(1f)}
    var center by remember(plan.width,plan.height){mutableStateOf(5000 to 5000)}
    var aim by remember{mutableStateOf(false)}
    fun viewport(w:Int,h:Int):RetouchStroke.Viewport{
        val scale=minOf(w.toFloat()/plan.width,h.toFloat()/plan.height)*zoom
        return RetouchStroke.Viewport(w,h,plan.width,plan.height,zoom,
            (5000-center.first)*scale*plan.width/10000f,(5000-center.second)*scale*plan.height/10000f)
    }
    val move=remember(points,layer,target,tool){
        val xy=points.flatMap{listOf(it.first,it.second)}.toIntArray()
        if(tool==PaneEdit.Tool.ISLAND&&xy.size==2)PaneEdit(tool,xy,layer,target)
        else if(tool==PaneEdit.Tool.BOX&&xy.size==4&&xy[0]!=xy[2]&&xy[1]!=xy[3])
            PaneEdit(xy[0],xy[1],xy[2],xy[3],layer,target)
        else if(tool==PaneEdit.Tool.LASSO&&xy.size>=6&&points.any{it.first!=xy[0]}&&points.any{it.second!=xy[1]})
            PaneEdit(tool,xy,layer,target)
        else null
    }
    var proof by remember(plan,move){mutableStateOf<ProofImage?>(null)}
    LaunchedEffect(plan,move){
        if(move!=null){
            delay(100)
            proof=withContext(Dispatchers.Default){
                val result=plan.proof(move)
                ensureActive()
                ProofImage(result.affected,Bitmap.createBitmap(result.pixels,plan.width,plan.height,Bitmap.Config.ARGB_8888).asImageBitmap())
            }
        }
    }
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        for(t in PaneEdit.Tool.values()){
            FilterChip(tool==t,{tool=t;aim=false},label={Text(when(t){
                PaneEdit.Tool.BOX->"Box"
                PaneEdit.Tool.LASSO->"Lasso"
                PaneEdit.Tool.ISLAND->"Island"
            })},enabled=enabled)
        }
    }
    val count=proof?.count
    Text(when{
        aim -> "Tap a detail to center and enlarge it."
        move!=null && count==null -> "Checking ink…"
        count==0 -> "Nothing to move. Tap ink or choose another destination."
        count!=null -> "Pink • $count pixels will move to pane $target."
        tool==PaneEdit.Tool.ISLAND -> "Tap ink to select the whole connected shape."
        tool==PaneEdit.Tool.LASSO -> "Tap around the outline. The loop closes after three points."
        points.size==1 -> "Tap the opposite corner."
        else -> "Tap two opposite corners to select ink."
    })
    if(preview!=null){
        val bitmap=proof?.image?:preview.asImageBitmap()
        Canvas(Modifier.fillMaxWidth().height(300.dp).background(Color(0xff14111c))
            .semantics{contentDescription="Ink selection, $zoom times magnification"}
            .pointerInput(plan,layer,enabled,tool,aim,zoom,center){
                if(enabled)detectTapGestures { point ->
                    val v=viewport(size.width,size.height)
                    if(v.contains(point.x,point.y)){
                        val xy=v.normalizedX(point.x) to v.normalizedY(point.y)
                        if(aim){center=xy;zoom=maxOf(zoom,3f);aim=false}
                        else points=when(tool){
                            PaneEdit.Tool.ISLAND -> listOf(xy)
                            PaneEdit.Tool.BOX -> if(points.size==1)points+xy else listOf(xy)
                            PaneEdit.Tool.LASSO -> if(points.size<128)points+xy else points
                        }
                    }
                }
            }){
            val v=viewport(size.width.roundToInt(),size.height.roundToInt())
            val marks=points.map{Offset(v.viewX(it.first),v.viewY(it.second))}
            clipRect {
                drawImage(bitmap,dstOffset=IntOffset(v.left.roundToInt(),v.top.roundToInt()),
                    dstSize=IntSize(v.width.roundToInt().coerceAtLeast(1),v.height.roundToInt().coerceAtLeast(1)),
                    filterQuality=FilterQuality.None)
                val gold=Color(0xffffcc50)
                if(marks.size>=2){
                    val path=Path()
                    path.moveTo(marks.first().x,marks.first().y)
                    if(tool==PaneEdit.Tool.BOX){
                        path.lineTo(marks.last().x,marks.first().y)
                        path.lineTo(marks.last().x,marks.last().y)
                        path.lineTo(marks.first().x,marks.last().y)
                    }else marks.drop(1).forEach{path.lineTo(it.x,it.y)}
                    path.close()
                    drawPath(path,Color.Black,style=Stroke(3.dp.toPx()))
                    drawPath(path,gold,style=Stroke(1.5.dp.toPx()))
                }
                marks.forEach{
                    drawCircle(Color.Black,5.dp.toPx(),it,style=Stroke(2.dp.toPx()))
                    drawCircle(gold,4.dp.toPx(),it,style=Stroke(1.5.dp.toPx()))
                }
            }
        }
    }else Box(Modifier.fillMaxWidth().height(300.dp)){LinearProgressIndicator(Modifier.fillMaxWidth())}
    Row(Modifier.horizontalScroll(rememberScrollState())){
        TextButton({aim=!aim},enabled=enabled){Text(if(aim)"Cancel zoom" else "Zoom here")}
        TextButton({zoom=6f;aim=false},enabled=enabled){Text("6×")}
        TextButton({zoom=1f;center=5000 to 5000;aim=false},enabled=enabled){Text("Fit")}
        TextButton({points=points.dropLast(1)},enabled=enabled&&points.isNotEmpty()){Text("Back one")}
        TextButton({points=emptyList();aim=false},enabled=enabled&&points.isNotEmpty()){Text("Clear")}
        if(tool==PaneEdit.Tool.BOX)TextButton({points=listOf(0 to 0,10000 to 10000);aim=false},enabled=enabled){Text("Select all")}
    }
    if(points.size==128)Text("128-point limit reached. Use Back one to adjust.")
    Text(if(layer==0)"From all panes → destination" else "From pane $layer → destination")
    Row(Modifier.horizontalScroll(rememberScrollState()),horizontalArrangement=Arrangement.spacedBy(6.dp)){
        for(i in 1..plan.count)if(i!=layer){
            FilterChip(target==i,{target=i},enabled=enabled,label={Text("$i")},
                leadingIcon={Box(Modifier.size(14.dp).background(Color(plan.colorFor(i))))})
        }
    }
    Button({if(move!=null)change(wall.copy(moves=wall.moves+move))},Modifier.fillMaxWidth(),
        enabled=enabled&&!aim&&(count?:0)>0&&wall.moves.size<100){Text("Move ink to pane $target")}
    if(wall.moves.size>=100)Text("100 moves saved. Undo a move to edit again.")
}
