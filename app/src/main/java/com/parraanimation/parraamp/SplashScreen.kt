package com.parraanimation.parraamp

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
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
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

// Pantalla de carga: logo, aro de carga debajo, y fundido a la pantalla de reproducción.
@Composable
fun SplashScreen(onFinished: () -> Unit) {
    val logoIn = remember { Animatable(0f) }
    val aro = remember { Animatable(0f) }
    val salida = remember { Animatable(1f) }
    val actualizado = rememberUpdatedState(onFinished)

    val giro = rememberInfiniteTransition(label = "giro")
    val angulo by giro.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable<Float>(tween<Float>(1100, easing = LinearEasing)),
        label = "angulo"
    )

    LaunchedEffect(Unit) {
        logoIn.animateTo(1f, tween(700, easing = FastOutSlowInEasing))
        aro.animateTo(1f, tween(300))
        delay(1600)
        aro.animateTo(0f, tween(300))
        salida.animateTo(0f, tween(550, easing = FastOutSlowInEasing))
        actualizado.value()
    }

    Box(
        modifier = Modifier.fillMaxSize().background(Color.Black).alpha(salida.value),
        contentAlignment = Alignment.Center
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Image(
                painter = painterResource(R.drawable.splash_logo_bitnamp),
                contentDescription = null,
                modifier = Modifier.size(240.dp).alpha(logoIn.value)
            )
            Spacer(Modifier.height(36.dp))
            Canvas(modifier = Modifier.size(56.dp).alpha(aro.value)) {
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
