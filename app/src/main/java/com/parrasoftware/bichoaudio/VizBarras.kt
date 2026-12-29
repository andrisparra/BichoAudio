package com.parrasoftware.bichoaudio

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope

// Visualizadores de bloques que suben desde abajo (como el de la pantalla de referencia)
private const val FILAS_COMPLETA = 40
private const val FILAS_INFERIOR = 14

// Dibuja columnas de bloques: el bloque más alto va en blanco, los de abajo en el color del visualizador
private fun DrawScope.dibujarBloques(bars: FloatArray, color: Color, top: Float, alto: Float, filas: Int) {
    val n = bars.size
    if (n == 0 || alto <= 0f) return
    val anchoSlot = size.width / n
    val anchoBloque = anchoSlot * 0.78f
    val altoFila = alto / filas
    val margen = (anchoSlot - anchoBloque) / 2f
    val altoBloque = altoFila * 0.8f
    val desfase = altoFila * 0.12f
    for (i in 0 until n) {
        val v = bars[i].coerceIn(0f, 1f)
        val encendidos = (v * filas).toInt()
        val x = i * anchoSlot + margen
        for (r in 0 until encendidos) {
            val y = top + alto - (r + 1) * altoFila + desfase
            val brillo = 0.35f + 0.65f * (r.toFloat() / filas)
            drawRect(color.copy(alpha = brillo), Offset(x, y), Size(anchoBloque, altoBloque))
        }
        if (encendidos > 0) {
            val y = top + alto - encendidos * altoFila + desfase
            drawRect(Color.White.copy(alpha = 0.85f), Offset(x, y), Size(anchoBloque, altoBloque))
        }
    }
}

/** Barras de bloques a toda la pantalla, subiendo desde el borde inferior. */
internal fun DrawScope.drawBarrasFull(bars: FloatArray, color: Color) {
    dibujarBloques(bars, color, 0f, size.height, FILAS_COMPLETA)
}

/** Barras de bloques en la parte inferior de la pantalla. */
internal fun DrawScope.drawBarrasBottom(bars: FloatArray, color: Color) {
    dibujarBloques(bars, color, 0f, size.height, FILAS_INFERIOR)
}
