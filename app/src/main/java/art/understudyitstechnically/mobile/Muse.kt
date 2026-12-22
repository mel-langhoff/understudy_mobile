package art.understudyitstechnically.mobile

import android.content.Context
import android.graphics.Bitmap
import java.nio.ByteBuffer
import java.nio.ByteOrder
import org.tensorflow.lite.Interpreter
import kotlin.math.*

internal object Muse {
    private const val SIZE=384
    private fun buffer(n:Int)=ByteBuffer.allocateDirect(n).order(ByteOrder.nativeOrder())
    private fun checkCancelled(){
        if(Thread.currentThread().isInterrupted)throw java.util.concurrent.CancellationException()
    }

    fun paint(ctx:Context,source:Bitmap,id:Int,second:Int,blend:Int,strength:Int,detail:Int):Bitmap{
        require(id in 1..57 && second in 1..57)
        val w=source.width
        val h=source.height
        val scale=SIZE.toDouble()/max(w,h)
        val sw=(w*scale).roundToInt().coerceIn(1,SIZE)
        val sh=(h*scale).roundToInt().coerceIn(1,SIZE)
        val dx=(SIZE-sw)/2
        val dy=(SIZE-sh)/2
        val reduced=Bitmap.createScaledBitmap(source,sw,sh,true)
        val rgb=bitmapPixels(reduced)
        if(reduced!==source)reduced.recycle()
        val content=buffer(SIZE*SIZE*12)
        // Extend the nearest edge into padding. Remove padding after inference.
        for(y in 0 until SIZE)for(x in 0 until SIZE){
            val c=rgb[(y-dy).coerceIn(0,sh-1)*sw+(x-dx).coerceIn(0,sw-1)]
            val a=(c ushr 24)/255f
            for(shift in 16 downTo 0 step 8)content.putFloat(1f-a+a*((c ushr shift) and 255)/255f)
        }
        content.rewind()
        val profiles=ByteBuffer.wrap(ctx.assets.open("banjo.bin").use{it.readBytes()}).order(ByteOrder.LITTLE_ENDIAN)
        require(profiles.capacity()==57*400)
        val style=buffer(400)
        for(i in 0 until 100){
            val a=profiles.getFloat((id-1)*400+i*4)
            val b=profiles.getFloat((second-1)*400+i*4)
            style.putFloat(a+(b-a)*blend/100f)
        }
        style.rewind()
        val raw=ctx.assets.open("muse.tflite").use{it.readBytes()}
        val model=buffer(raw.size).apply{put(raw);rewind()}
        val result=buffer(SIZE*SIZE*12)
        checkCancelled()
        Interpreter(model,Interpreter.Options().setNumThreads(2)).use{net->
            require(net.getInputTensor(0).shape().contentEquals(intArrayOf(1,SIZE,SIZE,3)))
            require(net.getInputTensor(1).numElements()==100)
            net.runForMultipleInputsOutputs(arrayOf<Any>(content,style),mutableMapOf<Int,Any>(0 to result))
        }
        checkCancelled()
        result.rewind()
        fun channel()=(result.float*255).roundToInt().coerceIn(0,255)
        val colors=IntArray(sw*sh)
        for(y in 0 until sh){
            result.position(((y+dy)*SIZE+dx)*12)
            for(x in 0 until sw)colors[y*sw+x]=android.graphics.Color.rgb(channel(),channel(),channel())
        }
        val art=Bitmap.createBitmap(colors,sw,sh,Bitmap.Config.ARGB_8888)
        val up=Bitmap.createScaledBitmap(art,w,h,true)
        val pixels=bitmapPixels(up)
        if(up!==art)up.recycle()
        art.recycle()
        val original=bitmapPixels(source)
        val gray=IntArray(original.size){PrintEngine.luminance(original[it])}
        val sums=PrintEngine.integral(gray,w,h)
        for(y in 0 until h){
            checkCancelled()
            for(x in 0 until w){
                val i=y*w+x
                val c=original[i]
                val base=Wardrobe.mix(0xffffff,c,c ushr 24)
                val delta=gray[i]-PrintEngine.mean(sums,w,h,x,y,max(2,max(w,h)/300))
                val protect=min(75,abs(delta))*detail/100
                val weight=strength*(100-protect)*255/10000
                val mixed=Wardrobe.mix(base,pixels[i],weight)
                pixels[i]=if((c ushr 24)==0) -1 else (0xff000000.toInt() or mixed)
            }
        }
        return Bitmap.createBitmap(pixels,w,h,Bitmap.Config.ARGB_8888)
    }
}
