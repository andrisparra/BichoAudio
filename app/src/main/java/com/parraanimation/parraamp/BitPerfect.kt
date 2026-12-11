package com.parraanimation.parraamp

import android.media.AudioAttributes
import android.media.AudioDeviceInfo
import android.media.AudioFormat
import android.media.AudioManager
import android.media.AudioMixerAttributes
import android.os.Build

/** Modo bit-perfect para DAC USB con la API oficial de Android 14 y superior. */
object BitPerfect {
    private val attrs: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .build()

    fun supported(): Boolean = Build.VERSION.SDK_INT >= 34

    /** Primer DAC USB conectado, o null si no hay ninguno. */
    fun usbDac(am: AudioManager): AudioDeviceInfo? =
        am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE || it.type == AudioDeviceInfo.TYPE_USB_HEADSET
        }

    /** Pide al sistema salida bit-perfect a la frecuencia indicada. Devuelve un mensaje para la pantalla. */
    fun enable(am: AudioManager, dev: AudioDeviceInfo, rate: Int): String {
        if (!supported()) return "Requiere Android 14 o superior"
        val entry = am.getSupportedMixerAttributes(dev)
            .filterNotNull()
            .firstOrNull { it.format.sampleRate == rate }
            ?: return "El DAC no acepta $rate Hz en bit-perfect"
        val mixer = AudioMixerAttributes.Builder(entry.format)
            .setMixerBehavior(AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT)
            .build()
        val ok = am.setPreferredMixerAttributes(attrs, dev, mixer)
        // Se lee de vuelta para confirmar que el sistema lo dejó activo
        val now = am.getPreferredMixerAttributes(attrs, dev)
        return if (ok && now?.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT) {
            "Activo: bit-perfect a $rate Hz en ${dev.productName}. Se aplica al reproducir ese formato."
        } else {
            "El sistema no confirmó bit-perfect (respuesta: $ok)"
        }
    }

    fun disable(am: AudioManager, dev: AudioDeviceInfo) {
        if (supported()) am.clearPreferredMixerAttributes(attrs, dev)
    }
}
