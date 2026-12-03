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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

private val SplashBg = Color(0xFF222222)
// Orificio de la "C" de BICHO dentro del logo, como fracción de su ancho y alto
private val HoleOrigin = TransformOrigin(0.53f, 0.25f)

/**
 * Pantalla de inicio: logo de BichoAudio con carga Premium. Luego la cámara entra agresivamente
 * por la "C" de BICHO y al terminar llama a [onFinished] para pasar al reproductor.
 */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val appear = remember { Animatable(0f) }
    val zoom = remember { Animatable(0f) }
    val finished = rememberUpdatedState(onFinished)

    LaunchedEffect(Unit) {
        appear.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
        delay(2000) // cargando
        zoom.animateTo(1f, tween(480, easing = FastOutLinearInEasing)) // entra por la C
        finished.value()
    }

    val spin = rememberInfiniteTransition(label = "splashSpin").animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "splashAngle"
    )

    BoxWithConstraints(Modifier.fillMaxSize().background(SplashBg)) {
        Image(
            painter = painterResource(R.drawable.bichoaudio_logo),
            contentDescription = "BichoAudio",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.5f)
                .graphicsLayer {
                    val a = appear.value
                    val z = zoom.value
                    alpha = a * (1f - z * z)
                    val sc = (0.9f + 0.1f * a) * (1f + 16f * z * z * z)
                    scaleX = sc
                    scaleY = sc
                    transformOrigin = HoleOrigin
                }
        )

        // Carga Premium, debajo del logo
        Canvas(
            Modifier
                .align(Alignment.Center)
                .offset(y = maxHeight * 0.09f)
                .size(44.dp)
                .alpha(appear.value * (1f - zoom.value))
                .graphicsLayer { rotationZ = spin.value }
        ) {
            val stroke = 4.dp.toPx()
            val inset = stroke / 2f
            val arcSize = Size(size.width - stroke, size.height - stroke)
            val arcTopLeft = Offset(inset, inset)
            drawArc(
                color = Color.White.copy(alpha = 0.12f),
                startAngle = 0f, sweepAngle = 360f, useCenter = false,
                topLeft = arcTopLeft, size = arcSize,
                style = Stroke(stroke)
            )
            drawArc(
                brush = Brush.sweepGradient(
                    0f to Color.Transparent,
                    1f to Color.White,
                    center = Offset(size.width / 2f, size.height / 2f)
                ),
                startAngle = -90f, sweepAngle = 300f, useCenter = false,
                topLeft = arcTopLeft, size = arcSize,
                style = Stroke(stroke, cap = StrokeCap.Round)
            )
        }
    }
}
