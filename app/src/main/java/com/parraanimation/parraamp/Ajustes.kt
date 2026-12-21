package com.parraanimation.parraamp

import androidx.compose.ui.res.stringResource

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

@Composable
private fun Interruptor(titulo: String, detalle: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        Column(Modifier.weight(1f)) {
            Text(titulo, color = Color.White, fontSize = 16.sp, fontWeight = FontWeight.Medium)
            Text(detalle, color = Muted, fontSize = 13.sp)
        }
        Switch(checked = checked, onCheckedChange = onChange)
    }
}

@Composable
fun AjustesOverlay() {
    val ctx = LocalContext.current
    BackHandler { AjustesState.visible = false }
    NativeAudioBridge.load(ctx)
    var nativo by remember { mutableStateOf(NativeAudioBridge.enabled) }
    var bit by remember { mutableStateOf(NativeAudioBridge.bitPerfect) }
    var usb by remember { mutableStateOf(NativeAudioBridge.usbMode) }
    var resultado by remember { mutableStateOf("") }
    val ex = NativeAudioBridge.lastExclusive

    Column(Modifier.fillMaxSize().background(Bg).statusBarsPadding().padding(24.dp)) {
        Text("Ajustes", color = Color.White, fontSize = 22.sp, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(28.dp))

        Interruptor(
            stringResource(R.string.ajustes_motor),
            stringResource(R.string.ajustes_motor_desc),
            nativo
        ) {
            nativo = it
            NativeAudioBridge.setEnabled(ctx, it)
        }

        Spacer(Modifier.height(24.dp))

        Interruptor(
            "BitPerfect",
            stringResource(R.string.ajustes_bitperfect_desc),
            bit
        ) {
            bit = it
            NativeAudioBridge.setBitPerfect(ctx, it)
        }

        Spacer(Modifier.height(24.dp))

        Interruptor(
            stringResource(R.string.ajustes_usb),
            stringResource(R.string.ajustes_usb_desc),
            usb
        ) {
            usb = it
            NativeAudioBridge.setUsbMode(ctx, it)
            if (it) DacUsb.probar(ctx) { msg -> resultado = msg }
        }

        Spacer(Modifier.height(16.dp))
        Text(
            when (ex) {
                null -> stringResource(R.string.ajustes_excl_nodata)
                true -> stringResource(R.string.ajustes_excl_ok)
                false -> stringResource(R.string.ajustes_excl_no)
            },
            color = Muted, fontSize = 13.sp
        )

        Spacer(Modifier.height(24.dp))
        TextButton(onClick = { DacUsb.probar(ctx) { resultado = it } }) {
            Text(stringResource(R.string.ajustes_probar_dac), color = Accent)
        }
        TextButton(onClick = { DacUsb.tono(ctx) { resultado = it } }) {
            Text(stringResource(R.string.ajustes_tono), color = Accent)
        }
        if (resultado.isNotEmpty()) {
            Text(resultado, color = Muted, fontSize = 13.sp, modifier = Modifier.padding(vertical = 4.dp))
        }

        TextButton(onClick = {
            DiagUsb.guardar(ctx, NativeAudioBridge.diagTexto() + "\n" + NativeEngine.usbStatus() + "\nBass: " + SpectrumTap.bassLevel() + " out0-5: " + (0 until 6).joinToString { SpectrumTap.outBand(it).toString() }) { resultado = it }
        }) {
            Text(stringResource(R.string.ajustes_diag), color = Accent)
        }

        Spacer(Modifier.weight(1f))
        TextButton(onClick = { AjustesState.visible = false }, modifier = Modifier.align(Alignment.End)) {
            Text("Cerrar", color = Accent)
        }
    }
}
