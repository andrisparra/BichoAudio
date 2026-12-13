package com.parraanimation.parraamp

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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

// Botón de engranaje arriba a la derecha (solo en la lista de canciones)
@Composable
fun BoxScope.AjustesButton(visible: Boolean) {
    if (!visible) return
    IconButton(
        onClick = { AjustesState.visible = true },
        modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(top = 4.dp, end = 4.dp)
    ) {
        Icon(Icons.Rounded.Settings, contentDescription = "Ajustes", tint = Color.White.copy(alpha = 0.75f))
    }
}

// Pantalla de ajustes: por ahora, el interruptor del motor nativo
@Composable
fun AjustesOverlay() {
    val ctx = LocalContext.current
    BackHandler { AjustesState.visible = false }
    NativeAudioBridge.load(ctx)
    var nativo by remember { mutableStateOf(NativeAudioBridge.enabled) }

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
        Spacer(Modifier.weight(1f))
        TextButton(onClick = { AjustesState.visible = false }, modifier = Modifier.align(Alignment.End)) {
            Text("Cerrar", color = Accent)
        }
    }
}
