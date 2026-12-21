package art.understudyitstechnically.mobile

import android.os.Bundle
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.graphics.Matrix
import android.content.Context
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.text.font.FontWeight
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { MaterialTheme(colorScheme = darkColorScheme(primary = Color(0xFFFFD36A), onPrimary = Color.Black, secondary = Color(0xFFFF39A8), background = Color(0xFF160B24), surface = Color(0xFF291338))) { Studio() } }
    }
}

private fun preview(source: Bitmap, threshold: Int, invert: Boolean, turns: Int, mirror: Boolean): Bitmap {
    val matrix = Matrix().apply { postRotate(turns * 90f); if (mirror) postScale(-1f, 1f) }
    val transformed = Bitmap.createBitmap(source, 0, 0, source.width, source.height, matrix, true)
    val pixels = IntArray(transformed.width * transformed.height)
    transformed.getPixels(pixels, 0, transformed.width, 0, 0, transformed.width, transformed.height)
    for (i in pixels.indices) {
        val p = pixels[i]
        val v = Stencil.tone((p shr 16) and 255, (p shr 8) and 255, p and 255, threshold, invert)
        pixels[i] = (0xff shl 24) or (v shl 16) or (v shl 8) or v
    }
    return Bitmap.createBitmap(pixels, transformed.width, transformed.height, Bitmap.Config.ARGB_8888)
}

@Composable
fun Studio() {
    val context = LocalContext.current
    var original by remember { mutableStateOf<Bitmap?>(null) }
    var result by remember { mutableStateOf<Bitmap?>(null) }
    var threshold by remember { mutableStateOf(128f) }
    var invert by remember { mutableStateOf(false) }
    var mirror by remember { mutableStateOf(false) }
    var turns by remember { mutableStateOf(0) }
    var tab by remember { mutableStateOf(0) }
    var message by remember { mutableStateOf("Choose a local photograph to begin.") }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        if (uri != null) try {
            original = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
                val scale = minOf(1f, 1600f / maxOf(info.size.width, info.size.height))
                decoder.setTargetSize(maxOf(1, (info.size.width * scale).toInt()), maxOf(1, (info.size.height * scale).toInt()))
            }
            threshold = 128f; invert = false; mirror = false; turns = 0; message = "Photo loaded. Local editing only."
        } catch (e: Exception) { message = "Could not open photo: ${e.message}" }
    }
    val exporter = rememberLauncherForActivityResult(ActivityResultContracts.CreateDocument("image/png")) { uri ->
        if (uri != null) try {
            val bitmap = result ?: error("No stencil")
            context.contentResolver.openOutputStream(uri)?.use { check(bitmap.compress(Bitmap.CompressFormat.PNG, 100, it)) } ?: error("Cannot open destination")
            message = "PNG exported."
        } catch (e: Exception) { message = "Export failed: ${e.message}" }
    }
    LaunchedEffect(original, threshold.toInt(), invert, turns, mirror) {
        result = null
        val photo = original
        if (photo != null) result = withContext(Dispatchers.Default) { preview(photo, threshold.toInt(), invert, turns, mirror) }
    }
    val gold = Color(0xFFFFD36A)
    val pink = Color(0xFFFF39A8)
    Column(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF160B24), Color(0xFF421348), Color(0xFF160B24)))).safeDrawingPadding().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
            Image(painterResource(R.drawable.foreman_art), "George Foreman", Modifier.size(78.dp).clip(RoundedCornerShape(12.dp)).border(2.dp, gold, RoundedCornerShape(12.dp)))
            Column { Text("UNDERSTUDY", color = gold, fontSize = 23.sp, fontWeight = FontWeight.Black); Text("GEORGE FOREMAN • BETA 0.2a", color = pink); Text("Technically Art.", color = Color.White) }
        }
        GoldChain()
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            listOf("Studio", "Director", "Styles").forEachIndexed { i, name -> FilterChip(selected = tab == i, onClick = { tab = i }, label = { Text(name) }) }
        }
        if (tab == 0) {
            IcedButton(onClick = { picker.launch(arrayOf("image/*")) }, modifier = Modifier.fillMaxWidth()) { Text("IMPORT PHOTO", fontWeight = FontWeight.Bold) }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Original" to original, "Stencil preview" to result).forEach { (label, bitmap) ->
                    Column(Modifier.weight(1f)) { Text(label, color = gold); Box(Modifier.fillMaxWidth().height(190.dp).border(2.dp, gold, RoundedCornerShape(8.dp)).background(Color(0xFF211328))) { if (bitmap != null) Image(bitmap.asImageBitmap(), label, Modifier.fillMaxSize()) } }
                }
            }
            Text("Threshold ${threshold.toInt()}", color = gold)
            Slider(value = threshold, onValueChange = { threshold = it }, valueRange = 0f..255f, enabled = original != null, colors = SliderDefaults.colors(thumbColor = Color(0xFFFFE8FA), activeTrackColor = pink, inactiveTrackColor = Color(0xFF806020)))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IcedButton(onClick = { turns = (turns+1)%4 }, enabled = original != null) { Text("Rotate") }
                IcedButton(onClick = { mirror = !mirror }, enabled = original != null) { Text("Mirror") }
                IcedButton(onClick = { invert = !invert }, enabled = original != null) { Text("Invert") }
            }
            IcedButton(onClick = { exporter.launch("understudy-stencil.png") }, enabled = result != null, modifier = Modifier.fillMaxWidth()) { Text("EXPORT PNG") }
            OutlinedButton(onClick = { val bitmap = original; if (bitmap != null) try { File(context.filesDir,"studio-photo.png").outputStream().use { check(bitmap.compress(Bitmap.CompressFormat.PNG,100,it)) }; context.getSharedPreferences("studio", Context.MODE_PRIVATE).edit().putFloat("threshold",threshold).putBoolean("invert",invert).putBoolean("mirror",mirror).putInt("turns",turns).apply(); message = "Project saved locally." } catch(e:Exception) { message = "Save failed: ${e.message}" } }, enabled = original != null) { Text("Save project") }
            OutlinedButton(onClick = { val photo = android.graphics.BitmapFactory.decodeFile(File(context.filesDir,"studio-photo.png").path); if(photo == null) message = "No saved project." else { val prefs = context.getSharedPreferences("studio",Context.MODE_PRIVATE); original = photo; threshold = prefs.getFloat("threshold",128f); invert = prefs.getBoolean("invert",false); mirror = prefs.getBoolean("mirror",false); turns = prefs.getInt("turns",0); message = "Project restored." } }) { Text("Open saved project") }
            Text("Preview uses thresholding, not AI. Backstage Mobile is not installed yet.", color = pink)
        } else if (tab == 1) { Text("THE DIRECTOR", color = gold, fontSize = 24.sp); Text("Awaiting auditions. AI quality evaluation is not implemented yet.") }
        else { Text("BANJO, 57 WAYS", color = gold, fontSize = 24.sp); Text("The style library is coming in a later update.") }
        GoldChain()
        Text(message, color = Color.White)
        Text("LOCAL STUDIO • NO NETWORK REQUIRED", color = gold, fontSize = 12.sp)
    }
}


@Composable
private fun IcedButton(onClick: () -> Unit, modifier: Modifier = Modifier, enabled: Boolean = true, content: @Composable RowScope.() -> Unit) {
    val shape = RoundedCornerShape(10.dp)
    Button(onClick = onClick, enabled = enabled, modifier = modifier.clip(shape).background(Brush.verticalGradient(listOf(Color(0xFFFFF0A1), Color(0xFFC28A18), Color(0xFFFFE8A0), Color(0xFFAC7010)))).border(1.dp, Color(0xFFFFE8A0), shape), shape = shape, colors = ButtonDefaults.buttonColors(containerColor = Color.Transparent, contentColor = Color(0xFF321600), disabledContainerColor = Color(0xCC211328), disabledContentColor = Color(0xFFB9A9B9)), content = content)
}

@Composable
private fun GoldChain() {
    Canvas(Modifier.fillMaxWidth().height(15.dp)) {
        val step = 13.dp.toPx()
        val count = (size.width / step).toInt()
        for (i in 0 until count) {
            val x = step * (i + 0.5f)
            val y = size.height / 2
            val r = step * 0.43f
            val gem = Path().apply { moveTo(x, y-r); lineTo(x+r,y); lineTo(x,y+r); lineTo(x-r,y); close() }
            drawPath(gem, if (i % 2 == 0) Color(0xFFFFD36A) else Color(0xFFFFE8FA))
            drawLine(Color.White, Offset(x-r/2,y), Offset(x,y-r/2), strokeWidth = 1.dp.toPx())
        }
    }
}
