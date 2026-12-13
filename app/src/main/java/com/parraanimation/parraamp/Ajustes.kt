package com.parraanimation.parraamp

import android.util.Log
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

object AjustesState {
    var visible by mutableStateOf(false)
}

// Pantalla de ajustes: motor nativo, BitPerfect, estado y prueba de salida exclusiva
@Composable
fun AjustesOverlay() {
    val ctx = LocalContext.current
    BackHandler { AjustesState.visible = false }
    NativeAudioBridge.load(ctx)
    var nativo by remember { mutableStateOf(NativeAudioBridge.enabled) }
    var bit by remember { mutableStateOf(NativeAudioBridge.bitPerfect) }
    val ex = NativeAudioBridge.lastExclusive
    var probando by remember { mutableStateOf(false) }
    var resultados by remember { mutableStateOf<List<String>>(emptyList()) }
    val scope = rememberCoroutineScope()

    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding().padding(24.dp)) {
        Text("Ajustes", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(28.dp))

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("Motor nativo (C++)", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text(
                    "Sonido por el motor de audio nuevo. Para que se aplique, toca otra canción.",
                    color = Muted, fontSize = 13.sp
                )
            }
            Switch(
                checked = nativo,
                onCheckedChange = {
                    nativo = it
                    NativeAudioBridge.setEnabled(ctx, it)
                }
            )
        }

        Spacer(Modifier.height(24.dp))

        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text("BitPerfect", color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
                Text(
                    "Sin efectos ni cambio de volumen, con salida exclusiva. Requiere el motor nativo.",
                    color = Muted, fontSize = 13.sp
                )
            }
            Switch(
                checked = bit,
                onCheckedChange = {
                    bit = it
                    NativeAudioBridge.setBitPerfect(ctx, it)
                }
            )
        }

        Spacer(Modifier.height(16.dp))
        Text(
            when (ex) {
                null -> "Salida exclusiva: sin datos todavía (reproduce una canción)"
                true -> "Salida exclusiva: concedida"
                false -> "Salida exclusiva: no concedida, se usa modo compartido"
            },
            color = Muted, fontSize = 13.sp
        )

        Spacer(Modifier.height(28.dp))
        TextButton(
            onClick = {
                if (probando) return@TextButton
                probando = true
                resultados = emptyList()
                scope.launch {
                    val lista = withContext(Dispatchers.IO) {
                        // Libera la salida actual para que la prueba no choque con ella
                        NativeAudioBridge.close()
                        val out = mutableListOf<String>()
                        for (rate in listOf(44100, 48000, 96000, 192000)) {
                            for (flt in listOf(false, true)) {
                                val r = NativeEngine.probeExclusive(rate, 2, flt)
                                Log.i("FidelidacProbe", "rate=$rate float=$flt -> $r")
                                out.add("$rate Hz, ${if (flt) "float" else "16 bits"}: $r")
                            }
                        }
                        out
                    }
                    resultados = lista
                    probando = false
                }
            }
        ) {
            Text(if (probando) "Probando..." else "Probar salida exclusiva", color = Accent)
        }
        resultados.forEach { linea ->
            Text(linea, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 2.dp))
        }

        Spacer(Modifier.weight(1f))
        TextButton(onClick = { AjustesState.visible = false }, modifier = Modifier.align(Alignment.End)) {
            Text("Cerrar", color = Accent)
        }
    }
}
