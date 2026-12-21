package art.understudyitstechnically.mobile

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File
import java.util.zip.ZipFile

@RunWith(AndroidJUnit4::class)
class FinishingIntegrationTest {
    private val context get()=InstrumentationRegistry.getInstrumentation().targetContext
    private fun image():Bitmap=Bitmap.createBitmap(40,40,Bitmap.Config.ARGB_8888).also{it.eraseColor(Color.WHITE)}
    @Test fun touchUpIsNonDestructiveAndInverts(){
        val base=image()
        val stroke=RetouchStroke(true,500,intArrayOf(5000,5000))
        val s=EditSettings(mode=PrintEngine.Mode.GLOBAL,strokes=listOf(stroke))
        val marked=renderStencil(base,s)
        val inverted=renderStencil(base,s.copy(invert=true))
        assertEquals(Color.WHITE,base.getPixel(20,20))
        assertEquals(Color.BLACK,marked.getPixel(20,20))
        assertEquals(Color.WHITE,inverted.getPixel(20,20))
        assertEquals(Color.WHITE,marked.getPixel(0,0))
        assertEquals(Color.BLACK,inverted.getPixel(0,0))
        base.recycle();marked.recycle();inverted.recycle()
    }
    @Test fun strokeSerializationAndProjectRoundtrip(){
        val base=image()
        val s=EditSettings(strokes=listOf(RetouchStroke(true,80,intArrayOf(100,200,300,400))))
        assertEquals(s,EditSettings.read(s.json()))
        val store=ProjectStore(context)
        val saved=store.save(null,"Retouch integration test",base,s,paperSizes.first(),.125f,false)
        try{
            val restored=store.open(saved.id)
            assertEquals(s,restored.settings)
            restored.photo.recycle()
        }finally{store.delete(saved.id);base.recycle()}
    }
    @Test fun batchKeepsSuccessAndReportsFailure()=runBlocking{
        val f=File.createTempFile("understudy-batch",".png",context.cacheDir)
        val b=image()
        f.outputStream().use{check(b.compress(Bitmap.CompressFormat.PNG,100,it))}
        b.recycle()
        val absent=File(f.parentFile,"missing-${System.nanoTime()}.png")
        try{
            val result=runBatch(context,listOf(Uri.fromFile(f),Uri.fromFile(absent)),EditSettings()){_,_->}
            try{
                assertEquals(1,result.success);assertEquals(1,result.failures)
                ZipFile(result.file).use{zip->
                    val names=zip.entries().toList().map{it.name}
                    assertEquals(2,names.size)
                    assertTrue(names.any{it.endsWith("-stencil.png")})
                    val report=zip.getInputStream(zip.getEntry("director-report.csv")).bufferedReader().use{it.readText()}
                    assertTrue(report.contains("\"OK\""));assertTrue(report.contains("\"FAILED\""))
                }
            }finally{result.file.delete()}
        }finally{f.delete()}
    }
}
