package com.parraanimation.parraamp

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.min
import kotlin.math.sin

// Nueve visualizadores nuevos, todos a pantalla completa. Leen las mismas bandas que los demás.

private fun barLevel(bars: FloatArray, i: Int): Float {
    if (bars.isEmpty()) return 0f
    val k = ((i % bars.size) + bars.size) % bars.size
    return bars[k].coerceIn(0f, 1f)
}

private fun avgBarLevel(bars: FloatArray): Float {
    if (bars.isEmpty()) return 0f
    var s = 0f
    for (b in bars) s += b.coerceIn(0f, 1f)
    return s / bars.size
}

// 1. Anillos que laten con las bandas
internal fun DrawScope.drawVRings(bars: FloatArray, color: Color) {
    val c = Offset(size.width / 2f, size.height * 0.5f)
    val base = min(size.width, size.height)
    val e = avgBarLevel(bars)
    for (k in 0 until 7) {
        val v = barLevel(bars, k * bars.size / 7)
        val r = base * (0.08f + 0.085f * k) * (1f + 0.35f * v + 0.2f * e)
        drawCircle(color.copy(alpha = (0.18f + 0.6f * v).coerceIn(0f, 0.9f)), r, c, style = Stroke(3f.dp.toPx()))
    }
}

// 2. Barras radiales alrededor del centro
internal fun DrawScope.drawVRadial(bars: FloatArray, color: Color) {
    val c = Offset(size.width / 2f, size.height * 0.5f)
    val base = min(size.width, size.height)
    val r0 = base * 0.2f
    val n = bars.size
    for (i in 0 until n) {
        val v = barLevel(bars, i)
        val a = (2.0 * PI * i / n).toFloat()
        val dir = Offset(cos(a), sin(a))
        val p0 = c + dir * r0
        val p1 = c + dir * (r0 + base * (0.04f + 0.3f * v))
        drawLine(color.copy(alpha = 0.3f + 0.6f * v), p0, p1, strokeWidth = 4f.dp.toPx())
    }
}

// 3. Rejilla en perspectiva que vibra con el audio
internal fun DrawScope.drawVGrid(bars: FloatArray, color: Color) {
    val w = size.width
    val h = size.height
    val hor = h * 0.5f
    val e = avgBarLevel(bars)
    val rows = 12
    for (j in 0..rows) {
        val t = j / rows.toFloat()
        val y = hor + (h - hor) * t * t
        val v = barLevel(bars, j)
        drawLine(color.copy(alpha = 0.12f + 0.5f * v + 0.1f * e), Offset(0f, y), Offset(w, y), strokeWidth = 1.5f.dp.toPx())
    }
    for (k in -6..6) {
        val v = barLevel(bars, k + 6)
        drawLine(
            color.copy(alpha = 0.2f + 0.4f * v),
            Offset(w / 2f + k * w * 0.02f, hor),
            Offset(w / 2f + k * w * 0.11f, h),
            strokeWidth = 1f.dp.toPx()
        )
    }
}

// 4. Rayos que salen desde abajo, con una chispa en cada punta
internal fun DrawScope.drawVBurst(bars: FloatArray, color: Color) {
    val w = size.width
    val h = size.height
    val origin = Offset(w / 2f, h * 0.85f)
    val n = bars.size
    val maxLen = h * 0.7f
    for (i in 0 until n) {
        val v = barLevel(bars, i)
        val t = if (n > 1) i / (n - 1f) else 0.5f
        val a = (t - 0.5f) * PI.toFloat() * 0.9f - PI.toFloat() / 2f
        val tip = origin + Offset(cos(a), sin(a)) * (maxLen * v)
        drawLine(color.copy(alpha = 0.12f + 0.3f * v), origin, tip, strokeWidth = 1f.dp.toPx())
        drawCircle(color.copy(alpha = 0.25f + 0.7f * v), 2f.dp.toPx() + 6f.dp.toPx() * v, tip)
    }
}

// 5. Celdas tipo panal que se encienden por columna
internal fun DrawScope.drawVHex(bars: FloatArray, color: Color) {
    val w = size.width
    val h = size.height
    val cols = 7
    val rows = 12
    val cw = w / cols
    val rh = h / rows
    for (r in 0 until rows) {
        for (c in 0 until cols) {
            val v = barLevel(bars, c * 3 + r)
            val shift = if (r % 2 == 0) 0f else cw * 0.5f
            val center = Offset(cw * (c + 0.5f) + shift, rh * (r + 0.5f))
            val radius = min(cw, rh) * (0.15f + 0.4f * v)
            drawCircle(color.copy(alpha = 0.08f + 0.5f * v), radius, center)
        }
    }
}

// 6. Luces suaves (bokeh) que crecen con el sonido
internal fun DrawScope.drawVBokeh(bars: FloatArray, color: Color) {
    val w = size.width
    val h = size.height
    val base = min(w, h)
    val n = bars.size
    for (i in 0 until 12) {
        val v = barLevel(bars, i * n / 12)
        val x = w * ((i * 0.173f + 0.05f) % 1f)
        val y = h * ((i * 0.397f + 0.2f) % 1f)
        val r = base * (0.08f + 0.22f * v)
        drawCircle(
            Brush.radialGradient(listOf(color.copy(alpha = 0.10f + 0.45f * v), Color.Transparent), Offset(x, y), r),
            r,
            Offset(x, y)
        )
    }
}

// 7. Columnas de pantalla completa con degradado hacia abajo
internal fun DrawScope.drawVColumns(bars: FloatArray, color: Color) {
    val w = size.width
    val h = size.height
    val n = bars.size
    val cw = w / n
    for (i in 0 until n) {
        val v = barLevel(bars, i)
        val bh = h * (0.05f + 0.7f * v)
        drawRect(
            Brush.verticalGradient(listOf(color.copy(alpha = 0.8f), color.copy(alpha = 0f)), h - bh, h),
            Offset(i * cw + cw * 0.15f, h - bh),
            Size(cw * 0.7f, bh)
        )
    }
}

// 8. Ondas senoidales en capas
internal fun DrawScope.drawVSines(bars: FloatArray, color: Color) {
    val w = size.width
    val h = size.height
    for (layer in 0 until 4) {
        val path = Path()
        val amp = h * (0.03f + 0.09f * barLevel(bars, layer * bars.size / 4))
        val k = (layer + 2) * 2f * PI.toFloat() / w
        val mid = h * (0.35f + 0.1f * layer)
        val steps = 90
        for (s in 0..steps) {
            val x = w * s / steps
            val y = mid + amp * sin(k * x + layer)
            if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color.copy(alpha = 0.25f + 0.15f * layer), style = Stroke(2f.dp.toPx()))
    }
}

// 9. Hélice doble: dos hebras que se abren con el sonido y travesaños en cada banda
internal fun DrawScope.drawVHelix(bars: FloatArray, color: Color) {
    val w = size.width
    val h = size.height
    val n = bars.size
    val e = avgBarLevel(bars)
    val steps = 60
    val cx = w / 2f
    val amp = w * (0.12f + 0.12f * e)
    var prev1: Offset? = null
    var prev2: Offset? = null
    for (s in 0..steps) {
        val t = s / steps.toFloat()
        val y = h * (0.05f + 0.9f * t)
        val ph = t * 4f * PI.toFloat()
        val p1 = Offset(cx + amp * sin(ph), y)
        val p2 = Offset(cx - amp * sin(ph), y)
        val a = prev1
        val b = prev2
        if (a != null && b != null) {
            drawLine(color.copy(alpha = 0.7f), a, p1, strokeWidth = 3f.dp.toPx())
            drawLine(color.copy(alpha = 0.5f), b, p2, strokeWidth = 3f.dp.toPx())
        }
        if (s % 4 == 0) {
            val v = barLevel(bars, s * n / steps)
            drawLine(color.copy(alpha = 0.15f + 0.6f * v), p1, p2, strokeWidth = 2f.dp.toPx())
        }
        prev1 = p1
        prev2 = p2
    }
}
