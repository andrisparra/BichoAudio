package com.parraanimation.parraamp

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.sin

private fun energiaMedia(bars: FloatArray): Float {
    if (bars.isEmpty()) return 0f
    var s = 0f
    for (v in bars) s += v
    return (s / bars.size).coerceIn(0f, 1f)
}

private fun segundos(): Double = System.nanoTime() / 1_000_000_000.0

internal fun DrawScope.drawWaveFlow(bars: FloatArray, color: Color) {
    val w = size.width
    val h = size.height
    val n = bars.size
    if (n < 2) return
    for (c in 0 until 3) {
        val base = h * (0.55f + 0.1f * c)
        val fase = (segundos() * (0.6 + 0.25 * c)).toFloat()
        val pasos = 96
        val path = Path()
        for (i in 0..pasos) {
            val x = w * i / pasos
            val idx = ((i.toFloat() / pasos) * (n - 1)).toInt().coerceIn(0, n - 1)
            val amp = h * (0.04f + 0.22f * bars[idx]) * (1f - 0.25f * c)
            val y = base + amp * sin(i * 0.12f + fase)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.lineTo(w, h)
        path.lineTo(0f, h)
        path.close()
        drawPath(path, Brush.verticalGradient(listOf(color.copy(alpha = 0.35f - 0.08f * c), Color.Transparent), base - h * 0.3f, h))
    }
}
