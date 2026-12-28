package com.parraanimation.parraamp

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private fun segs(): Double = System.nanoTime() / 1_000_000_000.0

internal fun DrawScope.drawOrbitBars(bars: FloatArray, color: Color) {
    val n = bars.size
    if (n == 0) return
    val c = Offset(size.width / 2f, size.height * 0.5f)
    val r0 = size.minDimension * 0.22f
    val rMax = size.minDimension * 0.22f
    val giro = (segs() * 0.15).toFloat()
    val grosor = 3.dp.toPx()
    for (i in 0 until n) {
        val v = bars[i].coerceIn(0f, 1f)
        val a = (2.0 * PI * i / n).toFloat() + giro
        val dx = cos(a)
        val dy = sin(a)
        val p1 = Offset(c.x + dx * r0, c.y + dy * r0)
        val p2 = Offset(c.x + dx * (r0 + rMax * v), c.y + dy * (r0 + rMax * v))
        drawLine(color.copy(alpha = 0.35f + 0.6f * v), p1, p2, strokeWidth = grosor, cap = StrokeCap.Round)
    }
}

internal fun DrawScope.drawCrystals(bars: FloatArray, color: Color) {
    val n = bars.size
    if (n == 0) return
    val slot = size.width / n
    val base = size.height * 0.92f
    val maxH = size.height * 0.6f
    for (i in 0 until n) {
        val v = bars[i].coerceIn(0f, 1f)
        val h = maxH * v + size.height * 0.02f
        val cx = i * slot + slot / 2f
        val half = slot * 0.36f
        val p = Path().apply {
            moveTo(cx, base - h)
            lineTo(cx + half, base - h * 0.5f)
            lineTo(cx, base)
            lineTo(cx - half, base - h * 0.5f)
            close()
        }
        drawPath(p, Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.1f + 0.55f * v), color.copy(alpha = 0.35f)), base - h, base))
    }
}

internal fun DrawScope.drawParticles(bars: FloatArray, color: Color) {
    val n = bars.size
    if (n == 0) return
    val t = segs()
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
