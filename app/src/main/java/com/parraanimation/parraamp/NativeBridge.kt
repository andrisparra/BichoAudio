package com.parraanimation.parraamp

import android.content.Context
import android.os.PowerManager
import android.util.Log
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.ForwardingAudioSink
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.min

object NativeAudioBridge {
    @Volatile var enabled = true
        private set
    @Volatile var bitPerfect = false
        private set
    @Volatile var usbMode = false
        private set
    // Verdadero mientras la música sale por USB directo en esta canción
    @Volatile var activeUsb = false
        private set
    var lastExclusive: Boolean? = null

    private var loaded = false
    private var appCtx: Context? = null
    private var wake: PowerManager.WakeLock? = null
    private var handle = 0L

    // Frecuencia del flujo USB abierto (0 si no hay flujo USB)
    var usbRate = 0
        private set
    private var lastRate = 48000

    // Últimos eventos del puente, para el diagnóstico
    private val eventos = ArrayDeque<String>()
    fun log(s: String) {
        synchronized(eventos) {
            eventos.addLast(s)
            while (eventos.size > 80) eventos.removeFirst()
        }
    }
    fun diagTexto(): String = synchronized(eventos) { eventos.joinToString("\n") }

    // En BitPerfect o USB directo no se aplican efectos ni volumen en el motor
    val bypassFx: Boolean get() = bitPerfect || activeUsb

    fun load(ctx: Context) {
        if (loaded) return
        loaded = true
        appCtx = ctx.applicationContext
        val p = prefs(ctx)
        enabled = p.getBoolean("nativo", true)
        bitPerfect = p.getBoolean("bitperfect", false)
        usbMode = p.getBoolean("usb", false)
    }

    private fun prefs(ctx: Context) = ctx.getSharedPreferences("motor", Context.MODE_PRIVATE)

    fun setEnabled(ctx: Context, v: Boolean) {
        loaded = true
        appCtx = ctx.applicationContext
        enabled = v
        prefs(ctx).edit().putBoolean("nativo", v).apply()
    }

    fun setBitPerfect(ctx: Context, v: Boolean) {
        loaded = true
        appCtx = ctx.applicationContext
        bitPerfect = v
        prefs(ctx).edit().putBoolean("bitperfect", v).apply()
    }

    // Se aplica desde la siguiente canción
    fun setUsbMode(ctx: Context, v: Boolean) {
        loaded = true
        appCtx = ctx.applicationContext
        usbMode = v
        prefs(ctx).edit().putBoolean("usb", v).apply()
    }

    private fun h(): Long {
        if (handle == 0L) handle = NativeEngine.create()
        return handle
    }

    fun open(rate: Int, channels: Int, isFloat: Boolean, usb: Boolean): Boolean {
        if (usb) {
            val ctx = appCtx ?: return false
            val s = DacUsb.obtenerSesion(ctx) ?: run {
                log("USB: no hay sesión con el DAC (revisa permiso y conexión)")
                return false
            }
            lastRate = rate
            val inf = DacUsb.infoInterfaz()
            activeUsb = NativeEngine.usbOpen(s.first, s.second, rate, inf.first, inf.second)
            usbRate = if (activeUsb) rate else 0
            if (activeUsb) mantenerDespierto()
            log("USB abierto a $rate Hz: $activeUsb")
            return activeUsb
        }
        activeUsb = false
        return NativeEngine.openOutput(h(), rate, channels, isFloat, bitPerfect)
    }

    fun isExclusive(): Boolean = !activeUsb && handle != 0L && NativeEngine.isExclusive(handle)

    // Mantiene el procesador activo mientras el USB directo suena, aunque la pantalla esté apagada
    private fun mantenerDespierto() {
        val c = appCtx ?: return
        if (wake == null) {
            wake = (c.getSystemService(Context.POWER_SERVICE) as PowerManager)
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "BichoAudio:usb")
        }
        wake?.let { if (!it.isHeld) it.acquire(4 * 60 * 60 * 1000L) }
    }

    private fun soltarDespierto() {
        wake?.let { if (it.isHeld) it.release() }
    }

    // Espera a que se toque lo pendiente (para no cortar el final) y cierra la salida actual
    fun close() {
        if (activeUsb) {
            var waited = 0
            while (NativeEngine.usbPending() > 0 && waited < 1500) {
                Thread.sleep(5)
                waited += 5
            }
            NativeEngine.usbClose()
            activeUsb = false
            usbRate = 0
            soltarDespierto()
            return
        }
        if (handle == 0L) return
        var waited = 0
        while (NativeEngine.pendingOutput(handle) > 0 && waited < 1500) {
            Thread.sleep(5)
            waited += 5
        }
        NativeEngine.closeOutput(handle)
    }

    fun free(): Int = when {
        activeUsb -> NativeEngine.usbFree()
        handle == 0L -> 0
        else -> NativeEngine.freeOutput(handle)
    }

    fun write(data: ByteArray, len: Int) {
        when {
            activeUsb -> NativeEngine.usbWrite(data, len)
            handle != 0L -> NativeEngine.writeOutput(handle, data, len)
        }
    }

    fun setVolume(v: Float) {
        if (!activeUsb && handle != 0L) NativeEngine.setOutputVolume(handle, v)
    }

    fun pause() {
        when {
            activeUsb -> NativeEngine.usbPause(true)
            handle != 0L -> NativeEngine.pauseOutput(handle)
        }
    }

    fun resume() {
        when {
            activeUsb -> NativeEngine.usbPause(false)
            handle != 0L -> NativeEngine.resumeOutput(handle)
        }
    }

    fun flush() {
        when {
            activeUsb -> NativeEngine.usbFlush()
            handle != 0L -> NativeEngine.flushOutput(handle)
        }
    }
}

/**
 * Puente temporal: Media3 sigue haciendo la cola, los tiempos y el fin de canción, pero el audio
 * que sale se envía al motor de C++ (salida nativa o USB directo). El mostrador de Android va en silencio.
 */
/**
 * BichoAudioSink: mostrador propio de BichoAudio. En modo USB directo envía la música al DAC
 * y calcula su posición con los frames que realmente salen por USB. Sin modo USB, usa el mostrador de Android.
 */
class BichoAudioSink(sink: AudioSink) : ForwardingAudioSink(sink) {
    private var nativeOn = false
    private var nativeIs16 = false
    private var nativeVol = 1f
    private var frameBytes = 4
    private var esperas = 0
    private var monoUsb = false
    private var curCh = 2
    private var scratch = ByteArray(0)
    private val beat = BeatDetector()
    // Posición propia: frames que salen por el DAC desde el primer bloque
    private var haveBase = false
    private var baseUs = 0L
    private var baseFrame = 0L
    private var endRequested = false
    private val fx = FxAudioProcessor()

    init {
        beat.onBeat = { f -> NativeAudioBridge.log("golpe fuerza=${"%.2f".format(f)}") }
    }

    override fun configure(inputFormat: Format, specifiedBufferSize: Int, outputChannels: IntArray?) {
        val enc = inputFormat.pcmEncoding
        val ch = inputFormat.channelCount
        val rate = inputFormat.sampleRate
        // USB directo solo para 16 bits estéreo; lo demás sigue por el motor nativo
        val usb = NativeAudioBridge.usbMode && ch in 1..2 && enc == C.ENCODING_PCM_16BIT
        val supported = usb || (NativeAudioBridge.enabled && ch in 1..2 &&
            (enc == C.ENCODING_PCM_16BIT || enc == C.ENCODING_PCM_FLOAT))

        // Si el flujo USB ya está abierto a la misma frecuencia, se mantiene (sin cortes)
        val reusar = usb && nativeOn && NativeAudioBridge.activeUsb && NativeAudioBridge.usbRate == rate
        if (!reusar) {
            if (nativeOn) NativeAudioBridge.close()
            if (!usb) DacUsb.cerrarSesion()
            nativeOn = supported && NativeAudioBridge.open(rate, ch, enc == C.ENCODING_PCM_FLOAT, usb)
        }
        monoUsb = nativeOn && usb && ch == 1
        NativeAudioBridge.log("configure ${rate} Hz ch=$ch enc=$enc usb=$usb soportado=$supported abierto=$nativeOn")
        if (nativeOn) {
            NativeAudioBridge.resume()  // cada canción nueva reanuda el canal (evita silencio por pausa pegada)
            curCh = ch
            beat.configure(rate)
            NativeAudioBridge.lastExclusive = NativeAudioBridge.isExclusive()
            nativeIs16 = enc == C.ENCODING_PCM_16BIT
            frameBytes = ch * (if (nativeIs16) 2 else 4)
            if (nativeIs16) {
                fx.configure(AudioProcessor.AudioFormat(rate, ch, C.ENCODING_PCM_16BIT))
                fx.flush()
            }
            NativeAudioBridge.setVolume(if (NativeAudioBridge.bypassFx) 1f else nativeVol)
        }
        super.configure(inputFormat, specifiedBufferSize, outputChannels)
        super.setVolume(if (nativeOn) 0f else nativeVol)
    }

    override fun handleBuffer(buffer: ByteBuffer, presentationTimeUs: Long, encodedAccessUnitCount: Int): Boolean {
        // Si el DAC se desconectó, se cierra el flujo y la música sigue por la salida normal
        if (nativeOn && NativeAudioBridge.activeUsb && !NativeEngine.usbActive()) {
            NativeAudioBridge.log("DAC USB perdido, se usa la salida normal")
            NativeAudioBridge.close()
            DacUsb.cerrarSesion()
            nativeOn = false
            super.setVolume(nativeVol)
        }
        if (!nativeOn) return super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
        if (NativeAudioBridge.activeUsb) return handleUsb(buffer, presentationTimeUs)
        val before = buffer.position()
        val remaining = buffer.remaining()
        if (remaining == 0) return true
        // Solo se acepta si el búfer del motor tiene lugar para todo el bloque
        val factor = if (monoUsb) 2 else 1
        if (NativeAudioBridge.free() < remaining * factor) {
            if (++esperas % 500 == 1) NativeAudioBridge.log("espera: libre=${NativeAudioBridge.free()} bloque=$remaining")
            return false
        }
        val done = super.handleBuffer(buffer, presentationTimeUs, encodedAccessUnitCount)
        val consumed = buffer.position() - before
        if (consumed > 0) {
            val bytes = ByteArray(consumed)
            val copy = buffer.duplicate()
            copy.position(before)
            copy.get(bytes)
            if (nativeIs16) beat.feed(bytes, bytes.size, curCh)
            val proc = if (nativeIs16 && !NativeAudioBridge.bypassFx) processPcm16(bytes) else bytes
            val out = if (monoUsb) duplicarMono(proc) else proc
            NativeAudioBridge.write(out, out.size)
        }
        return done
    }

    // Modo USB directo: el bloque va al búfer del DAC; BichoAudio no usa el mostrador de Android
    private fun handleUsb(buffer: ByteBuffer, pts: Long): Boolean {
        val remaining = buffer.remaining()
        if (remaining == 0) return true
        val factor = if (monoUsb) 2 else 1
        if (NativeAudioBridge.free() < remaining * factor) {
            if (++esperas % 500 == 1) NativeAudioBridge.log("espera: libre=${NativeAudioBridge.free()} bloque=$remaining")
            return false
        }
        if (!haveBase) {
            // Frames ya enviados más los que quedan en cola: aquí empieza este bloque
            baseUs = pts
            baseFrame = NativeEngine.usbFrames() + NativeEngine.usbPending() / 4
            haveBase = true
        }
        if (scratch.size < remaining) scratch = ByteArray(remaining * 2)
        buffer.get(scratch, 0, remaining)
        if (nativeIs16) beat.feed(scratch, remaining, curCh)
        if (monoUsb) {
            val out = duplicarMono(scratch.copyOf(remaining))
            NativeAudioBridge.write(out, out.size)
        } else {
            NativeAudioBridge.write(scratch, remaining)
        }
        return true
    }

    override fun getCurrentPositionUs(sourceEnded: Boolean): Long {
        if (nativeOn && NativeAudioBridge.activeUsb && haveBase && NativeAudioBridge.usbRate > 0) {
            val frames = NativeEngine.usbFrames() - baseFrame
            return baseUs + frames * 1_000_000L / NativeAudioBridge.usbRate
        }
        return super.getCurrentPositionUs(sourceEnded)
    }

    override fun hasPendingData(): Boolean =
        if (nativeOn && NativeAudioBridge.activeUsb) NativeEngine.usbPending() > 0 else super.hasPendingData()

    override fun isEnded(): Boolean =
        if (nativeOn && NativeAudioBridge.activeUsb) endRequested && NativeEngine.usbPending() == 0 else super.isEnded()

    override fun playToEndOfStream() {
        if (nativeOn && NativeAudioBridge.activeUsb) endRequested = true else super.playToEndOfStream()
    }

    // Convierte 16 bits mono a estéreo: cada muestra se repite en izquierda y derecha
    private fun duplicarMono(src: ByteArray): ByteArray {
        val dst = ByteArray(src.size * 2)
        var o = 0
        var i = 0
        while (i + 1 < src.size) {
            dst[o] = src[i]
            dst[o + 1] = src[i + 1]
            dst[o + 2] = src[i]
            dst[o + 3] = src[i + 1]
            o += 4
            i += 2
        }
        return dst.copyOf(o)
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
        if (nativeOn) NativeAudioBridge.setVolume(if (NativeAudioBridge.bypassFx) 1f else volume)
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
        haveBase = false
        endRequested = false
        if (nativeOn && NativeAudioBridge.activeUsb) return  // USB: se mantiene el audio en cola
        if (nativeOn) {
            if (nativeIs16 && !NativeAudioBridge.bypassFx) fx.flush()
            NativeAudioBridge.flush()
        }
    }

    override fun reset() {
        super.reset()
        haveBase = false
        endRequested = false
        if (nativeOn) {
            NativeAudioBridge.close()
            nativeOn = false
        }
    }
}
