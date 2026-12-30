package com.parrasoftware.bichoaudio

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.unit.dp
import kotlin.math.abs
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// Familia de visualizadores tipo rejilla LED. Todos a pantalla completa y leen las mismas bandas.

private const val LED_COLS = 14
private const val LED_ROWS = 30

private fun ledLevel(bars: FloatArray, i: Int): Float {
    if (bars.isEmpty()) return 0f
    val k = ((i % bars.size) + bars.size) % bars.size
    return bars[k].coerceIn(0f, 1f)
}

// Altura encendida por columna. Con mirror = true, las columnas se leen desde el centro hacia afuera.
private fun ledLit(bars: FloatArray, mirror: Boolean): IntArray = IntArray(LED_COLS) { c ->
    val idx = if (mirror) abs(c - (LED_COLS - 1) / 2) * bars.size / 7 else c * bars.size / LED_COLS
    (ledLevel(bars, idx) * LED_ROWS).roundToInt()
}

// Pinta la rejilla. alphaAt devuelve 0 para celdas apagadas.
private fun DrawScope.ledPaint(color: Color, alphaAt: (Int, Int) -> Float) {
    val cw = size.width / LED_COLS
    val rh = size.height / LED_ROWS
    val pad = 1.5f.dp.toPx()
    for (c in 0 until LED_COLS) {
        for (r in 0 until LED_ROWS) {
            val a = alphaAt(c, r)
            val topLeft = Offset(c * cw + pad, size.height - (r + 1) * rh + pad)
            val sz = Size(cw - 2 * pad, rh - 2 * pad)
            if (a > 0f) drawRect(color.copy(alpha = a), topLeft, sz)
            else drawRect(Color.White.copy(alpha = 0.05f), topLeft, sz)
        }
    }
}

// LED_GRID: columnas que se llenan desde abajo, con la celda superior destacada
internal fun DrawScope.drawVLedGrid(bars: FloatArray, color: Color) {
    val lit = ledLit(bars, false)
    ledPaint(color) { c, r ->
        if (r < lit[c]) (if (r == lit[c] - 1) 0.95f else 0.35f + 0.4f * r / LED_ROWS) else 0f
    }
}

// LED_MIRROR: la rejilla crece desde el centro hacia arriba y abajo
internal fun DrawScope.drawVLedMirror(bars: FloatArray, color: Color) {
    val lit = ledLit(bars, false)
    val mid = (LED_ROWS - 1) / 2f
    ledPaint(color) { c, r ->
        val d = abs(r - mid)
        if (d < lit[c] / 2f) 0.4f + 0.5f * (1f - d / (LED_ROWS / 2f)) else 0f
    }
}

// LED_PEAKS: cuerpo tenue con un pico blanco en la punta de cada columna
internal fun DrawScope.drawVLedPeaks(bars: FloatArray, color: Color) {
    val lit = ledLit(bars, false)
    ledPaint(color) { c, r -> if (r < lit[c] - 1) 0.22f else 0f }
    ledPaint(Color.White) { c, r -> if (r == lit[c] - 1) 0.9f else 0f }
}

// LED_DOTS: lo mismo que la rejilla, pero con puntos redondos
internal fun DrawScope.drawVLedDots(bars: FloatArray, color: Color) {
    val lit = ledLit(bars, false)
    val cw = size.width / LED_COLS
    val rh = size.height / LED_ROWS
    val rad = min(cw, rh) * 0.36f
    for (c in 0 until LED_COLS) {
        for (r in 0 until LED_ROWS) {
            val center = Offset(c * cw + cw / 2f, size.height - (r + 0.5f) * rh)
            val a = if (r < lit[c]) 0.35f + 0.6f * r / LED_ROWS else 0f
            drawCircle(if (a > 0f) color.copy(alpha = a) else Color.White.copy(alpha = 0.05f), rad, center)
        }
    }
}

// LED_WAVE: la altura de las columnas forma una ola suave
internal fun DrawScope.drawVLedWave(bars: FloatArray, color: Color) {
    val base = ledLit(bars, false)
    val lit = IntArray(LED_COLS) { c -> (base[c] * (0.6f + 0.4f * sin(c * 0.9f))).roundToInt() }
    ledPaint(color) { c, r -> if (r < lit[c]) 0.3f + 0.5f * r / LED_ROWS else 0f }
}

// LED_RADIAL: las celdas se encienden en anillos según el sonido, más brillantes en el centro
internal fun DrawScope.drawVLedRadial(bars: FloatArray, color: Color) {
    val cx = (LED_COLS - 1) / 2f
    val maxD = sqrt(cx * cx + (LED_ROWS - 1).toFloat() * (LED_ROWS - 1))
    ledPaint(color) { c, r ->
        val dx = c - cx
        val d = sqrt(dx * dx + r.toFloat() * r) / maxD
        if (ledLevel(bars, (d * bars.size).toInt()) > d) 0.9f - 0.6f * d else 0f
    }
}

// LED_STAIRS: escalones alternados, como un patrón de escalera
internal fun DrawScope.drawVLedStairs(bars: FloatArray, color: Color) {
    val lit = ledLit(bars, false)
    ledPaint(color) { c, r ->
        val on = r < lit[c] && (r % 2 == c % 2 || r < lit[c] / 2)
        if (on) 0.75f else 0f
    }
}

// LED_SPLIT: la música se reparte desde el centro hacia los lados
internal fun DrawScope.drawVLedSplit(bars: FloatArray, color: Color) {
    val lit = ledLit(bars, true)
    ledPaint(color) { c, r -> if (r < lit[c]) 0.6f else 0f }
}

// LED_GRADIENT: la intensidad sube hacia arriba y las celdas superiores brillan en blanco
internal fun DrawScope.drawVLedGradient(bars: FloatArray, color: Color) {
    val lit = ledLit(bars, false)
    ledPaint(color) { c, r -> if (r < lit[c]) 0.2f + 0.7f * r / LED_ROWS else 0f }
    ledPaint(Color.White) { c, r -> if (r < lit[c] && r >= lit[c] - 3) 0.5f else 0f }
}

// LED_CHECKER: celdas alternadas en tablero de ajedrez
internal fun DrawScope.drawVLedChecker(bars: FloatArray, color: Color) {
    val lit = ledLit(bars, false)
    ledPaint(color) { c, r -> if (r < lit[c]) (if ((r + c) % 2 == 0) 0.85f else 0.3f) else 0f }
}

// LED_TOPDOWN: la música cae desde arriba
internal fun DrawScope.drawVLedTopDown(bars: FloatArray, color: Color) {
    val lit = ledLit(bars, false)
    ledPaint(color) { c, r -> if (r >= LED_ROWS - lit[c]) 0.5f + 0.4f * r / LED_ROWS else 0f }
}

// ---------------- Visualizadores premium (agregados) ----------------

// LED_BLOOM: brillo que se intensifica hacia la punta, con destello blanco arriba
internal fun DrawScope.drawVLedBloom(bars: FloatArray, color: Color) {
    val lit = ledLit(bars, false)
    ledPaint(color) { c, r -> if (r < lit[c]) 0.12f + 0.7f * (r / LED_ROWS.toFloat()) else 0f }
    ledPaint(Color.White) { c, r -> if (r == lit[c] - 1) 0.7f else 0f }
}

// LED_AURORA: el brillo ondula en diagonal, como una aurora
internal fun DrawScope.drawVLedAurora(bars: FloatArray, color: Color) {
    val lit = ledLit(bars, false)
    ledPaint(color) { c, r ->
        if (r < lit[c]) 0.25f + 0.55f * (kotlin.math.sin(r * 0.45f + c * 0.6f) * 0.5f + 0.5f) else 0f
    }
}

// LED_PULSE: pulso que sale del centro, con un anillo blanco en el borde
internal fun DrawScope.drawVLedPulse(bars: FloatArray, color: Color) {
    val lit = ledLit(bars, false)
    val mid = (LED_ROWS - 1) / 2f
    ledPaint(color) { c, r ->
        val d = kotlin.math.abs(r - mid)
        if (d < lit[c] / 2f) 0.3f + 0.6f * (1f - d / (LED_ROWS / 2f)) else 0f
    }
    ledPaint(Color.White) { c, r ->
        val d = kotlin.math.abs(r - mid)
        if (lit[c] > 0 && kotlin.math.abs(d - (lit[c] / 2f - 0.5f)) < 0.5f) 0.6f else 0f
    }
}

// LED_SPARK: cuerpo con chispas sueltas y una punta blanca brillante
internal fun DrawScope.drawVLedSpark(bars: FloatArray, color: Color) {
    val lit = ledLit(bars, false)
    ledPaint(color) { c, r -> if (r < lit[c] - 1 && (r + c) % 3 == 0) 0.4f else 0f }
    ledPaint(Color.White) { c, r -> if (lit[c] > 0 && r == lit[c] - 1) 1f else 0f }
}

// LED_TWIN: columnas alternando dos tonos de brillo, con punta blanca en las pares
internal fun DrawScope.drawVLedTwin(bars: FloatArray, color: Color) {
    val lit = ledLit(bars, false)
    ledPaint(color) { c, r -> if (r < lit[c]) (if (c % 2 == 0) 0.8f else 0.4f) else 0f }
    ledPaint(Color.White) { c, r -> if (lit[c] > 0 && r == lit[c] - 1 && c % 2 == 0) 0.5f else 0f }
}

// LED_PULSE_LIMPIO: igual que LED Pulse, pero solo dibuja las celdas encendidas (sin rejilla gris)
internal fun DrawScope.drawVLedPulseLimpio(bars: FloatArray, color: Color) {
    val lit = IntArray(LED_COLS) { c ->
        (ledLevel(bars, c * bars.size / LED_COLS) * LED_ROWS).roundToInt()
    }
    val cw = size.width / LED_COLS
    val rh = size.height / LED_ROWS
    val pad = 1.5f.dp.toPx()
    val mid = (LED_ROWS - 1) / 2f
    for (c in 0 until LED_COLS) {
        for (r in 0 until LED_ROWS) {
            val d = kotlin.math.abs(r - mid)
            val topLeft = Offset(c * cw + pad, size.height - (r + 1) * rh + pad)
            val sz = Size(cw - 2 * pad, rh - 2 * pad)
            if (d < lit[c] / 2f) {
                val a = 0.3f + 0.6f * (1f - d / (LED_ROWS / 2f))
                drawRect(color.copy(alpha = a), topLeft, sz)
            }
            if (lit[c] > 0 && kotlin.math.abs(d - (lit[c] / 2f - 0.5f)) < 0.5f) {
                drawRect(Color.White.copy(alpha = 0.6f), topLeft, sz)
            }
        }
    }
}
