package com.parraanimation.parraamp

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbManager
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

    private fun modo(m: AudioMixerAttributes): String =
        if (m.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT) "bit-perfect" else "normal"

    /** Lista de formatos que el DAC reporta, para diagnosticar. */
    fun describe(am: AudioManager, dev: AudioDeviceInfo): String {
        if (!supported()) return "Requiere Android 14 o superior"
        val list = am.getSupportedMixerAttributes(dev).filterNotNull()
        if (list.isEmpty()) return "El DAC no reporta formatos"
        return list.joinToString("\n") { m -> "${m.format.sampleRate} Hz · codif ${m.format.encoding} · ${modo(m)}" }
    }

    /** Pide salida bit-perfect a la frecuencia indicada y confirma leyendo la configuración activa. */
    fun enable(am: AudioManager, dev: AudioDeviceInfo, rate: Int): String {
        if (!supported()) return "Requiere Android 14 o superior"
        val list = am.getSupportedMixerAttributes(dev).filterNotNull()
        val entry = list.firstOrNull {
            it.format.sampleRate == rate && it.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT
        } ?: list.firstOrNull { it.format.sampleRate == rate }
            ?: return "El DAC no acepta $rate Hz. Ofrece: ${list.map { it.format.sampleRate }.distinct()}"
        val mixer = if (entry.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT) entry
        else AudioMixerAttributes.Builder(entry.format)
            .setMixerBehavior(AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT)
            .build()
        val ok = am.setPreferredMixerAttributes(attrs, dev, mixer)
        val now = am.getPreferredMixerAttributes(attrs, dev)
        return if (ok && now?.mixerBehavior == AudioMixerAttributes.MIXER_BEHAVIOR_BIT_PERFECT) {
            "Activo: bit-perfect a $rate Hz en ${dev.productName}. Se aplica al reproducir ese formato."
        } else {
            "No confirmado: respuesta=$ok, activo=${now?.format?.sampleRate ?: "ninguno"} Hz, modo=${now?.let { modo(it) } ?: "ninguno"}"
        }
    }


    private const val ACCION_PERMISO = "com.parraanimation.parraamp.USB_PERMISO"

    /** Pide al sistema permiso para el DAC USB de audio. Sin esto el sink USB no arranca. */
    fun pedirPermisoDac(ctx: Context): String {
        val um = ctx.getSystemService(Context.USB_SERVICE) as UsbManager
        val dev = um.deviceList.values.firstOrNull { d ->
            (0 until d.interfaceCount).any { d.getInterface(it).interfaceClass == UsbConstants.USB_CLASS_AUDIO }
        } ?: return "No se encontró un DAC USB de audio conectado"
        if (um.hasPermission(dev)) return "Permiso USB ya concedido para ${dev.productName}"
        val intent = Intent(ACCION_PERMISO).setPackage(ctx.packageName)
        val pi = PendingIntent.getBroadcast(ctx, 0, intent, PendingIntent.FLAG_MUTABLE)
        um.requestPermission(dev, pi)
        return "Pidiendo permiso USB para ${dev.productName}. Acéptalo en el cuadro del sistema."
    }

    fun disable(am: AudioManager, dev: AudioDeviceInfo) {
        if (supported()) am.clearPreferredMixerAttributes(attrs, dev)
    }
}
