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
 * Pantalla de carga sobre fondo de cuadrícula. El logo está cerca de la cámara y el fondo lejos
 * (profundidad). La cámara entra rápido y agresivamente por el ojo del bicho, el logo se desvanece al
 * atravesarlo y al final llama a [onFinished] para que el reproductor aparezca con fundido.
 */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val logoIn = remember { Animatable(0f) }
    val zoom = remember { Animatable(0f) }
    val finished = rememberUpdatedState(onFinished)

    LaunchedEffect(Unit) {
        logoIn.animateTo(1f, tween(600, easing = FastOutSlowInEasing))
        delay(1600)
        zoom.animateTo(1f, tween(1100, easing = FastOutLinearInEasing))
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
                    val s = 1f + 0.12f * zoom.value
                    scaleX = s
                    scaleY = s
                    alpha = logoIn.value
                }
        )

        // Logo cerca: crece despacio y se desvanece al atravesar el ojo
        Image(
            painter = painterResource(R.drawable.splash_bicho),
            contentDescription = "BichoAudio",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxWidth(0.42f)
                .graphicsLayer {
                    val z = zoom.value
                    val sc = (0.92f + 0.08f * logoIn.value) * (1f + 45f * z * z * z)
                    transformOrigin = TransformOrigin(EYE_X, EYE_Y)
                    scaleX = sc
                    scaleY = sc
                    val fade = ((z - 0.8f) / 0.2f).coerceIn(0f, 1f)
                    alpha = logoIn.value * (1f - fade)
                }
        )
    }
}
