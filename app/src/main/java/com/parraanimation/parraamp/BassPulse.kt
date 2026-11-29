package com.parraanimation.parraamp

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.withFrameNanos
import kotlin.math.exp

/**
 * "Latido" de los graves (0 a 1): sube de golpe con cada bombo o bajo y baja suave.
 * Compara los graves de ahora con su promedio reciente, así funciona igual con canciones suaves o fuertes.
 * Se actualiza en cada cuadro de pantalla (60-120 Hz) y se lee solo al dibujar, sin recomponer.
 */
@Composable
fun rememberBassPulse(isPlaying: Boolean): State<Float> {
    val out = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(isPlaying) {
        val raw = FloatArray(SpectrumTap.BANDS)
        var fast = 0f
        var slow = 0f
        var last = 0L
        while (true) {
            val now = withFrameNanos { it }
            val dt = if (last == 0L) 1f / 60f else ((now - last) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            last = now
            SpectrumTap.heartbeat()
            val has = isPlaying && SpectrumTap.sample(raw, true)
            var bass = 0f
            if (has) {
                for (i in 0 until 10) bass += raw[i] // bandas de ~32 a ~140 Hz
                bass /= 10f
            }
            fast += (bass - fast) * (1f - exp(-dt * (if (bass > fast) 40f else 9f)))
            slow += (bass - slow) * (1f - exp(-dt * 1.2f))
            val beat = (((fast - slow) - 0.02f) * 5f).coerceIn(0f, 1f)
            out.floatValue = beat
            if (!isPlaying && fast < 0.005f && beat < 0.005f) break
        }
        out.floatValue = 0f
    }
    return out
}
