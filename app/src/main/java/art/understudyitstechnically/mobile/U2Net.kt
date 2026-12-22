package art.understudyitstechnically.mobile

import ai.onnxruntime.OnnxTensor
import ai.onnxruntime.OnnxJavaType
import ai.onnxruntime.OrtEnvironment
import ai.onnxruntime.OrtSession
import ai.onnxruntime.TensorInfo
import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import android.util.AtomicFile
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.coroutines.ensureActive
import kotlin.coroutines.coroutineContext

/** Supports the exact standard rembg U2-Net checkpoint, not arbitrary ONNX graphs. */
object U2Net {
    private const val SIDE=320
    private const val EXPECTED_MD5="60024c5c889badc19c04ad937298a77b"
    private const val MAX_BYTES=220L*1024*1024
    fun model(context:Context)=File(File(context.filesDir,"models").apply{mkdirs()},"u2net.onnx")
    suspend fun install(context:Context,uri:Uri)=withContext(Dispatchers.IO){
        val target=AtomicFile(model(context))
        val digest=MessageDigest.getInstance("MD5")
        val output=target.startWrite()
        try{
            var total=0L
            context.contentResolver.openInputStream(uri)?.use{input->
                val bytes=ByteArray(128*1024)
                while(true){
                    coroutineContext.ensureActive()
                    val n=input.read(bytes);if(n<0)break
                    total+=n;require(total<=MAX_BYTES){"Model is too large"}
                    digest.update(bytes,0,n);output.write(bytes,0,n)
                }
            }?:error("Cannot read model")
            val hash=digest.digest().joinToString(""){ "%02x".format(it.toInt() and 255) }
            require(hash==EXPECTED_MD5||hash=="8e83ca70e441ab06c318d82300c84806"){"This is not the standard rembg u2net.onnx model. Choose rembg u2net or u2netp."}
            target.finishWrite(output)
        }catch(e:Throwable){target.failWrite(output);throw e}
    }
    private fun sessionShape(session:OrtSession):String{
        require(session.inputNames.size==1){"Expected one U2-Net input"}
        val key=session.inputNames.first()
        val info=session.inputInfo[key]?.info as? TensorInfo?:error("Expected tensor input")
        require(info.type==OnnxJavaType.FLOAT&&info.shape.contentEquals(longArrayOf(1,3,SIDE.toLong(),SIDE.toLong()))){"Unsupported input shape/type"}
        return key
    }
    suspend fun cutout(context:Context,source:Bitmap):Bitmap=withContext(Dispatchers.Default){
        heatWarning(context)?.let{error(it)}
        val file=model(context);require(file.isFile){"Import u2net.onnx first"}
        val scaled=Bitmap.createScaledBitmap(source,SIDE,SIDE,true)
        val input=try{MaskMath.input(bitmapPixels(scaled))}finally{if(scaled!==source)scaled.recycle()}
        val env=OrtEnvironment.getEnvironment()
        val mask=OrtSession.SessionOptions().use{options->
            options.setIntraOpNumThreads(2)
            options.setInterOpNumThreads(1)
            env.createSession(file.path,options).use{session->
                val key=sessionShape(session)
                OnnxTensor.createTensor(env,input,longArrayOf(1,3,SIDE.toLong(),SIDE.toLong())).use{tensor->
                    session.run(mapOf(key to tensor)).use{result->
                        val out=result.get(0) as? OnnxTensor?:error("Expected U2-Net mask output")
                        val info=out.info as? TensorInfo?:error("Expected tensor output")
                        require(info.shape.contentEquals(longArrayOf(1,1,SIDE.toLong(),SIDE.toLong()))){"Unexpected mask shape"}
                        val buffer=out.floatBuffer?:error("Expected floating-point mask")
                        require(buffer.remaining()==SIDE*SIDE)
                        val scores=FloatArray(SIDE*SIDE);buffer.get(scores);MaskMath.mask(scores)
                    }
                }
            }
        }
        coroutineContext.ensureActive()
        val small=Bitmap.createBitmap(mask,SIDE,SIDE,Bitmap.Config.ARGB_8888)
        val large=Bitmap.createScaledBitmap(small,source.width,source.height,true)
        try{
            val maskPixels=bitmapPixels(large);val pixels=bitmapPixels(source)
            for(i in pixels.indices)pixels[i]=MaskMath.applyAlpha(pixels[i],maskPixels[i])
            Bitmap.createBitmap(pixels,source.width,source.height,Bitmap.Config.ARGB_8888)
        }finally{if(large!==small)large.recycle();small.recycle()}
    }
}
