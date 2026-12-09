package com.parraanimation.parraamp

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
    SpectrumStyle.LED_GRID -> "Rejilla LED"
    SpectrumStyle.LED_MIRROR -> "Rejilla espejo"
    SpectrumStyle.LED_PEAKS -> "Picos LED"
    SpectrumStyle.LED_DOTS -> "Puntos LED"
    SpectrumStyle.LED_WAVE -> "Ola LED"
    SpectrumStyle.LED_RADIAL -> "Radial LED"
    SpectrumStyle.LED_STAIRS -> "Escalera LED"
    SpectrumStyle.LED_SPLIT -> "Partida LED"
    SpectrumStyle.LED_GRADIENT -> "Degradado LED"
    SpectrumStyle.LED_CHECKER -> "Tablero LED"
    SpectrumStyle.LED_TOPDOWN -> "Cascada LED"
    SpectrumStyle.LED_BLOOM -> "Florecer LED"
    SpectrumStyle.LED_AURORA -> "Aurora LED"
    SpectrumStyle.LED_PULSE -> "Pulso LED"
    SpectrumStyle.LED_SPARK -> "Chispa LED"
    SpectrumStyle.LED_TWIN -> "Doble tono LED"
    SpectrumStyle.OFF -> "Apagado"
    SpectrumStyle.OFF_BLUR -> "Apagado con fondo"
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
