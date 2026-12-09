package com.parraanimation.parraamp

import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbManager

// Etapa A: lectura de descriptores USB de audio. No pide permiso ni envía audio.
object UsbAudioInfo {
    fun resumen(ctx: Context): List<String> {
        val um = ctx.getSystemService(Context.USB_SERVICE) as UsbManager
        val lineas = mutableListOf<String>()
        for (d in um.deviceList.values) {
            val interfacesAudio = (0 until d.interfaceCount)
                .map { d.getInterface(it) }
                .filter { it.interfaceClass == UsbConstants.USB_CLASS_AUDIO }
            if (interfacesAudio.isEmpty()) continue
            lineas.add((d.productName ?: "USB") + " · VID " + hex(d.vendorId) + " · PID " + hex(d.productId))
            for (i in interfacesAudio) {
                val tipo = when (i.interfaceSubclass) {
                    1 -> "control"
                    2 -> "streaming"
                    3 -> "MIDI"
                    else -> "subclase " + i.interfaceSubclass
                }
                lineas.add("  interfaz " + i.id + " · " + tipo + " · " + i.endpointCount + " endpoints")
                for (e in 0 until i.endpointCount) {
                    val ep = i.getEndpoint(e)
                    val dir = if (ep.direction == UsbConstants.USB_DIR_OUT) "salida" else "entrada"
                    val transfer = when (ep.attributes and UsbConstants.USB_ENDPOINT_XFERTYPE_MASK) {
                        UsbConstants.USB_ENDPOINT_XFER_CONTROL -> "control"
                        UsbConstants.USB_ENDPOINT_XFER_ISOC -> "isócrono"
                        UsbConstants.USB_ENDPOINT_XFER_BULK -> "masivo"
                        else -> "interrupción"
                    }
                    lineas.add("    endpoint " + hex(ep.address) + " · " + dir + " · " + transfer +
                        " · paquete máx " + ep.maxPacketSize + " bytes")
                }
            }
        }
        if (lineas.isEmpty()) lineas.add("No se detectó ningún dispositivo USB de audio.")
        return lineas
    }

    private fun hex(v: Int): String = "0x" + Integer.toHexString(v).uppercase()
}
