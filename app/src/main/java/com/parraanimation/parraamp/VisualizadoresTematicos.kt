package com.parraanimation.parraamp

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.sin

// Diez visualizadores a pantalla completa, cada uno con su propia temática y forma de dibujar.
// Reciben las bandas de la música (bars, valores de 0 a 1) y el color de la portada.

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

// Temática: ondas en el agua
fun DrawScope.drawOceanRipple(bars: FloatArray, color: Color) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val radioMax = minOf(size.width, size.height) * 0.5f
    for (k in 0 until 6) {
        val v = promedioEntre(bars, k * bars.size / 6, (k + 1) * bars.size / 6)
        val radio = radioMax * (0.15f + 0.14f * k) * (0.8f + 0.4f * v)
        drawCircle(
            color = color.copy(alpha = 0.2f + 0.6f * v),
            radius = radio,
            center = Offset(cx, cy),
            style = Stroke(width = 4f + 10f * v)
        )
    }
}

// Temática: rejilla de neón
fun DrawScope.drawNeonGrid(bars: FloatArray, color: Color) {
    val n = bars.size
    if (n == 0) return
    for (r in 0 until 12) {
        val v = promedioEntre(bars, r * n / 12, (r + 1) * n / 12)
        val y = size.height * (r + 1) / 13f
        drawLine(
            color = color.copy(alpha = 0.2f + 0.8f * v),
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 2f + 6f * v
        )
    }
    for (c in 0 until n) {
        val v = nivelEn(bars, c, n)
        val x = size.width * (c + 0.5f) / n
        drawLine(
            color = color.copy(alpha = 0.1f + 0.5f * v),
            start = Offset(x, size.height),
            end = Offset(x, size.height * (1f - v)),
            strokeWidth = 2f
        )
    }
}

// Temática: estrellas que caen
fun DrawScope.drawStarFall(bars: FloatArray, color: Color) {
    val t = tiempoVisual()
    for (i in 0 until 60) {
        val v = nivelEn(bars, i, 60)
        val semilla = (i * 0.618f) % 1f
        val velocidad = 0.05f + 0.25f * v
        val fase = ((t * velocidad + semilla) % 1f + 1f) % 1f
        drawCircle(
            color = color.copy(alpha = 0.3f + 0.7f * v),
            radius = 2f + 6f * v,
            center = Offset(size.width * ((i * 0.381f) % 1f), size.height * fase)
        )
    }
}

// Temática: disco de vinilo que gira
fun DrawScope.drawVinylSpin(bars: FloatArray, color: Color) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val radioMax = minOf(size.width, size.height) * 0.45f
    for (k in 0 until 14) {
        val v = nivelEn(bars, k, 14)
        val radio = radioMax * (0.25f + 0.75f * k / 14f)
        drawCircle(
            color = color.copy(alpha = 0.15f + 0.6f * v),
            radius = radio,
            center = Offset(cx, cy),
            style = Stroke(width = 2f + 5f * v)
        )
    }
    val angulo = (tiempoVisual() * 90f) % 360f
    drawArc(
        color = Color.White.copy(alpha = 0.6f),
        startAngle = angulo,
        sweepAngle = 40f,
        useCenter = false,
        topLeft = Offset(cx - radioMax, cy - radioMax),
        size = Size(radioMax * 2f, radioMax * 2f),
        style = Stroke(width = 6f)
    )
    drawCircle(color = color, radius = radioMax * 0.08f, center = Offset(cx, cy))
}

// Temática: relámpagos
fun DrawScope.drawLightning(bars: FloatArray, color: Color) {
    val t = tiempoVisual()
    for (k in 0 until 6) {
        val v = nivelEn(bars, k, 6)
        val xBase = size.width * (k + 0.5f) / 6f
        val pasos = 14
        var px = xBase
        var py = 0f
        for (p in 1..pasos) {
            val ny = size.height * p / pasos
            val nx = xBase + sin(t * 6f + k * 1.7f + p * 2.3f) * size.width * 0.05f * (0.3f + v)
            drawLine(
                color = color.copy(alpha = 0.4f + 0.6f * v),
                start = Offset(px, py),
                end = Offset(nx, ny),
                strokeWidth = 2f + 4f * v
            )
            px = nx
            py = ny
        }
    }
}

// Temática: anillos que se expanden desde el centro
fun DrawScope.drawRingPulse(bars: FloatArray, color: Color) {
    val cx = size.width / 2f
    val cy = size.height / 2f
    val radioMax = minOf(size.width, size.height) * 0.6f
    val promedio = promedioEntre(bars, 0, bars.size)
    val t = tiempoVisual()
    for (j in 0 until 8) {
        val fase = (t * 0.5f + j / 8f) % 1f
        drawCircle(
            color = color.copy(alpha = (1f - fase) * (0.2f + 0.8f * promedio)),
            radius = radioMax * fase,
            center = Offset(cx, cy),
            style = Stroke(width = 3f + 8f * promedio)
        )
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

// Temática: barras de cristal con brillo
fun DrawScope.drawGlassBars(bars: FloatArray, color: Color) {
    val n = bars.size
    if (n == 0) return
    val paso = size.width / n
    for (i in 0 until n) {
        val v = nivelEn(bars, i, n)
        val alto = size.height * 0.7f * v
        val x = i * paso + paso * 0.15f
        val arriba = size.height * 0.85f - alto
        drawRoundRect(
            color = color.copy(alpha = 0.15f + 0.5f * v),
            topLeft = Offset(x, arriba),
            size = Size(paso * 0.7f, alto),
            cornerRadius = CornerRadius(paso * 0.35f)
        )
        drawRoundRect(
            color = Color.White.copy(alpha = 0.25f * v),
            topLeft = Offset(x + paso * 0.1f, arriba + alto * 0.02f),
            size = Size(paso * 0.12f, alto * 0.9f),
            cornerRadius = CornerRadius(paso * 0.06f)
        )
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
