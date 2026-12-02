package com.parraanimation.parraamp

import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import kotlin.math.exp
import kotlin.math.sin

// Moco verde que late con los graves de la canción: sube, salpica y embarra la pantalla.
private const val DROPS = 36
private const val SMEARS = 14
private const val BASE_Y = 0.68f                 // altura de reposo del moco (0 = arriba, 1 = abajo)
private val SPIKE_X = floatArrayOf(0.06f, 0.2f, 0.34f, 0.5f, 0.66f, 0.8f, 0.94f)

private class SlimeSim {
    val raw = FloatArray(SpectrumTap.BANDS)
    var energy = 0f
    var time = 0f
    private var prevLow = 0f
    private var cooldown = 0f
    private val rnd = java.util.Random()

    val dX = FloatArray(DROPS); val dY = FloatArray(DROPS)
    val dVx = FloatArray(DROPS); val dVy = FloatArray(DROPS)
    val dLife = FloatArray(DROPS); val dSize = FloatArray(DROPS)

    val sX = FloatArray(SMEARS); val sY = FloatArray(SMEARS)
    val sLife = FloatArray(SMEARS); val sSize = FloatArray(SMEARS)

    /** Altura de la superficie del moco en x (0..1), en fracción de la pantalla. */
    fun topY(x: Float): Float {
        val wave = 0.010f * sin(x * 9f + time * 2.1f) +
            0.007f * sin(x * 17f - time * 3.3f) +
            0.005f * sin(x * 27f + time * 4.7f)
        val amp = 0.05f + 0.22f * energy
        var spike = 0f
        for (k in SPIKE_X.indices) {
            val d = x - SPIKE_X[k]
            spike += amp * (0.55f + 0.45f * sin(time * 5f + k * 1.7f)) * exp(-(d * d) / (2f * 0.035f * 0.035f))
        }
        return BASE_Y + wave * (1f + 2f * energy) - spike
    }

    fun step(dt: Float, playing: Boolean) {
        time += dt
        val has = playing && SpectrumTap.sample(raw, true)
        var low = 0f
        if (has) {
            for (i in 0 until 8) low += raw[i]
            low /= 8f
        }
        // Sube rápido con el golpe y baja despacio: se siente pesado, como un líquido espeso.
        val k = if (low > energy) 1f - exp(-dt * 28f) else 1f - exp(-dt * 4f)
        energy += (low - energy) * k

        cooldown -= dt
        if (has && low - prevLow > 0.05f && low > 0.3f && cooldown <= 0f) {
            burst(low)
            cooldown = 0.12f
        }
        prevLow = low

        for (i in 0 until DROPS) {
            if (dLife[i] <= 0f) continue
            dVy[i] += 1.5f * dt                 // gravedad
            dX[i] += dVx[i] * dt
            dY[i] += dVy[i] * dt
            dLife[i] -= dt
            val surface = topY(dX[i])
            if (dVy[i] > 0f && dY[i] >= surface) {
                splat(dX[i], surface, dSize[i])
                dLife[i] = 0f
            }
        }
        for (i in 0 until SMEARS) if (sLife[i] > 0f) sLife[i] -= dt
    }

    fun anyAlive(): Boolean = dLife.any { it > 0f } || sLife.any { it > 0f }

    private fun burst(low: Float) {
        val count = 3 + (low * 4f).toInt()
        repeat(count) {
            val slot = freeSlot(dLife) ?: return
            val x = 0.04f + rnd.nextFloat() * 0.92f
            dX[slot] = x
            dY[slot] = topY(x) - 0.02f
            dVx[slot] = (rnd.nextFloat() - 0.5f) * 0.5f
            dVy[slot] = -(0.7f + rnd.nextFloat() * 0.6f) * (0.6f + low)
            dLife[slot] = 1.1f + rnd.nextFloat() * 0.5f
            dSize[slot] = 0.008f + rnd.nextFloat() * 0.010f
        }
    }

    private fun splat(x: Float, y: Float, size: Float) {
        val slot = freeSlot(sLife) ?: return
        sX[slot] = x
        sY[slot] = y
        sLife[slot] = 0.9f
        sSize[slot] = size * 3f
    }

    private fun freeSlot(life: FloatArray): Int? {
        for (i in life.indices) if (life[i] <= 0f) return i
        return null
    }
}

@Composable
internal fun SlimeOverlay(isPlaying: Boolean, modifier: Modifier = Modifier) {
    val sim = remember { SlimeSim() }
    var tick by remember { mutableLongStateOf(0L) }

    LaunchedEffect(isPlaying) {
        var last = 0L
        while (true) {
            val now = withFrameNanos { it }
            val dt = if (last == 0L) 1f / 60f else ((now - last) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            last = now
            SpectrumTap.heartbeat()
            sim.step(dt, isPlaying)
            tick = now
            if (!isPlaying && sim.energy < 0.01f && !sim.anyAlive()) break
        }
    }

    Canvas(modifier) {
        @Suppress("UNUSED_VARIABLE") val redraw = tick   // solo redibuja, sin recomponer
        drawSlime(sim, size.width, size.height)
    }
}

private fun DrawScope.drawSlime(sim: SlimeSim, w: Float, h: Float) {
    // Cuerpo del moco: superficie ondulada hasta la parte baja de la pantalla
    val steps = 72
    val body = Path()
    val edge = Path()
    body.moveTo(0f, h)
    for (i in 0..steps) {
        val x = i / steps.toFloat()
        val y = sim.topY(x) * h
        body.lineTo(x * w, y)
        if (i == 0) edge.moveTo(0f, y) else edge.lineTo(x * w, y)
    }
    body.lineTo(w, h)
    body.close()

    val fill = Brush.verticalGradient(
        colorStops = arrayOf(
            0.00f to Color(0xFFC6FF6E),
            0.28f to Color(0xFF5BE02E),
            0.70f to Color(0xFF1C8A22),
            1.00f to Color(0xFF0A3E12),
        ),
        startY = 0.45f * h,
        endY = h,
    )
    drawPath(body, fill)
    // Brillo húmedo sobre el borde superior
    drawPath(edge, Color(0xCCFFFFFF), style = Stroke(width = 3f))

    // Gotas en el aire
    for (i in 0 until DROPS) {
        val life = sim.dLife[i]
        if (life <= 0f) continue
        val a = (life / 0.6f).coerceIn(0f, 1f)
        val cx = sim.dX[i] * w
        val cy = sim.dY[i] * h
        val r = sim.dSize[i] * w
        drawCircle(Color(0xFF7CFF3E).copy(alpha = a), radius = r, center = Offset(cx, cy))
        drawCircle(Color.White.copy(alpha = 0.6f * a), radius = r * 0.3f, center = Offset(cx - r * 0.3f, cy - r * 0.3f))
    }

    // Manchas que dejan las gotas al caer sobre el moco (embarran la pantalla)
    for (i in 0 until SMEARS) {
        val life = sim.sLife[i]
        if (life <= 0f) continue
        val age = 1f - life / 0.9f
        val rx = sim.sSize[i] * w * (1f + age * 1.5f)
        val ry = rx * 0.45f
        val a = (life / 0.9f).coerceIn(0f, 1f) * 0.85f
        drawOval(
            color = Color(0xFF6CF53A).copy(alpha = a),
            topLeft = Offset(sim.sX[i] * w - rx, sim.sY[i] * h - ry * 0.5f),
            size = Size(rx * 2f, ry * 2f),
        )
    }
}
