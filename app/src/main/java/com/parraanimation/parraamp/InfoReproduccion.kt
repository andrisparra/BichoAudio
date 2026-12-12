package com.parraanimation.parraamp

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.exoplayer.ExoPlayer

/** Texto del cintillo: información de la canción, calidad, procesamiento y salida. */
object InfoReproduccion {
    private var uriCache: String? = null
    private var tamanoCache = "—"

    /** soloTecnico = true omite título, artista, álbum, año y género (ya se ven en la pantalla del reproductor). */
    fun texto(ctx: Context, soloTecnico: Boolean = false): String {
        val app = ctx.applicationContext
        val p = FidelidacFx.player ?: return "Sin reproducción"
        val item = p.currentMediaItem ?: return "Sin reproducción"
        val md = item.mediaMetadata
        val fmt: Format? = (p as? ExoPlayer)?.audioFormat
        val partes = mutableListOf<String>()

        if (!soloTecnico) {
            partes += "CANCIÓN: ${md.title ?: "sin título"}"
            md.artist?.let { partes += "ARTISTA: $it" }
            md.albumTitle?.let { partes += "ÁLBUM: $it" }
            md.releaseYear?.let { partes += "AÑO: $it" }
            md.genre?.let { partes += "GÉNERO: $it" }
        }
        if (p.duration > 0 && p.duration != C.TIME_UNSET) partes += "DURACIÓN: ${mmss(p.duration)}"
        partes += "TAMAÑO: ${tamano(app, item.localConfiguration?.uri)}"

        val mime = fmt?.sampleMimeType ?: ""
        partes += "FORMATO: ${nombreFormato(mime)}"
        val sr = fmt?.sampleRate ?: Format.NO_VALUE
        if (sr > 0) partes += "MUESTREO: ${sr / 1000.0} kHz"
        val bits = bitsDe(fmt?.pcmEncoding ?: Format.NO_VALUE)
        if (bits != null) partes += "PROFUNDIDAD: $bits"
        fmt?.channelCount?.takeIf { it > 0 }?.let { partes += "CANALES: $it" }
        fmt?.bitrate?.takeIf { it > 0 }?.let { partes += "TASA: ${it / 1000} kbps" }
        partes += "CALIDAD: ${calidad(mime, sr, bits)}"

        val proc = mutableListOf<String>()
        proc += if (FidelidacFx.enabled) "EQ activo" else "EQ apagado"
        FidelidacFx.autoEqName?.let { proc += "AutoEQ: $it" }
        if (FidelidacFx.eqDb.any { kotlin.math.abs(it) > 0.05f }) {
            proc += "bandas " + FidelidacFx.eqDb.joinToString(",") { "%+.0f".format(it) }
        }
        if (FidelidacFx.bassDb != 0f) proc += "graves ${"%+.0f".format(FidelidacFx.bassDb)}"
        if (FidelidacFx.trebleDb != 0f) proc += "agudos ${"%+.0f".format(FidelidacFx.trebleDb)}"
        if (FidelidacFx.reverb > 0f) proc += "reverb ${(FidelidacFx.reverb * 100).toInt()}%"
        if (FidelidacFx.espacial > 0f) proc += "espacial ${(FidelidacFx.espacial * 100).toInt()}%"
        if (FidelidacFx.balance != 0f) proc += "balance ${(FidelidacFx.balance * 100).toInt()}%"
        if (FidelidacFx.mono) proc += "mono"
        if (FidelidacFx.limiterOn) proc += "limitador"
        if (FidelidacFx.speed != 1f) {
            proc += "velocidad ${"%.2f".format(FidelidacFx.speed)}x" + if (FidelidacFx.keepPitch) " (tono fijo)" else ""
        }
        proc += if (FidelidacFx.dither) (if (FidelidacFx.ditherShaped) "dither modelado" else "dither TPDF") else "dither apagado"
        partes += "PROCESAMIENTO: " + proc.joinToString(" · ")

        val am = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val salidas = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val dac = salidas.firstOrNull { esUsb(it) }
        val activa = dac
            ?: salidas.firstOrNull { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP }
            ?: salidas.firstOrNull { it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET }
            ?: salidas.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
        partes += "SALIDA: " + (activa?.let { nombreTipo(it.type) + " · " + it.productName } ?: "desconocida")
        if (dac != null) {
            partes += "DAC: ${dac.productName}"
            val rates = dac.sampleRates.filter { it > 0 }.distinct().sorted()
            if (rates.isNotEmpty()) partes += "DAC FRECUENCIAS: " + rates.joinToString(" / ") { "${it / 1000.0} kHz" }
        } else {
            partes += "DAC: ninguno conectado"
        }
        return partes.joinToString("   ·   ")
    }

    private fun esUsb(d: AudioDeviceInfo) =
        d.type == AudioDeviceInfo.TYPE_USB_DEVICE || d.type == AudioDeviceInfo.TYPE_USB_HEADSET || d.type == AudioDeviceInfo.TYPE_USB_ACCESSORY

    private fun nombreTipo(t: Int): String = when (t) {
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Cable"
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Altavoz"
        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB"
        else -> "Otra salida"
    }

    private fun nombreFormato(mime: String): String = when (mime) {
        "audio/flac" -> "FLAC"
        "audio/alac" -> "ALAC"
        "audio/mp4a-latm" -> "AAC"
        "audio/mpeg" -> "MP3"
        "audio/opus" -> "Opus"
        "audio/vorbis" -> "Vorbis"
        "audio/raw" -> "PCM"
        "" -> "desconocido"
        else -> mime.removePrefix("audio/")
    }

    private fun bitsDe(enc: Int): String? = when (enc) {
        C.ENCODING_PCM_16BIT -> "16 bit"
        C.ENCODING_PCM_24BIT -> "24 bit"
        C.ENCODING_PCM_32BIT -> "32 bit"
        C.ENCODING_PCM_FLOAT -> "float 32 bit"
        else -> null
    }

    private fun calidad(mime: String, sr: Int, bits: String?): String {
        val sinPerdida = mime == "audio/flac" || mime == "audio/alac" || mime == "audio/raw"
        val hires = sr > 48000 || bits == "24 bit" || bits == "32 bit" || bits == "float 32 bit"
        val cd = bits == "16 bit" && (sr == 44100 || sr == 48000)
        return when {
            hires && sinPerdida -> "HI-RES · sin pérdida"
            hires -> "HI-RES"
            cd && sinPerdida -> "CD QUALITY · sin pérdida"
            cd -> "CD QUALITY"
            sinPerdida -> "sin pérdida"
            else -> "con pérdida"
        }
    }

    private fun mmss(ms: Long): String {
        val s = ms / 1000
        return "%d:%02d".format(s / 60, s % 60)
    }

    private fun tamano(app: Context, uri: Uri?): String {
        if (uri == null) return "—"
        val s = uri.toString()
        if (s != uriCache) {
            uriCache = s
            tamanoCache = try {
                app.contentResolver.query(uri, arrayOf(OpenableColumns.SIZE), null, null, null)?.use { c ->
                    if (c.moveToFirst() && !c.isNull(0)) "%.1f MB".format(c.getLong(0) / 1_048_576.0) else "—"
                } ?: "—"
            } catch (e: Exception) {
                "—"
            }
        }
        return tamanoCache
    }
}
