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
enum class SpectrumStyle(val label: String, val full: Boolean = false) {
    LINE("line"), FLOW("flow"), ORBS("orbs"),
    MIRROR("mirror"), GLOW("glow"), RADIAL("radial"), LED("led"), RINGS("rings"),
    THIN("thin"), DOTS("dots"),
    PULSE_CORE("pulse", true), STARFIELD("starfield", true), AURORA("aurora", true),
    EMBERS("embers", true), TUNNEL("tunnel", true), HEX_GRID("hex", true),
    VINYL_WAVE("vinyl", true), NEON_GRID("neon", true), LIGHT_BEAMS("beams", true),
    CONFETTI("confetti", true),
    SPLIT_BARS("split"), BUBBLES("bubbles"), RIBBONS("ribbons"), PIXEL_BARS("pixels"),
    STRINGS("strings"), SQUARES_RAIN("squares"), ARC_RINGS("arcs"), SAW_TOOTH("saw"),
    WATER_DROPS("drops"), CHROME_BARS("chrome"),
    OFF("off");

    fun next(): SpectrumStyle = entries[(ordinal + 1) % entries.size]
}

class SpectrumSettings(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("visualizer", Context.MODE_PRIVATE)

    var style by mutableStateOf(
        SpectrumStyle.entries.firstOrNull { it.name == prefs.getString("style", "") } ?: SpectrumStyle.LINE
    )
        private set

    fun next(): SpectrumStyle {
        style = style.next()
        prefs.edit().putString("style", style.name).apply()
        return style
    }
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
            SpectrumStyle.LINE -> drawSpectrumLine(bars, path, color)
            SpectrumStyle.FLOW -> drawFlow(bars, color)
            SpectrumStyle.ORBS -> drawOrbs(bars, color)
            SpectrumStyle.MIRROR -> drawMirror(bars, color)
            SpectrumStyle.GLOW -> drawGlow(bars, path, color)
            SpectrumStyle.RADIAL -> drawRadial(bars, color)
            SpectrumStyle.LED -> drawLed(bars, color)
            SpectrumStyle.RINGS -> drawRings(bars, color)
            SpectrumStyle.THIN -> drawThin(bars, color)
            SpectrumStyle.DOTS -> drawDots(bars, color)
            SpectrumStyle.PULSE_CORE -> drawPulseCore(bars, color)
            SpectrumStyle.STARFIELD -> drawStarfield(bars, color)
            SpectrumStyle.AURORA -> drawAurora(bars, color)
            SpectrumStyle.EMBERS -> drawEmbers(bars, color)
            SpectrumStyle.TUNNEL -> drawTunnel(bars, color)
            SpectrumStyle.HEX_GRID -> drawHexGrid(bars, color)
            SpectrumStyle.VINYL_WAVE -> drawVinylWave(bars, color)
            SpectrumStyle.NEON_GRID -> drawNeonGrid(bars, color)
            SpectrumStyle.LIGHT_BEAMS -> drawLightBeams(bars, color)
            SpectrumStyle.CONFETTI -> drawConfetti(bars, color)
            SpectrumStyle.SPLIT_BARS -> drawSplitBars(bars, color)
            SpectrumStyle.BUBBLES -> drawBubbles(bars, color)
            SpectrumStyle.RIBBONS -> drawRibbons(bars, color)
            SpectrumStyle.PIXEL_BARS -> drawPixelBars(bars, color)
            SpectrumStyle.STRINGS -> drawStrings(bars, color)
            SpectrumStyle.SQUARES_RAIN -> drawSquaresRain(bars, color)
            SpectrumStyle.ARC_RINGS -> drawArcRings(bars, color)
            SpectrumStyle.SAW_TOOTH -> drawSawTooth(bars, color)
            SpectrumStyle.WATER_DROPS -> drawWaterDrops(bars, color)
            SpectrumStyle.CHROME_BARS -> drawChromeBars(bars, color)
            SpectrumStyle.OFF -> Unit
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

/** Espejo: barras que crecen desde una línea central hacia arriba y abajo, con degradado. */
private fun DrawScope.drawMirror(bars: FloatArray, color: Color) {
    val n = bars.size
    val slot = size.width / n
    val bw = slot * 0.6f
    val mid = size.height * 0.62f
    val rad = CornerRadius(bw / 2f, bw / 2f)
    for (i in 0 until n) {
        val v = bars[i].coerceIn(0f, 1f)
        val h = max(bw * 0.5f, v * size.height * 0.5f)
        val x = i * slot + (slot - bw) / 2f
        val brush = Brush.verticalGradient(
            listOf(color.copy(alpha = 0.15f + 0.8f * v), color.copy(alpha = 0.05f)),
            mid - h, mid + h
        )
        drawRoundRect(brush, Offset(x, mid - h), Size(bw, h * 2f), rad)
    }
}

/** Onda con halo: una curva suave de color con núcleo blanco brillante. */
private fun DrawScope.drawGlow(bars: FloatArray, path: Path, color: Color) {
    val n = bars.size
    val step = size.width / (n - 1)
    fun xAt(i: Int) = i * step
    fun yAt(i: Int) = size.height * 0.92f - bars[i].coerceIn(0f, 1f) * size.height * 0.8f
    path.reset()
    path.moveTo(xAt(0), yAt(0))
    for (i in 1 until n) {
        val mx = (xAt(i - 1) + xAt(i)) / 2f
        val my = (yAt(i - 1) + yAt(i)) / 2f
        path.quadraticBezierTo(xAt(i - 1), yAt(i - 1), mx, my)
    }
    path.lineTo(xAt(n - 1), yAt(n - 1))
    drawPath(path, color.copy(alpha = 0.22f), style = Stroke(width = 12.dp.toPx(), cap = StrokeCap.Round))
    drawPath(path, color.copy(alpha = 0.6f), style = Stroke(width = 4.dp.toPx(), cap = StrokeCap.Round))
    drawPath(path, Color.White.copy(alpha = 0.85f), style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round))
}

/** Barras radiales en semicírculo, con centro en el borde inferior. */
private fun DrawScope.drawRadial(bars: FloatArray, color: Color) {
    val cx = size.width / 2f
    val cy = size.height * 0.95f
    val r0 = min(size.width * 0.22f, size.height * 0.45f)
    val rMax = min(size.width * 0.5f, size.height * 0.95f)
    val n = bars.size
    val thick = size.width / n * 0.55f
    for (i in 0 until n) {
        val a = PI.toFloat() * (1f + (i + 0.5f) / n)
        val v = bars[i].coerceIn(0f, 1f)
        val r1 = r0 + (rMax - r0) * v
        val c = cos(a)
        val s = sin(a)
        drawLine(
            color.copy(alpha = 0.3f + 0.65f * v),
            Offset(cx + c * r0, cy + s * r0),
            Offset(cx + c * r1, cy + s * r1),
            strokeWidth = thick,
            cap = StrokeCap.Round
        )
    }
}

/** Ecualizador de LED: columnas de celdas que se encienden de abajo hacia arriba. */
private fun DrawScope.drawLed(bars: FloatArray, color: Color) {
    val n = bars.size
    val rows = 14
    val cw = size.width / n
    val ch = size.height / rows
    val gx = cw * 0.2f
    val gy = ch * 0.22f
    for (i in 0 until n) {
        val lit = (bars[i].coerceIn(0f, 1f) * rows).toInt()
        for (r in 0 until rows) {
            val on = r < lit
            val y = size.height - (r + 1) * ch
            val alpha = if (on) 0.3f + 0.65f * (r + 1f) / rows else 0.07f
            drawRoundRect(
                color.copy(alpha = alpha),
                Offset(i * cw + gx / 2f, y + gy / 2f),
                Size(cw - gx, ch - gy),
                CornerRadius(cw * 0.15f, cw * 0.15f)
            )
        }
    }
}

/** Anillos que se expanden desde el centro inferior; los graves los hacen crecer más. */
private fun DrawScope.drawRings(bars: FloatArray, color: Color) {
    val cx = size.width / 2f
    val cy = size.height * 0.9f
    val rings = 5
    val group = bars.size / rings
    for (k in 0 until rings) {
        var sum = 0f
        for (j in k * group until (k + 1) * group) sum += bars[j]
        val e = (sum / group).coerceIn(0f, 1f)
        val r = size.width * 0.12f * (k + 1) + e * size.width * 0.12f
        drawCircle(
            color.copy(alpha = 0.2f + 0.6f * e),
            radius = r,
            center = Offset(cx, cy),
            style = Stroke(width = (2f + 6f * e).dp.toPx())
        )
    }
}

/** Líneas finas y translúcidas: un trazo por banda, sin relleno, muy discreto. */
private fun DrawScope.drawThin(bars: FloatArray, color: Color) {
    val n = bars.size
    val slot = size.width / n
    val base = size.height * 0.95f
    val w = 2.dp.toPx()
    for (i in 0 until n) {
        val v = bars[i].coerceIn(0f, 1f)
        val x = slot * (i + 0.5f)
        drawLine(
            color.copy(alpha = 0.18f + 0.6f * v),
            Offset(x, base),
            Offset(x, base - max(w, v * size.height * 0.8f)),
            strokeWidth = w,
            cap = StrokeCap.Round
        )
    }
}

/** Puntos sueltos que se encienden con el volumen de cada banda; el más alto queda más brillante. */
private fun DrawScope.drawDots(bars: FloatArray, color: Color) {
    val n = bars.size
    val rows = 8
    val cw = size.width / n
    val ch = size.height / rows
    val r = min(cw, ch) * 0.22f
    for (i in 0 until n) {
        val lit = (bars[i].coerceIn(0f, 1f) * rows).toInt()
        for (k in 0 until rows) {
            val on = k < lit
            val cx = cw * (i + 0.5f)
            val cy = size.height - ch * (k + 0.5f)
            drawCircle(
                color.copy(alpha = if (on) 0.25f + 0.7f * (k + 1f) / rows else 0.06f),
                radius = r,
                center = Offset(cx, cy)
            )
        }
    }
}

// ------------------------- 20 visualizadores nuevos (10 a pantalla completa) -------------------------

private fun specT(): Float = (System.nanoTime() / 1_000_000_000.0).toFloat()
private fun specAvg(b: FloatArray): Float = b.average().toFloat()
private fun specBass(b: FloatArray): Float = (b[0] + b[1] + b[2] + b[3]) / 4f

/** Círculos concéntricos que laten con los graves. */
private fun DrawScope.drawPulseCore(bars: FloatArray, color: Color) {
    val bass = specBass(bars)
    val c = Offset(size.width / 2f, size.height / 2f)
    val base = minOf(size.width, size.height) * 0.10f
    for (k in 0 until 9) {
        val r = base * (1f + k * 0.55f) * (1f + bass * 0.7f)
        drawCircle(color.copy(alpha = (0.55f - k * 0.05f).coerceAtLeast(0.04f)), radius = r, center = c,
            style = Stroke(width = (2f + bass * 6f).dp.toPx()))
    }
}

/** Estrellas que salen del centro; la energía las acelera. */
private fun DrawScope.drawStarfield(bars: FloatArray, color: Color) {
    val t = specT()
    val c = Offset(size.width / 2f, size.height / 2f)
    val speed = 0.12f + specAvg(bars) * 0.5f
    for (i in 0 until 110) {
        val seed = i * 0.7317f
        val d = (t * speed * (0.6f + (i % 5) * 0.12f) + seed) % 1f
        val ang = seed * 6.283f
        val r = d * d * maxOf(size.width, size.height) * 0.75f
        drawCircle(color.copy(alpha = d), radius = (1f + d * 2.5f).dp.toPx(),
            center = Offset(c.x + cos(ang) * r, c.y + sin(ang) * r))
    }
}

/** Cintas de luz que ondulan por todo el fondo. */
private fun DrawScope.drawAurora(bars: FloatArray, color: Color) {
    val t = specT()
    for (layer in 0 until 4) {
        val baseY = size.height * (0.22f + layer * 0.16f)
        val path = Path()
        path.moveTo(0f, size.height)
        for (i in 0..40) {
            val b = bars[(i * (bars.size - 1)) / 40]
            val y = baseY + sin(i * 0.35f + t * (0.5f + layer * 0.2f)) * size.height * 0.04f - b * size.height * 0.16f
            path.lineTo(size.width * i / 40f, y)
        }
        path.lineTo(size.width, size.height)
        path.close()
        drawPath(path, Brush.verticalGradient(listOf(color.copy(alpha = 0.30f), Color.Transparent),
            startY = baseY, endY = size.height))
    }
}

/** Brasas que suben desde abajo; cada banda enciende las suyas. */
private fun DrawScope.drawEmbers(bars: FloatArray, color: Color) {
    val t = specT()
    for (i in 0 until 60) {
        val seed = i * 0.6180f
        val d = (t * (0.08f + (i % 4) * 0.03f) + seed) % 1f
        val x = ((seed * 7.31f) % 1f) * size.width + sin(t + i) * 12.dp.toPx()
        val y = size.height * (1f - d)
        val e = bars[(i * (bars.size - 1)) / 59]
        drawCircle(color.copy(alpha = (0.2f + e) * (1f - d)), radius = (1f + e * 4f).dp.toPx(), center = Offset(x, y))
    }
}

/** Anillos que avanzan hacia dentro, como un túnel. */
private fun DrawScope.drawTunnel(bars: FloatArray, color: Color) {
    val t = specT()
    val c = Offset(size.width / 2f, size.height / 2f)
    val maxR = maxOf(size.width, size.height) * 0.7f
    for (k in 0 until 10) {
        val d = (t * 0.25f + k / 10f) % 1f
        val r = maxR * (1f - d)
        val e = bars[(k * (bars.size - 1)) / 9]
        drawCircle(color.copy(alpha = (1f - d) * (0.3f + e * 0.7f)), radius = r, center = c,
            style = Stroke(width = (1.5f + e * 5f).dp.toPx()))
    }
}

/** Rejilla de hexágonos que se iluminan por banda. */
private fun DrawScope.drawHexGrid(bars: FloatArray, color: Color) {
    val r = 22.dp.toPx()
    val w = r * 1.8f
    val h = r * 1.56f
    var row = 0
    var y = 0f
    while (y < size.height + h) {
        var x = if (row % 2 == 0) 0f else w / 2f
        while (x < size.width + w) {
            val e = bars[((x / size.width) * (bars.size - 1)).toInt().coerceIn(0, bars.size - 1)]
            val path = Path()
            for (k in 0 until 6) {
                val a = k * 1.0472f
                val px = x + cos(a) * r * 0.9f
                val py = y + sin(a) * r * 0.9f
                if (k == 0) path.moveTo(px, py) else path.lineTo(px, py)
            }
            path.close()
            drawPath(path, color.copy(alpha = 0.08f + e * 0.6f), style = Stroke(width = 1.dp.toPx()))
            x += w
        }
        y += h * 0.75f
        row++
    }
}

/** Círculo de ondas que gira alrededor del centro, como un disco. */
private fun DrawScope.drawVinylWave(bars: FloatArray, color: Color) {
    val t = specT()
    val c = Offset(size.width / 2f, size.height / 2f)
    val base = minOf(size.width, size.height) * 0.32f
    val path = Path()
    val n = bars.size
    for (i in 0..n) {
        val a = i * 6.283f / n + t * 0.4f
        val r = base + bars[i % n] * base * 0.8f
        val x = c.x + cos(a) * r
        val y = c.y + sin(a) * r
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    path.close()
    drawPath(path, color.copy(alpha = 0.7f), style = Stroke(width = 2.dp.toPx()))
}

/** Perspectiva de rejilla que late en el horizonte. */
private fun DrawScope.drawNeonGrid(bars: FloatArray, color: Color) {
    val t = specT()
    val horizon = size.height * 0.55f
    val bass = specBass(bars)
    for (k in 0 until 14) {
        val d = ((k / 14f) + (t * 0.3f) % (1f / 14f) * 14f / 14f) % 1f
        val y = horizon + (size.height - horizon) * d * d
        drawLine(color.copy(alpha = 0.2f + bass * 0.6f), Offset(0f, y), Offset(size.width, y), strokeWidth = 1.5.dp.toPx())
    }
    for (k in -8..8) {
        val x0 = size.width / 2f + k * size.width * 0.18f
        drawLine(color.copy(alpha = 0.25f), Offset(size.width / 2f, horizon), Offset(x0, size.height),
            strokeWidth = 1.dp.toPx())
    }
}

/** Rayos de luz que nacen abajo y se abren hacia arriba. */
private fun DrawScope.drawLightBeams(bars: FloatArray, color: Color) {
    val origin = Offset(size.width / 2f, size.height)
    val n = bars.size
    for (i in 0 until n step 2) {
        val a = -1.2f + i * (2.4f / n)
        val len = size.height * (0.3f + bars[i] * 0.9f)
        val tip = Offset(origin.x + sin(a) * len, origin.y - cos(a) * len)
        drawLine(color.copy(alpha = 0.15f + bars[i] * 0.5f), origin, tip, strokeWidth = (2f + bars[i] * 6f).dp.toPx())
    }
}

/** Confeti que cae girando; la energía lo impulsa. */
private fun DrawScope.drawConfetti(bars: FloatArray, color: Color) {
    val t = specT()
    val avg = specAvg(bars)
    for (i in 0 until 70) {
        val seed = i * 0.4142f
        val d = (t * (0.05f + avg * 0.2f) + seed) % 1f
        val x = ((seed * 3.7f) % 1f) * size.width + sin(t * 2f + i) * 16.dp.toPx()
        val y = d * size.height
        val e = bars[(i * (bars.size - 1)) / 69]
        drawRect(color.copy(alpha = 0.3f + e * 0.6f), topLeft = Offset(x, y),
            size = Size(6.dp.toPx(), 3.dp.toPx() + e * 4.dp.toPx()))
    }
}

/** Barras que nacen desde arriba y abajo y se encuentran en el centro. */
private fun DrawScope.drawSplitBars(bars: FloatArray, color: Color) {
    val n = bars.size
    val cw = size.width / n
    val half = size.height / 2f
    for (i in 0 until n) {
        val x = cw * i
        val hh = bars[i] * half * 0.95f
        drawRect(color.copy(alpha = 0.85f), topLeft = Offset(x + cw * 0.15f, half - hh), size = Size(cw * 0.7f, hh))
        drawRect(color.copy(alpha = 0.85f), topLeft = Offset(x + cw * 0.15f, half), size = Size(cw * 0.7f, hh))
    }
}

/** Burbujas que suben; cada una nace de una banda. */
private fun DrawScope.drawBubbles(bars: FloatArray, color: Color) {
    val t = specT()
    for (i in 0 until 36) {
        val seed = i * 0.5f
        val d = (t * (0.07f + (i % 3) * 0.03f) + seed) % 1f
        val x = ((seed * 0.618f) % 1f) * size.width + sin(t + i) * 8.dp.toPx()
        val y = size.height * (1f - d)
        val e = bars[(i * (bars.size - 1)) / 35]
        drawCircle(color.copy(alpha = 0.15f + e * 0.5f), radius = (4f + e * 16f).dp.toPx(), center = Offset(x, y),
            style = Stroke(width = 1.2.dp.toPx()))
    }
}

/** Cintas gruesas que se cruzan y ondulan. */
private fun DrawScope.drawRibbons(bars: FloatArray, color: Color) {
    val t = specT()
    for (k in 0 until 3) {
        val path = Path()
        for (i in 0..40) {
            val b = bars[(i * (bars.size - 1)) / 40]
            val x = size.width * i / 40f
            val y = size.height * (0.5f + k * 0.12f - 0.1f) + sin(i * 0.3f + t * (1f + k * 0.4f)) * size.height * 0.08f * (0.4f + b)
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(path, color.copy(alpha = 0.35f), style = Stroke(width = (6f + k * 3f).dp.toPx(), cap = StrokeCap.Round))
    }
}

/** Columnas de pixeles, como un visualizador de los 80. */
private fun DrawScope.drawPixelBars(bars: FloatArray, color: Color) {
    val cell = 10.dp.toPx()
    val cols = (size.width / cell).toInt()
    val rows = (size.height / cell).toInt()
    for (c in 0 until cols) {
        val e = bars[(c * (bars.size - 1)) / maxOf(1, cols - 1)]
        val lit = (e * rows).toInt()
        for (r in 0 until lit) {
            drawRect(color.copy(alpha = 0.9f), topLeft = Offset(c * cell, size.height - (r + 1) * cell), size = Size(cell * 0.8f, cell * 0.8f))
        }
    }
}

/** Cuerdas verticales que vibran con su banda. */
private fun DrawScope.drawStrings(bars: FloatArray, color: Color) {
    val t = specT()
    val n = bars.size
    for (i in 0 until n) {
        val x = size.width * (i + 0.5f) / n
        val amp = bars[i] * size.width * 0.04f
        val path = Path()
        path.moveTo(x, 0f)
        for (k in 1..24) {
            val y = size.height * k / 24f
            path.lineTo(x + sin(k * 0.8f + t * 6f + i) * amp, y)
        }
        drawPath(path, color.copy(alpha = 0.2f + bars[i] * 0.6f), style = Stroke(width = 1.dp.toPx()))
    }
}

/** Cuadros que caen; cada uno se enciende con su banda. */
private fun DrawScope.drawSquaresRain(bars: FloatArray, color: Color) {
    val t = specT()
    for (i in 0 until 50) {
        val seed = i * 0.733f
        val d = (t * (0.06f + (i % 4) * 0.02f) + seed) % 1f
        val x = ((seed * 5.13f) % 1f) * size.width
        val y = d * size.height
        val e = bars[(i * (bars.size - 1)) / 49]
        val s = (6f + e * 14f).dp.toPx()
        drawRect(color.copy(alpha = 0.2f + e * 0.7f), topLeft = Offset(x, y), size = Size(s, s))
    }
}

/** Arcos alrededor del centro; cada uno se abre según su banda. */
private fun DrawScope.drawArcRings(bars: FloatArray, color: Color) {
    val c = Offset(size.width / 2f, size.height / 2f)
    val base = minOf(size.width, size.height) * 0.12f
    for (k in 0 until 6) {
        val e = bars[(k * (bars.size - 1)) / 5]
        val r = base + k * base * 0.7f
        drawArc(color.copy(alpha = 0.3f + e * 0.6f), startAngle = -90f, sweepAngle = 40f + e * 300f, useCenter = false,
            topLeft = Offset(c.x - r, c.y - r), size = Size(r * 2f, r * 2f), style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round))
    }
}

/** Línea en zigzag cuya amplitud sigue a la música. */
private fun DrawScope.drawSawTooth(bars: FloatArray, color: Color) {
    val n = bars.size
    val path = Path()
    val mid = size.height * 0.5f
    for (i in 0 until n) {
        val x = size.width * i / (n - 1f)
        val amp = bars[i] * size.height * 0.4f
        val y = if (i % 2 == 0) mid - amp else mid + amp
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(path, color.copy(alpha = 0.9f), style = Stroke(width = 2.dp.toPx()))
}

/** Gotas que caen en ondas desde abajo. */
private fun DrawScope.drawWaterDrops(bars: FloatArray, color: Color) {
    val t = specT()
    val rings = 5
    for (k in 0 until rings) {
        val d = (t * 0.3f + k / rings.toFloat()) % 1f
        val x = size.width * (0.2f + ((k * 0.37f) % 0.6f))
        val y = size.height * (0.4f + 0.5f * ((k * 0.21f) % 0.5f))
        val e = specAvg(bars)
        drawCircle(color.copy(alpha = (1f - d) * (0.25f + e)), radius = d * size.width * 0.35f, center = Offset(x, y),
            style = Stroke(width = 2.dp.toPx()))
    }
}

/** Barras con brillo metálico en la punta. */
private fun DrawScope.drawChromeBars(bars: FloatArray, color: Color) {
    val n = bars.size
    val cw = size.width / n
    for (i in 0 until n) {
        val h = bars[i] * size.height * 0.85f
        val x = cw * i + cw * 0.2f
        drawRect(Brush.verticalGradient(listOf(Color.White.copy(alpha = 0.8f), color.copy(alpha = 0.6f), Color.Transparent),
            startY = size.height - h, endY = size.height), topLeft = Offset(x, size.height - h), size = Size(cw * 0.6f, h))
    }
}
