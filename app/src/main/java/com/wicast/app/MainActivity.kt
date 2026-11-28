package com.wicast.app

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Cast
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.Monitor
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Tv
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.mediarouter.app.MediaRouteButton
import android.view.View
import androidx.compose.ui.viewinterop.AndroidView
import com.google.android.gms.cast.MediaInfo
import com.google.android.gms.cast.MediaLoadRequestData
import com.google.android.gms.cast.MediaMetadata
import com.google.android.gms.cast.framework.CastContext
import com.google.android.gms.cast.framework.CastButtonFactory
import kotlinx.coroutines.launch

private val Ink = Color(0xFF0B1020)
private val CardInk = Color(0xFF171F33)
private val Violet = Color(0xFF9A83FF)

class MainActivity : ComponentActivity() {
    private val pickMedia = registerForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
        uri?.let { contentResolver.takePersistableUriPermission(it, Intent.FLAG_GRANT_READ_URI_PERMISSION) }
        if (uri != null) Toast.makeText(this, "Archivo seleccionado. Para enviarlo, el receptor debe poder acceder a una URL de red; el puente local se incorporará en una siguiente fase.", Toast.LENGTH_LONG).show()
    }
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        setContent { WiCastScreen(onPick = { pickMedia.launch(arrayOf("video/*", "audio/*", "image/*")) }) }
    }
}

@Composable
private fun WiCastScreen(onPick: () -> Unit) {
    val context = LocalContext.current
    var url by remember { mutableStateOf("") }
    var status by remember { mutableStateOf("Conecta un receptor Google Cast compatible") }
    val scope = rememberCoroutineScope()
    MaterialTheme(colorScheme = darkColorScheme(primary = Violet, background = Ink, surface = CardInk)) {
        Column(Modifier.fillMaxSize().background(Ink).verticalScroll(rememberScrollState()).padding(20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Column { Text("WiCast", fontSize = 30.sp, color = Color.White); Text("Tu contenido en pantalla grande", color = Color.LightGray) }
                CastPicker()
            }
            Card(colors = CardDefaults.cardColors(containerColor = CardInk), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) { Icon(Icons.Default.Tv, null, tint = Violet); Spacer(Modifier.width(8.dp)); Text("Dispositivo de destino", color = Color.White) }
                    Text(status, color = Color.LightGray)
                    Button(onClick = {
                        val intent = Intent("android.settings.CAST_SETTINGS")
                        runCatching { context.startActivity(intent) }.onFailure { Toast.makeText(context, "Busca Transmitir en los ajustes de Android", Toast.LENGTH_LONG).show() }
                    }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.Monitor, null); Spacer(Modifier.width(8.dp)); Text("Abrir transmisión del sistema") }
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = CardInk), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Transmitir desde una URL", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    OutlinedTextField(value = url, onValueChange = { url = it }, modifier = Modifier.fillMaxWidth(), singleLine = true, placeholder = { Text("https://servidor/video.mp4") })
                    Button(onClick = {
                        val parsed = Uri.parse(url.trim())
                        if (parsed.scheme !in listOf("http", "https") || parsed.host.isNullOrBlank()) { status = "Introduce una URL HTTP/HTTPS válida" }
                        else sendToCast(context, url.trim(), onStatus = { status = it })
                    }, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text("Enviar a Chromecast") }
                    Text("La URL debe ser pública o accesible desde el televisor y usar un formato compatible.", color = Color.Gray, fontSize = 12.sp)
                }
            }
            Card(colors = CardDefaults.cardColors(containerColor = CardInk), shape = RoundedCornerShape(22.dp)) {
                Column(Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("Archivos del teléfono", color = Color.White, style = MaterialTheme.typography.titleMedium)
                    Text("Selecciona fotos, audio o vídeo. El envío directo de archivos locales requiere un servidor temporal en la red; esta versión todavía no lo incluye.", color = Color.LightGray, fontSize = 13.sp)
                    OutlinedButton(onClick = onPick, modifier = Modifier.fillMaxWidth()) { Icon(Icons.Default.FolderOpen, null); Spacer(Modifier.width(8.dp)); Text("Seleccionar archivo") }
                }
            }
            Text("Compatibilidad: Google Cast para URLs. Mirroring se delega al sistema Android. DLNA y servidor local aún no están implementados en esta versión.", color = Color(0xFFFFD180), fontSize = 12.sp)
            Text("WiCast · versión 0.1.0", color = Color.Gray, modifier = Modifier.align(Alignment.CenterHorizontally))
        }
    }
}

@Composable
private fun CastPicker() {
    AndroidView(factory = { ctx -> MediaRouteButton(ctx).also { CastButtonFactory.setUpMediaRouteButton(ctx, it) } }, modifier = Modifier.size(52.dp))
}

private fun sendToCast(context: android.content.Context, url: String, onStatus: (String) -> Unit) {
    try {
        val cast = CastContext.getSharedInstance(context)
        val client = cast.sessionManager.currentCastSession?.remoteMediaClient
        if (client == null) { onStatus("Pulsa el icono Cast y conecta primero tu televisor"); return }
        val ext = url.substringBefore('?').substringAfterLast('.', "").lowercase()
        val mime = when (ext) { "mp4" -> "video/mp4"; "m3u8" -> "application/x-mpegURL"; "mp3" -> "audio/mpeg"; "m4a" -> "audio/mp4"; "webm" -> "video/webm"; else -> "application/octet-stream" }
        val metadata = MediaMetadata(if (mime.startsWith("audio")) MediaMetadata.MEDIA_TYPE_MUSIC_TRACK else MediaMetadata.MEDIA_TYPE_MOVIE)
        metadata.putString(MediaMetadata.KEY_TITLE, "WiCast")
        val media = MediaInfo.Builder(url).setContentType(mime).setStreamType(MediaInfo.STREAM_TYPE_BUFFERED).setMetadata(metadata).build()
        client.load(MediaLoadRequestData.Builder().setMediaInfo(media).setAutoplay(true).build())
        onStatus("Solicitud enviada al receptor")
    } catch (e: Exception) { onStatus("Error al iniciar Cast: ${e.localizedMessage ?: "desconocido"}") }
}
