package com.parrasoftware.bichoaudio

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import kotlin.math.sin

// Visualizadores a pantalla completa con temática propia. Reciben las bandas de la música (0 a 1).

private fun tiempoVisual(): Float = (System.nanoTime() / 1_000_000_000.0).toFloat()

private fun nivelEn(bars: FloatArray, i: Int, total: Int): Float {
    if (bars.isEmpty()) return 0f
    return bars[(i * bars.size / total).coerceIn(0, bars.size - 1)].coerceIn(0f, 1f)
}

private fun promedioEntre(bars: FloatArray, desde: Int, hasta: Int): Float {
    if (bars.isEmpty()) return 0f
    var suma = 0f
    var cuenta = 0
    for (i in desde until hasta) {
        suma += bars[i.coerceIn(0, bars.size - 1)]
        cuenta++
    }
    return if (cuenta == 0) 0f else (suma / cuenta).coerceIn(0f, 1f)
}

// Temática: fuego que sube
fun DrawScope.drawEmberRise(bars: FloatArray, color: Color) {
    val n = bars.size
    if (n == 0) return
    val ancho = size.width / n
    for (i in 0 until n) {
        val v = nivelEn(bars, i, n)
        val alto = v * size.height * 0.85f
        val x = i * ancho
        val arriba = size.height - alto
        drawRect(color.copy(alpha = 0.25f + 0.6f * v), topLeft = Offset(x, arriba), size = Size(ancho * 0.8f, alto))
        drawRect(Color.White.copy(alpha = 0.15f * v), topLeft = Offset(x, arriba), size = Size(ancho * 0.8f, alto * 0.08f))
    }
}

// Temática: cortinas de aurora boreal
fun DrawScope.drawAuroraCurtain(bars: FloatArray, color: Color) {
    val t = tiempoVisual()
    for (c in 0 until 5) {
        val v = promedioEntre(bars, c * bars.size / 5, (c + 1) * bars.size / 5)
        val yBase = size.height * (0.25f + 0.12f * c)
        val path = Path()
        val pasos = 40
        for (p in 0..pasos) {
            val x = size.width * p / pasos
            val y = yBase + sin(p * 0.35f + t * 1.5f + c) * size.height * (0.04f + 0.12f * v)
            if (p == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path = path, color = color.copy(alpha = 0.3f + 0.6f * v), style = Stroke(width = 3f + 10f * v))
    }
}

// Temática: montañas que se levantan con la música
fun DrawScope.drawMountainPeaks(bars: FloatArray, color: Color) {
    val n = bars.size
    if (n == 0) return
    val path = Path()
    path.moveTo(0f, size.height)
    for (i in 0 until n) {
        val v = nivelEn(bars, i, n)
        path.lineTo(size.width * (i + 0.5f) / n, size.height * (1f - 0.6f * v))
    }
    path.lineTo(size.width, size.height)
    path.close()
    drawPath(path = path, color = color.copy(alpha = 0.5f))
    drawPath(path = path, color = Color.White.copy(alpha = 0.35f), style = Stroke(width = 3f))
}
