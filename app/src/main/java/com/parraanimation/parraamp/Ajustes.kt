package com.parraanimation.parraamp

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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

object AjustesState {
    var visible by mutableStateOf(false)
}

// Pantalla de ajustes: motor nativo, BitPerfect, estado de la salida y conexión con el DAC
@Composable
fun AjustesOverlay() {
    val ctx = LocalContext.current
    BackHandler { AjustesState.visible = false }
    NativeAudioBridge.load(ctx)
    var nativo by remember { mutableStateOf(NativeAudioBridge.enabled) }
    var bit by remember { mutableStateOf(NativeAudioBridge.bitPerfect) }
    var resultadoDac by remember { mutableStateOf("") }
    val ex = NativeAudioBridge.lastExclusive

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
        TextButton(onClick = {
            resultadoDac = "Probando..."
            DacUsb.probar(ctx) { resultadoDac = it }
        }) {
            Text("Probar conexión con el DAC", color = Accent)
        }
        if (resultadoDac.isNotEmpty()) {
            Text(resultadoDac, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp))
        }

        TextButton(onClick = { DacDescriptores.volcar(ctx) { resultadoDac = it } }) {
            Text("Leer descriptores del DAC (para registros)", color = Accent)
        }

        TextButton(onClick = { DacUsb.tono(ctx) { resultadoDac = it } }) {
            Text("Tono de prueba 1 kHz (3 s)", color = Accent)
        }

        Spacer(Modifier.weight(1f))
        TextButton(onClick = { AjustesState.visible = false }, modifier = Modifier.align(Alignment.End)) {
            Text("Cerrar", color = Accent)
        }
    }
}
