package com.parraanimation.parraamp

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke

// Tres corazones de ondas que laten con la música. Se pintan con el color de la portada.
// bars: niveles de la música (de 0 a 1). Este archivo no está conectado todavía a la pantalla.
@Composable
fun CorazonVisualizador(bars: FloatArray, color: Color, modifier: Modifier = Modifier) {
    Canvas(modifier = modifier) {
        val n = if (bars.isEmpty()) 1 else bars.size
        val base = minOf(size.width, size.height) * 0.22f
        for (k in 0 until 3) {
            val desde = k * n / 3
            val hasta = ((k + 1) * n / 3).coerceIn(desde + 1, n)
            var suma = 0f
            if (!bars.isEmpty()) for (i in desde until hasta) suma += bars[i]
            val nivel = (suma / (hasta - desde)).coerceIn(0f, 1f)
            val cx = size.width * (0.22f + 0.28f * k)
            val cy = size.height * 0.5f
            val s = base * (0.8f + 0.6f * nivel)
            drawPath(
                path = corazonPath(cx, cy, s),
                color = color.copy(alpha = 0.25f + 0.75f * nivel),
                style = Stroke(width = s * 0.06f)
            )
        }
    }
}

private fun corazonPath(cx: Float, cy: Float, s: Float): Path = Path().apply {
    moveTo(cx, cy + s * 0.5f)
    cubicTo(cx - s * 0.9f, cy + s * 0.05f, cx - s * 0.55f, cy - s * 0.7f, cx, cy - s * 0.25f)
    cubicTo(cx + s * 0.55f, cy - s * 0.7f, cx + s * 0.9f, cy + s * 0.05f, cx, cy + s * 0.5f)
    close()
}
