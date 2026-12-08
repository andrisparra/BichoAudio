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
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin

// Tres visualizadores nuevos a pantalla completa. Se dibujan en cada cuadro de la pantalla
// (fluidos a la frecuencia del panel) y solo leen las bandas que ya calcula el visualizador.

private fun nvLevel(bars: FloatArray, i: Int): Float {
    if (bars.isEmpty()) return 0f
    val k = ((i % bars.size) + bars.size) % bars.size
    return bars[k].coerceIn(0f, 1f)
}

// 1. Rejilla de celdas tipo LED: las columnas se llenan desde abajo y la celda de arriba destaca
internal fun DrawScope.drawVLedGrid(bars: FloatArray, color: Color) {
    val w = size.width
    val h = size.height
    val cols = 16
    val rows = 36
    val cw = w / cols
    val rh = h / rows
    val pad = 1.5f.dp.toPx()
    for (c in 0 until cols) {
        val v = nvLevel(bars, c * bars.size / cols)
        val lit = (v * rows).roundToInt()
        for (r in 0 until rows) {
            val x = c * cw + pad
            val y = h - (r + 1) * rh + pad
            val cell = Size(cw - 2 * pad, rh - 2 * pad)
            if (r < lit) {
                val t = r / rows.toFloat()
                val a = if (r == lit - 1) 0.95f else 0.3f + 0.4f * t
                drawRect(color.copy(alpha = a), Offset(x, y), cell)
            } else {
                drawRect(Color.White.copy(alpha = 0.05f), Offset(x, y), cell)
            }
        }
    }
}

// 2. Círculo de barras radiales con brillo
internal fun DrawScope.drawVGlowCircle(bars: FloatArray, color: Color) {
    val w = size.width
    val h = size.height
    val c = Offset(w / 2f, h * 0.5f)
    val base = min(w, h)
    val r0 = base * 0.18f
    val n = bars.size
    for (i in 0 until n) {
        val v = nvLevel(bars, i)
        val a = (2.0 * PI * i / n).toFloat()
        val dir = Offset(cos(a), sin(a))
        val p0 = c + dir * r0
        val p1 = c + dir * (r0 + base * (0.02f + 0.22f * v))
        drawLine(color.copy(alpha = 0.12f * v), p0, p1, strokeWidth = 14f.dp.toPx(), cap = StrokeCap.Round)
        drawLine(color.copy(alpha = 0.35f + 0.5f * v), p0, p1, strokeWidth = 4f.dp.toPx(), cap = StrokeCap.Round)
    }
    drawCircle(color.copy(alpha = 0.35f), r0 * 0.92f, c, style = Stroke(2f.dp.toPx()))
}

// 3. Montaña suave en espejo: la forma del sonido con degradado y línea de luz arriba
internal fun DrawScope.drawVMountain(bars: FloatArray, color: Color) {
    val w = size.width
    val h = size.height
    val mid = h * 0.5f
    val n = bars.size
    val steps = 120
    val amps = FloatArray(steps + 1)
    for (s in 0..steps) {
        val pos = s / steps.toFloat() * (n - 1)
        val i0 = pos.toInt().coerceIn(0, n - 1)
        val i1 = (i0 + 1).coerceAtMost(n - 1)
        val f = pos - i0
        amps[s] = h * 0.42f * (nvLevel(bars, i0) * (1f - f) + nvLevel(bars, i1) * f)
    }
    val poly = Path()
    val top = Path()
    for (s in 0..steps) {
        val x = w * s / steps
        val y = mid - amps[s]
        if (s == 0) {
            poly.moveTo(x, y)
            top.moveTo(x, y)
        } else {
            poly.lineTo(x, y)
            top.lineTo(x, y)
        }
    }
    for (s in steps downTo 0) {
        poly.lineTo(w * s / steps, mid + amps[s])
    }
    poly.close()
    drawPath(
        poly,
        Brush.verticalGradient(
            listOf(color.copy(alpha = 0.55f), color.copy(alpha = 0.05f)),
            mid - h * 0.42f,
            mid + h * 0.42f
        )
    )
    drawPath(top, color.copy(alpha = 0.9f), style = Stroke(2f.dp.toPx(), cap = StrokeCap.Round))
}
