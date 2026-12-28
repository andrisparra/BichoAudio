package com.parraanimation.parraamp

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.sin

internal fun DrawScope.drawMirrorGlow(bars: FloatArray, color: Color) {
    val n = bars.size
    if (n == 0) return
    val slot = size.width / n
    val bw = slot * 0.55f
    val mid = size.height * 0.6f
    for (i in 0 until n) {
        val v = bars[i].coerceIn(0f, 1f)
        val h = v * size.height * 0.35f
        val x = i * slot + (slot - bw) / 2f
        drawRect(color.copy(alpha = 0.12f * v), Offset(x - bw * 0.4f, mid - h - bw * 0.4f), Size(bw * 1.8f, h * 2f + bw * 0.8f))
        drawRect(Brush.verticalGradient(listOf(color.copy(alpha = 0.2f + 0.7f * v), color.copy(alpha = 0.05f)), mid - h, mid + h), Offset(x, mid - h), Size(bw, h * 2f))
    }
}

internal fun DrawScope.drawScopeWave(bars: FloatArray, color: Color) {
    val n = bars.size
    if (n < 2) return
    val mid = size.height * 0.5f
    val step = size.width / (n - 1)
    val path = Path()
    for (i in 0 until n) {
        val v = bars[i].coerceIn(0f, 1f)
        val sgn = if (i % 2 == 0) 1f else -1f
        val y = mid + sgn * v * size.height * 0.25f
        if (i == 0) path.moveTo(0f, y) else path.lineTo(i * step, y)
    }
    drawPath(path, color.copy(alpha = 0.25f), style = Stroke(width = 10.dp.toPx(), cap = StrokeCap.Round))
    drawPath(path, color.copy(alpha = 0.95f), style = Stroke(width = 2.dp.toPx(), cap = StrokeCap.Round))
}

internal fun DrawScope.drawNeonRings(bars: FloatArray, color: Color) {
    val n = bars.size
    if (n == 0) return
    val c = Offset(size.width / 2f, size.height * 0.5f)
    val base = size.minDimension * 0.08f
    val maxR = size.minDimension * 0.42f
    for (i in 0 until n) {
        val v = bars[i].coerceIn(0f, 1f)
        val r = base + (maxR - base) * (i + 1f) / n * (0.4f + 0.6f * v)
        drawCircle(color.copy(alpha = 0.15f + 0.6f * v), r, c, style = Stroke(width = (1f + 3f * v).dp.toPx()))
    }
}

internal fun DrawScope.drawParticles(bars: FloatArray, color: Color) {
    val n = bars.size
    if (n == 0) return
    val t = System.nanoTime() / 1_000_000_000.0
    val slot = size.width / n
    for (i in 0 until n) {
        val v = bars[i].coerceIn(0f, 1f)
        val cx = i * slot + slot / 2f
        for (k in 0 until 3) {
            val f = ((t * (0.25 + 0.1 * k) + i * 0.13 + k * 0.33) % 1.0).toFloat()
            val y = size.height * (0.95f - f * (0.3f + 0.6f * v))
            val x = cx + sin(t * 2.0 + k + i).toFloat() * slot * 0.4f
            drawCircle(color.copy(alpha = (1f - f) * (0.3f + 0.6f * v)), (2f + 4f * v).dp.toPx(), Offset(x, y))
        }
    }
}
