package com.parrasoftware.bichoaudio

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.geometry.Rect
import kotlin.math.PI
import kotlin.math.cos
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

private val CORAZON_PIXEL = arrayOf(" XX XX ", "XXXXXXX", "XXXXXXX", " XXXXX ", "  XXX  ", "   X   ")

private fun segs(): Double = System.nanoTime() / 1_000_000_000.0

internal fun DrawScope.drawHeartParticles(bars: FloatArray, color: Color) {
    val n = bars.size
    if (n == 0) return
    val t = segs()
    val slot = size.width / n
    val px = size.width / 110f
    val rojo = Color(0xFFE53935)
    for (i in 0 until n) {
        val v = bars[i].coerceIn(0f, 1f)
        val cx = i * slot + slot / 2f
        for (k in 0 until 2) {
            val f = ((t * (0.18 + 0.1 * k) + i * 0.11 + k * 0.5) % 1.0).toFloat()
            val y = size.height * (0.95f - f * (0.35f + 0.55f * v))
            val col = if ((i + k) % 2 == 0) rojo else color
            val a = (1f - f) * (0.35f + 0.6f * v)
            for (r in CORAZON_PIXEL.indices) {
                for (c in CORAZON_PIXEL[r].indices) {
                    if (CORAZON_PIXEL[r][c] == 'X') {
                        drawRect(col.copy(alpha = a), Offset(cx + (c - 3) * px - px / 2f, y + (r - 3) * px), Size(px * 0.9f, px * 0.9f))
                    }
                }
            }
        }
    }
}

internal fun DrawScope.drawRainParticles(bars: FloatArray, color: Color) {
    val n = bars.size
    if (n == 0) return
    val t = segs()
    val slot = size.width / n
    for (i in 0 until n) {
        val v = bars[i].coerceIn(0f, 1f)
        val cx = i * slot + slot / 2f
        for (k in 0 until 3) {
            val f = ((t * (0.3 + 0.15 * v) + i * 0.07 + k * 0.33) % 1.0).toFloat()
            drawRect(color.copy(alpha = 0.25f + 0.6f * v), Offset(cx - 1.dp.toPx(), f * size.height), Size(2.dp.toPx(), (6f + 30f * v).dp.toPx()))
        }
    }
}

internal fun DrawScope.drawBurstParticles(bars: FloatArray, color: Color) {
    val n = bars.size
    if (n == 0) return
    val t = segs()
    val c = Offset(size.width / 2f, size.height * 0.5f)
    for (i in 0 until n) {
        val v = bars[i].coerceIn(0f, 1f)
        val ang = (2.0 * PI * i / n + t * 0.2).toFloat()
        for (k in 0 until 2) {
            val f = ((t * 0.4 + k * 0.5 + i * 0.03) % 1.0).toFloat()
            val r = size.minDimension * (0.05f + f * (0.25f + 0.4f * v))
            val p = Offset(c.x + cos(ang) * r, c.y + sin(ang) * r)
            drawCircle(color.copy(alpha = (1f - f) * (0.3f + 0.6f * v)), (1.5f + 3f * v).dp.toPx(), p)
        }
    }
}

internal fun DrawScope.drawSpiralParticles(bars: FloatArray, color: Color) {
    val n = bars.size
    if (n == 0) return
    val t = segs()
    val c = Offset(size.width / 2f, size.height * 0.5f)
    val total = n * 6
    for (j in 0 until total) {
        val v = bars[j % n].coerceIn(0f, 1f)
        val u = j.toFloat() / total
        val ang = (u * 6.2831853f * 3f + t * 0.6).toFloat()
        val r = size.minDimension * (0.05f + u * 0.42f) * (0.7f + 0.3f * v)
        val p = Offset(c.x + cos(ang) * r, c.y + sin(ang) * r)
        drawCircle(color.copy(alpha = 0.25f + 0.6f * v), (1f + 2.5f * v).dp.toPx(), p)
    }
}

internal fun DrawScope.drawStarSparkle(bars: FloatArray, color: Color) {
    val n = bars.size
    if (n == 0) return
    val t = segs()
    for (j in 0 until 60) {
        val x = size.width * ((j * 0.618f) % 1f)
        val y = size.height * ((j * 0.381f + 0.13f) % 1f)
        val v = bars[j % n].coerceIn(0f, 1f)
        val tw = (0.5 + 0.5 * sin(t * 3.0 + j)).toFloat()
        drawCircle(color.copy(alpha = (0.1f + 0.8f * v) * tw), (1f + 3f * v).dp.toPx(), Offset(x, y))
    }
}

private val BICHO = arrayOf(
    "........................",
    "........................",
    ".........XXXXXX.........",
    ".......XX......XX.......",
    ".....XX..........XX.....",
    ".....X............X.....",
    "....X..X........X..X....",
    "...X....X......X....X...",
    "...X....X.XXXX.X....X...",
    "...X...XXXXXXXXXX...X...",
    "..X.X.XXXXXXXXXXXX.X.X..",
    ".XX.X.XXXXXXXXXXXX.X.XX.",
    ".XX.X.XXX.XXXXX.XX.X.XX.",
    ".XX.X.XX..XXXX..XX.X.XX.",
    ".XX.X.XX..XXXX..XX.X.XX.",
    "..XXX.XXXXXXXXXXXX.XXX..",
    ".....XXXXXXXXXXXXXX.....",
    "......XXXXXXXXXXXX......",
    ".....XX.XXXXXXXX.XX.....",
    "....XXX..XX..XX..XXX....",
    "........XX....XX........",
    "........XX....XX........",
    "........................",
    "........................"
)

private val BICHO_PATH: Path by lazy {
    Path().apply {
        BICHO.forEachIndexed { r, fila ->
            fila.forEachIndexed { c, ch ->
                if (ch == 'X') addRect(Rect(c.toFloat(), r.toFloat(), c + 1f, r + 1f))
            }
        }
    }
}

internal fun DrawScope.drawBichos(bars: FloatArray, color: Color) {
    val n = bars.size
    if (n == 0) return
    val t = segs()
    val slot = size.width / n
    for (i in 0 until n) {
        val v = bars[i].coerceIn(0f, 1f)
        val cx = i * slot + slot / 2f
        for (k in 0 until 2) {
            val f = ((t * (0.16 + 0.08 * k) + i * 0.09 + k * 0.5) % 1.0).toFloat()
            val y = size.height * (0.95f - f * (0.35f + 0.55f * v))
            val tam = size.width * 0.13f * (0.6f + 0.6f * v)
            val col = if ((i + k) % 2 == 0) Color.White else color
            withTransform({
                translate(cx - tam / 2f, y - tam / 2f)
                scale(tam / 24f, tam / 24f, Offset.Zero)
            }) {
                drawPath(BICHO_PATH, col.copy(alpha = (1f - f) * (0.4f + 0.6f * v)))
            }
        }
    }
}

internal fun DrawScope.drawSnow(bars: FloatArray, color: Color) {
    val n = bars.size
    if (n == 0) return
    val t = segs()
    val slot = size.width / n
    for (i in 0 until n) {
        val v = bars[i].coerceIn(0f, 1f)
        val cx = i * slot + slot / 2f
        for (k in 0 until 3) {
            val f = ((t * (0.12 + 0.05 * k) + i * 0.07 + k * 0.31) % 1.0).toFloat()
            val x = cx + sin(t * 1.5 + k + i).toFloat() * slot * 0.5f
            drawCircle(Color.White.copy(alpha = (0.3f + 0.6f * v) * (1f - f)), (1f + 2f * v).dp.toPx(), Offset(x, f * size.height))
        }
    }
}

internal fun DrawScope.drawLeaves(bars: FloatArray, color: Color) {
    val n = bars.size
    if (n == 0) return
    val t = segs()
    val slot = size.width / n
    for (i in 0 until n) {
        val v = bars[i].coerceIn(0f, 1f)
        val cx = i * slot + slot / 2f
        for (k in 0 until 2) {
            val f = ((t * (0.14 + 0.06 * k) + i * 0.11 + k * 0.45) % 1.0).toFloat()
            val y = size.height * (0.95f - f * (0.35f + 0.5f * v))
            val x = cx + cos(t * 1.2 + k).toFloat() * slot * 0.3f
            val ang = (t * 90.0 + i * 37.0 + k * 53.0).toFloat()
            val w = (4f + 8f * v).dp.toPx()
            val h = w * 0.5f
            withTransform({ rotate(ang, Offset(x, y)) }) {
                drawOval(color.copy(alpha = (1f - f) * (0.4f + 0.5f * v)), Offset(x - w / 2f, y - h / 2f), androidx.compose.ui.geometry.Size(w, h))
            }
        }
    }
}

internal fun DrawScope.drawSparks(bars: FloatArray, color: Color) {
    val n = bars.size
    if (n == 0) return
    val t = segs()
    val slot = size.width / n
    for (i in 0 until n) {
        val v = bars[i].coerceIn(0f, 1f)
        val cx = i * slot + slot / 2f
        for (k in 0 until 2) {
            val f = ((t * (0.5 + 0.2 * v) + i * 0.05 + k * 0.4) % 1.0).toFloat()
            val y = size.height * (1f - f)
            val len = (6f + 24f * v).dp.toPx()
            drawLine(Color.White.copy(alpha = (1f - f) * (0.4f + 0.5f * v)), Offset(cx, y), Offset(cx, y + len), strokeWidth = 1.5.dp.toPx())
        }
    }
}

internal fun DrawScope.drawPulses(bars: FloatArray, color: Color) {
    val n = bars.size
    if (n == 0) return
    val t = segs()
    val slot = size.width / n
    for (i in 0 until n) {
        val v = bars[i].coerceIn(0f, 1f)
        val cx = i * slot + slot / 2f
        val f = ((t * (0.3 + 0.1 * v) + i * 0.06) % 1.0).toFloat()
        val y = size.height * (0.9f - f * 0.5f)
        val r = slot * (0.3f + 0.9f * v) * (0.5f + f)
        drawCircle(color.copy(alpha = (1f - f) * (0.25f + 0.6f * v)), r, Offset(cx, y), style = Stroke(width = 1.5.dp.toPx()))
    }
}

internal fun DrawScope.drawBichosRebote(bars: FloatArray, color: Color) {
    val n = bars.size
    if (n == 0) return
    val t = segs()
    val slot = size.width / n
    val tam = size.width * 0.06f
    for (i in 0 until n) {
        val v = bars[i].coerceIn(0f, 1f)
        val cx = i * slot + slot / 2f
        val rebote = abs(sin(t * (2.2 + 0.15 * (i % 4)) + i * 0.5)).toFloat()
        val altura = size.height * (0.08f + 0.5f * v * rebote)
        val y = size.height * 0.92f - altura
        val col = if (i % 2 == 0) Color.White else color
        withTransform({
            translate(cx - tam / 2f, y - tam / 2f)
            scale(tam / 24f, tam / 24f, Offset.Zero)
        }) {
            drawPath(BICHO_PATH, col.copy(alpha = 0.55f + 0.45f * v))
        }
    }
}
