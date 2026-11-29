package com.parraanimation.parraamp

import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.PlaybackParameters
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.max

/**
 * Envuelve la salida de audio normal de ExoPlayer para hacer dos cosas sin cambiarle el sonido:
 *
 * 1. Alimenta el visualizador de espectro (solo lectura).
 * 2. Aplica los efectos (graves, agudos, ecualizador de 8 bandas, estéreo, reverb) a los archivos de ALTA
 *    RESOLUCIÓN (24 bits, 32 bits y float). Con la salida en float, ExoPlayer no aplica procesadores de audio,
 *    así que esos archivos se quedaban sin efectos; aquí se convierten a float, se procesan y se entregan.
 *    Los archivos de 16 bits siguen por el camino de siempre (FxAudioProcessor).
 */
class FidelidacAudioSink(sink: AudioSink, private val floatOutput: Boolean) : ForwardingAudioSink(sink) {
    private val engine = FxEngine()
    private var convert = false
    private var inEncoding = C.ENCODING_INVALID
    private var inChannels = 2

    private var pending: ByteBuffer? = null // bloque ya convertido, a la espera de que la salida lo acepte entero
    private val pool = arrayOfNulls<ByteBuffer>(2)
    private var poolIdx = 0

    private var lastBuffer: ByteBuffer? = null
    private var lastPts = Long.MIN_VALUE

    override fun configure(inputFormat: Format, specifiedBufferSize: Int, outputChannels: IntArray?) {
        SpectrumTap.configure(inputFormat)
        val enc = inputFormat.pcmEncoding
        pending = null
        convert = floatOutput && inputFormat.channelCount in 1..2 &&
            (enc == C.ENCODING_PCM_24BIT || enc == C.ENCODING_PCM_32BIT || enc == C.ENCODING_PCM_FLOAT)
        if (convert) {
            inEncoding = enc
            inChannels = inputFormat.channelCount
            engine.configure(inChannels, inputFormat.sampleRate)
            val asFloat = inputFormat.buildUpon().setPcmEncoding(C.ENCODING_PCM_FLOAT).build()
            super.configure(asFloat, specifiedBufferSize, outputChannels)
        } else {
            super.configure(inputFormat, specifiedBufferSize, outputChannels)
        }
    }

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        // Visualizador: ExoPlayer repite la llamada con el mismo bloque hasta que cabe entero; se analiza una vez.
        if (SpectrumTap.isActive() && (buffer !== lastBuffer || presentationTimeUs != lastPts)) {
            SpectrumTap.feed(buffer, presentationTimeUs)
            lastBuffer = buffer
            lastPts = presentationTimeUs
        }
        if (!convert) return super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)

        var block = pending
        if (block == null) {
            engine.refresh()
            // Archivo float y sin efectos: pasa exactamente igual que antes
            if (inEncoding == C.ENCODING_PCM_FLOAT && engine.bypass) {
                return super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
            }
            block = convertAndProcess(buffer)
            pending = block
        }
        val done = super.handleBuffer(block, presentationTimeUs, encodedAccessUnitCount)
        if (done) {
            buffer.position(buffer.limit()) // el bloque original se da por consumido
            pending = null
        }
        return done
    }

    private fun convertAndProcess(src: ByteBuffer): ByteBuffer {
        val bps = if (inEncoding == C.ENCODING_PCM_24BIT) 3 else 4
        val frameBytes = bps * inChannels
        val frames = src.remaining() / frameBytes
        val dst = nextBuffer(frames * inChannels * 4)
        val s = src.duplicate().order(src.order())
        var p = s.position()
        val bypass = engine.bypass
        for (i in 0 until frames) {
            var l = read(s, p)
            p += bps
            var r = l
            if (inChannels == 2) {
                r = read(s, p)
                p += bps
            }
            if (!bypass) {
                engine.process(l, r)
                l = engine.outL
                r = engine.outR
            }
            dst.putFloat(l)
            if (inChannels == 2) dst.putFloat(r)
        }
        dst.flip()
        return dst
    }

    private fun read(b: ByteBuffer, p: Int): Float = when (inEncoding) {
        C.ENCODING_PCM_24BIT ->
            ((b.get(p + 2).toInt() shl 16) or ((b.get(p + 1).toInt() and 0xFF) shl 8) or (b.get(p).toInt() and 0xFF)) / 8388608f
        C.ENCODING_PCM_32BIT -> b.getInt(p) / 2147483648f
        else -> b.getFloat(p)
    }

    // Dos búferes que se alternan: el que acaba de entregarse nunca se reescribe enseguida.
    private fun nextBuffer(bytes: Int): ByteBuffer {
        poolIdx = (poolIdx + 1) % pool.size
        var b = pool[poolIdx]
        if (b == null || b.capacity() < bytes) {
            b = ByteBuffer.allocateDirect(max(bytes, 32 * 1024)).order(ByteOrder.nativeOrder())
            pool[poolIdx] = b
        }
        b!!.clear()
        return b
    }

    override fun setPlaybackParameters(playbackParameters: PlaybackParameters) {
        SpectrumTap.speed = playbackParameters.speed
        super.setPlaybackParameters(playbackParameters)
    }

    override fun getCurrentPositionUs(sourceEnded: Boolean): Long {
        val p = super.getCurrentPositionUs(sourceEnded)
        SpectrumTap.updatePosition(p)
        return p
    }

    override fun flush() {
        lastBuffer = null
        lastPts = Long.MIN_VALUE
        pending = null
        SpectrumTap.reset()
        super.flush()
    }

    override fun reset() {
        pending = null
        super.reset()
    }
}
