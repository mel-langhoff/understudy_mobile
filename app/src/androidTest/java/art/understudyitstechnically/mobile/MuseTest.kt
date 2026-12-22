package art.understudyitstechnically.mobile
import android.graphics.Bitmap
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test

class MuseTest {
    @Test fun localTransferPreservesDimensionsAndMask(){
        val ctx=InstrumentationRegistry.getInstrumentation().targetContext
        val pixels=IntArray(120*80){if(it%120<10)0 else 0xff000000.toInt() or (it*149)}
        val src=Bitmap.createBitmap(pixels,120,80,Bitmap.Config.ARGB_8888)
        val result=Muse.paint(ctx,src,1,6,30,80,60)
        assertEquals(120,result.width)
        assertEquals(80,result.height)
        assertEquals(-1,result.getPixel(0,0))
        assertTrue(bitmapPixels(result).distinct().size>10)
        assertFalse(bitmapPixels(result).contentEquals(pixels))
    }
}
