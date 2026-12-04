package com.parraanimation.parraamp

import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.DrawStyle
import androidx.compose.ui.graphics.drawscope.Fill
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.math.max
import kotlin.math.min

/**
 * Superficie estilo Liquid Glass: tinte translúcido, brillo superior, sombra inferior
 * y un borde luminoso en diagonal. Funciona desde Android 8 (minSdk 26).
 * circle = true para botones redondos; si no, usa cornerRadius.
 */
fun Modifier.liquidGlass(
    tint: Color,
    tintAlpha: Float,
    circle: Boolean = false,
    cornerRadius: Dp = 0.dp,
): Modifier {
    val shape = if (circle) CircleShape else RoundedCornerShape(cornerRadius)
    return this.clip(shape).drawWithCache {
        val w = size.width
        val h = size.height
        val radius = if (circle) 0f else cornerRadius.toPx()
        val rimWidth = 1.dp.toPx()
        val sheen = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.34f), Color.Transparent), 0f, h * 0.55f
        )
        val shade = Brush.verticalGradient(
            listOf(Color.Transparent, Color.Black.copy(alpha = 0.24f)), h * 0.45f, h
        )
        val rim = Brush.linearGradient(
            listOf(Color.White.copy(alpha = 0.80f), Color.White.copy(alpha = 0.06f), Color.White.copy(alpha = 0.38f)),
            start = Offset.Zero,
            end = Offset(w, h),
        )
        onDrawBehind {
            glassLayer(circle, radius, color = tint.copy(alpha = tintAlpha))
            glassLayer(circle, radius, brush = sheen)
            glassLayer(circle, radius, brush = shade)
            glassLayer(circle, radius, brush = rim, inset = rimWidth / 2f, style = Stroke(width = rimWidth))
        }
    }
}

private fun DrawScope.glassLayer(
    circle: Boolean,
    radius: Float,
    color: Color? = null,
    brush: Brush? = null,
    inset: Float = 0f,
    style: DrawStyle = Fill,
) {
    if (circle) {
        val r = min(size.width, size.height) / 2f - inset
        val center = Offset(size.width / 2f, size.height / 2f)
        if (brush != null) {
            drawCircle(brush = brush, radius = r, center = center, style = style)
        } else {
            drawCircle(color = color ?: return, radius = r, center = center, style = style)
        }
    } else {
        val topLeft = Offset(inset, inset)
        val rectSize = Size(size.width - 2 * inset, size.height - 2 * inset)
        val corner = CornerRadius(max(0f, radius - inset))
        if (brush != null) {
            drawRoundRect(brush = brush, topLeft = topLeft, size = rectSize, cornerRadius = corner, style = style)
        } else {
            drawRoundRect(color = color ?: return, topLeft = topLeft, size = rectSize, cornerRadius = corner, style = style)
        }
    }
}
