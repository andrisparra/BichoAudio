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
    LINE("line"), FLOW("flow"), ORBS("orbs"), MIRROR("mirror"),
    STARFIELD("starfield", true), AURORA("aurora", true),
    VINYL_WAVE("vinyl", true), CONFETTI("confetti", true),
    RIBBONS("ribbons"), WATER_DROPS("drops"), CHROME_BARS("chrome"),
    RINGS("rings", true), RADIAL("radial", true), GRID("grid", true),
    BURST("burst", true), HEX("hex", true), BOKEH("bokeh", true),
    COLUMNS("columns", true), SINES("sines", true), HELIX("helix", true),
    OFF("off");

    fun next(): SpectrumStyle = entries[(ordinal + 1) % entries.size]
}

class SpectrumSettings(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("visualizer", Context.MODE_PRIVATE)

    var style by mutableStateOf(
        SpectrumStyle.entries.firstOrNull { it.name == prefs.getString("style", "") } ?: SpectrumStyle.LINE
    )
        private set

    fun step(d: Int): SpectrumStyle {
        val all = SpectrumStyle.entries
        style = all[((style.ordinal + d) % all.size + all.size) % all.size]
        prefs.edit().putString("style", style.name).apply()
        return style
    }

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
            SpectrumStyle.STARFIELD -> drawStarfield(bars, color)
            SpectrumStyle.AURORA -> drawAurora(bars, color)
            SpectrumStyle.VINYL_WAVE -> drawVinylWave(bars, color)
            SpectrumStyle.CONFETTI -> drawConfetti(bars, color)
            SpectrumStyle.RIBBONS -> drawRibbons(bars, color)
            SpectrumStyle.WATER_DROPS -> drawWaterDrops(bars, color)
            SpectrumStyle.CHROME_BARS -> drawChromeBars(bars, color)
            SpectrumStyle.RINGS -> drawVRings(bars, color)
            SpectrumStyle.RADIAL -> drawVRadial(bars, color)
            SpectrumStyle.GRID -> drawVGrid(bars, color)
            SpectrumStyle.BURST -> drawVBurst(bars, color)
            SpectrumStyle.HEX -> drawVHex(bars, color)
            SpectrumStyle.BOKEH -> drawVBokeh(bars, color)
            SpectrumStyle.COLUMNS -> drawVColumns(bars, color)
            SpectrumStyle.SINES -> drawVSines(bars, color)
            SpectrumStyle.HELIX -> drawVHelix(bars, color)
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

// ------------------------- Visualizadores (algunos a pantalla completa) -------------------------

private fun specT(): Float = (System.nanoTime() / 1_000_000_000.0).toFloat()
private fun specAvg(b: FloatArray): Float = b.average().toFloat()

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
