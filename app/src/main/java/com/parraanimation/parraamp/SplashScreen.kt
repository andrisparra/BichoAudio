package com.parraanimation.parraamp

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

// Punto del ojo del bicho dentro del logo (0 = izquierda/arriba, 1 = derecha/abajo)
private const val EYE_X = 0.5f
private const val EYE_Y = 0.55f

/**
 * Splash de carga: fondo de cuadrícula y logo. La cámara atraviesa muy rápido el ojo del bicho.
 * El logo crece por toda la pantalla (no solo dentro de su imagen), se desenfoca al acercarse
 * y se desvanece. Al terminar llama a [onFinished].
 */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val logoIn = remember { Animatable(0f) }
    val zoom = remember { Animatable(0f) }
    val finished = rememberUpdatedState(onFinished)

    LaunchedEffect(Unit) {
        logoIn.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
        delay(1200)
        zoom.animateTo(1f, tween(350, easing = FastOutLinearInEasing))
        finished.value()
    }

    Box(Modifier.fillMaxSize()) {
        // Fondo fijo de cuadrícula
        Image(
            painter = painterResource(R.drawable.splash_fondo),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer { alpha = logoIn.value }
        )

        // Capa a tamaño de pantalla: el logo puede crecer hasta cubrirla completa
        Box(
            Modifier
                .fillMaxSize()
                .blur(radius = (20f * zoom.value).dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(R.drawable.splash_bicho),
                contentDescription = "BichoAudio",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxWidth(0.55f)
                    .aspectRatio(1f)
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
}
