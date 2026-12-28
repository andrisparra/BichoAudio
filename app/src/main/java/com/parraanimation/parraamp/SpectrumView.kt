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
const val SPECTRUM_OPACITY = 0.30f

/** Modelos de visualizador. Tocar la línea de calidad del reproductor cambia al siguiente. */
enum class SpectrumStyle(val label: String, val full: Boolean = false, val silent: Boolean = false) {
    EMBER_RISE("Ember Rise", true), MOUNTAIN_PEAKS("Mountain Peaks", true),
    WAVE_FLOW("Ondas fluidas", true),
    MIRROR_GLOW("Espejo neón", true), SCOPE_WAVE("Osciloscopio", true), NEON_RINGS("Anillos neón", true),
    PARTICLES("Partículas detrás", true),
    PARTICLES_FRONT("Partículas delante", true),
    HEART_PIX("Corazones pixel", true), RAIN_PARTICLES("Lluvia", true), BURST_PARTICLES("Explosión", true),
    SPIRAL_PARTICLES("Espiral", true), STAR_SPARKLE("Destellos", true),
    BICHOS_PIX("Bichos pixel", true), NIEVE("Nieve", true), HOJAS("Hojas", true), CHISPAS("Chispas", true), PULSOS("Pulsos", true),
    BICHOS_REBOTE("Bichos rebotando", true),
    OFF("off", silent = true);

    fun next(): SpectrumStyle = entries[(ordinal + 1) % entries.size]
}

class SpectrumSettings(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("visualizer", Context.MODE_PRIVATE)

    var style by mutableStateOf(
        SpectrumStyle.entries.firstOrNull { it.name == prefs.getString("style", "") } ?: SpectrumStyle.OFF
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
            SpectrumStyle.EMBER_RISE -> drawEmberRise(bars, color)
            SpectrumStyle.MOUNTAIN_PEAKS -> drawMountainPeaks(bars, color)
            SpectrumStyle.WAVE_FLOW -> drawWaveFlow(bars, color)
            SpectrumStyle.MIRROR_GLOW -> drawMirrorGlow(bars, color)
            SpectrumStyle.SCOPE_WAVE -> drawScopeWave(bars, color)
            SpectrumStyle.NEON_RINGS -> drawNeonRings(bars, color)
            SpectrumStyle.PARTICLES -> drawParticles(bars, color)
            SpectrumStyle.PARTICLES_FRONT -> drawParticles(bars, color)
            SpectrumStyle.HEART_PIX -> drawHeartParticles(bars, color)
            SpectrumStyle.RAIN_PARTICLES -> drawRainParticles(bars, color)
            SpectrumStyle.BURST_PARTICLES -> drawBurstParticles(bars, color)
            SpectrumStyle.SPIRAL_PARTICLES -> drawSpiralParticles(bars, color)
            SpectrumStyle.STAR_SPARKLE -> drawStarSparkle(bars, color)
            SpectrumStyle.BICHOS_PIX -> drawBichos(bars, color)
            SpectrumStyle.NIEVE -> drawSnow(bars, color)
            SpectrumStyle.HOJAS -> drawLeaves(bars, color)
            SpectrumStyle.CHISPAS -> drawSparks(bars, color)
            SpectrumStyle.PULSOS -> drawPulses(bars, color)
            SpectrumStyle.BICHOS_REBOTE -> drawBichosRebote(bars, color)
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
