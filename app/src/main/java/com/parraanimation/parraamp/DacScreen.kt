package com.parraanimation.parraamp

import android.content.Context
import android.media.AudioManager
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

// Estado de la pantalla de salida de audio. Se abre desde el botón DAC.
object DacState {
    var visible by mutableStateOf(false)
}

private val GOLD = Color(0xFFD4AF37)
private val GREY = Color(0xFF9A9AA6)

@Composable
fun DacScreen() {
    val ctx = LocalContext.current
    val salidas = remember { salidasDeAudio(ctx) }
    var bitPerfect by remember { mutableStateOf(FidelidacFx.bitPerfect) }
    var hiRes by remember { mutableStateOf(FidelidacFx.hiResFloat) }
    val perfiles = ctx.getSharedPreferences("dac_perfiles", android.content.Context.MODE_PRIVATE)
    val dacActual = salidas.firstOrNull { it.nombre.contains("USB", true) || it.detalle.contains("USB", true) }?.nombre ?: ""
    androidx.compose.runtime.LaunchedEffect(dacActual) {
        if (dacActual.isNotEmpty() && perfiles.contains("hires_" + dacActual)) {
            val v = perfiles.getBoolean("hires_" + dacActual, false)
            hiRes = v
            FidelidacFx.setHiResFloat(v)
        }
    }

    Column(
        Modifier.fillMaxSize()
            .background(Color(0xFF0B0B0F))
            .statusBarsPadding()
            .padding(20.dp)
            .verticalScroll(rememberScrollState())
    ) {
        Row(Modifier.fillMaxWidth().clickable { DacState.visible = false }.padding(vertical = 8.dp)) {
            BasicText("← Volver", style = TextStyle(color = GOLD, fontSize = 16.sp))
        }
        BasicText("Salida de audio", style = TextStyle(color = Color.White, fontSize = 26.sp))
        BasicText("Motor nativo: " + NativeMotor.versionSegura(), style = TextStyle(color = Color(0xFF9A9AA6), fontSize = 12.sp))
        val scope = rememberCoroutineScope()
        var resultado by remember { mutableStateOf("") }
        var tasaElegida by remember { mutableStateOf(96000) }
        Row(Modifier.padding(top = 12.dp)) {
            listOf(48000, 96000, 176400, 192000, 384000).forEach { t ->
                Box(
                    Modifier.padding(end = 8.dp)
                        .background(
                            if (tasaElegida == t) GOLD else Color(0xFF3A3A44),
                            RoundedCornerShape(12.dp)
                        )
                        .clickable { tasaElegida = t }
                        .padding(horizontal = 12.dp, vertical = 8.dp)
                ) {
                    BasicText(
                        kHz(t),
                        style = TextStyle(
                            color = if (tasaElegida == t) Color.Black else Color.White,
                            fontSize = 13.sp
                        )
                    )
                }
            }
        }
        Box(
            Modifier.padding(top = 8.dp)
                .background(GOLD, RoundedCornerShape(12.dp))
                .clickable {
                    scope.launch {
                        resultado = "probando..."
                        resultado = withContext(Dispatchers.IO) { NativeMotor.probarSeguro(tasaElegida) }
                    }
                }
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            BasicText("Probar salida a " + kHz(tasaElegida), style = TextStyle(color = Color.Black, fontSize = 14.sp))
        }
        if (resultado.isNotEmpty()) {
            BasicText(resultado, style = TextStyle(color = Color.White, fontSize = 13.sp))
        }
        Box(Modifier.height(18.dp))

        BasicText("Dispositivos conectados", style = TextStyle(color = GOLD, fontSize = 14.sp))
        Box(Modifier.height(8.dp))
        if (salidas.isEmpty()) {
            BasicText("No se detectó ninguna salida.", style = TextStyle(color = GREY, fontSize = 14.sp))
        }
        salidas.forEach { s ->
            Column(Modifier.fillMaxWidth().padding(vertical = 8.dp)) {
                BasicText(s.nombre, style = TextStyle(color = Color.White, fontSize = 16.sp))
                BasicText(s.detalle, style = TextStyle(color = GREY, fontSize = 13.sp))
            }
        }
        BasicText(
            "Si tu DAC USB no aparece, conéctalo antes de abrir esta pantalla.",
            style = TextStyle(color = GREY, fontSize = 12.sp)
        )
        Box(Modifier.height(24.dp))

        val usbLineas = remember { UsbAudioInfo.resumen(ctx) }
        BasicText("USB directo (lectura)", style = TextStyle(color = GOLD, fontSize = 14.sp))
        usbLineas.forEach { linea ->
            BasicText(linea, style = TextStyle(color = GREY, fontSize = 12.sp))
        }
        Box(Modifier.height(16.dp))
        var usbResultado by remember { mutableStateOf("") }
        Box(
            Modifier.padding(top = 8.dp)
                .background(GOLD, RoundedCornerShape(12.dp))
                .clickable {
                    usbResultado = "consultando..."
                    UsbAudioPermiso.probar(ctx) { usbResultado = it }
                }
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            BasicText("Probar USB directo", style = TextStyle(color = Color.Black, fontSize = 14.sp))
        }
        if (usbResultado.isNotEmpty()) {
            BasicText(usbResultado, style = TextStyle(color = Color.White, fontSize = 13.sp))
        }
        Box(Modifier.height(16.dp))
        var formatosUsb by remember { mutableStateOf(listOf<String>()) }
        Box(
            Modifier.padding(top = 8.dp)
                .background(GOLD, RoundedCornerShape(12.dp))
                .clickable { formatosUsb = UsbFormatos.leer(ctx) }
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            BasicText("Leer formatos USB", style = TextStyle(color = Color.Black, fontSize = 14.sp))
        }
        formatosUsb.forEach { linea ->
            BasicText(linea, style = TextStyle(color = GREY, fontSize = 12.sp))
        }
        Box(Modifier.height(16.dp))
        val tonoScope = rememberCoroutineScope()
        var tonoResultado by remember { mutableStateOf("") }
        Box(
            Modifier.padding(top = 8.dp)
                .background(GOLD, RoundedCornerShape(12.dp))
                .clickable {
                    tonoResultado = "enviando tono..."
                    tonoScope.launch {
                        tonoResultado = withContext(Dispatchers.IO) { UsbTono.reproducir(ctx) }
                    }
                }
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            BasicText("Tono USB 48 kHz (3 s)", style = TextStyle(color = Color.Black, fontSize = 14.sp))
        }
        if (tonoResultado.isNotEmpty()) {
            BasicText(tonoResultado, style = TextStyle(color = Color.White, fontSize = 13.sp))
        }
        Box(Modifier.height(16.dp))
        val streamScope = rememberCoroutineScope()
        var streamResultado by remember { mutableStateOf("") }
        Box(
            Modifier.padding(top = 8.dp)
                .background(GOLD, RoundedCornerShape(12.dp))
                .clickable {
                    streamResultado = "transmitiendo..."
                    streamScope.launch {
                        streamResultado = withContext(Dispatchers.IO) { UsbTono.streamPrueba(ctx) }
                    }
                }
                .padding(horizontal = 16.dp, vertical = 10.dp)
        ) {
            BasicText("Stream USB 96 kHz (3 s)", style = TextStyle(color = Color.Black, fontSize = 14.sp))
        }
        if (streamResultado.isNotEmpty()) {
            BasicText(streamResultado, style = TextStyle(color = Color.White, fontSize = 13.sp))
        }
        Box(Modifier.height(16.dp))
        BasicText("Reproducción", style = TextStyle(color = GOLD, fontSize = 14.sp))
        Interruptor(
            titulo = "BitPerfect",
            detalle = "Desactiva ecualizador, graves, agudos, reverb y estéreo para que el audio pase sin procesar. " +
                "Android puede seguir remuestreando la salida.",
            activo = bitPerfect,
            onChange = { v -> bitPerfect = v; FidelidacFx.setBitPerfect(v) }
        )
        Interruptor(
            titulo = "Alta resolución (experimental)",
            detalle = "Usa salida en punto flotante para archivos de 24 y 32 bits. Con esto activo, los archivos de 16 bits " +
                "no reciben efectos. Se aplica al reiniciar la app.",
            activo = hiRes,
            onChange = { v ->
                hiRes = v
                FidelidacFx.setHiResFloat(v)
                if (dacActual.isNotEmpty()) perfiles.edit().putBoolean("hires_" + dacActual, v).apply()
            }
        )
    }
}

@Composable
private fun Interruptor(titulo: String, detalle: String, activo: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable { onChange(!activo) }.padding(vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            BasicText(titulo, style = TextStyle(color = Color.White, fontSize = 16.sp))
            BasicText(detalle, style = TextStyle(color = GREY, fontSize = 13.sp))
        }
        Box(
            Modifier.width(52.dp).height(30.dp)
                .background(if (activo) GOLD else Color(0xFF3A3A44), RoundedCornerShape(15.dp))
                .padding(3.dp),
            contentAlignment = if (activo) Alignment.CenterEnd else Alignment.CenterStart
        ) {
            Box(Modifier.size(24.dp).background(Color.White, CircleShape))
        }
    }
}

private class Salida(val nombre: String, val detalle: String)

private fun salidasDeAudio(ctx: Context): List<Salida> {
    if (Build.VERSION.SDK_INT < 23) return emptyList()
    val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    return am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        .filter { d -> d.sampleRates.none { it in 1 until 40000 } || d.type == 11 || d.type == 22 }
        .distinctBy { d -> d.type.toString() + "|" + (d.productName?.toString() ?: "") }
        .map { d ->
        val nombre = d.productName?.toString()?.takeIf { it.isNotBlank() } ?: tipoSalida(d.type)
        val frecuencias = if (d.sampleRates.isEmpty()) "frecuencias no informadas"
            else d.sampleRates.joinToString(" / ") { kHz(it) }
        val formatos = d.encodings.map { formato(it) }.distinct().joinToString(", ")
            .ifEmpty { "formatos no informados" }
        Salida(nombre, tipoSalida(d.type) + " · " + frecuencias + " · " + formatos)
    }
}

// Valores de AudioDeviceInfo.TYPE_* (escritos como números para no depender de la versión de Android)
private fun tipoSalida(type: Int): String = when (type) {
    2 -> "Bocina del celular"
    3, 4 -> "Audífonos con cable"
    8 -> "Bluetooth"
    9 -> "HDMI"
    11, 22 -> "DAC / audífonos USB"
    else -> "Otra salida"
}

// Valores de AudioFormat.ENCODING_*
private fun formato(e: Int): String = when (e) {
    2 -> "16 bits"
    3 -> "8 bits"
    4 -> "float"
    21 -> "24 bits"
    22 -> "32 bits"
    else -> "otro"
}

private fun kHz(hz: Int): String {
    val k = hz / 1000.0
    return (if (k % 1.0 == 0.0) k.toInt().toString() else k.toString()) + " kHz"
}
