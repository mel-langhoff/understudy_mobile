package art.understudyitstechnically.mobile

import android.app.ActivityManager
import android.content.Context
import android.graphics.Bitmap
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

@Composable
fun BackstagePanel(source:Bitmap?,busy:Boolean,run:(suspend (Bitmap)->Bitmap)->Unit,notify:(String)->Unit){
    val context=LocalContext.current
    val scope=rememberCoroutineScope()
    var installing by remember{mutableStateOf(false)}
    var installed by remember{mutableStateOf(U2Net.model(context).isFile)}
    var status by remember{mutableStateOf(if(installed)"U²-Net model file installed." else "No model imported.")}
    val picker=rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()){uri->
        if(uri!=null&&!installing){
            installing=true
            scope.launch{
                try{status="Copying and verifying the model…";U2Net.install(context,uri);installed=true;status="Verified model imported."}
                catch(e:CancellationException){throw e}
                catch(e:Exception){status="Import failed: ${e.message}";installed=U2Net.model(context).isFile}
                finally{installing=false}
            }
        }
    }
    val mem=remember{
        ActivityManager.MemoryInfo().apply{(context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager).getMemoryInfo(this)}
    }
    Card(Modifier.fillMaxWidth()){
        Column(Modifier.padding(13.dp),verticalArrangement=Arrangement.spacedBy(10.dp)){
            Text("BACKSTAGE MOBILE")
            Text("${Build.MANUFACTURER} ${Build.MODEL} · Android ${Build.VERSION.RELEASE}")
            Text("ABI: ${Build.SUPPORTED_ABIS.joinToString()} · RAM: ${mem.totalMem/1024/1024} MB")
            Text("ONNX Runtime 1.22.0 · CPU · 320 × 320 segmentation")
            Text(status)
            Button({picker.launch(arrayOf("*/*"))},Modifier.fillMaxWidth(),enabled=!busy&&!installing){Text("IMPORT U2NET / U2NETP")}
            if(installing)LinearProgressIndicator(Modifier.fillMaxWidth())
            Button({run{bitmap->U2Net.cutout(context,bitmap)}},Modifier.fillMaxWidth(),enabled=source!=null&&installed&&!busy&&!installing){Text("REMOVE BACKGROUND")}
            if(!installed)Text("Copy the rembg u2netp.onnx or u2net.onnx model to your phone's Downloads folder and select it above.")
            Text("The model runs on your phone. Use Restore background in Studio to undo the cutout. Saved projects retain both images.")
            Text("This is neural background segmentation, not generative stencil AI. The Studio still uses editable local filters.")
        }
    }
}
