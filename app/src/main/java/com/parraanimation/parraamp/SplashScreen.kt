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

// Punto del orificio de la "D" (en AUDIO) dentro del logo, como fracción de su ancho y alto
private val HoleOrigin = TransformOrigin(0.53f, 0.66f)

/**
 * Pantalla de inicio: logo de BichoAudio con carga Premium. Al terminar, el logo se acerca a la cámara
 * y entra por el orificio de la "D"; al final llama a [onFinished] para pasar al reproductor.
 */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val appear = remember { Animatable(0f) }
    val zoom = remember { Animatable(0f) }
    val finished = rememberUpdatedState(onFinished)

    LaunchedEffect(Unit) {
        appear.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
        delay(1800) // tiempo de carga
        zoom.animateTo(1f, tween(900, easing = FastOutLinearInEasing))
        finished.value()
    }

    val spin = rememberInfiniteTransition(label = "splashSpin").animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(1100, easing = LinearEasing), RepeatMode.Restart),
        label = "splashAngle"
    )

    Box(Modifier.fillMaxSize().background(Color.Black), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(R.drawable.bichoaudio_logo),
                contentDescription = "BichoAudio",
                contentScale = ContentScale.Fit,
                modifier = Modifier.fillMaxWidth(0.62f).graphicsLayer {
                    val a = appear.value
                    val z = zoom.value
                    alpha = a * (1f - z)
                    val sc = (0.85f + 0.15f * a) * (1f + 9f * z * z)
                    scaleX = sc
                    scaleY = sc
                    transformOrigin = HoleOrigin
                }
            )
            Spacer(Modifier.height(56.dp))
            Canvas(
                Modifier.size(56.dp)
                    .alpha(appear.value * (1f - zoom.value))
                    .graphicsLayer { rotationZ = spin.value }
            ) {
                val stroke = 4.dp.toPx()
                val inset = stroke / 2f
                val arcSize = Size(size.width - stroke, size.height - stroke)
                val arcTopLeft = Offset(inset, inset)
                // Pista tenue y arco blanco que se desvanece al inicio (efecto de carga)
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
}
