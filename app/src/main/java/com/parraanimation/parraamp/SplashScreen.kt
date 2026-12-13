package com.parraanimation.parraamp

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import kotlin.math.abs
import kotlin.math.sin

// Cambia a true para volver a mostrar la rueda de carga.
private const val SHOW_SPINNER = false

// Punto del ojo del bicho dentro de la imagen (0 = izquierda/arriba, 1 = derecha/abajo).
// Si la cámara no entra exactamente por el ojo, ajusta estos dos valores.
private const val EYE_X = 0.5f
private const val EYE_Y = 0.55f

private const val BAR_COUNT = 28

/**
 * Pantalla de carga sobre fondo de cuadrícula con sombras. Mientras carga se activan los
 * visualizadores. Antes de que la cámara entre al ojo del bicho, los visualizadores se apagan.
 * La cámara pasa muy rápido por el ojo, y luego la pantalla se desvanece hacia el reproductor
 * sin pasar por negro. [onFinished] se llama al empezar ese desvanecimiento.
 */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val logoIn = remember { Animatable(0f) }
    val vizAlpha = remember { Animatable(0f) }
    val spinnerOut = remember { Animatable(0f) }
    val zoom = remember { Animatable(0f) }
    val rootAlpha = remember { Animatable(1f) }
    val finished = rememberUpdatedState(onFinished)

    // Tiempo en segundos, avanza con cada frame del dispositivo (120 Hz o 60 Hz)
    var time by remember { mutableFloatStateOf(0f) }

    val spin = rememberInfiniteTransition(label = "spin")
    val angle by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart),
        label = "angle"
    )

    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { nanos -> time = nanos / 1_000_000_000f }
        }
    }

    LaunchedEffect(Unit) {
        logoIn.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
        vizAlpha.animateTo(0.9f, tween(350, easing = FastOutSlowInEasing))
        delay(1400)
        vizAlpha.animateTo(0f, tween(200, easing = FastOutSlowInEasing))
        if (SHOW_SPINNER) spinnerOut.animateTo(1f, tween(150, easing = FastOutSlowInEasing))
        zoom.animateTo(1f, tween(300, easing = FastOutLinearInEasing))
        // Fade Premium hacia el reproductor: avisamos al empezar para que aparezca debajo
        finished.value()
        rootAlpha.animateTo(0f, tween(450, easing = FastOutSlowInEasing))
    }

    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { alpha = rootAlpha.value },
        contentAlignment = Alignment.Center
    ) {
        // Fondo lejos: casi no se mueve
        Image(
            painter = painterResource(R.drawable.splash_fondo),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer {
                    val s = 1f + 0.08f * zoom.value
                    scaleX = s
                    scaleY = s
                    alpha = logoIn.value
                }
        )

        // Visualizadores: barras que se activan y se apagan antes de la cámara
        Canvas(
            Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(0.8f)
                .height(120.dp)
                .padding(bottom = 64.dp)
                .graphicsLayer { alpha = vizAlpha.value * (1f - zoom.value) }
        ) {
            val slot = size.width / BAR_COUNT
            val barWidth = slot * 0.6f
            for (i in 0 until BAR_COUNT) {
                val level = abs(sin(time * (2.2f + i * 0.09f) + i * 0.7f))
                val h = size.height * (0.12f + 0.88f * level)
                drawRect(
                    color = Color.White,
                    topLeft = Offset(i * slot + (slot - barWidth) / 2f, size.height - h),
                    size = Size(barWidth, h)
                )
            }
        }

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Logo cerca: la cámara lo atraviesa muy rápido por el ojo y se desvanece
            Image(
                painter = painterResource(R.drawable.splash_bicho),
                contentDescription = "BichoAudio",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .graphicsLayer {
                        val z = zoom.value
                        val sc = (0.92f + 0.08f * logoIn.value) * (1f + 60f * z * z * z)
                        transformOrigin = TransformOrigin(EYE_X, EYE_Y)
                        scaleX = sc
                        scaleY = sc
                        val fade = ((z - 0.85f) / 0.15f).coerceIn(0f, 1f)
                        alpha = logoIn.value * (1f - fade)
                    }
            )
            if (SHOW_SPINNER) {
                Spacer(Modifier.height(28.dp))
                // Carga: aro con un arco blanco que gira
                Canvas(
                    Modifier
                        .size(44.dp)
                        .graphicsLayer {
                            alpha = logoIn.value * (1f - spinnerOut.value)
                            rotationZ = angle
                        }
                ) {
                    val stroke = 4.dp.toPx()
                    val inset = stroke / 2f
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    drawArc(
                        color = Color.White.copy(alpha = 0.18f),
                        startAngle = 0f,
                        sweepAngle = 360f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke)
                    )
                    drawArc(
                        color = Color.White,
                        startAngle = -90f,
                        sweepAngle = 110f,
                        useCenter = false,
                        topLeft = Offset(inset, inset),
                        size = arcSize,
                        style = Stroke(width = stroke, cap = StrokeCap.Round)
                    )
                }
            }
        }
    }
}
