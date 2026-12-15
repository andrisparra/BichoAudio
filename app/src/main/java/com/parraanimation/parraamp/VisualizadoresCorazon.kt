package com.parraanimation.parraamp

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipPath

// Tres visualizadores LED a pantalla completa, recortados con forma de corazón.
// Cada uno usa un estilo LED que ya existe en la app, con un patrón distinto.

fun DrawScope.drawEmmaHeart(bars: FloatArray, color: Color) {
    clipPath(pathCorazonPantalla()) { drawVLedGrid(bars, color) }
}

fun DrawScope.drawNoahHeart(bars: FloatArray, color: Color) {
    clipPath(pathCorazonPantalla()) { drawVLedDots(bars, color) }
}

fun DrawScope.drawMaryHeart(bars: FloatArray, color: Color) {
    clipPath(pathCorazonPantalla()) { drawVLedBloom(bars, color) }
}

// Corazón grande centrado en la pantalla
private fun DrawScope.pathCorazonPantalla(): Path {
    val s = minOf(size.width * 0.5f, size.height * 0.42f)
    val cx = size.width / 2f
    val cy = size.height * 0.5f
    return Path().apply {
        moveTo(cx, cy + s * 0.5f)
        cubicTo(cx - s * 0.9f, cy + s * 0.05f, cx - s * 0.55f, cy - s * 0.7f, cx, cy - s * 0.25f)
        cubicTo(cx + s * 0.55f, cy - s * 0.7f, cx + s * 0.9f, cy + s * 0.05f, cx, cy + s * 0.5f)
        close()
    }
}
