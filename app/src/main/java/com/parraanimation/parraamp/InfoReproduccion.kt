package com.parraanimation.parraamp

import android.content.Context
import android.media.AudioDeviceInfo
import android.media.AudioManager
import android.net.Uri
import android.provider.OpenableColumns
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.exoplayer.ExoPlayer

/** Texto del cintillo, en inglés, separado por comas. */
object InfoReproduccion {
    private var uriCache: String? = null
    private var tamanoCache = "—"

    /** soloTecnico = true: sin título, artista, álbum, año, género ni duración (ya se ven en la pantalla del reproductor). */
    fun texto(ctx: Context, soloTecnico: Boolean = false): String {
        val app = ctx.applicationContext
        val p = FidelidacFx.player ?: return "No playback"
        val item = p.currentMediaItem ?: return "No playback"
        val md = item.mediaMetadata
        val fmt: Format? = (p as? ExoPlayer)?.audioFormat
        val partes = mutableListOf<String>()

        if (!soloTecnico) {
            partes += "Title: ${md.title ?: "unknown"}"
            md.artist?.let { partes += "Artist: $it" }
            md.albumTitle?.let { partes += "Album: $it" }
            md.releaseYear?.let { partes += "Year: $it" }
            md.genre?.let { partes += "Genre: $it" }
            if (p.duration > 0 && p.duration != C.TIME_UNSET) partes += "Duration: ${mmss(p.duration)}"
        }
        partes += "Size: ${tamano(app, item.localConfiguration?.uri)}"

        val mime = fmt?.sampleMimeType ?: ""
        partes += "Format: ${nombreFormato(mime)}"
        val sr = fmt?.sampleRate ?: Format.NO_VALUE
        if (sr > 0) partes += "Sample rate: ${sr / 1000.0} kHz"
        val bits = bitsDe(fmt?.pcmEncoding ?: Format.NO_VALUE)
        if (bits != null) partes += "Bit depth: $bits"
        fmt?.channelCount?.takeIf { it > 0 }?.let { partes += "Channels: $it" }
        fmt?.bitrate?.takeIf { it > 0 }?.let { partes += "Bitrate: ${it / 1000} kbps" }
        partes += "Quality: ${calidad(mime, sr, bits)}"

        // Procesamiento: solo el estado del ecualizador y los efectos activos
        partes += if (FidelidacFx.enabled) "Equalizer on" else "Equalizer off"
        if (FidelidacFx.reverb > 0f) partes += "Reverb ${(FidelidacFx.reverb * 100).toInt()}%"
        if (FidelidacFx.espacial > 0f) partes += "Spatial ${(FidelidacFx.espacial * 100).toInt()}%"
        if (FidelidacFx.balance != 0f) {
            partes += "Balance ${if (FidelidacFx.balance < 0f) "left" else "right"} ${(kotlin.math.abs(FidelidacFx.balance) * 100).toInt()}%"
        }
        if (FidelidacFx.mono) partes += "Mono"
        if (FidelidacFx.limiterOn) partes += "Limiter on"
        if (FidelidacFx.speed != 1f) {
            partes += "Speed ${"%.2f".format(FidelidacFx.speed)}x" + if (FidelidacFx.keepPitch) " (pitch kept)" else ""
        }
        partes += if (FidelidacFx.dither) (if (FidelidacFx.ditherShaped) "Dither shaped" else "Dither TPDF") else "Dither off"

        val am = app.getSystemService(Context.AUDIO_SERVICE) as AudioManager
        val salidas = am.getDevices(AudioManager.GET_DEVICES_OUTPUTS)
        val dac = salidas.firstOrNull { esUsb(it) }
        val activa = dac
            ?: salidas.firstOrNull { it.type == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP }
            ?: salidas.firstOrNull { it.type == AudioDeviceInfo.TYPE_WIRED_HEADPHONES || it.type == AudioDeviceInfo.TYPE_WIRED_HEADSET }
            ?: salidas.firstOrNull { it.type == AudioDeviceInfo.TYPE_BUILTIN_SPEAKER }
        partes += "Output: " + (activa?.let { nombreTipo(it.type) + ", " + it.productName } ?: "unknown")
        if (dac != null) {
            partes += "DAC: ${dac.productName}"
            val rates = dac.sampleRates.filter { it > 0 }.distinct().sorted()
            if (rates.isNotEmpty()) partes += "DAC rates: " + rates.joinToString(" / ") { "${it / 1000.0} kHz" }
        } else {
            partes += "DAC: none"
        }
        return partes.joinToString(", ")
    }

    private fun esUsb(d: AudioDeviceInfo) =
        d.type == AudioDeviceInfo.TYPE_USB_DEVICE || d.type == AudioDeviceInfo.TYPE_USB_HEADSET || d.type == AudioDeviceInfo.TYPE_USB_ACCESSORY

    private fun nombreTipo(t: Int): String = when (t) {
        AudioDeviceInfo.TYPE_BLUETOOTH_A2DP -> "Bluetooth"
        AudioDeviceInfo.TYPE_WIRED_HEADPHONES, AudioDeviceInfo.TYPE_WIRED_HEADSET -> "Cable"
        AudioDeviceInfo.TYPE_BUILTIN_SPEAKER -> "Speaker"
        AudioDeviceInfo.TYPE_USB_DEVICE, AudioDeviceInfo.TYPE_USB_HEADSET, AudioDeviceInfo.TYPE_USB_ACCESSORY -> "USB"
        else -> "Other"
    }

    private fun nombreFormato(mime: String): String = when (mime) {
        "audio/flac" -> "FLAC"
        "audio/alac" -> "ALAC"
        "audio/mp4a-latm" -> "AAC"
        "audio/mpeg" -> "MP3"
        "audio/opus" -> "Opus"
        "audio/vorbis" -> "Vorbis"
        "audio/raw" -> "PCM"
        "" -> "unknown"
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
            hires && sinPerdida -> "Hi-Res, lossless"
            hires -> "Hi-Res"
            cd && sinPerdida -> "CD quality, lossless"
            cd -> "CD quality"
            sinPerdida -> "lossless"
            else -> "lossy"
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
