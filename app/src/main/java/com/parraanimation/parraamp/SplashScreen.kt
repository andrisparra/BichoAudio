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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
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
import kotlinx.coroutines.launch

// Fondo del logo del bicho
private val SplashBg = Color(0xFF222222)
// Punto del orificio de la "D" (en AUDIO) dentro del logo de texto
private val HoleOrigin = TransformOrigin(0.53f, 0.66f)

/**
 * Pantalla de inicio: el bicho carga; luego la cámara lo gira hasta dejar el texto "BichoAudio",
 * las patas y antenas se desvanecen, y la cámara entra por la "D" de AUDIO para pasar al reproductor.
 */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val appear = remember { Animatable(0f) }
    val spinAlpha = remember { Animatable(1f) }
    val rot = remember { Animatable(0f) }
    val cross = remember { Animatable(0f) } // 0 = bicho, 1 = texto BichoAudio
    val zoom = remember { Animatable(0f) }
    val finished = rememberUpdatedState(onFinished)

    LaunchedEffect(Unit) {
        appear.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
        delay(1600) // cargando
        launch { spinAlpha.animateTo(0f, tween(500)) }
        rot.animateTo(-90f, tween(1200, easing = FastOutSlowInEasing)) // la cámara gira el logo
        delay(300)
        cross.animateTo(1f, tween(700, easing = FastOutSlowInEasing)) // se quitan patas y antenas
        zoom.animateTo(1f, tween(600, easing = FastOutLinearInEasing)) // la cámara entra por la D
        finished.value()
    }

    val spin = rememberInfiniteTransition(label = "splashSpin").animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "splashAngle"
    )

    BoxWithConstraints(Modifier.fillMaxSize().background(SplashBg)) {
        // Bicho: gira y se desvanece al convertirse en el texto
        Box(
            Modifier
                .align(Alignment.Center)
                .fillMaxHeight(0.55f)
                .aspectRatio(862f / 1920f)
                .graphicsLayer {
                    alpha = appear.value * (1f - cross.value)
                    val a = appear.value
                    val sc = 0.9f + 0.1f * a
                    scaleX = sc
                    scaleY = sc
                    rotationZ = rot.value
                }
        ) {
            Image(
                painter = painterResource(R.drawable.bichoaudio_bug),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxSize()
            )
        }

        // Texto BichoAudio: aparece al quitar las patas y la cámara entra por la D
        Image(
            painter = painterResource(R.drawable.bichoaudio_logo),
            contentDescription = "BichoAudio",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.62f)
                .graphicsLayer {
                    val c = cross.value
                    val z = zoom.value
                    alpha = c * (1f - z)
                    val sc = (0.92f + 0.08f * c) * (1f + 9f * z * z)
                    scaleX = sc
                    scaleY = sc
                    transformOrigin = HoleOrigin
                }
        )

        // Carga Premium, debajo del logo
        Canvas(
            Modifier
                .align(Alignment.Center)
                .offset(y = maxHeight * 0.36f)
                .size(56.dp)
                .alpha(spinAlpha.value * appear.value * (1f - zoom.value))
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
