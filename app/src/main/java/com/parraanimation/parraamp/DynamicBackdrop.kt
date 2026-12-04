package com.parraanimation.parraamp

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.blur
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.sin

/**
 * Fondo de la pantalla Reproduciendo: el color más vivo de la portada, muy desenfocado,
 * con tres focos de luz que se mueven despacio. Se mueven más al sonar y se calman en pausa.
 */
@Composable
fun DynamicBackdrop(color: Color, playing: Boolean, modifier: Modifier = Modifier) {
    val t = rememberInfiniteTransition(label = "backdrop")
    val a = t.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(16000, easing = LinearEasing), RepeatMode.Reverse),
        label = "backdropA"
    )
    val b = t.animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(22000, easing = LinearEasing), RepeatMode.Reverse),
        label = "backdropB"
    )
    val amp by animateFloatAsState(if (playing) 1f else 0.3f, tween(1400), label = "backdropAmp")

    Canvas(modifier.blur(48.dp)) {
        val w = size.width
        val h = size.height
        val ta = a.value * 2f * PI.toFloat()
        val tb = b.value * 2f * PI.toFloat()
        val r = max(w, h) * 0.85f

        drawRect(Brush.verticalGradient(listOf(color.copy(alpha = 0.55f), Color.Black), 0f, h))
        drawRect(
            Brush.radialGradient(
                listOf(color.copy(alpha = 0.95f), Color.Transparent),
                center = Offset(w * (0.25f + 0.2f * amp * sin(ta)), h * (0.22f + 0.12f * amp * cos(ta))),
                radius = r
            )
        )
        drawRect(
            Brush.radialGradient(
                listOf(color.copy(alpha = 0.75f), Color.Transparent),
                center = Offset(w * (0.8f - 0.2f * amp * cos(tb)), h * (0.5f + 0.18f * amp * sin(tb))),
                radius = r * 0.9f
            )
        )
        drawRect(
            Brush.radialGradient(
                listOf(color.copy(alpha = 0.65f), Color.Transparent),
                center = Offset(w * (0.5f + 0.25f * amp * sin(tb + 1.3f)), h * (0.95f - 0.08f * amp * cos(ta))),
                radius = r * 0.8f
            )
        )
    }
}
