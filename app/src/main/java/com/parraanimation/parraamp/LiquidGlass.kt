package com.parraanimation.parraamp

import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.unit.dp

/**
 * Superficie estilo Liquid Glass: tinte translúcido, brillo superior, sombra inferior
 * y un borde luminoso en diagonal. Funciona desde Android 8 (minSdk 26).
 */
fun Modifier.liquidGlass(tint: Color, shape: Shape, tintAlpha: Float): Modifier =
    this.clip(shape).drawWithCache {
        val outline = shape.createOutline(size, layoutDirection, this)
        val sheen = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.34f), Color.Transparent),
            0f, size.height * 0.55f
        )
        val shade = Brush.verticalGradient(
            listOf(Color.Transparent, Color.Black.copy(alpha = 0.24f)),
            size.height * 0.45f, size.height
        )
        val rim = Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.80f), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.38f)),
            start = Offset.Zero,
            end = Offset(size.width, size.height)
        )
        val rimWidth = 1.dp.toPx()
        onDrawBehind {
            drawOutline(outline, tint.copy(alpha = tintAlpha))
            drawOutline(outline, sheen)
            drawOutline(outline, shade)
            drawOutline(outline, rim, style = Stroke(width = rimWidth))
        }
    }
