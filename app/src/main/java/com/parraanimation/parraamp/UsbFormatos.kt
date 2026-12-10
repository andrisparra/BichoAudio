package com.parraanimation.parraamp

import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbManager

// Etapa C0: lectura de formatos de audio USB (solo descriptores, no envía audio).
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
            return parsear(raw)
        } finally {
            con.close()
        }
    }

    private fun u(b: ByteArray, p: Int): Int = b[p].toInt() and 0xFF

    private fun f3(b: ByteArray, p: Int): Int = u(b, p) or (u(b, p + 1) shl 8) or (u(b, p + 2) shl 16)

    private fun frecuencias(b: ByteArray, i: Int, len: Int, tipo: Int): String {
        if (tipo == 0) {
            val n = (len - 8) / 3
            return (0 until n).joinToString(" / ") { k -> f3(b, i + 8 + 3 * k).toString() + " Hz" }
        }
        return "rango " + f3(b, i + 8) + " a " + f3(b, i + 11) + " Hz"
    }

    private fun parsear(b: ByteArray): List<String> {
        val out = mutableListOf<String>()
        var i = 0
        while (i + 2 <= b.size) {
            val len = u(b, i)
            if (len < 2 || i + len > b.size) break
            when (u(b, i + 1)) {
                0x04 -> {
                    val iface = u(b, i + 2)
                    val alt = u(b, i + 3)
                    if (u(b, i + 5) == 1 && u(b, i + 6) == 2) {
                        out.add("interfaz " + iface + " · configuración " + alt)
                    }
                }
                0x05 -> {
                    val direccion = u(b, i + 2)
                    val tipoEp = u(b, i + 3) and 3
                    if (tipoEp == 1) {
                        val dir = if ((direccion and 0x80) != 0) "entrada" else "salida"
                        val max = u(b, i + 4) or (u(b, i + 5) shl 8)
                        out.add("   endpoint 0x" + Integer.toHexString(direccion) + " · " + dir +
                            " · isócrono · paquete máx " + max + " bytes")
                    }
                }
                0x24 -> {
                    if (len >= 8 && u(b, i + 2) == 0x02 && u(b, i + 3) == 0x01) {
                        out.add("   formato: " + u(b, i + 4) + " canales · " + u(b, i + 6) +
                            " bits · " + frecuencias(b, i, len, u(b, i + 7)))
                    }
                }
            }
            i += len
        }
        return if (out.isEmpty()) listOf("No se encontraron formatos de audio.") else out
    }
}
