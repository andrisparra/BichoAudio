package com.parraanimation.parraamp

import android.content.Context
import androidx.media3.common.Player
import androidx.media3.common.PlaybackParameters
import android.content.SharedPreferences
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import java.nio.ByteBuffer
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

// Ajustes de sonido globales: valen para todas las canciones y se guardan en el teléfono.
// La app y el servicio de reproducción viven en el mismo proceso, por eso comparten este objeto.
object FidelidacFx {
    const val EQ_BANDS = 10
    val EQ_FREQS = floatArrayOf(31f, 62f, 125f, 250f, 500f, 1000f, 2000f, 4000f, 8000f, 16000f)
    // Tipos de banda: campana, shelf bajo, shelf alto, pasa-bajos, pasa-altos, notch
    const val TYPE_PEAK = 0
    const val TYPE_LOW_SHELF = 1
    const val TYPE_HIGH_SHELF = 2
    const val TYPE_LOW_PASS = 3
    const val TYPE_HIGH_PASS = 4
    const val TYPE_NOTCH = 5

    @Volatile var bassDb: Float = 0f
        private set
    @Volatile var trebleDb: Float = 0f
        private set
    @Volatile var reverb: Float = 0f
        private set
    // Tamaño de sala (retroalimentación) y amortiguación de la reverb
    @Volatile var reverbRoom: Float = 0.84f
        private set
    @Volatile var reverbDamp: Float = 0.2f
        private set
    @Volatile var stereo: Float = 0f
        private set
    @Volatile var hiResFloat: Boolean = false
        private set
    // Voz (centro) y música (lados): 1 = normal, 0 = silencio, 1.5 = más fuerte.
    @Volatile var voiceGain: Float = 1f
        private set
    @Volatile var musicGain: Float = 1f
        private set
    // Audio mono: junta izquierda y derecha en una sola señal
    @Volatile var mono: Boolean = false
        private set
    // Ecualizador de 10 bandas, en dB (-12 a +12). Se reemplaza el arreglo entero en cada cambio.
    // Balance: -1 izquierda, 0 centro, +1 derecha
    @Volatile var balance: Float = 0f
        private set
    // Velocidad de reproducción (0.5x a 2x)
    @Volatile var speed: Float = 1f
        private set
    // Dithering al bajar a 16 bits (activo por defecto)
    @Volatile var dither: Boolean = true
        private set
    // Reproductor activo, lo asigna PlaybackService
    @Volatile var player: Player? = null
    // Limitador de picos (umbral -0.5 dB)
    @Volatile var limiterOn: Boolean = false
    // Espacial: 0 a 1 (ensanchado y retardo del canal derecho)
    @Volatile var rmsSum: Double = 0.0
    @Volatile var rmsN: Long = 0L
    // Dithering con modelado de ruido (mueve el ruido a frecuencias poco audibles)
    @Volatile var ditherShaped: Boolean = false
        private set
    @Volatile var espacial: Float = 0f
        private set
    // Pitch independiente de la velocidad
    @Volatile var keepPitch: Boolean = false
        private set
    // Medidor: pico reciente (lineal) y veces que se pasó de 0 dB
    @Volatile var peakNow: Float = 0f
    @Volatile var clipCount: Int = 0
    // Minutos de reproducción acumulados (aviso de descanso)
    @Volatile var listenMinutes: Int = 0
        private set
    private val mainHandler = android.os.Handler(android.os.Looper.getMainLooper())
    private var sleepRunnable: Runnable? = null
    private var listenRunnable: Runnable? = null
    @Volatile var eqDb: FloatArray = FloatArray(EQ_BANDS)
        private set
    @Volatile var eqType: IntArray = IntArray(EQ_BANDS) { TYPE_PEAK }
        private set
    @Volatile var eqQ: FloatArray = FloatArray(EQ_BANDS) { 1.1f }
        private set
    // Frecuencia de cada banda: AutoEq la cambia; por defecto son las 10 fijas
    @Volatile var eqFreq: FloatArray = EQ_FREQS.copyOf()
        private set
    // Preamp en dB: AutoEq lo usa para dejar margen y evitar saturación
    @Volatile var preampDb: Float = 0f
        private set
    // Nombre del preset AutoEq activo (se recuerda al volver a la pantalla)
    @Volatile var autoEqName: String? = null
        private set
    @Volatile var enabled: Boolean = true
        private set
    @Volatile var version: Int = 0
        private set

    private var prefs: SharedPreferences? = null
    val processor = FxAudioProcessor()

    fun init(ctx: Context) {
        CrashLog.install(ctx)
        CrashLog.paso(ctx, "init Fx")
        startListenCounter()
        if (prefs != null) return
        val p = ctx.applicationContext.getSharedPreferences("fx", Context.MODE_PRIVATE)
        prefs = p
        try {
            cargarAjustes(p)
        } catch (e: Exception) {
            // Ajuste guardado con otro tipo por una versión anterior: se quita solo ese y se reintenta
            CrashLog.paso(ctx, "ajuste incompatible: ${e.javaClass.simpleName}; se quita 'mono'")
            p.edit().remove("mono").apply()
            try {
                cargarAjustes(p)
            } catch (e2: Exception) {
                CrashLog.paso(ctx, "ajustes ilegibles; se restablecen todos")
                p.edit().clear().apply()
                cargarAjustes(p)
            }
        }
        version += 1
    }

    private fun cargarAjustes(p: android.content.SharedPreferences) {
        limiterOn = p.getString("limiter", "0") == "1"
        espacial = p.getString("espacial", "0")?.toFloatOrNull() ?: 0f
        bassDb = p.getFloat("bass", 0f)
        trebleDb = p.getFloat("treble", 0f)
        reverb = p.getFloat("reverb", 0f)
        reverbRoom = p.getFloat("reverb_room", 0.84f)
        reverbDamp = p.getFloat("reverb_damp", 0.2f)
        stereo = p.getFloat("stereo", 0f)
        hiResFloat = p.getBoolean("hirez_float", false)
        voiceGain = p.getFloat("voice", 1f)
        musicGain = p.getFloat("music", 1f)
        mono = p.getBoolean("mono", false)
        eqDb = FloatArray(EQ_BANDS) { p.getFloat("eqv2_$it", 0f) }
        eqType = IntArray(EQ_BANDS) { p.getInt("type$it", TYPE_PEAK) }
        eqQ = FloatArray(EQ_BANDS) { p.getFloat("q$it", 1.1f) }
        enabled = p.getBoolean("enabled", true)
        ditherShaped = p.getString("dither_shaped", "0") == "1"
    }

    fun setMono(v: Boolean) {
        mono = v
        prefs?.edit()?.putBoolean("mono", v)?.apply()
        version += 1
    }
    fun setBalance(v: Float) { balance = v.coerceIn(-1f, 1f); changed("balance", balance) }
    // Debe llamarse desde el hilo principal (la interfaz)
    fun setSpeed(v: Float) {
        speed = v.coerceIn(0.5f, 2f)
        player?.setPlaybackParameters(PlaybackParameters(speed, if (keepPitch) 1f else speed))
    }

    fun setKeepPitch(v: Boolean) {
        keepPitch = v
        player?.setPlaybackParameters(PlaybackParameters(speed, if (v) 1f else speed))
    }

    /** Texto con las ganancias de las bandas y los graves/agudos, para guardar A o B. */
    fun snapshot(): String = buildString {
        for (i in 0 until EQ_BANDS) { append(eqDb[i]); append(',') }
        append('|'); append(bassDb); append('|'); append(trebleDb)
    }

    fun applySnapshot(s: String) {
        try {
            val p = s.split('|')
            val g = p[0].split(',').filter { it.isNotEmpty() }.map { it.toFloat() }
            for (i in 0 until EQ_BANDS) setEq(i, g[i])
            setBass(p[1].toFloat())
            setTreble(p[2].toFloat())
        } catch (_: Exception) {
        }
    }

    /** Apaga la reproducción con fundido de 10 s. minutes = 0 cancela el temporizador. */
    fun setSleepTimer(minutes: Int) {
        sleepRunnable?.let { mainHandler.removeCallbacks(it) }
        sleepRunnable = null
        if (minutes <= 0) return
        val r = Runnable { fadeOut() }
        sleepRunnable = r
        mainHandler.postDelayed(r, minutes * 60_000L)
    }

    private fun fadeOut() {
        val p = player ?: return
        val inicio = p.volume
        val pasos = 50
        var paso = 0
        val tick = object : Runnable {
            override fun run() {
                paso++
                p.volume = (inicio * (1f - paso / pasos.toFloat())).coerceAtLeast(0f)
                if (paso < pasos) {
                    mainHandler.postDelayed(this, 200L)
                } else {
                    p.pause()
                    p.volume = 1f
                    sleepRunnable = null
                }
            }
        }
        mainHandler.post(tick)
    }

    fun resetListenMinutes() { listenMinutes = 0 }

    private fun startListenCounter() {
        if (listenRunnable != null) return
        val r = object : Runnable {
            override fun run() {
                if (player?.isPlaying == true) listenMinutes++
                mainHandler.postDelayed(this, 60_000L)
            }
        }
        listenRunnable = r
        mainHandler.postDelayed(r, 60_000L)
    }
    fun setDither(v: Boolean) {
        dither = v
        savePref("dither", if (v) "1" else "0")
        version += 1
    }

    /** Restablece todo el ecualizador: bandas, graves, agudos, preamp y AutoEQ. */
    fun resetEqualizer() {
        autoEqName = null
        savePref("autoeq_name", null)
        savePref("autoeq_data", null)
        preampDb = 0f
        eqFreq = EQ_FREQS.copyOf()
        eqDb = FloatArray(EQ_BANDS)
        eqType = IntArray(EQ_BANDS) { TYPE_PEAK }
        eqQ = FloatArray(EQ_BANDS) { 1.1f }
        bassDb = 0f
        trebleDb = 0f
        val e = prefs?.edit()
        if (e != null) {
            for (i in 0 until EQ_BANDS) {
                e.putFloat("eqv2_$i", 0f)
                e.putInt("type$i", TYPE_PEAK)
            }
            e.putFloat("bass", 0f)
            e.putFloat("treble", 0f)
            e.apply()
        }
        version += 1
    }

    fun setDitherShaped(v: Boolean) {
        ditherShaped = v
        savePref("dither_shaped", if (v) "1" else "0")
    }

    /** Clave de salida de audio: bluetooth, usb, cable o altavoz (aproximación según dispositivos conectados). */
    fun outputKey(ctx: Context): String {
        val am = ctx.applicationContext.getSystemService(Context.AUDIO_SERVICE) as android.media.AudioManager
        val tipos = am.getDevices(android.media.AudioManager.GET_DEVICES_OUTPUTS).map { it.type }
        return when {
            tipos.any { it == android.media.AudioDeviceInfo.TYPE_BLUETOOTH_A2DP || it == android.media.AudioDeviceInfo.TYPE_BLE_HEADSET } -> "bluetooth"
            tipos.any { it == android.media.AudioDeviceInfo.TYPE_USB_DEVICE || it == android.media.AudioDeviceInfo.TYPE_USB_HEADSET } -> "usb"
            tipos.any { it == android.media.AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it == android.media.AudioDeviceInfo.TYPE_WIRED_HEADSET } -> "cable"
            else -> "altavoz"
        }
    }

    /** Aplica el perfil de la canción, si no hay, el del álbum, luego el de la salida, y por último el general. */
    fun applyProfileFor(mediaId: String?, album: String?, output: String?) {
        val s = mediaId?.let { loadPref("perfil_cancion_$it") }
            ?: album?.let { loadPref("perfil_album_$it") }
            ?: output?.let { loadPref("perfil_salida_$it") }
            ?: loadPref("perfil_general")
        if (s == null) return
        clearAutoEq()
        applySnapshot(s)
    }

    fun guardarPerfil(tipo: String, mediaId: String?, album: String?, output: String?): String {
        val clave = when (tipo) {
            "cancion" -> mediaId?.let { "perfil_cancion_$it" }
            "album" -> album?.let { "perfil_album_$it" }
            "salida" -> output?.let { "perfil_salida_$it" }
            else -> "perfil_general"
        } ?: return "No hay datos para ese perfil"
        savePref(clave, snapshot())
        return "Perfil guardado"
    }

    fun setLimiter(v: Boolean) {
        limiterOn = v
        savePref("limiter", if (v) "1" else "0")
        version += 1
    }

    fun setEspacial(v: Float) {
        espacial = v.coerceIn(0f, 1f)
        savePref("espacial", espacial.toString())
        version += 1
    }

    fun setBass(v: Float) { bassDb = v.coerceIn(-10f, 10f); changed("bass", bassDb) }
    fun setTreble(v: Float) { trebleDb = v.coerceIn(-10f, 10f); changed("treble", trebleDb) }
    fun setReverb(v: Float) { reverb = v.coerceIn(0f, 1f); changed("reverb", reverb) }

    /** Preset de reverb: tamaño de sala (0.5 a 0.95), amortiguación (0 a 0.9) y mezcla (0 a 1). */
    fun setReverbPreset(room: Float, damp: Float, wet: Float) {
        reverbRoom = room.coerceIn(0.5f, 0.95f)
        reverbDamp = damp.coerceIn(0f, 0.9f)
        val e = prefs?.edit()
        if (e != null) {
            e.putFloat("reverb_room", reverbRoom)
            e.putFloat("reverb_damp", reverbDamp)
            e.apply()
        }
        setReverb(wet)
    }
    fun setStereo(v: Float) { stereo = v.coerceIn(0f, 1f); changed("stereo", stereo) }
    fun setVoice(v: Float) { voiceGain = v.coerceIn(0f, 1.5f); changed("voice", voiceGain) }
    fun setMusic(v: Float) { musicGain = v.coerceIn(0f, 1.5f); changed("music", musicGain) }
    fun setBandType(band: Int, type: Int) {
        if (band !in 0 until EQ_BANDS) return
        val a = eqType.copyOf()
        a[band] = type
        eqType = a
        version += 1
        prefs?.edit()?.putInt("type$band", type)?.apply()
    }
    fun setEnabled(v: Boolean) {
        enabled = v
        version += 1
        prefs?.edit()?.putBoolean("enabled", v)?.apply()
    }
    fun setHiResFloat(v: Boolean) {
        hiResFloat = v
        prefs?.edit()?.putBoolean("hirez_float", v)?.apply()
    }

    fun setEq(band: Int, v: Float) {
        if (band !in 0 until EQ_BANDS) return
        val a = eqDb.copyOf()
        a[band] = v.coerceIn(-12f, 12f)
        eqDb = a
        changed("eqv2_$band", a[band])
    }

    /** Deja todo en cero: el audio vuelve a pasar sin tocarse. */
    fun resetAll() {
        bassDb = 0f; trebleDb = 0f; reverb = 0f; stereo = 0f
        reverbRoom = 0.84f; reverbDamp = 0.2f
        voiceGain = 1f; musicGain = 1f; mono = false
        eqDb = FloatArray(EQ_BANDS)
        eqType = IntArray(EQ_BANDS) { TYPE_PEAK }
        eqQ = FloatArray(EQ_BANDS) { 1.1f }
        eqFreq = EQ_FREQS.copyOf()
        preampDb = 0f
        enabled = true
        version += 1
        prefs?.edit()?.apply {
            putFloat("bass", 0f); putFloat("treble", 0f); putFloat("reverb", 0f); putFloat("stereo", 0f); putFloat("reverb_room", 0.84f); putFloat("reverb_damp", 0.2f)
            putFloat("voice", 1f); putFloat("music", 1f); putBoolean("mono", false)
            for (i in 0 until EQ_BANDS) {
                putFloat("eqv2_$i", 0f); putInt("type$i", TYPE_PEAK); putFloat("q$i", 1.1f)
            }
            putBoolean("enabled", true)
        }?.apply()
    }

    /** Guarda y guarda en preferencias un valor de interfaz (texto o null para borrarlo). */
    fun savePref(key: String, v: String?) {
        val e = prefs?.edit() ?: return
        if (v == null) e.remove(key) else e.putString(key, v)
        e.apply()
    }

    fun loadPref(key: String): String? = try { prefs?.getString(key, null) } catch (e: ClassCastException) { null }

    /** Aplica un perfil de AutoEq y lo guarda para que se recuerde al reiniciar. */
    fun activateAutoEq(name: String, preamp: Float, freqs: FloatArray, gains: FloatArray, types: IntArray, qs: FloatArray) {
        applyAutoEq(preamp, freqs, gains, types, qs)
        autoEqName = name
        val sb = StringBuilder().append(preamp).append('|')
        for (i in 0 until EQ_BANDS) {
            if (i > 0) sb.append(';')
            sb.append(freqs[i]).append(',').append(gains[i]).append(',').append(types[i]).append(',').append(qs[i])
        }
        savePref("autoeq_name", name)
        savePref("autoeq_data", sb.toString())
    }

    /** Vuelve a aplicar el perfil AutoEq guardado, si existe. */
    fun restoreAutoEq() {
        val name = loadPref("autoeq_name") ?: return
        val data = loadPref("autoeq_data") ?: return
        try {
            val head = data.split('|')
            val preamp = head[0].toFloat()
            val bands = head[1].split(';')
            if (bands.size != EQ_BANDS) return
            val f = FloatArray(EQ_BANDS)
            val g = FloatArray(EQ_BANDS)
            val t = IntArray(EQ_BANDS)
            val q = FloatArray(EQ_BANDS)
            for (i in 0 until EQ_BANDS) {
                val p = bands[i].split(',')
                f[i] = p[0].toFloat()
                g[i] = p[1].toFloat()
                t[i] = p[2].toInt()
                q[i] = p[3].toFloat()
            }
            applyAutoEq(preamp, f, g, t, q)
            autoEqName = name
        } catch (e: Exception) {
            clearAutoEq()
        }
    }

    /** Aplica un perfil de AutoEq: 10 filtros con su frecuencia, ganancia, tipo y Q. No se guarda en el teléfono. */
    fun applyAutoEq(preamp: Float, freqs: FloatArray, gains: FloatArray, types: IntArray, qs: FloatArray) {
        preampDb = preamp
        eqFreq = freqs.copyOf()
        eqDb = gains.copyOf()
        eqType = types.copyOf()
        eqQ = qs.copyOf()
        version += 1
    }

    /** Quita AutoEq y regresa a los ajustes manuales guardados. */
    fun clearAutoEq() {
        autoEqName = null
        savePref("autoeq_name", null)
        savePref("autoeq_data", null)
        val p = prefs
        applyAutoEq(
            0f,
            EQ_FREQS,
            FloatArray(EQ_BANDS) { p?.getFloat("eqv2_$it", 0f) ?: 0f },
            IntArray(EQ_BANDS) { p?.getInt("type$it", TYPE_PEAK) ?: TYPE_PEAK },
            FloatArray(EQ_BANDS) { p?.getFloat("q$it", 1.1f) ?: 1.1f }
        )
    }

    /** Coeficientes [b0, b1, b2, a1, a2] de un filtro, con la misma fórmula que usa el audio. */
    fun coefficients(type: Int, rate: Int, freq: Double, gainDb: Double, q: Double): DoubleArray {
        val b = Biquad()
        applyBand(b, rate, type, freq, gainDb, q)
        return doubleArrayOf(b.b0, b.b1, b.b2, b.a1, b.a2)
    }

    private fun changed(key: String, v: Float) {
        version += 1
        prefs?.edit()?.putFloat(key, v)?.apply()
    }
}

// ---- Piezas de DSP ----

private class Biquad {
    var b0 = 1.0; var b1 = 0.0; var b2 = 0.0; var a1 = 0.0; var a2 = 0.0
    var z1 = 0.0; var z2 = 0.0
    fun set(nb0: Double, nb1: Double, nb2: Double, na1: Double, na2: Double) {
        b0 = nb0; b1 = nb1; b2 = nb2; a1 = na1; a2 = na2
    }
    fun clear() { z1 = 0.0; z2 = 0.0 }
    fun process(x: Double): Double {
        val y = b0 * x + z1
        z1 = b1 * x - a1 * y + z2
        z2 = b2 * x - a2 * y
        return y
    }
}

// Filtro "shelf" (graves o agudos) con la fórmula estándar RBJ
private fun setShelf(b: Biquad, rate: Int, f0: Double, gainDb: Double, high: Boolean) {
    val f = minOf(f0, rate * 0.45)
    val a = 10.0.pow(gainDb / 40.0)
    val w0 = 2.0 * PI * f / rate
    val cosw = cos(w0)
    val sinw = sin(w0)
    val alpha = sinw / 2.0 * sqrt(2.0)
    val sA = 2.0 * sqrt(a) * alpha
    val b0: Double; val b1: Double; val b2: Double
    val a0: Double; val a1: Double; val a2: Double
    if (!high) {
        b0 = a * ((a + 1) - (a - 1) * cosw + sA)
        b1 = 2 * a * ((a - 1) - (a + 1) * cosw)
        b2 = a * ((a + 1) - (a - 1) * cosw - sA)
        a0 = (a + 1) + (a - 1) * cosw + sA
        a1 = -2 * ((a - 1) + (a + 1) * cosw)
        a2 = (a + 1) + (a - 1) * cosw - sA
    } else {
        b0 = a * ((a + 1) + (a - 1) * cosw + sA)
        b1 = -2 * a * ((a - 1) + (a + 1) * cosw)
        b2 = a * ((a + 1) + (a - 1) * cosw - sA)
        a0 = (a + 1) - (a - 1) * cosw + sA
        a1 = 2 * ((a - 1) - (a + 1) * cosw)
        a2 = (a + 1) - (a - 1) * cosw - sA
    }
    b.set(b0 / a0, b1 / a0, b2 / a0, a1 / a0, a2 / a0)
}

// Tipos de banda del ecualizador (fórmulas RBJ): campana, shelves, pasa-altos, pasa-bajos y notch
private fun applyBand(b: Biquad, rate: Int, type: Int, f0: Double, gainDb: Double, q: Double) {
    when (type) {
        FidelidacFx.TYPE_LOW_SHELF -> setShelf(b, rate, f0, gainDb, false)
        FidelidacFx.TYPE_HIGH_SHELF -> setShelf(b, rate, f0, gainDb, true)
        FidelidacFx.TYPE_LOW_PASS, FidelidacFx.TYPE_HIGH_PASS, FidelidacFx.TYPE_NOTCH -> setFilter(b, rate, f0, q, type)
        else -> setPeak(b, rate, f0, gainDb, q)
    }
}

private fun setFilter(b: Biquad, rate: Int, f0: Double, q: Double, type: Int) {
    val f = minOf(f0, rate * 0.45)
    val w0 = 2.0 * PI * f / rate
    val cosw = cos(w0)
    val alpha = sin(w0) / (2.0 * q)
    val b0: Double
    val b1: Double
    val b2: Double
    when (type) {
        FidelidacFx.TYPE_LOW_PASS -> { b0 = (1 - cosw) / 2; b1 = 1 - cosw; b2 = (1 - cosw) / 2 }
        FidelidacFx.TYPE_HIGH_PASS -> { b0 = (1 + cosw) / 2; b1 = -(1 + cosw); b2 = (1 + cosw) / 2 }
        else -> { b0 = 1.0; b1 = -2 * cosw; b2 = 1.0 } // notch
    }
    val a0 = 1 + alpha
    b.set(b0 / a0, b1 / a0, b2 / a0, -2 * cosw / a0, (1 - alpha) / a0)
}

// Filtro "campana" (una banda del ecualizador) con la fórmula estándar RBJ
private fun setPeak(b: Biquad, rate: Int, f0: Double, gainDb: Double, q: Double) {
    if (abs(gainDb) < 0.05) { b.set(1.0, 0.0, 0.0, 0.0, 0.0); return }
    val f = minOf(f0, rate * 0.45)
    val a = 10.0.pow(gainDb / 40.0)
    val w0 = 2.0 * PI * f / rate
    val cosw = cos(w0)
    val alpha = sin(w0) / (2.0 * q)
    val a0 = 1 + alpha / a
    b.set((1 + alpha * a) / a0, (-2 * cosw) / a0, (1 - alpha * a) / a0, (-2 * cosw) / a0, (1 - alpha / a) / a0)
}

// Reverb tipo Freeverb: 8 filtros peine + 4 pasa-todo por canal
private class Comb(size: Int) {
    private val buf = FloatArray(size)
    private var idx = 0
    private var store = 0f
    fun process(input: Float, feedback: Float, damp: Float): Float {
        val out = buf[idx]
        store = out * (1f - damp) + store * damp
        buf[idx] = input + store * feedback
        idx += 1
        if (idx >= buf.size) idx = 0
        return out
    }
}

private class Allpass(size: Int) {
    private val buf = FloatArray(size)
    private var idx = 0
    fun process(input: Float): Float {
        val b = buf[idx]
        val out = -input + b
        buf[idx] = input + b * 0.5f
        idx += 1
        if (idx >= buf.size) idx = 0
        return out
    }
}

/**
 * El motor de efectos en sí: graves, agudos, ecualizador de 8 bandas, ensanchado estéreo y reverb.
 * Lo usan dos caminos: el procesador de audio de ExoPlayer (archivos de 16 bits) y la etapa propia de
 * FidelidacAudioSink (alta resolución), porque ExoPlayer no aplica procesadores con salida en float.
 */
internal class FxEngine {
    private var channels = 2
    private var rate = 44100
    private var seenVersion = -1
    var bypass = true
        private set
    private var outGain = 1f
    private var limGain = 1f
    private var spat = 0f
    private var spatDelay = 0
    private val spatBuf = FloatArray(4096)
    private var spatPos = 0
    private val LIM_THR = 0.944f
    private val LIM_REL = 0.0008f
    private var balL = 1f
    private var balR = 1f
    private var width = 1f
    private var wetGain = 0f
    private var feedback = 0.84f
    private var damp = 0.2f
    private var voiceG = 1f
    private var musicG = 1f
    private var monoOn = false

    var outL = 0f
        private set
    var outR = 0f
        private set

    private val bassL = Biquad()
    private val bassR = Biquad()
    private val trebL = Biquad()
    private val trebR = Biquad()
    private val eqL = Array(FidelidacFx.EQ_BANDS) { Biquad() }
    private val eqR = Array(FidelidacFx.EQ_BANDS) { Biquad() }
    private var combsL = emptyArray<Comb>()
    private var combsR = emptyArray<Comb>()
    private var apL = emptyArray<Allpass>()
    private var apR = emptyArray<Allpass>()

    private companion object {
        val COMB = intArrayOf(1116, 1188, 1277, 1356, 1422, 1491, 1557, 1617)
        val AP = intArrayOf(556, 441, 341, 225)
        const val FEEDBACK = 0.84f
        const val DAMP = 0.2f
        const val EQ_Q = 1.1
    }

    fun configure(channelCount: Int, sampleRate: Int) {
        channels = channelCount.coerceAtLeast(1)
        rate = sampleRate.coerceAtLeast(8000)
        val scale = rate / 44100.0
        fun size(n: Int, spread: Int) = max(1, ((n + spread) * scale).toInt())
        combsL = Array(8) { Comb(size(COMB[it], 0)) }
        combsR = Array(8) { Comb(size(COMB[it], 23)) }
        apL = Array(4) { Allpass(size(AP[it], 0)) }
        apR = Array(4) { Allpass(size(AP[it], 23)) }
        bassL.clear(); bassR.clear(); trebL.clear(); trebR.clear()
        for (b in eqL) b.clear()
        for (b in eqR) b.clear()
        seenVersion = -1
    }

    /** Se llama una vez por bloque de audio: si cambió algún ajuste, recalcula los filtros. */
    fun refresh() {
        val v = FidelidacFx.version
        if (v == seenVersion) return
        seenVersion = v
        val bass = FidelidacFx.bassDb
        val treble = FidelidacFx.trebleDb
        val rev = FidelidacFx.reverb
        feedback = FidelidacFx.reverbRoom
        damp = FidelidacFx.reverbDamp
        val st = FidelidacFx.stereo
        val eq = FidelidacFx.eqDb
        val pre = FidelidacFx.preampDb
        var eqMax = 0f
        var eqFlat = true
        for (i in eq.indices) {
            val g = eq[i]
            if (abs(g) >= 0.05f || FidelidacFx.eqType[i] != FidelidacFx.TYPE_PEAK) eqFlat = false
            eqMax = max(eqMax, g)
        }
        voiceG = FidelidacFx.voiceGain
        musicG = FidelidacFx.musicGain
        monoOn = FidelidacFx.mono
        val bal = FidelidacFx.balance
        balL = if (bal > 0f) 1f - bal else 1f
        balR = if (bal < 0f) 1f + bal else 1f
        spat = FidelidacFx.espacial
        spatDelay = (spat * 0.010f * rate).toInt().coerceIn(0, spatBuf.size - 1)
        bypass = !FidelidacFx.enabled || abs(bass) < 0.05f && abs(treble) < 0.05f && rev < 0.005f && st < 0.005f && eqFlat &&
            voiceG == 1f && musicG == 1f && !monoOn && abs(pre) < 0.05f && !FidelidacFx.limiterOn && FidelidacFx.espacial == 0f && FidelidacFx.balance == 0f
        setShelf(bassL, rate, 120.0, bass.toDouble(), false)
        setShelf(bassR, rate, 120.0, bass.toDouble(), false)
        setShelf(trebL, rate, 6000.0, treble.toDouble(), true)
        setShelf(trebR, rate, 6000.0, treble.toDouble(), true)
        for (i in 0 until FidelidacFx.EQ_BANDS) {
            val f = FidelidacFx.eqFreq[i].toDouble()
            val g = eq[i].toDouble()
            val q = FidelidacFx.eqQ[i].toDouble()
            val t = FidelidacFx.eqType[i]
            applyBand(eqL[i], rate, t, f, g, q)
            applyBand(eqR[i], rate, t, f, g, q)
        }
        width = 1f + 1.4f * st
        wetGain = 0.5f * rev
        // Margen real: se mide el pico de toda la curva (graves, agudos, bandas y preamp)
        // y solo se baja lo necesario para que no sature; el preamp no reduce el volumen.
        // Sin reducir el volumen: el nivel real se mantiene aunque subas graves, agudos o efectos
        outGain = 1f
    }

    // Pico de la respuesta total en dB (incluye el preamp, aunque no se aplica a la señal)
    private fun maxResponseDb(pre: Float): Float {
        val n = FidelidacFx.EQ_BANDS + 2
        val coefs = Array(n) { i ->
            val f: Biquad = if (i == 0) bassL else if (i == 1) trebL else eqL[i - 2]
            doubleArrayOf(f.b0, f.b1, f.b2, f.a1, f.a2)
        }
        var peak = -200.0
        for (k in 0 until 96) {
            val hz = 20.0 * 1000.0.pow(k / 95.0)
            var sum = pre.toDouble()
            for (c in coefs) sum += biquadMagnitudeDb(c, hz, rate)
            if (sum > peak) peak = sum
        }
        return peak.toFloat()
    }

    /** Procesa un cuadro (izquierda y derecha); el resultado queda en [outL] y [outR]. */
    fun process(l0In: Float, r0In: Float) {
        var l0 = l0In
        var r0 = r0In
        val stereoIn = channels == 2
        if (stereoIn && monoOn) {
            val m = (l0 + r0) * 0.5f
            l0 = m
            r0 = m
        }
        // Voz = parte central (M), música = parte de los lados (S)
        if (stereoIn && (voiceG != 1f || musicG != 1f)) {
            val m = (l0 + r0) * 0.5f * voiceG
            val s = (l0 - r0) * 0.5f * musicG
            l0 = m + s
            r0 = m - s
        }
        var ld = trebL.process(bassL.process(l0.toDouble()))
        for (b in eqL) ld = b.process(ld)
        var l = ld.toFloat()
        var r = r0
        if (stereoIn) {
            var rd = trebR.process(bassR.process(r0.toDouble()))
            for (b in eqR) rd = b.process(rd)
            r = rd.toFloat()
        } else {
            r = l
        }
        // Ensanchado estéreo (más lados, centro igual)
        if (stereoIn && width != 1f) {
            val m = (l + r) * 0.5f
            val s = (l - r) * 0.5f * width
            l = m + s
            r = m - s
        }
        // Reverb
        if (wetGain > 0f) {
            val x = (l + r) * 0.015f
            var wl = 0f
            var wr = 0f
            for (c in combsL) wl += c.process(x, feedback, damp)
            for (c in combsR) wr += c.process(x, feedback, damp)
            for (a in apL) wl = a.process(wl)
            for (a in apR) wr = a.process(wr)
            l += wl * wetGain
            r = if (stereoIn) r + wr * wetGain else l
        }
        // Límite duro solo si la señal se pasa de 1.0: sin distorsión en las partes normales
        // Espacial: ensancha la imagen y retrasa levemente el canal derecho (sensación de sala)
        if (stereoIn && spat > 0f) {
            val m = (l + r) * 0.5f
            val sd = (l - r) * 0.5f * (1f + 1.5f * spat)
            l = m + sd
            r = m - sd
            spatBuf[spatPos] = r
            r = spatBuf[(spatPos - spatDelay + spatBuf.size) % spatBuf.size]
            spatPos = (spatPos + 1) % spatBuf.size
        }
        val rl0 = l * outGain * balL
        val rr0 = r * outGain * balR
        // Medición antes del limitador: muestra la saturación que el limitador evita
        val pk = max(abs(rl0), abs(rr0))
        if (pk > FidelidacFx.peakNow) FidelidacFx.peakNow = pk
        if (pk > 1f) FidelidacFx.clipCount++
        // Limitador: baja solo lo necesario cuando el pico pasa del umbral; la recuperación es suave
        var g = 1f
        if (FidelidacFx.limiterOn) {
            val want = if (pk > LIM_THR) LIM_THR / pk else 1f
            limGain = if (want < limGain) want else limGain + (1f - limGain) * LIM_REL
            g = limGain
        }
        outL = (rl0 * g).coerceIn(-1f, 1f)
        outR = (rr0 * g).coerceIn(-1f, 1f)
        FidelidacFx.rmsSum += (outL * outL + outR * outR).toDouble()
        FidelidacFx.rmsN += 2
    }
}

// Procesador de audio de ExoPlayer: se usa con archivos de 16 bits (con salida en float, ExoPlayer no aplica
// procesadores; esos archivos de alta resolución los trata FidelidacAudioSink).
// Si todos los ajustes están en cero, copia el audio tal cual (sin alterarlo).
class FxAudioProcessor : BaseAudioProcessor() {
    private val engine = FxEngine()
    private var channels = 2
    private var isFloat = false
    private var lastBypass = true

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val enc = inputAudioFormat.encoding
        if ((enc != C.ENCODING_PCM_16BIT && enc != C.ENCODING_PCM_FLOAT) || inputAudioFormat.channelCount !in 1..2) {
            return AudioProcessor.AudioFormat.NOT_SET
        }
        return inputAudioFormat
    }

    override fun onFlush() {
        val f = inputAudioFormat
        channels = f.channelCount.coerceAtLeast(1)
        isFloat = f.encoding == C.ENCODING_PCM_FLOAT
        engine.configure(channels, f.sampleRate)
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val size = inputBuffer.remaining()
        if (size == 0) return
        val out = replaceOutputBuffer(size).order(ByteOrder.LITTLE_ENDIAN)
        engine.refresh()
        if (engine.bypass != lastBypass) {
            // Al cambiar entre procesado y paso directo se reinician los filtros, sin estados viejos
            lastBypass = engine.bypass
            engine.configure(channels, inputAudioFormat.sampleRate)
        }
        if (engine.bypass) {
            // Aunque el audio pase directo, se mide el pico para el medidor
            measurePeak(inputBuffer)
            out.put(inputBuffer)
        } else {
            // PCM de 16 bits es little-endian; se lee así en todos los equipos, sin depender del búfer
            val src = inputBuffer.duplicate().order(ByteOrder.LITTLE_ENDIAN)
            process(src, out)
            inputBuffer.position(inputBuffer.limit())
        }
        out.flip()
    }

    private var errL = 0f
    private var errR = 0f

    private fun measurePeak(buf: ByteBuffer) {
        val src = buf.duplicate().order(ByteOrder.LITTLE_ENDIAN)
        var pk = 0f
        var suma = 0.0
        var n = 0L
        if (isFloat) {
            while (src.remaining() >= 4) {
                val v = src.getFloat()
                val a = abs(v)
                if (a > pk) pk = a
                suma += (v * v).toDouble()
                n++
            }
        } else {
            while (src.remaining() >= 2) {
                val v = src.getShort() / 32768f
                val a = abs(v)
                if (a > pk) pk = a
                suma += (v * v).toDouble()
                n++
            }
        }
        if (pk > FidelidacFx.peakNow) FidelidacFx.peakNow = pk
        if (pk > 1f) FidelidacFx.clipCount++
        FidelidacFx.rmsSum += suma
        FidelidacFx.rmsN += n
    }

    // Dithering TPDF: ruido de ±1 LSB que evita la distorsión de cuantización al bajar a 16 bits
    private var seed = 0x2545F491
    private fun nextRand(): Int {
        var x = seed
        x = x xor (x shl 13)
        x = x xor (x ushr 17)
        x = x xor (x shl 5)
        seed = x
        return x
    }
    private fun toPcm16(x: Float, ch: Int): Short {
        if (!x.isFinite()) return 0
        val d = ((nextRand() and 0xFFFF) - (nextRand() and 0xFFFF)) / 65536f
        val dd = if (FidelidacFx.dither) d else 0f
        val v: Float
        if (FidelidacFx.ditherShaped) {
            val prev = if (ch == 0) errL else errR
            v = x * 32767f + dd - prev
        } else {
            v = x * 32767f + dd
        }
        val q = v.roundToInt().coerceIn(-32768, 32767)
        if (FidelidacFx.ditherShaped) {
            val e = q - v
            if (ch == 0) errL = e else errR = e
        }
        return q.toShort()
    }

    private fun process(inp: ByteBuffer, out: ByteBuffer) {
        val stereoIn = channels == 2
        val frameBytes = channels * (if (isFloat) 4 else 2)
        val frames = inp.remaining() / frameBytes
        for (n in 0 until frames) {
            val l: Float
            val r: Float
            if (isFloat) {
                l = inp.getFloat()
                r = if (stereoIn) inp.getFloat() else l
            } else {
                l = inp.getShort() / 32768f
                r = if (stereoIn) inp.getShort() / 32768f else l
            }
            engine.process(l, r)
            if (isFloat) {
                out.putFloat(engine.outL)
                if (stereoIn) out.putFloat(engine.outR)
            } else {
                out.putShort(toPcm16(engine.outL, 0))
                if (stereoIn) out.putShort(toPcm16(engine.outR, 1))
            }
        }
        // Por seguridad: si quedara algún byte suelto, se copia sin tocar
        while (inp.hasRemaining()) out.put(inp.get())
    }
}
