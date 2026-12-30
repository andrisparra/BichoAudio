package com.parrasoftware.bichoaudio

import kotlin.math.PI
import kotlin.math.exp
import kotlin.math.max

// Detecta golpes de graves (el bombo) en el audio de 16 bits que sale. Solo análisis: no vibra todavía.
class BeatDetector {
    private var a = 0.0
    private var lp = 0.0
    private var avg = 0.0
    private var acc = 0.0
    private var n = 0
    private var blockLen = 441
    private var lastBeatMs = 0L
    var onBeat: ((Float) -> Unit)? = null

    // Filtro de graves de unos 120 Hz; bloques de 10 ms
    fun configure(sampleRate: Int) {
        a = 1.0 - exp(-2.0 * PI * 120.0 / sampleRate)
        blockLen = max(1, sampleRate / 100)
        reset()
    }

    fun reset() {
        lp = 0.0
        avg = 0.0
        acc = 0.0
        n = 0
    }

    // bytes: PCM de 16 bits, intercalado, little endian
    fun feed(bytes: ByteArray, len: Int, channels: Int) {
        val frame = 2 * channels
        var i = 0
        while (i + frame <= len) {
            var m = 0.0
            for (c in 0 until channels) {
                val idx = i + c * 2
                val s = ((bytes[idx].toInt() and 0xFF) or (bytes[idx + 1].toInt() shl 8)).toShort().toInt()
                m += s / 32768.0
            }
            m /= channels
            lp += a * (m - lp)
            acc += lp * lp
            n++
            if (n >= blockLen) {
                process(acc / n)
                acc = 0.0
                n = 0
            }
            i += frame
        }
    }

    private fun process(energy: Double) {
        avg = if (avg == 0.0) energy else avg * 0.98 + energy * 0.02
        val ahora = System.currentTimeMillis()
        if (energy > avg * 1.6 && energy > 0.0005 && ahora - lastBeatMs > 250) {
            lastBeatMs = ahora
            val fuerza = ((energy / max(avg, 1e-9)) - 1.6).coerceIn(0.0, 3.0) / 3.0
            onBeat?.invoke(fuerza.toFloat())
        }
    }
}
