package com.parrasoftware.fidelidac.ui.songlist

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import kotlin.math.cos
import kotlin.math.sin

/** Perilla dorada del ecualizador Premium. Gira al tocarla; la página del EQ llega en otra actualización. */
@Composable
fun EqualizerKnobButton(onClick: () -> Unit, modifier: Modifier = Modifier) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val rotation by animateFloatAsState(
        targetValue = if (pressed) 40f else 0f,
        animationSpec = spring(dampingRatio = 0.55f, stiffness = 300f),
        label = "knobRotation",
    )
    val scale by animateFloatAsState(if (pressed) 0.94f else 1f, spring(dampingRatio = 0.65f), label = "knobScale")

    Canvas(
        modifier
            .size(56.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(interactionSource = interaction, indication = null, onClick = onClick)
    ) {
        val c = center
        val r = size.minDimension / 2f

        // Anillo de marcas
        val ticks = 48
        for (i in 0 until ticks) {
            val a = Math.toRadians(i * 360.0 / ticks)
            val inner = r * 0.9f
            drawLine(
                color = Color(0x99FFFFFF),
                start = Offset(c.x + (inner * cos(a)).toFloat(), c.y + (inner * sin(a)).toFloat()),
                end = Offset(c.x + (r * cos(a)).toFloat(), c.y + (r * sin(a)).toFloat()),
                strokeWidth = 1.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }

        // Cuerpo dorado con brillo; gira junto con el indicador.
        val knobR = r * 0.8f
        rotate(rotation, pivot = c) {
            drawCircle(
                brush = Brush.radialGradient(
                    colors = listOf(Color(0xFFE9CE86), FidelColors.GoldDeep, Color(0xFF8A6A1F)),
                    center = Offset(c.x - r * 0.2f, c.y - r * 0.25f),
                    radius = r * 1.1f,
                ),
                radius = knobR,
                center = c,
            )
            drawLine(
                color = Color(0xFF2A2A2A),
                start = Offset(c.x, c.y - knobR * 0.18f),
                end = Offset(c.x, c.y - knobR * 0.92f),
                strokeWidth = 2.dp.toPx(),
                cap = StrokeCap.Round,
            )
        }
    }
}
