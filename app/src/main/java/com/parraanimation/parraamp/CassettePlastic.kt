package com.parraanimation.parraamp

// Dibujo realista del casete del carrusel 3 (como la referencia 68691.jpg):
// plástico gris oscuro opaco con grano, tornillos, etiqueta con bordes cortados,
// pastilla central con carretes visibles por dentro y cinta que se gasta con la canción.

import androidx.compose.foundation.shape.GenericShape
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageShader
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

// ---------- Textura de plástico (se genera una sola vez) ----------

internal val CassettePlasticBrush: ShaderBrush by lazy {
    val s = 128
    val px = IntArray(s * s)
    val rnd = java.util.Random(11)
    for (i in px.indices) {
        var v = 70 + rnd.nextInt(120)
        if (rnd.nextInt(60) == 0) v = (v + 70).coerceAtMost(255) // motas claras
        if (rnd.nextInt(90) == 0) v = (v - 55).coerceAtLeast(0)  // poros oscuros
        px[i] = (0xFF shl 24) or (v shl 16) or (v shl 8) or v
    }
    val bmp = android.graphics.Bitmap.createBitmap(px, s, s, android.graphics.Bitmap.Config.ARGB_8888)
    ShaderBrush(ImageShader(bmp.asImageBitmap(), TileMode.Repeated, TileMode.Repeated))
}

private val CassLetterPaint by lazy {
    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(215, 255, 255, 255)
        typeface = android.graphics.Typeface.create(
            android.graphics.Typeface.SANS_SERIF, android.graphics.Typeface.BOLD
        )
    }
}

private val CassMadePaint by lazy {
    android.graphics.Paint(android.graphics.Paint.ANTI_ALIAS_FLAG).apply {
        color = android.graphics.Color.argb(60, 255, 255, 255)
        letterSpacing = 0.12f
    }
}

// ---------- Forma de la etiqueta (esquinas superiores redondas, inferiores cortadas) ----------

private fun Path.cassLabelOutline(l: Float, t: Float, r: Float, b: Float, c: Float, ch: Float) {
    moveTo(l + c, t)
    lineTo(r - c, t); quadraticBezierTo(r, t, r, t + c)
    lineTo(r, b - ch); lineTo(r - ch, b)
    lineTo(l + ch, b); lineTo(l, b - ch)
    lineTo(l, t + c); quadraticBezierTo(l, t, l + c, t)
    close()
}

/** Para recortar la carátula con la misma forma de la etiqueta. */
internal val CassetteLabelShape = GenericShape { size, _ ->
    cassLabelOutline(0f, 0f, size.width, size.height, size.width * 0.04f, size.width * 0.056f)
}

// ---------- 1) Carcasa, parte inferior, tornillos y desgaste (estático) ----------

internal fun DrawScope.drawCassetteBody(wear: FloatArray) {
    val w = size.width
    val h = size.height
    val r = CornerRadius(w * 0.03f)

    // Plástico: degradado + grano + brillo arriba y sombra abajo
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF7B7B7E), Color(0xFF4A4A4D))),
        size = Size(w, h), cornerRadius = r
    )
    drawRoundRect(brush = CassettePlasticBrush, size = Size(w, h), cornerRadius = r, alpha = 0.13f)
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.16f), Color.Transparent, Color.Black.copy(alpha = 0.22f))
        ),
        size = Size(w, h), cornerRadius = r
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.20f), size = Size(w, h),
        cornerRadius = r, style = Stroke(w * 0.004f)
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.35f),
        topLeft = Offset(w * 0.006f, w * 0.006f),
        size = Size(w - w * 0.012f, h - w * 0.012f),
        cornerRadius = r, style = Stroke(w * 0.003f)
    )

    // Parte inferior en trapecio
    val trap = Path().apply {
        moveTo(w * 0.19f, h * 0.755f); lineTo(w * 0.81f, h * 0.755f)
        lineTo(w * 0.845f, h * 0.995f); lineTo(w * 0.155f, h * 0.995f)
        close()
    }
    drawPath(
        trap,
        Brush.verticalGradient(listOf(Color(0xFF6B6B6F), Color(0xFF4E4E51)), startY = h * 0.755f, endY = h)
    )
    drawPath(trap, Color.Black.copy(alpha = 0.45f), style = Stroke(w * 0.004f))

    // Dos orificios grandes y dos cuadrados pequeños
    val holeY = h * 0.925f
    for (x in listOf(0.263f, 0.740f)) {
        val c = Offset(w * x, holeY)
        drawCircle(Color(0xFF101011), w * 0.024f, c)
        drawCircle(Color.White.copy(alpha = 0.18f), w * 0.024f, c, style = Stroke(w * 0.003f))
    }
    for (x in listOf(0.364f, 0.637f)) {
        drawRoundRect(
            Color(0xFF101011),
            topLeft = Offset(w * x - w * 0.011f, holeY - w * 0.017f),
            size = Size(w * 0.022f, w * 0.026f),
            cornerRadius = CornerRadius(w * 0.003f)
        )
    }
    // Aros de las esquinas inferiores
    for (x in listOf(0.103f, 0.895f)) {
        val c = Offset(w * x, h * 0.915f)
        drawCircle(Color.Black.copy(alpha = 0.35f), w * 0.029f, Offset(c.x, c.y + w * 0.003f))
        drawCircle(Color(0xFF58585B), w * 0.028f, c)
        drawCircle(Color.Black.copy(alpha = 0.5f), w * 0.028f, c, style = Stroke(w * 0.003f))
        drawCircle(Color(0xFF3F3F42), w * 0.015f, c)
        drawCircle(Color.White.copy(alpha = 0.15f), w * 0.015f, c, style = Stroke(w * 0.002f))
    }
    // Texto pequeño "MADE IN..."
    CassMadePaint.textSize = w * 0.022f
    drawContext.canvas.nativeCanvas.drawText("MADE IN...", w * 0.70f, h * 0.84f, CassMadePaint)

    // Tornillos
    val sr = w * 0.016f
    cassScrew(w * 0.030f, h * 0.052f, sr, 20f)
    cassScrew(w * 0.970f, h * 0.052f, sr, 65f)
    cassScrew(w * 0.026f, h * 0.955f, sr, 40f)
    cassScrew(w * 0.974f, h * 0.955f, sr, 10f)
    cassScrew(w * 0.500f, h * 0.830f, w * 0.014f, 30f)

    // Desgaste leve: rayones finos y manchas de uso
    var wi = 0
    fun nxt(): Float = wear[(wi++) % wear.size]
    repeat(6) {
        val x0 = w * (0.08f + nxt() * 0.84f)
        val y0 = h * (0.05f + nxt() * 0.9f)
        val ang = nxt() * 3.14f
        val len = w * (0.04f + nxt() * 0.12f)
        drawLine(
            Color.White.copy(alpha = 0.15f), Offset(x0, y0),
            Offset(x0 + cos(ang) * len, y0 + sin(ang) * len), w * 0.0015f
        )
    }
}

private fun DrawScope.cassScrew(cx: Float, cy: Float, r: Float, angle: Float) {
    val c = Offset(cx, cy)
    drawCircle(Color.Black.copy(alpha = 0.35f), r * 1.1f, Offset(cx, cy + r * 0.15f))
    drawCircle(
        brush = Brush.radialGradient(
            listOf(Color(0xFF909094), Color(0xFF38383B)),
            center = Offset(cx - r * 0.3f, cy - r * 0.3f), radius = r * 1.5f
        ),
        radius = r, center = c
    )
    drawCircle(Color.Black.copy(alpha = 0.6f), r, c, style = Stroke(r * 0.18f))
    rotate(angle, c) {
        drawLine(Color(0xFF1C1C1E), Offset(cx - r * 0.6f, cy), Offset(cx + r * 0.6f, cy), r * 0.22f)
        drawLine(Color(0xFF1C1C1E), Offset(cx, cy - r * 0.6f), Offset(cx, cy + r * 0.6f), r * 0.22f)
    }
}

// ---------- 2) Encima de la carátula: etiqueta, letra A, pastilla y ventana (estático) ----------

internal fun DrawScope.drawCassetteFront() {
    val w = size.width
    val h = size.height

    // Brillo y viñeta de la etiqueta, recortados con su forma
    val l = w * 0.057f
    val r = w * 0.947f
    val t = h * 0.082f
    val b = h * 0.730f
    val label = Path().apply { cassLabelOutline(l, t, r, b, w * 0.035f, w * 0.05f) }
    clipPath(label) {
        drawRect(
            brush = Brush.radialGradient(
                listOf(Color.Transparent, Color.Black.copy(alpha = 0.28f)),
                center = Offset(w * 0.5f, h * 0.40f), radius = w * 0.6f
            ),
            topLeft = Offset(l, t), size = Size(r - l, b - t)
        )
        drawRect(
            brush = Brush.verticalGradient(
                listOf(Color.White.copy(alpha = 0.10f), Color.Transparent),
                startY = t, endY = t + (b - t) * 0.5f
            ),
            topLeft = Offset(l, t), size = Size(r - l, b - t)
        )
    }
    drawPath(label, Color.Black.copy(alpha = 0.55f), style = Stroke(w * 0.004f))

    // Letra de la cara
    CassLetterPaint.textSize = h * 0.15f
    CassLetterPaint.setShadowLayer(h * 0.01f, 0f, h * 0.006f, android.graphics.Color.argb(170, 0, 0, 0))
    drawContext.canvas.nativeCanvas.drawText("A", w * 0.095f, h * 0.515f, CassLetterPaint)

    // Pastilla central
    val pl = w * 0.216f
    val pr = w * 0.790f
    val pt = h * 0.338f
    val pb = h * 0.572f
    val rad = CornerRadius((pb - pt) / 2f)
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.40f),
        topLeft = Offset(pl, pt + h * 0.014f), size = Size(pr - pl, pb - pt), cornerRadius = rad
    )
    drawRoundRect(
        brush = Brush.verticalGradient(listOf(Color(0xFF727276), Color(0xFF3B3B3E)), startY = pt, endY = pb),
        topLeft = Offset(pl, pt), size = Size(pr - pl, pb - pt), cornerRadius = rad
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.6f),
        topLeft = Offset(pl, pt), size = Size(pr - pl, pb - pt), cornerRadius = rad,
        style = Stroke(w * 0.004f)
    )
    drawRoundRect(
        color = Color.White.copy(alpha = 0.18f),
        topLeft = Offset(pl + w * 0.003f, pt + w * 0.003f),
        size = Size(pr - pl - w * 0.006f, pb - pt - w * 0.006f), cornerRadius = rad,
        style = Stroke(w * 0.002f)
    )

    // Ventana central de la cinta
    val cl = w * 0.387f
    val cr = w * 0.613f
    val ct = pt + (pb - pt) * 0.07f
    val cb = pb - (pb - pt) * 0.07f
    val cy = (ct + cb) / 2f
    drawRoundRect(
        brush = Brush.verticalGradient(
            listOf(Color(0xFF1A1411), Color(0xFF34271F), Color(0xFF1A1411)), startY = ct, endY = cb
        ),
        topLeft = Offset(cl, ct), size = Size(cr - cl, cb - ct), cornerRadius = CornerRadius(w * 0.006f)
    )
    drawLine(Color(0xFF5B473A), Offset(cl, cy), Offset(cr, cy), (cb - ct) * 0.30f)
    val n = 16
    val tickH = (cb - ct) * 0.55f
    for (i in 1 until n) {
        val x = cl + (cr - cl) * i / n
        drawLine(Color.White.copy(alpha = 0.18f), Offset(x, cy - tickH / 2), Offset(x, cy + tickH / 2), w * 0.0018f)
    }
    drawRect(
        brush = Brush.verticalGradient(
            listOf(Color.White.copy(alpha = 0.12f), Color.Transparent), startY = ct, endY = cy
        ),
        topLeft = Offset(cl, ct), size = Size(cr - cl, (cb - ct) / 2f)
    )
    drawRoundRect(
        color = Color.Black.copy(alpha = 0.7f),
        topLeft = Offset(cl, ct), size = Size(cr - cl, cb - ct),
        cornerRadius = CornerRadius(w * 0.006f), style = Stroke(w * 0.003f)
    )
}

// ---------- 3) Carretes: cinta enrollada que se gasta y núcleo dentado que gira ----------

/** p = avance de la canción (0..1). El carrete izquierdo se vacía y el derecho se llena. */
internal fun DrawScope.drawCassetteReels(p: Float, spinDeg: Float) {
    val w = size.width
    val h = size.height
    val cy = h * 0.455f
    val openR = w * 0.066f
    val hubR = openR * 0.56f
    val pp = p.coerceIn(0f, 1f)
    cassReel(w * 0.287f, cy, openR, hubR, 1f - pp, spinDeg)
    cassReel(w * 0.713f, cy, openR, hubR, pp, spinDeg)
}

private fun DrawScope.cassReel(
    cx: Float, cy: Float, openR: Float, hubR: Float, frac: Float, spinDeg: Float
) {
    val c = Offset(cx, cy)
    drawCircle(Color(0xFF0B0B0C), openR, c)

    // La cinta ocupa área proporcional a lo que queda: el radio crece con la raíz
    val minR = hubR * 1.03f
    val maxR = openR * 0.97f
    val tapeR = sqrt(minR * minR + (maxR * maxR - minR * minR) * frac.coerceIn(0f, 1f))
    drawCircle(
        brush = Brush.radialGradient(listOf(Color(0xFF3D2E26), Color(0xFF221812)), center = c, radius = tapeR),
        radius = tapeR, center = c
    )
    for (i in 1..3) {
        val rr = hubR + (tapeR - hubR) * i / 4f
        drawCircle(Color.Black.copy(alpha = 0.25f), rr, c, style = Stroke(openR * 0.015f))
    }

    // Núcleo dentado que gira
    rotate(spinDeg, c) {
        drawCircle(Color(0xFFABABAF), hubR, c)
        drawCircle(Color(0xFF0E0E0F), hubR * 0.66f, c)
        for (k in 0 until 6) {
            rotate(k * 60f, c) {
                drawRoundRect(
                    color = Color(0xFFABABAF),
                    topLeft = Offset(cx - hubR * 0.07f, cy - hubR * 0.68f),
                    size = Size(hubR * 0.14f, hubR * 0.30f),
                    cornerRadius = CornerRadius(hubR * 0.03f)
                )
            }
        }
        for (k in 0 until 12) {
            rotate(k * 30f, c) {
                drawRect(
                    Color(0xFF3A3A3D),
                    Offset(cx - hubR * 0.06f, cy - hubR),
                    Size(hubR * 0.12f, hubR * 0.10f)
                )
            }
        }
    }
    // Borde de la abertura
    drawCircle(Color(0xFF2B2B2E), openR, c, style = Stroke(openR * 0.12f))
    drawCircle(Color.White.copy(alpha = 0.10f), openR * 0.94f, c, style = Stroke(openR * 0.02f))
}
