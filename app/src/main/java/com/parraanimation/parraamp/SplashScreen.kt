package com.parraanimation.parraamp

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

// Pantalla de carga: logo y aro de carga. Sin fondo propio para que el fundido a la app no deje pantalla negra.
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val logoIn = remember { Animatable(0f) }
    val aro = remember { Animatable(0f) }
    val actualizado = rememberUpdatedState(onFinished)

    val giro = rememberInfiniteTransition(label = "giro")
    val angulo by giro.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable<Float>(tween<Float>(1100, easing = LinearEasing)),
        label = "angulo"
    )

    LaunchedEffect(Unit) {
        logoIn.animateTo(1f, tween(800, easing = FastOutSlowInEasing))
        aro.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        delay(1400)
        aro.animateTo(0f, tween(500, easing = FastOutLinearInEasing))
        actualizado.value()
    }

    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(R.drawable.splash_logo),
                contentDescription = null,
                modifier = Modifier.size(240.dp).alpha(logoIn.value)
            )
            Spacer(Modifier.height(36.dp))
            Canvas(
                modifier = Modifier.size(56.dp).graphicsLayer {
                    alpha = aro.value
                    val escala = 0.85f + 0.15f * aro.value
                    scaleX = escala
                    scaleY = escala
                }
            ) {
                val grosor = 4.dp.toPx()
                drawArc(
                    color = Color.White.copy(alpha = 0.2f),
                    startAngle = 0f,
                    sweepAngle = 360f,
                    useCenter = false,
                    style = Stroke(width = grosor)
                )
                drawArc(
                    color = Color(0xFFFF1A1A),
                    startAngle = angulo,
                    sweepAngle = 110f,
                    useCenter = false,
                    style = Stroke(width = grosor, cap = StrokeCap.Round)
                )
            }
        }
    }
}
