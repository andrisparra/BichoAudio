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
enum class SpectrumStyle(val label: String, val full: Boolean = false, val silent: Boolean = false) {
    LED_GRID("led", true), LED_MIRROR("mirror", true), LED_PEAKS("peaks", true), LED_DOTS("dots", true),
    LED_WAVE("wave", true), LED_RADIAL("radial", true), LED_STAIRS("stairs", true), LED_SPLIT("split", true),
    LED_GRADIENT("gradient", true), LED_CHECKER("checker", true), LED_TOPDOWN("topdown", true),
    LED_BLOOM("bloom", true), LED_AURORA("aurora", true), LED_PULSE("pulse", true),
    LED_SPARK("spark", true), LED_TWIN("twin", true),
    OFF("off", silent = true),
    OFF_BLUR("offblur", silent = true);

    fun next(): SpectrumStyle = entries[(ordinal + 1) % entries.size]
}

class SpectrumSettings(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("visualizer", Context.MODE_PRIVATE)

    var style by mutableStateOf(
        SpectrumStyle.entries.firstOrNull { it.name == prefs.getString("style", "") } ?: SpectrumStyle.LED_GRID
    )
        private set

    var changed by mutableStateOf(0)
        private set

    // Deslizar: avanza o retrocede entre visualizadores, de forma infinita (sin contar 'off')
    fun step(d: Int): SpectrumStyle {
        val all = SpectrumStyle.entries.toList()
        val idx = all.indexOf(style).let { if (it < 0) 0 else it }
        style = all[((idx + d) % all.size + all.size) % all.size]
        changed++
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
    if (style.silent) return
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
            SpectrumStyle.LED_GRID -> drawVLedGrid(bars, color)
            SpectrumStyle.LED_MIRROR -> drawVLedMirror(bars, color)
            SpectrumStyle.LED_PEAKS -> drawVLedPeaks(bars, color)
            SpectrumStyle.LED_DOTS -> drawVLedDots(bars, color)
            SpectrumStyle.LED_WAVE -> drawVLedWave(bars, color)
            SpectrumStyle.LED_RADIAL -> drawVLedRadial(bars, color)
            SpectrumStyle.LED_STAIRS -> drawVLedStairs(bars, color)
            SpectrumStyle.LED_SPLIT -> drawVLedSplit(bars, color)
            SpectrumStyle.LED_GRADIENT -> drawVLedGradient(bars, color)
            SpectrumStyle.LED_CHECKER -> drawVLedChecker(bars, color)
            SpectrumStyle.LED_TOPDOWN -> drawVLedTopDown(bars, color)
            SpectrumStyle.LED_BLOOM -> drawVLedBloom(bars, color)
            SpectrumStyle.LED_AURORA -> drawVLedAurora(bars, color)
            SpectrumStyle.LED_PULSE -> drawVLedPulse(bars, color)
            SpectrumStyle.LED_SPARK -> drawVLedSpark(bars, color)
            SpectrumStyle.LED_TWIN -> drawVLedTwin(bars, color)
            SpectrumStyle.OFF, SpectrumStyle.OFF_BLUR -> Unit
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
/** Esferas de luz que suben y bajan por banda, con halo suave alrededor. */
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
/** Círculo de ondas que gira alrededor del centro, como un disco. */
/** Confeti que cae girando; la energía lo impulsa. */
/** Cintas gruesas que se cruzan y ondulan. */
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

// ---------------- Visualizadores premium (agregados) ----------------

// LED_BLOOM: brillo que se intensifica hacia la punta, con destello blanco arriba
internal fun DrawScope.drawVLedBloom(bars: FloatArray, color: Color) {
    val lit = ledLit(bars, false)
    ledPaint(color) { c, r -> if (r < lit[c]) 0.12f + 0.7f * (r / LED_ROWS.toFloat()) else 0f }
    ledPaint(Color.White) { c, r -> if (r == lit[c] - 1) 0.7f else 0f }
}

// LED_AURORA: el brillo ondula en diagonal, como una aurora
internal fun DrawScope.drawVLedAurora(bars: FloatArray, color: Color) {
    val lit = ledLit(bars, false)
    ledPaint(color) { c, r ->
        if (r < lit[c]) 0.25f + 0.55f * (kotlin.math.sin(r * 0.45f + c * 0.6f) * 0.5f + 0.5f) else 0f
    }
}

// LED_PULSE: pulso que sale del centro, con un anillo blanco en el borde
internal fun DrawScope.drawVLedPulse(bars: FloatArray, color: Color) {
    val lit = ledLit(bars, false)
    val mid = (LED_ROWS - 1) / 2f
    ledPaint(color) { c, r ->
        val d = kotlin.math.abs(r - mid)
        if (d < lit[c] / 2f) 0.3f + 0.6f * (1f - d / (LED_ROWS / 2f)) else 0f
    }
    ledPaint(Color.White) { c, r ->
        val d = kotlin.math.abs(r - mid)
        if (lit[c] > 0 && kotlin.math.abs(d - (lit[c] / 2f - 0.5f)) < 0.5f) 0.6f else 0f
    }
}

// LED_SPARK: cuerpo con chispas sueltas y una punta blanca brillante
internal fun DrawScope.drawVLedSpark(bars: FloatArray, color: Color) {
    val lit = ledLit(bars, false)
    ledPaint(color) { c, r -> if (r < lit[c] - 1 && (r + c) % 3 == 0) 0.4f else 0f }
    ledPaint(Color.White) { c, r -> if (lit[c] > 0 && r == lit[c] - 1) 1f else 0f }
}

// LED_TWIN: columnas alternando dos tonos de brillo, con punta blanca en las pares
internal fun DrawScope.drawVLedTwin(bars: FloatArray, color: Color) {
    val lit = ledLit(bars, false)
    ledPaint(color) { c, r -> if (r < lit[c]) (if (c % 2 == 0) 0.8f else 0.4f) else 0f }
    ledPaint(Color.White) { c, r -> if (lit[c] > 0 && r == lit[c] - 1 && c % 2 == 0) 0.5f else 0f }
}
