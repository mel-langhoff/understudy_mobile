package art.understudyitstechnically.mobile

import android.graphics.Bitmap
import android.graphics.Color
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import kotlinx.coroutines.runBlocking
import org.junit.Test
import org.junit.Assert.*
import org.junit.runner.RunWith
import java.io.ByteArrayOutputStream
import java.util.zip.ZipInputStream

@RunWith(AndroidJUnit4::class)
class StudioV2IntegrationTest {
    @Test fun babiesCatalog(){
        assertEquals((1..57).toList(), babyStyles.map { it.settings.technique })
        assertEquals(114,(babyStyles+studioStyles).map { it.name }.distinct().size)
        babyStyles.forEach {
            assertEquals(it.settings, EditSettings.read(it.settings.json()))
            assertTrue(it.matchesQuery(it.code()))
        }
    }
    @Test fun fullCatalog(){
        assertEquals(57,studioStyles.size)
        assertEquals(57,studioStyles.map{it.name}.distinct().size)
        val photo=Bitmap.createBitmap(96,128,Bitmap.Config.ARGB_8888).apply{eraseColor(Color.WHITE)}
        try{
            studioStyles.forEach{
                val s=it.settings
                assertEquals(s,EditSettings.read(s.json()))
                val result=renderStencil(photo,s)
                assertEquals(Color.WHITE,result.getPixel(0,0))
                result.recycle()
            }
        }finally{photo.recycle()}
    }
    @Test fun savedPortraitAndCutout(){
        val store=ProjectStore(InstrumentationRegistry.getInstrumentation().targetContext)
        val photo=Bitmap.createBitmap(60,90,Bitmap.Config.ARGB_8888)
        val original=Bitmap.createBitmap(60,90,Bitmap.Config.ARGB_8888).apply{eraseColor(Color.WHITE)}
        val s=babyStyles.last().settings
        val item=store.save(null,"V2 test",photo,s,paperSizes.first(),.125f,true,original)
        try{
            val project=store.open(item.id)
            assertEquals(s,project.settings)
            assertEquals(Color.WHITE,project.originalBeforeCutout!!.getPixel(0,0))
            assertEquals(0,project.photo.getPixel(0,0))
        }finally{store.delete(item.id);photo.recycle();original.recycle()}
    }
    @Test fun completeStyleExport() = verifyPack(studioStyles)
    @Test fun babiesExport() = verifyPack(babyStyles)
    private fun verifyPack(styles:List<StylePreset>)=runBlocking{
        val photo=Bitmap.createBitmap(64,80,Bitmap.Config.ARGB_8888).apply{eraseColor(Color.BLACK)}
        val bytes=ByteArrayOutputStream()
        val progress=mutableListOf<Int>()
        makeProofPack(photo,EditSettings(),styles,bytes){progress.add(it)}
        assertEquals((1..57).toList(),progress)
        val files=mutableSetOf<String>()
        ZipInputStream(bytes.toByteArray().inputStream()).use{input->
            while(true){
                val name=input.nextEntry?.name?:break
                val data=input.readBytes()
                assertTrue(files.add(name))
                assertTrue(data.isNotEmpty())
                if(name=="filters.json")assertEquals(57,org.json.JSONArray(String(data)).length())
                if(name=="proofs.pdf"){
                    val folder=InstrumentationRegistry.getInstrumentation().targetContext.cacheDir
                    val pdf=java.io.File.createTempFile("proof",".pdf",folder)
                    try{
                        pdf.writeBytes(data)
                        val fd=android.os.ParcelFileDescriptor.open(pdf,android.os.ParcelFileDescriptor.MODE_READ_ONLY)
                        android.graphics.pdf.PdfRenderer(fd).use{assertEquals(10,it.pageCount)}
                    }finally{pdf.delete()}
                }
            }
        }
        assertEquals(59,files.size)
        assertTrue(files.containsAll(styles.map{it.exportName()}))
        assertTrue("filters.json" in files && "proofs.pdf" in files)
        photo.recycle()
    }
    @Test fun sixPrints()=runBlocking{
        val photo=Bitmap.createBitmap(96,128,Bitmap.Config.ARGB_8888).apply{eraseColor(Color.BLACK)}
        val bytes=ByteArrayOutputStream()
        var steps=0
        makeProofPack(photo,EditSettings(),studioStyles.takeLast(6),bytes){steps=it}
        assertEquals(6,steps)
        val files=mutableSetOf<String>()
        ZipInputStream(bytes.toByteArray().inputStream()).use{input->
            while(true){
                val name=input.nextEntry?.name?:break
                files.add(name)
                assertTrue(input.readBytes().isNotEmpty())
            }
        }
        assertEquals(8,files.size)
        assertTrue("proofs.pdf" in files)
        assertTrue("filters.json" in files)
        photo.recycle()
    }
}
