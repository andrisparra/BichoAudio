package com.parraanimation.parraamp

import android.content.Context
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min

// Ajustes del puente con el motor de C++.
object NativeAudioBridge {
    // Interruptor guardado en el teléfono: false = sonido normal, true = sonido por el motor de C++.
    @Volatile var enabled = true
        private set
    private var loaded = false

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        enabled = ctx.getSharedPreferences("motor", Context.MODE_PRIVATE).getBoolean("nativo", true)
        bitPerfect = ctx.getSharedPreferences("motor", Context.MODE_PRIVATE).getBoolean("bitperfect", false)
    }

    fun setEnabled(ctx: Context, v: Boolean) {
        loaded = true
        enabled = v
        ctx.getSharedPreferences("motor", Context.MODE_PRIVATE).edit().putBoolean("nativo", v).apply()
    }

    @Volatile var bitPerfect = false
        private set
    // Resultado de la última apertura: true = salida exclusiva concedida, false = modo compartido, null = sin datos
    var lastExclusive: Boolean? = null

    private var handle = 0L

    private fun h(): Long {
        if (handle == 0L) handle = NativeEngine.create()
        return handle
    }

    fun open(rate: Int, channels: Int, isFloat: Boolean): Boolean =
        NativeEngine.openOutput(h(), rate, channels, isFloat, bitPerfect)

    fun isExclusive(): Boolean = handle != 0L && NativeEngine.isExclusive(handle)

    // Espera a que se toque lo que quedó en el búfer (para no cortar el final de la canción), y cierra.
    fun close() {
        if (handle == 0L) return
        var waited = 0
        while (NativeEngine.pendingOutput(handle) > 0 && waited < 1500) {
            Thread.sleep(5)
            waited += 5
        }
        NativeEngine.closeOutput(handle)
    }

    fun setBitPerfect(ctx: Context, v: Boolean) {
        loaded = true
        bitPerfect = v
        ctx.getSharedPreferences("motor", Context.MODE_PRIVATE).edit().putBoolean("bitperfect", v).apply()
    }

    fun free(): Int = if (handle == 0L) 0 else NativeEngine.freeOutput(handle)
    fun write(data: ByteArray, len: Int) { if (handle != 0L) NativeEngine.writeOutput(handle, data, len) }
    fun setVolume(v: Float) { if (handle != 0L) NativeEngine.setOutputVolume(handle, v) }
    fun pause() { if (handle != 0L) NativeEngine.pauseOutput(handle) }
    fun resume() { if (handle != 0L) NativeEngine.resumeOutput(handle) }
    fun flush() { if (handle != 0L) NativeEngine.flushOutput(handle) }
}

/**
 * Puente temporal: deja que Media3 siga haciendo todo (cola, tiempos, fin de canción), pero
 * el audio que sale se envía al motor de C++. El mostrador original de Android va en silencio.
 * Con el interruptor apagado (ENABLED = false), este objeto no cambia nada.
 */
class NativeBridgeSink(sink: AudioSink) : ForwardingAudioSink(sink) {
    private var nativeOn = false
    private var nativeIs16 = false
    private var nativeVol = 1f
    private var dbgCalls = 0
    private var frameBytes = 4
    // Los archivos de 16 bits pasan por los mismos efectos que en el camino normal
    private val fx = FxAudioProcessor()

    override fun configure(inputFormat: Format, specifiedBufferSize: Int, outputChannels: IntArray?) {
        val enc = inputFormat.pcmEncoding
        val ch = inputFormat.channelCount
        val supported = NativeAudioBridge.enabled && ch in 1..2 &&
            (enc == C.ENCODING_PCM_16BIT || enc == C.ENCODING_PCM_FLOAT)
        if (nativeOn) NativeAudioBridge.close()
        nativeOn = supported && NativeAudioBridge.open(inputFormat.sampleRate, ch, enc == C.ENCODING_PCM_FLOAT)
        Log.i("FidelidacBridge", "configure soportado=$supported abierto=$nativeOn rate=${inputFormat.sampleRate} ch=$ch enc=$enc")
        if (nativeOn) NativeAudioBridge.setVolume(if (NativeAudioBridge.bitPerfect) 1f else nativeVol)
        if (nativeOn) {
            NativeAudioBridge.lastExclusive = NativeAudioBridge.isExclusive()
            nativeIs16 = enc == C.ENCODING_PCM_16BIT
            frameBytes = ch * (if (nativeIs16) 2 else 4)
            if (nativeIs16 && !NativeAudioBridge.bitPerfect) {
                fx.configure(AudioProcessor.AudioFormat(inputFormat.sampleRate, ch, C.ENCODING_PCM_16BIT))
                fx.flush()
            }
        }
        super.configure(inputFormat, specifiedBufferSize, outputChannels)
        super.setVolume(if (nativeOn) 0f else nativeVol)
    }

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        if (!nativeOn) return super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
        dbgCalls++
        val before = buffer.position()
        val remaining = buffer.remaining()
        if (remaining == 0) return true
        // Solo se acepta si el búfer del motor tiene lugar para todo el bloque.
        // Media3 exige que se le pase el mismo objeto hasta terminar el bloque, por eso no se recorta.
        if (NativeAudioBridge.free() < remaining) return false
        val done = super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
        val consumed = buffer.position() - before
        if (dbgCalls % 200 == 1) Log.i("FidelidacBridge", "handleBuffer restante=$remaining consumido=$consumed")
        if (consumed > 0) {
            val bytes = ByteArray(consumed)
            val copy = buffer.duplicate()
            copy.position(before)
            copy.get(bytes)
            val out = if (nativeIs16 && !NativeAudioBridge.bitPerfect) processPcm16(bytes) else bytes
            NativeAudioBridge.write(out, out.size)
        }
        return done
    }

    private fun processPcm16(bytes: ByteArray): ByteArray {
        fx.queueInput(ByteBuffer.wrap(bytes).order(ByteOrder.LITTLE_ENDIAN))
        val o = fx.output
        val arr = ByteArray(o.remaining())
        o.get(arr)
        return arr
    }

    override fun setVolume(volume: Float) {
        nativeVol = volume
        super.setVolume(if (nativeOn) 0f else volume)
        if (nativeOn) NativeAudioBridge.setVolume(if (NativeAudioBridge.bitPerfect) 1f else volume)
    }

    override fun play() {
        super.play()
        if (nativeOn) NativeAudioBridge.resume()
    }

    override fun pause() {
        super.pause()
        if (nativeOn) NativeAudioBridge.pause()
    }

    override fun flush() {
        super.flush()
        if (nativeOn) {
            if (nativeIs16 && !NativeAudioBridge.bitPerfect) fx.flush()
            NativeAudioBridge.flush()
        }
    }

    override fun reset() {
        super.reset()
        if (nativeOn) {
            NativeAudioBridge.close()
            nativeOn = false
        }
    }
}
