package com.parrasoftware.bichoaudio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay

// Nombre que se muestra para cada visualizador
internal fun nombreVisualizador(s: SpectrumStyle): String = when (s) {
    SpectrumStyle.WAVE_FLOW -> "Ondas fluidas"
    SpectrumStyle.MIRROR_GLOW -> "Espejo neón"
    SpectrumStyle.SCOPE_WAVE -> "Osciloscopio"
    SpectrumStyle.NEON_RINGS -> "Anillos neón"
    SpectrumStyle.PARTICLES -> "Partículas detrás"
    SpectrumStyle.PARTICLES_FRONT -> "Partículas delante"
    SpectrumStyle.HEART_PIX -> "Corazones pixel"
    SpectrumStyle.RAIN_PARTICLES -> "Lluvia"
    SpectrumStyle.BURST_PARTICLES -> "Explosión"
    SpectrumStyle.SPIRAL_PARTICLES -> "Espiral"
    SpectrumStyle.STAR_SPARKLE -> "Destellos"
    SpectrumStyle.BICHOS_PIX -> "Bichos pixel"
    SpectrumStyle.NIEVE -> "Nieve"
    SpectrumStyle.HOJAS -> "Hojas"
    SpectrumStyle.CHISPAS -> "Chispas"
    SpectrumStyle.PULSOS -> "Pulsos"
    SpectrumStyle.BICHOS_REBOTE -> "Bichos rebotando"
    SpectrumStyle.OFF -> "OFF Screen"
    SpectrumStyle.EMBER_RISE -> "Ember Rise"
    SpectrumStyle.MOUNTAIN_PEAKS -> "Mountain Peaks"
    else -> s.name
}

// Muestra el nombre del visualizador 2 segundos cada vez que se desliza para cambiar de visualizador
@Composable
internal fun VizNameBanner(style: SpectrumStyle, changed: Int, modifier: Modifier) {
    val initial = remember { changed } // al abrir la pantalla no se muestra nada
    var visible by remember { mutableStateOf(false) }
    var shown by remember { mutableStateOf(style) }
    LaunchedEffect(changed) {
        if (changed == initial) return@LaunchedEffect
        shown = style
        visible = true
        delay(2000)
        visible = false
    }
    AnimatedVisibility(
        visible = visible,
        modifier = modifier,
        enter = fadeIn(tween(250)),
        exit = fadeOut(tween(400))
    ) {
        Box(
            Modifier
                .clip(RoundedCornerShape(50))
                .background(Color(0xB3000000))
                .padding(horizontal = 18.dp, vertical = 8.dp)
        ) {
            Text(
                text = nombreVisualizador(shown),
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

// Estado compartido del visualizador: lo leen el ecualizador (fondo) y el nombre en pantalla.
object VizLive {
    var style by mutableStateOf(SpectrumStyle.OFF)
    var changed by mutableStateOf(0)
    var color by mutableStateOf(Color.White)
    var playing by mutableStateOf(false)
}
