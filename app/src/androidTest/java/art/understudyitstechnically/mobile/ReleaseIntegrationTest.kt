package art.understudyitstechnically.mobile

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

@RunWith(AndroidJUnit4::class)
class ReleaseIntegrationTest {
    @Test fun projectMovesRoundTrip(){
        val wall=WallSettings(4,true,false,listOf(PaneEdit(1,2,3000,4000,0,3)))
        val settings=EditSettings(wall=wall)
        assertEquals(settings,EditSettings.read(org.json.JSONObject(settings.json().toString())))
        assertEquals(WallSettings(),settings.recipe().wall)
        assertEquals(wall,styleForCurrent(studioStyles.first(),settings).wall)
        val legacy=settings.json()
        legacy.remove("wall")
        assertEquals(WallSettings(),EditSettings.read(legacy).wall)
    }
    @Test fun editedExport(){
        val plan=PanePlan(2,1,intArrayOf(Color.BLACK,Color.BLACK),intArrayOf(Color.BLACK,Color.WHITE),false,2,false,false)
        val wall=WallSettings(2,moves=listOf(PaneEdit(0,0,10000,10000,0,2)))
        val output=ByteArrayOutputStream()
        exportPanes(plan.edited(wall.moves),paperSizes.first(),.2f,output,wall){}
        val entries=mutableMapOf<String,ByteArray>()
        ZipInputStream(output.toByteArray().inputStream()).use{zip->
            while(true){
                val e=zip.nextEntry?:break
                entries[e.name]=zip.readBytes()
            }
        }
        assertEquals(wall,WallSettings.read(org.json.JSONObject(String(entries.getValue("arrangement.json")))))
        assertTrue(String(entries.getValue("assembly.csv")).contains("02,2,front-to-back"))
        val data=entries.getValue("pane-01.png")
        val blank=android.graphics.BitmapFactory.decodeByteArray(data,0,data.size)!!
        assertEquals(Color.WHITE,blank.getPixel(0,0))
        assertEquals(Color.WHITE,blank.getPixel(1,0))
    }
    @Test fun registeredPack(){
        val p=PanePlan(2,1,intArrayOf(Color.BLACK,Color.BLACK),intArrayOf(Color.BLACK,Color.WHITE),false,2,false,false)
        val bytes=ByteArrayOutputStream()
        var done=0
        exportPanes(p,paperSizes.first(),.125f,bytes){done=it}
        assertEquals(2,done)
        val names=mutableListOf<String>()
        ZipInputStream(bytes.toByteArray().inputStream()).use{zip->
            while(true){
                val entry=zip.nextEntry?:break
                names.add(entry.name)
                val body=zip.readBytes()
                assertTrue(body.isNotEmpty())
                if(entry.name.endsWith(".pdf"))assertEquals("%PDF",String(body,0,4,Charsets.US_ASCII))
            }
        }
        assertEquals(6,names.size)
        assertTrue(names.contains("assembly.csv"))
    }
    @Test fun geometryMatches(){
        val b=Bitmap.createBitmap(200,300,Bitmap.Config.ARGB_8888)
        val s=EditSettings(mode=PrintEngine.Mode.STROKENET,crop=10,turns=1,mirror=true)
        val a=alignedPhoto(b,s);val result=renderStencil(b,s)
        assertEquals(240,result.width);assertEquals(160,result.height)
        assertEquals(a.width,result.width);assertEquals(a.height,result.height)
        assertEquals(s,EditSettings.read(s.json()))
    }
}
