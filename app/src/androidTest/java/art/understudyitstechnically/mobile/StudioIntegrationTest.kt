package art.understudyitstechnically.mobile

import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.pdf.PdfRenderer
import android.os.ParcelFileDescriptor
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.io.File

@RunWith(AndroidJUnit4::class)
class StudioIntegrationTest {
    private val context get()=InstrumentationRegistry.getInstrumentation().targetContext
    @Test fun savedProjectRestoresSettingsAndSource(){
        val photo=Bitmap.createBitmap(10,12,Bitmap.Config.ARGB_8888).apply{eraseColor(Color.BLUE)}
        val original=Bitmap.createBitmap(10,12,Bitmap.Config.ARGB_8888).apply{eraseColor(Color.GREEN)}
        val store=ProjectStore(context)
        val s=EditSettings(crop=5,turns=1,mirror=true)
        val saved=store.save(null,"Integration test",photo,s,paperSizes[1],.25f,true,original)
        try{
            val restored=store.open(saved.id)
            assertEquals(s,restored.settings)
            assertEquals(paperSizes[1],restored.paper)
            assertEquals(.25f,restored.margin,0f)
            assertTrue(restored.registration)
            assertEquals(Color.BLUE,restored.photo.getPixel(0,0))
            assertEquals(Color.GREEN,restored.originalBeforeCutout!!.getPixel(0,0))
            assertTrue(store.list().any{it.id==saved.id})
        }finally{store.delete(saved.id)}
    }
    @Test fun actualPdfDimensions(){
        val f=File.createTempFile("paper-test",".pdf",context.cacheDir)
        try{
            val photo=Bitmap.createBitmap(40,60,Bitmap.Config.ARGB_8888).apply{eraseColor(Color.WHITE)}
            f.outputStream().use{writePrintPdf(photo,paperSizes[0],.125f,true,it)}
            val descriptor=ParcelFileDescriptor.open(f,ParcelFileDescriptor.MODE_READ_ONLY)
            PdfRenderer(descriptor).use{renderer->
                assertEquals(1,renderer.pageCount)
                renderer.openPage(0).use{page->assertEquals(288,page.width);assertEquals(432,page.height)}
            }
        }finally{f.delete()}
    }
}
