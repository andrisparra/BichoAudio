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

internal fun DrawScope.drawWaveRibbon(bars: FloatArray, color: Color) {
    val w = size.width
    val h = size.height
    val n = bars.size
    if (n < 2) return
    val e = energiaMedia(bars)
    for (c in 0 until 5) {
        val yBase = h * (0.25f + 0.13f * c)
        val fase = (segundos() * (0.5 + 0.12 * c)).toFloat()
        val pasos = 80
        val path = Path()
        for (i in 0..pasos) {
            val x = w * i / pasos
            val idx = ((i.toFloat() / pasos) * (n - 1)).toInt().coerceIn(0, n - 1)
            val y = yBase + h * (0.02f + 0.12f * bars[idx] + 0.04f * e) * sin(i * 0.18f + fase + c * 0.6f)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color.copy(alpha = 0.25f + 0.12f * e), style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
    }
}

internal fun DrawScope.drawWaveRipple(bars: FloatArray, color: Color) {
    val e = energiaMedia(bars)
    val centro = Offset(size.width / 2f, size.height * 0.5f)
    val base = size.minDimension * 0.12f
    for (r in 0 until 6) {
        val t = ((segundos() * 0.35 + r / 6.0) % 1.0).toFloat()
        val radio = base + t * size.minDimension * 0.55f * (0.6f + 0.8f * e)
        drawCircle(color.copy(alpha = (1f - t) * (0.25f + 0.5f * e)), radio, centro, style = Stroke(width = 2.dp.toPx()))
    }
}
