package com.parraanimation.parraamp

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath

// Visualizador en forma de corazón: la forma siempre es de corazón y las barras de la música lo llenan por dentro.
// modo 0 = rojo fijo, modo 1 = color de la portada, modo 2 = estilo propio (barras desde el centro, con brillo blanco)
fun DrawScope.drawCorazonBarras(bars: FloatArray, color: Color, modo: Int) {
    val n = if (bars.isEmpty()) 1 else bars.size
    var suma = 0f
    for (v in bars) suma += v
    val nivel = if (bars.isEmpty()) 0f else (suma / n).coerceIn(0f, 1f)
    val s = minOf(size.width, size.height) * 0.36f * (1f + 0.07f * nivel)
    val cx = size.width / 2f
    val cy = size.height * 0.5f
    val corazon = corazonRutaVisual(cx, cy, s)
    val tinte = if (modo == 0) Color(0xFFFF1A1A) else color
    val izquierda = cx - s * 0.95f
    val ancho = s * 1.9f
    val paso = ancho / n

    drawPath(corazon, color = tinte.copy(alpha = 0.12f + 0.2f * nivel))
    clipPath(corazon) {
        for (i in 0 until n) {
            val v = if (bars.isEmpty()) 0f else bars[i].coerceIn(0f, 1f)
            val alto = s * 1.6f * v
            val x = izquierda + i * paso
            val brillo = tinte.copy(alpha = 0.35f + 0.65f * v)
            if (modo == 2) {
                drawRect(brillo, topLeft = Offset(x, cy - alto / 2f), size = Size(paso * 0.7f, alto))
            } else {
                drawRect(brillo, topLeft = Offset(x, cy + s * 0.5f - alto), size = Size(paso * 0.7f, alto))
            }
        }
    }
    drawPath(corazon, color = tinte, style = Stroke(width = s * 0.05f))
    if (modo == 2) {
        drawPath(corazon, color = Color.White.copy(alpha = 0.3f + 0.4f * nivel), style = Stroke(width = s * 0.015f))
    }
}

private fun corazonRutaVisual(cx: Float, cy: Float, s: Float): Path = Path().apply {
    moveTo(cx, cy + s * 0.5f)
    cubicTo(cx - s * 0.9f, cy + s * 0.05f, cx - s * 0.55f, cy - s * 0.7f, cx, cy - s * 0.25f)
    cubicTo(cx + s * 0.55f, cy - s * 0.7f, cx + s * 0.9f, cy + s * 0.05f, cx, cy + s * 0.5f)
    close()
}
