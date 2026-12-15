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
    SpectrumStyle.LED_GRID -> "LED Grid"
    SpectrumStyle.LED_MIRROR -> "Mirror Grid"
    SpectrumStyle.LED_PEAKS -> "LED Peaks"
    SpectrumStyle.LED_DOTS -> "LED Dots"
    SpectrumStyle.LED_WAVE -> "LED Wave"
    SpectrumStyle.LED_RADIAL -> "LED Radial"
    SpectrumStyle.LED_STAIRS -> "LED Stairs"
    SpectrumStyle.LED_SPLIT -> "LED Split"
    SpectrumStyle.LED_GRADIENT -> "LED Gradient"
    SpectrumStyle.LED_CHECKER -> "LED Checker"
    SpectrumStyle.LED_TOPDOWN -> "LED Cascade"
    SpectrumStyle.LED_BLOOM -> "LED Bloom"
    SpectrumStyle.LED_AURORA -> "LED Aurora"
    SpectrumStyle.LED_PULSE -> "LED Pulse"
    SpectrumStyle.LED_SPARK -> "LED Spark"
    SpectrumStyle.LED_TWIN -> "LED Twin"
    SpectrumStyle.OFF -> "Off"
    SpectrumStyle.OFF_BLUR -> "Off · blurred background"
    SpectrumStyle.AURORA_MIRROR -> "Aurora Mirror"
    SpectrumStyle.PULSE_SHRINK -> "Pulse Shrink"
    SpectrumStyle.SPARK_RAIN -> "Spark Rain"
    SpectrumStyle.TWIN_STAIRS -> "Twin Stairs"
    SpectrumStyle.RADIAL_SHRINK -> "Radial Shrink"
    SpectrumStyle.SPLIT_MIRROR -> "Split Mirror"
    SpectrumStyle.CHECKER_FLIP -> "Checker Flip"
    SpectrumStyle.TOP_DOWN_SOFT -> "Top Down Soft"
    SpectrumStyle.GRADIENT_MIRROR -> "Gradient Mirror"
    SpectrumStyle.DOTS_FLIP -> "Dots Flip"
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
    var style by mutableStateOf(SpectrumStyle.LED_GRID)
    var changed by mutableStateOf(0)
    var color by mutableStateOf(Color.White)
    var playing by mutableStateOf(false)
}
