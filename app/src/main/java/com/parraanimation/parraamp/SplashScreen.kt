package com.parraanimation.parraamp

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import kotlinx.coroutines.delay

private val SplashBg = Color(0xFF222222)

/**
 * Pantalla de inicio: aparece el logo BichoAudio; luego el bicho aparece y viene rápido hacia
 * la cámara. Al terminar llama a [onFinished] para pasar al reproductor.
 */
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val wordIn = remember { Animatable(0f) }     // aparece BichoAudio
    val wordOut = remember { Animatable(0f) }    // BichoAudio se va
    val bichoIn = remember { Animatable(0f) }    // aparece el bicho
    val bichoZoom = remember { Animatable(0f) }  // el bicho viene hacia la cámara
    val finished = rememberUpdatedState(onFinished)

    LaunchedEffect(Unit) {
        wordIn.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
        delay(1400)
        wordOut.animateTo(1f, tween(250, easing = FastOutSlowInEasing))
        bichoIn.animateTo(1f, tween(200, easing = FastOutSlowInEasing))
        bichoZoom.animateTo(1f, tween(450, easing = FastOutLinearInEasing))
        finished.value()
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(SplashBg)) {
        Image(
            painter = painterResource(R.drawable.bichoaudio_logo),
            contentDescription = "BichoAudio",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.5f)
                .graphicsLayer { alpha = wordIn.value * (1f - wordOut.value) }
        )
        Image(
            painter = painterResource(R.drawable.bichoaudio_hq),
            contentDescription = "Bicho",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .align(Alignment.Center)
                .fillMaxWidth(0.36f)
                .graphicsLayer {
                    val z = bichoZoom.value
                    val sc = (0.8f + 0.2f * bichoIn.value) * (1f + 14f * z * z * z)
                    scaleX = sc
                    scaleY = sc
                    alpha = bichoIn.value * (1f - z * z)
                }
        )
    }
}
