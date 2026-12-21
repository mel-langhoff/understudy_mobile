package art.understudyitstechnically.mobile

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import java.util.UUID

@RunWith(AndroidJUnit4::class)
class ShelfIntegrationTest {
    private val context get()=InstrumentationRegistry.getInstrumentation().targetContext
    @Test fun personalFilterDoesNotTransferMarks(){
        val name=UUID.randomUUID().toString()
        val shelf=StudioShelf(context)
        val s=EditSettings(crop=9,turns=3,mirror=true,invert=true,cleanup=4,strokes=listOf(RetouchStroke(true,80,intArrayOf(50,60))))
        try{
            shelf.saveStyle(name,s)
            val saved=StudioShelf(context).styles().single{it.name==name}.settings
            assertEquals(EditSettings(invert=true,cleanup=4),saved)
            assertEquals(s,EditSettings.read(s.json()))
        }finally{shelf.removeStyle(name)}
    }
    @Test fun reopenDetailedLayout(){
        val source=Bitmap.createBitmap(32,32,Bitmap.Config.ARGB_8888).apply{eraseColor(Color.BLACK)}
        val store=ProjectStore(context)
        val settings=EditSettings(wall=WallSettings(5,false,true,listOf(
            PaneEdit(0,0,5000,5000,0,3),
            PaneEdit(PaneEdit.Tool.LASSO,intArrayOf(0,0,10000,0,5000,10000),0,4),
            PaneEdit(PaneEdit.Tool.ISLAND,intArrayOf(5000,2000),4,2))))
        val p=store.save(null,"Lasso test",source,settings,paperSizes.first(),0f,false)
        try{
            val saved=store.open(p.id)
            assertEquals(settings,saved.settings)
            val pixels=bitmapPixels(source)
            val plan=PanePlan(32,32,pixels,pixels,false,5,false,true)
            assertArrayEquals(plan.edited(settings.wall.moves).render(0),plan.edited(saved.settings.wall.moves).render(0))
            saved.photo.recycle()
        }finally{store.delete(p.id);source.recycle()}
    }
    @Test fun previewExistingProject(){
        val source=Bitmap.createBitmap(960,640,Bitmap.Config.ARGB_8888).apply{eraseColor(Color.WHITE)}
        val store=ProjectStore(context)
        val p=store.save(null,"Gallery test",source,EditSettings(),paperSizes.first(),0f,false)
        try{
            val preview=StudioShelf(context).thumbnail(p)
            assertTrue(preview.width in 1..320)
            assertEquals(Color.WHITE,preview.getPixel(0,0))
            preview.recycle()
        }finally{store.delete(p.id);source.recycle()}
    }
}
