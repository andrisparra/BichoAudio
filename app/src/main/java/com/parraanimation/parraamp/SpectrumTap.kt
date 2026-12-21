package com.parraanimation.parraamp

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Analizador de espectro. Escucha el audio justo antes de entregarlo a la salida (no necesita micrófono),
 * calcula una FFT y guarda unos ~3 segundos de "fotogramas" con su hora de reproducción.
 * La pantalla pide el fotograma que corresponde al instante exacto que está sonando, así que las barras
 * quedan sincronizadas con el sonido aunque el sistema tenga el audio en cola con antelación.
 */
object SpectrumTap {
    const val BANDS = 40
    private const val N = 2048          // tamaño de la FFT
    private const val HOP = 1024        // un fotograma nuevo cada 1024 muestras (~43-47 por segundo)
    private const val CAP = 160         // fotogramas guardados
    private const val ACTIVE_NS = 500_000_000L
    private const val TILT_DB = 9f      // compensa que la música tiene menos energía en agudos

    // ---- La pantalla avisa que está viva; si deja de avisar (app en segundo plano) no se analiza nada ----
    @Volatile private var lastSeenNs = 0L
    fun heartbeat() { lastSeenNs = System.nanoTime() }
    // Energía de graves (0 a 1) para que la portada de adelante pulse con la música
    @Volatile private var lastBass = 0f
    fun outBand(i: Int): Float = if (i in 0 until BANDS) out[i] else 0f
    // Compensación de retraso del análisis (ms). Positivo adelanta la portada, negativo la atrasa.
    @Volatile var pulseOffsetMs = 0
    @Volatile var songId: String? = null
    @Volatile var posMs: Long = 0L
    @Volatile private var lastHitMs = -1000L
    @Volatile private var lastHitVal = 0f
    fun bassLevel(): Float {
        val id = songId
        if (id != null) {
            val prof = BassProfile.get(id)
            if (prof != null && prof.size > 3) {
                val t = posMs + pulseOffsetMs
                val idx = (t / 10L).toInt().coerceIn(1, prof.size - 2)
                val rise = prof[idx] - prof[idx - 1]
                val avg = (prof[idx - 1] + prof[idx] + prof[idx + 1]) / 3f
                if (rise > 0.08f && prof[idx] > avg * 1.25f && t - lastHitMs > 120L) {
                    lastHitMs = t
                    lastHitVal = prof[idx].coerceIn(0f, 1f)
                }
                val age = (t - lastHitMs).coerceAtLeast(0L)
                return lastHitVal * kotlin.math.exp(-age / 140.0).toFloat()
            }
        }
        if (id != null) {
            val prof = BassProfile.get(id)
            if (prof != null && prof.isNotEmpty()) {
                val idx = ((posMs + pulseOffsetMs) / 10L).toInt().coerceIn(0, prof.size - 1)
                return prof[idx].coerceIn(0f, 1f)
            }
        }
        var sum = 0f
        for (i in 0 until 6) sum += out[i]
        val v = (sum / 6f).coerceIn(0f, 1f)
        if (v > lastBass) lastBass = v else lastBass *= 0.92f
        return lastBass
    }
    fun isActive(): Boolean = System.nanoTime() - lastSeenNs < ACTIVE_NS

    // ---- Estado del hilo de audio ----
    private var encoding = C.ENCODING_INVALID
    private var bytesPerSample = 0
    private var channels = 2
    private var rate = 44100
    private val ring = FloatArray(N)
    private var w = 0
    private var filled = 0
    private var since = 0
    private val window = FloatArray(N) { (0.5 * (1.0 - cos(2.0 * PI * it / (N - 1)))).toFloat() }
    private val cosT = FloatArray(N / 2) { cos(2.0 * PI * it / N).toFloat() }
    private val sinT = FloatArray(N / 2) { sin(2.0 * PI * it / N).toFloat() }
    private val re = FloatArray(N)
    private val im = FloatArray(N)
    private val mag = FloatArray(N / 2 + 1)
    private val out = FloatArray(BANDS)
    private val edges = FloatArray(BANDS + 1)

    // ---- Fotogramas compartidos con la pantalla ----
    private val lock = Any()
    private val fTimes = LongArray(CAP)
    private val fArrive = LongArray(CAP)
    @Volatile private var fed = 0L
    private val fData = Array(CAP) { FloatArray(BANDS) }
    private var fHead = 0
    private var fCount = 0

    @Volatile private var posUs = Long.MIN_VALUE
    @Volatile var speed = 1f   // velocidad de reproducción actual (la fija BichoAudioSink)
    @Volatile private var posNs = 0L

    internal fun configure(f: Format) {
        encoding = f.pcmEncoding
        bytesPerSample = when (encoding) {
            C.ENCODING_PCM_16BIT -> 2
            C.ENCODING_PCM_24BIT -> 3
            C.ENCODING_PCM_32BIT, C.ENCODING_PCM_FLOAT -> 4
            else -> 0
        }
        channels = f.channelCount.coerceAtLeast(1)
        rate = f.sampleRate.coerceAtLeast(8000)
        val fMin = 32f
        val fMax = min(16000f, rate * 0.45f)
        for (i in 0..BANDS) {
            val freq = fMin * (fMax / fMin).pow(i.toFloat() / BANDS)
            edges[i] = freq * N / rate
        }
        reset()
    }

    internal fun reset() {
        java.util.Arrays.fill(ring, 0f)
        w = 0; filled = 0; since = 0
        synchronized(lock) { fHead = 0; fCount = 0 }
    }

    internal fun updatePosition(us: Long) {
        if (us == Long.MIN_VALUE || us == C.TIME_UNSET) return
        posUs = us
        posNs = System.nanoTime()
    }

    /** Recibe un bloque de audio sin modificarlo (solo lectura). */
    internal fun feed(src: ByteBuffer, presentationTimeUs: Long) {
        fed++
        if (bytesPerSample == 0) return
        val b = src.duplicate().order(src.order())
        val frameBytes = bytesPerSample * channels
        var p = b.position()
        val end = b.limit()
        var idx = 0L
        while (p + frameBytes <= end) {
            var s = sample(b, p)
            if (channels > 1) s = (s + sample(b, p + bytesPerSample)) * 0.5f
            ring[w] = s
            w = (w + 1) and (N - 1)
            if (filled < N) filled++
            since++
            if (since >= HOP) {
                since = 0
                if (filled >= N) {
                    // la hora del fotograma es el centro de la ventana analizada
                    val newest = presentationTimeUs + idx * 1_000_000L / rate
                    analyze(newest - (N / 2) * 1_000_000L / rate)
                }
            }
            p += frameBytes
            idx++
        }
    }

    private fun sample(b: ByteBuffer, p: Int): Float = when (encoding) {
        C.ENCODING_PCM_16BIT -> b.getShort(p) / 32768f
        C.ENCODING_PCM_24BIT ->
            ((b.get(p + 2).toInt() shl 16) or ((b.get(p + 1).toInt() and 0xFF) shl 8) or (b.get(p).toInt() and 0xFF)) / 8388608f
        C.ENCODING_PCM_32BIT -> b.getInt(p) / 2147483648f
        else -> b.getFloat(p)
    }

    private fun analyze(timeUs: Long) {
        for (i in 0 until N) {
            re[i] = ring[(w + i) and (N - 1)] * window[i]
            im[i] = 0f
        }
        fft()
        val norm = 4f / N // 1.0 = seno a escala completa
        for (k in 0..N / 2) mag[k] = sqrt(re[k] * re[k] + im[k] * im[k]) * norm
        for (i in 0 until BANDS) {
            val lo = edges[i]
            val hi = edges[i + 1]
            val m: Float = if (hi - lo < 1f) {
                val c = (lo + hi) * 0.5f
                val k = c.toInt().coerceIn(0, N / 2 - 1)
                val fr = c - k
                mag[k] * (1f - fr) + mag[k + 1] * fr
            } else {
                var mx = 0f
                val a = ceil(lo).toInt().coerceAtLeast(0)
                val z = floor(hi).toInt().coerceAtMost(N / 2)
                for (k in a..z) mx = max(mx, mag[k])
                mx
            }
            val db = 20f * log10(m + 1e-7f) + TILT_DB * i / (BANDS - 1)
            out[i] = ((db + 84f) / 78f).coerceIn(0f, 1f).pow(1.35f) // curva suave: más contraste, no se llena todo
        }
        synchronized(lock) {
            fTimes[fHead] = timeUs
            fArrive[fHead] = System.nanoTime()
            System.arraycopy(out, 0, fData[fHead], 0, BANDS)
            fHead = (fHead + 1) % CAP
            if (fCount < CAP) fCount++
        }
    }

    private fun fft() {
        var j = 0
        for (i in 1 until N) {
            var bit = N shr 1
            while ((j and bit) != 0) { j = j xor bit; bit = bit shr 1 }
            j = j xor bit
            if (i < j) {
                val tr = re[i]; re[i] = re[j]; re[j] = tr
                val ti = im[i]; im[i] = im[j]; im[j] = ti
            }
        }
        var len = 2
        while (len <= N) {
            val half = len shr 1
            val step = N / len
            var i = 0
            while (i < N) {
                var k = 0
                for (q in 0 until half) {
                    val wr = cosT[k]
                    val wi = -sinT[k]
                    val a = i + q
                    val c = a + half
                    val tr = re[c] * wr - im[c] * wi
                    val ti = re[c] * wi + im[c] * wr
                    re[c] = re[a] - tr; im[c] = im[a] - ti
                    re[a] += tr; im[a] += ti
                    k += step
                }
                i += len
            }
            len = len shl 1
        }
    }

    /**
     * Copia en [dst] el fotograma del instante que está sonando ahora. Devuelve false si no hay datos recientes.
     * Plan A: busca por la posición exacta de reproducción. Plan B (si la posición no cuadra con algún archivo):
     * usa el fotograma que llegó hace unos 180 ms, que se ve casi igual de sincronizado.
     */
    fun sample(dst: FloatArray, playing: Boolean): Boolean {
        val wall = System.nanoTime()
        synchronized(lock) {
            if (fCount == 0) return false
            val base = posUs
            if (base != Long.MIN_VALUE) {
                val now = base + if (playing) ((wall - posNs) / 1000L * speed).toLong() else 0L
                var i = (fHead - 1 + CAP) % CAP
                var seen = 0
                while (seen < fCount) {
                    if (fTimes[i] <= now) {
                        if (now - fTimes[i] < 400_000L) {
                            System.arraycopy(fData[i], 0, dst, 0, BANDS)
                            return true
                        }
                        break
                    }
                    i = (i - 1 + CAP) % CAP
                    seen++
                }
            }
            // Plan B
            val newest = (fHead - 1 + CAP) % CAP
            if (wall - fArrive[newest] > 600_000_000L) return false // ya no llegan datos (pausa o silencio)
            var i = newest
            var pick = newest
            var seen = 0
            while (seen < fCount) {
                if (wall - fArrive[i] >= 180_000_000L) { pick = i; break }
                i = (i - 1 + CAP) % CAP
                seen++
            }
            System.arraycopy(fData[pick], 0, dst, 0, BANDS)
            return true
        }
    }

}
