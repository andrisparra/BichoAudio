package com.parraanimation.parraamp

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

// Corazón hecho de barras verticales, igual que el logo. Las barras salen desde el centro
// del corazón hacia arriba y hacia abajo, al ritmo de la música. La forma siempre es de corazón.
// modo 0 = rojo fijo, modo 1 = color de la portada, modo 2 = estilo propio (con brillo blanco)

private const val COLUMNAS_CORAZON = 28
private const val ANCHO_UNIDADES = 2.4f

// Alto del corazón en cada columna, calculado una sola vez (la forma nunca cambia)
private val EXTENSIONES_CORAZON: Array<Pair<Float, Float>> by lazy {
    Array(COLUMNAS_CORAZON) { i -> extensionCorazon(xDeColumna(i)) }
}

fun DrawScope.drawCorazonBarras(bars: FloatArray, color: Color, modo: Int) {
    val tinte = if (modo == 0) Color(0xFFFF1A1A) else color
    val k = minOf(size.width * 0.9f / ANCHO_UNIDADES, size.height * 0.5f / ANCHO_UNIDADES)
    val cx = size.width / 2f
    val cy = size.height * 0.5f
    val paso = ANCHO_UNIDADES * k / COLUMNAS_CORAZON
    val ancho = paso * 0.66f
    val n = bars.size
    for (i in 0 until COLUMNAS_CORAZON) {
        val (arriba, abajo) = EXTENSIONES_CORAZON[i]
        if (arriba <= 0f && abajo <= 0f) continue
        val v = if (n == 0) 0f else bars[(i * n / COLUMNAS_CORAZON).coerceIn(0, n - 1)].coerceIn(0f, 1f)
        // Mínimo visible en silencio: la forma de corazón se ve siempre
        val f = 0.12f + 0.88f * v
        val subir = arriba * k * f
        val bajar = abajo * k * f
        val x = cx + xDeColumna(i) * k - ancho / 2f
        val top = cy - subir
        val alto = subir + bajar
        drawRoundRect(
            color = tinte.copy(alpha = 0.5f + 0.5f * v),
            topLeft = Offset(x, top),
            size = Size(ancho, alto),
            cornerRadius = CornerRadius(ancho / 2f)
        )
        if (modo == 2 && v > 0.05f) {
            drawRoundRect(
                color = Color.White.copy(alpha = 0.25f + 0.5f * v),
                topLeft = Offset(x + ancho * 0.3f, top),
                size = Size(ancho * 0.4f, alto),
                cornerRadius = CornerRadius(ancho * 0.2f)
            )
        }
    }
}

private fun xDeColumna(i: Int): Float = -1.2f + (i + 0.5f) * ANCHO_UNIDADES / COLUMNAS_CORAZON

// Cuánto mide el corazón por arriba y por abajo del centro en esa columna
private fun extensionCorazon(x: Float): Pair<Float, Float> {
    var arriba = 0f
    var abajo = 0f
    var y = -1.2f
    while (y <= 1.4f) {
        if (dentroCorazon(x, y)) {
            if (y > arriba) arriba = y
            if (y < 0f && -y > abajo) abajo = -y
        }
        y += 0.01f
    }
    return arriba to abajo
}

// Ecuación clásica del corazón: (x² + y² − 1)³ − x²·y³ ≤ 0
private fun dentroCorazon(x: Float, y: Float): Boolean {
    val a = x * x + y * y - 1f
    return a * a * a - x * x * y * y * y <= 0f
}
