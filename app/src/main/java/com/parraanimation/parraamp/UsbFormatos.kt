package com.parraanimation.parraamp

import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbManager

// Volcado crudo de los descriptores USB del DAC (solo lectura, no envía audio).
object UsbFormatos {
    fun leer(ctx: Context): List<String> {
        val um = ctx.getSystemService(Context.USB_SERVICE) as UsbManager
        val d = um.deviceList.values.firstOrNull { dev ->
            (0 until dev.interfaceCount).any { dev.getInterface(it).interfaceClass == UsbConstants.USB_CLASS_AUDIO }
        } ?: return listOf("No hay DAC USB de audio conectado.")
        if (!um.hasPermission(d)) {
            return listOf("Primero toca 'Probar USB directo' y acepta el permiso.")
        }
        val con = um.openDevice(d) ?: return listOf("No se pudo abrir el DAC.")
        try {
            val raw = con.rawDescriptors ?: return listOf("Sin descriptores.")
            val lineas = mutableListOf("bytes: " + raw.size)
            var p = 0
            while (p < raw.size) {
                val fin = minOf(p + 16, raw.size)
                val hex = (p until fin).joinToString(" ") { "%02X".format(raw[it].toInt() and 0xFF) }
                lineas.add("%04X  ".format(p) + hex)
                p = fin
            }
            return lineas
        } finally {
            con.close()
        }
    }
}
