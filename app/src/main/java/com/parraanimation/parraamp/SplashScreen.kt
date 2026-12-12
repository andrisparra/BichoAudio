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

// Punto del ojo del bicho dentro de la imagen (0 = izquierda/arriba, 1 = derecha/abajo).
// Si la cámara no entra exactamente por el ojo, ajusta estos dos valores.
private const val EYE_X = 0.5f
private const val EYE_Y = 0.55f

/**
 * Pantalla de carga sobre fondo de cuadrícula. El logo está cerca de la cámara y el fondo lejos
 * (profundidad). Mientras carga gira un aro; después la cámara entra por el ojo del bicho,
 * el logo se desvanece al atravesarlo y al final llama a [onFinished].
 */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val logoIn = remember { Animatable(0f) }
    val spinnerOut = remember { Animatable(0f) }
    val zoom = remember { Animatable(0f) }
    val finished = rememberUpdatedState(onFinished)

    val spin = rememberInfiniteTransition(label = "spin")
    val angle by spin.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(tween(1000, easing = LinearEasing), RepeatMode.Restart),
        label = "angle"
    )

    LaunchedEffect(Unit) {
        logoIn.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
        delay(1600)
        spinnerOut.animateTo(1f, tween(180, easing = FastOutSlowInEasing))
        zoom.animateTo(1f, tween(1600, easing = FastOutLinearInEasing))
        finished.value()
    }

    Box(
        Modifier.fillMaxSize().background(Color.Black),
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
                    val s = 1f + 0.10f * zoom.value
                    scaleX = s
                    scaleY = s
                    alpha = logoIn.value
                }
        )

        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            // Logo cerca: crece con más control y se desvanece al atravesar el ojo
            Image(
                painter = painterResource(R.drawable.splash_bicho),
                contentDescription = "BichoAudio",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth(0.42f)
                    .graphicsLayer {
                        val z = zoom.value
                        val sc = (0.92f + 0.08f * logoIn.value) * (1f + 22f * z * z * z)
                        transformOrigin = TransformOrigin(EYE_X, EYE_Y)
                        scaleX = sc
                        scaleY = sc
                        val fade = ((z - 0.8f) / 0.2f).coerceIn(0f, 1f)
                        alpha = logoIn.value * (1f - fade)
                    }
            )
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
