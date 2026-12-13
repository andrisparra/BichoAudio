package com.parraanimation.parraamp

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import kotlinx.coroutines.delay

// Punto del ojo del bicho dentro de la imagen (0 = izquierda/arriba, 1 = derecha/abajo).
// Si la cámara no entra exactamente por el ojo, ajusta estos dos valores.
private const val EYE_X = 0.5f
private const val EYE_Y = 0.55f

/**
 * Pantalla de carga sobre fondo de cuadrícula con sombras. La cámara pasa muy rápido por el
 * ojo del bicho, luego una transición Premium (fundido con leve zoom) lleva al reproductor
 * y al final se llama a [onFinished].
 */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val logoIn = remember { Animatable(0f) }
    val zoom = remember { Animatable(0f) }
    val premium = remember { Animatable(0f) }
    val finished = rememberUpdatedState(onFinished)

    LaunchedEffect(Unit) {
        logoIn.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
        delay(1200)
        zoom.animateTo(1f, tween(250, easing = FastOutLinearInEasing))
        premium.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
        finished.value()
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .graphicsLayer {
                alpha = 1f - premium.value
                val s = 1f + 0.06f * premium.value
                scaleX = s
                scaleY = s
            },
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

        // Logo cerca: la cámara lo atraviesa muy rápido por el ojo y se desvanece
        Image(
            painter = painterResource(R.drawable.splash_bicho),
            contentDescription = "BichoAudio",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth(0.6f)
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
    }
}
