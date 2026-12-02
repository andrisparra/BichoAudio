package com.parraanimation.parraamp

import android.content.Context
import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.sin
import kotlin.math.max
import kotlin.math.min

/** Opacidad del visualizador (0.45 = 45 %). Más bajo = más discreto. */
const val SPECTRUM_OPACITY = 0.45f

/** Modelos de visualizador. Tocar la línea de calidad del reproductor cambia al siguiente. */
enum class SpectrumStyle(val label: String) {
    SEGMENTS("segments"), BARS("bars"), MIRROR("mirror"), LINE("line"),
    RADIAL("radial"), FLOW("flow"), DOTS("dots"), ORBS("orbs"), RINGS("rings"),
    OFF("off");

    fun next(): SpectrumStyle = entries[(ordinal + 1) % entries.size]
}

class SpectrumSettings(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("visualizer", Context.MODE_PRIVATE)

    var style by mutableStateOf(
        SpectrumStyle.entries.getOrElse(prefs.getInt("style", 0)) { SpectrumStyle.SEGMENTS }
    )
        private set

    fun next(): SpectrumStyle {
        style = style.next()
        prefs.edit().putInt("style", style.ordinal).apply()
        return style
    }
}

// ------------------------------- Color más vivo de la carátula -------------------------------

private val vividCache = HashMap<String, Color>()
private val DefaultVivid = Color(0xFFFCE373)

@Composable
fun rememberVividColor(uri: Uri?): Color {
    val ctx = LocalContext.current
    val target by produceState(DefaultVivid, uri) {
        value = if (uri == null) DefaultVivid else {
            val key = uri.toString()
            vividCache[key] ?: withContext(Dispatchers.Default) {
                vividColorOf(withContext(Dispatchers.IO) { loadArt(ctx, uri, 96) })
            }.also { vividCache[key] = it }
        }
    }
    val animated by animateColorAsState(target, tween(700), label = "vividColor")
    return animated
}

/** Agrupa los píxeles por tono y elige el tono con más color y brillo; lo avivamos un poco. */
private fun vividColorOf(img: ImageBitmap?): Color {
    if (img == null) return DefaultVivid
    var bmp = img.asAndroidBitmap()
    if (bmp.config == Bitmap.Config.HARDWARE) bmp = bmp.copy(Bitmap.Config.ARGB_8888, false) ?: return DefaultVivid
    val small = Bitmap.createScaledBitmap(bmp, 48, 48, true)
    val px = IntArray(48 * 48)
    small.getPixels(px, 0, 48, 0, 0, 48, 48)

    val bins = 24
    val score = FloatArray(bins)
    val sumH = FloatArray(bins)
    val sumS = FloatArray(bins)
    val sumV = FloatArray(bins)
    val cnt = IntArray(bins)
    val hsv = FloatArray(3)
    for (c in px) {
        android.graphics.Color.colorToHSV(c, hsv)
        val s = hsv[1]
        val v = hsv[2]
        if (s < 0.25f || v < 0.25f) continue
        val bin = ((hsv[0] / 360f) * bins).toInt().coerceIn(0, bins - 1)
        score[bin] += s * v
        sumH[bin] += hsv[0]; sumS[bin] += s; sumV[bin] += v
        cnt[bin]++
    }
    var best = -1
    for (i in 0 until bins) if (cnt[i] > 0 && (best < 0 || score[i] > score[best])) best = i
    if (best < 0) return Color(0xFFEDEDED) // carátula en blanco y negro: barras claras
    val h = sumH[best] / cnt[best]
    val s = max(sumS[best] / cnt[best], 0.65f)
    val v = max(sumV[best] / cnt[best], 0.92f)
    return Color(android.graphics.Color.HSVToColor(floatArrayOf(h, min(s, 1f), min(v, 1f))))
}

// ------------------------------- Dibujo -------------------------------

/**
 * Corre al ritmo de la pantalla (60, 90 o 120 Hz): en cada cuadro toma el fotograma de audio que corresponde
 * al instante actual, sube rápido y baja suave. Todo se calcula y dibuja fuera de la recomposición.
 */
@Composable
fun SpectrumView(
    style: SpectrumStyle,
    isPlaying: Boolean,
    color: Color,
    modifier: Modifier = Modifier,
) {
    if (style == SpectrumStyle.OFF) return
    val n = SpectrumTap.BANDS
    val raw = remember { FloatArray(n) }
    val bars = remember { FloatArray(n) }
    val peaks = remember { FloatArray(n) }
    val peakVel = remember { FloatArray(n) }
    val peakHold = remember { FloatArray(n) }
    val path = remember { Path() }
    var tick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(isPlaying) {
        var last = 0L
        while (true) {
            val now = androidx.compose.runtime.withFrameNanos { it }
            val dt = if (last == 0L) 1f / 60f else ((now - last) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            last = now
            SpectrumTap.heartbeat()
            val has = isPlaying && SpectrumTap.sample(raw, true)
            if (!has) java.util.Arrays.fill(raw, 0f)
            val attack = 1f - exp(-dt * 30f)
            val release = 1f - exp(-dt * 8f)
            var energy = 0f
            for (i in 0 until n) {
                val t = raw[i]
                var b = bars[i]
                b += (t - b) * (if (t > b) attack else release)
                bars[i] = b
                if (b >= peaks[i]) {
                    peaks[i] = b; peakHold[i] = 0.15f; peakVel[i] = 0f
                } else if (peakHold[i] > 0f) {
                    peakHold[i] -= dt
                } else {
                    peakVel[i] += 2.4f * dt
                    peaks[i] = max(b, peaks[i] - peakVel[i] * dt)
                }
                energy += b + peaks[i]
            }
            tick = now
            if (!isPlaying && energy < 0.01f) break // ya está en calma: se deja de dibujar y de gastar batería
        }
    }

    Canvas(modifier) {
        @Suppress("UNUSED_VARIABLE") val redraw = tick // leerlo aquí hace que solo se redibuje, sin recomponer
        when (style) {
            SpectrumStyle.SEGMENTS -> drawSegments(bars, peaks, color)
            SpectrumStyle.BARS -> drawBars(bars, peaks, color)
            SpectrumStyle.MIRROR -> drawMirror(bars, peaks, color)
            SpectrumStyle.LINE -> drawSpectrumLine(bars, path, color)
            SpectrumStyle.RADIAL -> drawRadial(bars, peaks, color)
            SpectrumStyle.FLOW -> drawFlow(bars, color)
            SpectrumStyle.DOTS -> drawDots(bars, color)
            SpectrumStyle.ORBS -> drawOrbs(bars, color)
            SpectrumStyle.RINGS -> drawRings(bars, color)
            SpectrumStyle.OFF -> Unit
        }
    }
}

private fun DrawScope.drawSegments(bars: FloatArray, peaks: FloatArray, color: Color) {
    val n = bars.size
    val gap = 3.dp.toPx()
    val barW = (size.width - gap * (n - 1)) / n
    val segH = 7.dp.toPx()
    val segGap = 2.dp.toPx()
    val pitch = segH + segGap
    val segs = (size.height / pitch).toInt().coerceAtLeast(1)
    val capColor = lerp(color, Color.White, 0.7f)
    for (i in 0 until n) {
        val x = i * (barW + gap)
        val level = bars[i] * segs
        val lit = level.toInt().coerceAtMost(segs)
        for (s in 0 until lit) {
            val y = size.height - (s + 1) * pitch + segGap
            drawRect(color.copy(alpha = 0.45f + 0.35f * s / segs), Offset(x, y), Size(barW, segH))
        }
        val frac = level - lit
        if (lit < segs && frac > 0.02f) { // el segmento de arriba se enciende poco a poco: movimiento suave a 120 Hz
            val y = size.height - (lit + 1) * pitch + segGap
            drawRect(color.copy(alpha = (0.45f + 0.35f * lit / segs) * frac), Offset(x, y), Size(barW, segH))
        }
        if (peaks[i] > 0.03f) {
            val ps = (peaks[i] * segs).toInt().coerceIn(0, segs - 1)
            val y = size.height - (ps + 1) * pitch + segGap
            drawRect(capColor.copy(alpha = 0.95f), Offset(x, y), Size(barW, segH))
        }
    }
}

private fun DrawScope.drawBars(bars: FloatArray, peaks: FloatArray, color: Color) {
    val n = bars.size
    val gap = 4.dp.toPx()
    val barW = (size.width - gap * (n - 1)) / n
    val r = CornerRadius(barW / 2f)
    val brush = Brush.verticalGradient(
        listOf(color.copy(alpha = 0.95f), color.copy(alpha = 0.25f)),
        startY = 0f, endY = size.height
    )
    for (i in 0 until n) {
        val x = i * (barW + gap)
        val h = bars[i] * size.height
        if (h > 1f) drawRoundRect(brush, Offset(x, size.height - h), Size(barW, h), r)
        if (peaks[i] > 0.03f) {
            val y = size.height - peaks[i] * size.height - barW
            drawRoundRect(lerp(color, Color.White, 0.7f), Offset(x, y), Size(barW, barW * 0.7f), r)
        }
    }
}

private fun DrawScope.drawMirror(bars: FloatArray, peaks: FloatArray, color: Color) {
    val n = bars.size
    val gap = 4.dp.toPx()
    val barW = (size.width - gap * (n - 1)) / n
    val r = CornerRadius(barW / 2f)
    val mid = size.height / 2f
    for (i in 0 until n) {
        val x = i * (barW + gap)
        val h = bars[i] * mid
        if (h > 1f) {
            drawRoundRect(color.copy(alpha = 0.9f), Offset(x, mid - h), Size(barW, h), r)
            drawRoundRect(color.copy(alpha = 0.40f), Offset(x, mid), Size(barW, h), r)
        }
        if (peaks[i] > 0.03f) {
            val py = peaks[i] * mid
            drawRect(lerp(color, Color.White, 0.7f), Offset(x, mid - py - 2.dp.toPx()), Size(barW, 2.dp.toPx()))
        }
    }
}

private fun DrawScope.drawSpectrumLine(bars: FloatArray, path: Path, color: Color) {
    val n = bars.size
    val stepX = size.width / (n - 1)
    fun xAt(i: Int) = i * stepX
    fun yAt(i: Int) = size.height - bars[i] * size.height * 0.95f
    path.reset()
    path.moveTo(xAt(0), yAt(0))
    for (i in 1 until n) {
        val mx = (xAt(i - 1) + xAt(i)) / 2f
        val my = (yAt(i - 1) + yAt(i)) / 2f
        path.quadraticBezierTo(xAt(i - 1), yAt(i - 1), mx, my)
    }
    path.lineTo(xAt(n - 1), yAt(n - 1))
    // relleno
    val fill = Path().apply {
        addPath(path)
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        close()
    }
    drawPath(fill, Brush.verticalGradient(listOf(color.copy(alpha = 0.40f), Color.Transparent), 0f, size.height))
    drawPath(path, color.copy(alpha = 0.95f), style = Stroke(width = 2.5.dp.toPx(), cap = StrokeCap.Round))
}

// ------------------------- Visualizadores nuevos -------------------------

/** Barras en semicírculo que nacen alrededor del centro inferior, como un radar de música. */
private fun DrawScope.drawRadial(bars: FloatArray, peaks: FloatArray, color: Color) {
    val n = bars.size
    val cx = size.width / 2f
    val cy = size.height * 0.88f
    val r0 = size.width * 0.16f
    val maxLen = size.width * 0.34f
    val stroke = (size.width / n * 0.55f).coerceIn(3.dp.toPx(), 9.dp.toPx())
    for (i in 0 until n) {
        val ang = PI.toFloat() + (i.toFloat() / (n - 1)) * PI.toFloat()
        val dx = cos(ang)
        val dy = sin(ang)
        val len = r0 + bars[i] * maxLen
        drawLine(
            color.copy(alpha = 0.45f + 0.5f * bars[i]),
            Offset(cx + dx * r0, cy + dy * r0),
            Offset(cx + dx * len, cy + dy * len),
            strokeWidth = stroke,
            cap = StrokeCap.Round,
        )
        if (peaks[i] > 0.03f) {
            val pr = r0 + peaks[i] * maxLen + stroke
            drawCircle(lerp(color, Color.White, 0.7f), radius = stroke * 0.45f,
                center = Offset(cx + dx * pr, cy + dy * pr))
        }
    }
}

/** Tres capas de agua que ondulan a la vez: el sonido se ve como un líquido que fluye. */
private fun DrawScope.drawFlow(bars: FloatArray, color: Color) {
    val t = (System.nanoTime() / 1_000_000_000.0).toFloat()
    val steps = bars.size - 1
    for (layer in 0 until 3) {
        val baseY = size.height * (0.62f + 0.12f * layer)
        val k = 1f - 0.25f * layer
        val path = Path()
        path.moveTo(0f, size.height)
        for (i in 0..steps) {
            val x = size.width * i / steps
            val wave = sin(i * 0.42f + t * (1.6f + layer * 0.7f) + layer * 1.3f) * 0.035f
            val lift = (bars[i] * 0.85f + wave) * size.height * 0.5f * k
            path.lineTo(x, baseY - lift)
        }
        path.lineTo(size.width, size.height)
        path.close()
        drawPath(path, color.copy(alpha = 0.22f + 0.16f * (2 - layer) / 2f))
    }
}

/** Matriz de puntos que se encienden en columnas, como un ecualizador de LED. */
private fun DrawScope.drawDots(bars: FloatArray, color: Color) {
    val cols = bars.size
    val rows = 12
    val cellW = size.width / cols
    val cellH = size.height / rows
    val r = min(cellW, cellH) * 0.30f
    for (c in 0 until cols) {
        val lit = bars[c] * rows
        val x = cellW * (c + 0.5f)
        for (row in 0 until rows) {
            val on = lit > row + 0.5f
            val y = size.height - cellH * (row + 0.5f)
            val tint = if (on) lerp(color, Color.White, row.toFloat() / rows * 0.6f) else color
            drawCircle(tint.copy(alpha = if (on) 0.95f else 0.10f), radius = r, center = Offset(x, y))
        }
    }
}

/** Esferas de luz que suben y bajan por banda, con halo suave alrededor. */
private fun DrawScope.drawOrbs(bars: FloatArray, color: Color) {
    val n = bars.size
    val cellW = size.width / n
    for (i in 0 until n) {
        val e = bars[i]
        val x = cellW * (i + 0.5f)
        val y = size.height - e * size.height * 0.85f - cellW * 0.5f
        val r = cellW * (0.45f + e * 0.9f)
        val halo = Brush.radialGradient(
            colors = listOf(color.copy(alpha = 0.55f * e + 0.08f), Color.Transparent),
            center = Offset(x, y),
            radius = r * 3.2f,
        )
        drawCircle(halo, radius = r * 3.2f, center = Offset(x, y))
        drawCircle(color.copy(alpha = 0.35f + 0.6f * e), radius = r, center = Offset(x, y))
        drawCircle(Color.White.copy(alpha = 0.5f * e), radius = r * 0.35f,
            center = Offset(x - r * 0.3f, y - r * 0.3f))
    }
}

/** Anillos que se expanden desde el centro inferior; los graves los hacen crecer más rápido. */
private fun DrawScope.drawRings(bars: FloatArray, color: Color) {
    var low = 0f
    for (i in 0 until 6) low += bars[i]
    low /= 6f
    val t = (System.nanoTime() / 1_000_000_000.0).toFloat()
    val cx = size.width / 2f
    val cy = size.height * 0.95f
    val maxR = size.width * 0.8f
    for (k in 0 until 6) {
        val p = ((t * (0.35f + low * 0.9f)) + k / 6f) % 1f
        val r = maxR * p
        val a = (1f - p) * (0.25f + 0.6f * low)
        drawCircle(
            color.copy(alpha = a.coerceIn(0f, 1f)),
            radius = r.coerceAtLeast(1f),
            center = Offset(cx, cy),
            style = Stroke(width = (2f + low * 7f).dp.toPx()),
        )
    }
}
