package com.parraanimation.parraamp

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform

// Diez visualizadores nuevos, a pantalla completa, creados a partir de los estilos LED que ya existen.
// Cada uno aplica una transformación distinta (espejo, escala o volteo) para que se vean diferentes.

fun DrawScope.drawAuroraMirror(bars: FloatArray, color: Color) {
    withTransform({ scale(scaleX = 1f, scaleY = -1f) }) { drawVLedAurora(bars, color) }
}

fun DrawScope.drawPulseShrink(bars: FloatArray, color: Color) {
    withTransform({ scale(scaleX = 0.9f, scaleY = 0.9f) }) { drawVLedPulse(bars, color) }
}

fun DrawScope.drawSparkRain(bars: FloatArray, color: Color) {
    withTransform({ scale(scaleX = 1f, scaleY = -1f) }) { drawVLedSpark(bars, color) }
}

fun DrawScope.drawTwinStairs(bars: FloatArray, color: Color) {
    withTransform({ scale(scaleX = -1f, scaleY = 1f) }) { drawVLedTwin(bars, color) }
}

fun DrawScope.drawRadialShrink(bars: FloatArray, color: Color) {
    withTransform({ scale(scaleX = 0.85f, scaleY = 0.85f) }) { drawVLedRadial(bars, color) }
}

fun DrawScope.drawSplitMirror(bars: FloatArray, color: Color) {
    withTransform({ scale(scaleX = -1f, scaleY = 1f) }) { drawVLedSplit(bars, color) }
}

fun DrawScope.drawCheckerFlip(bars: FloatArray, color: Color) {
    withTransform({ scale(scaleX = 1f, scaleY = -1f) }) { drawVLedChecker(bars, color) }
}

fun DrawScope.drawTopDownSoft(bars: FloatArray, color: Color) {
    withTransform({ scale(scaleX = 0.95f, scaleY = 0.95f) }) { drawVLedTopDown(bars, color) }
}

fun DrawScope.drawGradientMirror(bars: FloatArray, color: Color) {
    withTransform({ scale(scaleX = -1f, scaleY = 1f) }) { drawVLedGradient(bars, color) }
}

fun DrawScope.drawDotsFlip(bars: FloatArray, color: Color) {
    withTransform({ scale(scaleX = 1f, scaleY = -1f) }) { drawVLedDots(bars, color) }
}
