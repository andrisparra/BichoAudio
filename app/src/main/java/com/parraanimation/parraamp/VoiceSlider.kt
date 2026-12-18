package com.parraanimation.parraamp

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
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

// Botón de voz (karaoke). Cerrado: botón pequeño con el icono del cantante.
// Al tocarlo se despliega hacia arriba (hasta 130 dp). Arriba = voz normal, abajo = sin voz.
// Avisa a la pantalla con onAbierto para ocultar el corazón. Se cierra solo tras 3 s sin tocarlo.
@Composable
fun VoiceSlider(trackKey: Any?, modifier: Modifier = Modifier, onAbierto: (Boolean) -> Unit = {}) {
    val bitPerfect by produceState(NativeAudioBridge.bitPerfect) {
        while (true) {
            value = NativeAudioBridge.bitPerfect
            delay(300)
        }
    }
    val habilitado = !bitPerfect

    var voz by remember { mutableFloatStateOf(FidelidacFx.voiceGain.coerceIn(0f, 1f)) }
    var abierto by remember { mutableStateOf(false) }
    val ultimaCancion = remember { mutableStateOf(trackKey) }

    LaunchedEffect(trackKey, bitPerfect) {
        if (ultimaCancion.value != trackKey || bitPerfect) {
            voz = 1f
            FidelidacFx.setVoice(1f)
        }
        ultimaCancion.value = trackKey
    }

    LaunchedEffect(abierto) { onAbierto(abierto) }

    // Se cierra solo tras 3 s sin tocarlo (cada movimiento reinicia el tiempo)
    LaunchedEffect(abierto, voz) {
        if (abierto) {
            delay(3000)
            abierto = false
        }
    }

    val altura by animateDpAsState(
        targetValue = if (abierto) 130.dp else 44.dp,
        animationSpec = spring(dampingRatio = 0.62f, stiffness = 260f),
        label = "alturaVoz"
    )

    fun cambiar(v: Float) {
        if (!habilitado) return
        voz = v
        FidelidacFx.setVoice(v)
    }

    Box(
        modifier
            .width(44.dp)
            .height(altura)
            .alpha(if (habilitado) 1f else 0.35f)
            .clip(RoundedCornerShape(50))
            .background(Color(0xFF8FA39A))
            .clickable(enabled = habilitado && !abierto) { abierto = true }
            .pointerInput(abierto, habilitado) {
                if (!abierto || !habilitado) return@pointerInput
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
