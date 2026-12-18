package com.parraanimation.parraamp

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

// Deslizador de voz (karaoke). Arriba = voz normal (100 %), abajo = sin voz (0 %).
// Usa la misma perilla que el ecualizador: FidelidacFx.setVoice().
// Al cambiar de canción vuelve a voz normal. Con BitPerfect activado se ve gris y no responde.
@Composable
fun VoiceSlider(trackKey: Any?, modifier: Modifier = Modifier) {
    val bitPerfect by produceState(NativeAudioBridge.bitPerfect) {
        while (true) {
            value = NativeAudioBridge.bitPerfect
            delay(300)
        }
    }
    val habilitado = !bitPerfect

    // Empieza con el valor que ya tiene la app (no se reinicia al cambiar de carrusel)
    var voz by remember { mutableFloatStateOf(FidelidacFx.voiceGain.coerceIn(0f, 1f)) }
    val ultimaCancion = remember { mutableStateOf(trackKey) }

    // Solo se reinicia cuando cambia la canción o al activar BitPerfect
    LaunchedEffect(trackKey, bitPerfect) {
        if (ultimaCancion.value != trackKey || bitPerfect) {
            voz = 1f
            FidelidacFx.setVoice(1f)
        }
        ultimaCancion.value = trackKey
    }

    fun cambiar(v: Float) {
        if (!habilitado) return
        voz = v
        FidelidacFx.setVoice(v)
    }

    Box(
        modifier
            .width(44.dp)
            .height(180.dp)
            .alpha(if (habilitado) 1f else 0.35f)
            .clip(RoundedCornerShape(50))
            .background(Color(0xFF8FA39A))
            .pointerInput(habilitado) {
                if (!habilitado) return@pointerInput
                detectVerticalDragGestures(
                    onDragStart = { p -> cambiar((1f - p.y / size.height).coerceIn(0f, 1f)) },
                    onVerticalDrag = { change, _ ->
                        change.consume()
                        cambiar((1f - change.position.y / size.height).coerceIn(0f, 1f))
                    }
                )
            }
    ) {
        Box(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .fillMaxHeight(voz.coerceIn(0f, 1f))
                .background(Color.White)
        )
        Image(
            painter = painterResource(R.drawable.icono_voz),
            contentDescription = "Voz",
            colorFilter = ColorFilter.tint(Color(0xFF3F4F48)),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 8.dp)
                .size(28.dp)
        )
    }
}
