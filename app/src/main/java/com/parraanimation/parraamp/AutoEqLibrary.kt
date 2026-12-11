package com.parraanimation.parraamp

import android.content.Context
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.pow
import kotlin.math.sin

/** Un audífono de AutoEq: 10 filtros (frecuencia, ganancia, tipo y Q) y su preamp. */
class AutoEqPreset(
    val id: Int,
    val name: String,
    val preamp: Float,
    val freqs: FloatArray,
    val gains: FloatArray,
    val types: IntArray,
    val qs: FloatArray
) {
    /** Curva de respuesta en dB (64 puntos, de 20 Hz a 20 kHz) para la miniatura de la lista. */
    val curve: FloatArray by lazy {
        val rate = 48000
        val coefs = Array(freqs.size) {
            FidelidacFx.coefficients(types[it], rate, freqs[it].toDouble(), gains[it].toDouble(), qs[it].toDouble())
        }
        FloatArray(64) { k ->
            val hz = 20.0 * 1000.0.pow(k / 63.0)
            var sum = 0.0
            for (c in coefs) sum += biquadMagnitudeDb(c, hz, rate)
            sum.toFloat()
        }
    }

    /** Aplica este perfil al motor de audio. */
    fun activate() {
        FidelidacFx.activateAutoEq(name, preamp, freqs, gains, types, qs)
    }
}

/** Magnitud en dB de un filtro biquad [b0, b1, b2, a1, a2] a una frecuencia dada. */
fun biquadMagnitudeDb(c: DoubleArray, hz: Double, rate: Int): Double {
    val w = 2.0 * PI * hz / rate
    val c1 = cos(w)
    val s1 = sin(w)
    val c2 = cos(2 * w)
    val s2 = sin(2 * w)
    val nr = c[0] + c[1] * c1 + c[2] * c2
    val ni = -(c[1] * s1 + c[2] * s2)
    val dr = 1.0 + c[3] * c1 + c[4] * c2
    val di = -(c[3] * s1 + c[4] * s2)
    val ratio = (nr * nr + ni * ni) / max(dr * dr + di * di, 1e-30)
    return 10.0 * log10(max(ratio, 1e-20))
}

/** Lee el archivo de presets de AutoEq incluido en la app (assets). */
object AutoEqLibrary {
    private const val ASSET = "headphone_iem_eq_presets.txt"
    private const val BANDS = 10
    private val FILTER = Regex("""Filter \d+: ON (\w+) Fc ([\d.]+) Hz Gain (-?[\d.]+) dB Q ([\d.]+)""")

    @Volatile private var cache: List<AutoEqPreset>? = null

    /** Carga la lista una sola vez, en segundo plano. */
    suspend fun load(ctx: Context): List<AutoEqPreset> = withContext(Dispatchers.IO) {
        cache ?: parse(ctx).also { cache = it }
    }

    private class Builder(val name: String) {
        var preamp = 0f
        val freqs = FloatArray(BANDS)
        val gains = FloatArray(BANDS)
        val types = IntArray(BANDS) { FidelidacFx.TYPE_PEAK }
        val qs = FloatArray(BANDS) { 1f }
        var n = 0

        fun build(id: Int) = AutoEqPreset(id, name, preamp, freqs, gains, types, qs)
    }

    private fun parse(ctx: Context): List<AutoEqPreset> {
        val out = ArrayList<AutoEqPreset>(6100)
        var cur: Builder? = null
        ctx.assets.open(ASSET).bufferedReader().useLines { lines ->
            for (raw in lines) {
                val line = raw.trim()
                if (line.startsWith("[") && line.endsWith("]")) {
                    cur?.let { out.add(it.build(out.size)) }
                    cur = Builder(line.substring(1, line.length - 1))
                    continue
                }
                if (line.startsWith("Preamp:")) {
                    val b = cur ?: continue
                    b.preamp = line.substringAfter(":").replace("dB", "").trim().toFloatOrNull() ?: 0f
                    continue
                }
                val m = FILTER.find(line) ?: continue
                val b = cur ?: continue
                if (b.n >= BANDS) continue
                val (type, fc, gain, q) = m.destructured
                b.freqs[b.n] = fc.toFloat()
                b.gains[b.n] = gain.toFloat()
                b.qs[b.n] = q.toFloat()
                b.types[b.n] = when (type) {
                    "LSC" -> FidelidacFx.TYPE_LOW_SHELF
                    "HSC" -> FidelidacFx.TYPE_HIGH_SHELF
                    else -> FidelidacFx.TYPE_PEAK
                }
                b.n++
            }
            cur?.let { out.add(it.build(out.size)) }
        }
        return out
    }
}
