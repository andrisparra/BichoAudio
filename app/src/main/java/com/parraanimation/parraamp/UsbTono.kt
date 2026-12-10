package com.parraanimation.parraamp

import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbManager

// Etapa C1: tono de 1 kHz a 48 kHz por USB. Solo prueba corta.
object UsbTono {
    fun reproducir(ctx: Context): String {
        val um = ctx.getSystemService(Context.USB_SERVICE) as UsbManager
        val d = um.deviceList.values.firstOrNull { dev ->
            (0 until dev.interfaceCount).any { dev.getInterface(it).interfaceClass == UsbConstants.USB_CLASS_AUDIO }
        } ?: return "No hay DAC USB de audio conectado."
        if (!um.hasPermission(d)) return "Primero toca 'Probar USB directo' y acepta el permiso."
        val con = um.openDevice(d) ?: return "No se pudo abrir el DAC."
        val streaming = (0 until d.interfaceCount).map { d.getInterface(it) }
            .firstOrNull { it.id == 1 && it.alternateSetting == 3 }
            ?: return "No encontré la configuración 3 de streaming."
        try {
            // Reloj 9 a 48 000 Hz (48000 = 0x0000BB80, en little-endian)
            val reloj = con.controlTransfer(
                0x21, 0x01, 0x0100, (9 shl 8) or 0,
                byteArrayOf(0x80.toByte(), 0xBB.toByte(), 0, 0), 4, 1000
            )
            if (!con.claimInterface(streaming, true)) return "No se pudo reclamar la interfaz 1."
            // Configuración 3 de la interfaz 1 (32 bits)
            val alt = con.controlTransfer(0x01, 0x0B, 3, 1, null, 0, 1000)
            val resultado = try {
                NativeMotor.tonoUsb(con.fileDescriptor, 3)
            } catch (e: Throwable) {
                "error nativo: " + e.message
            }
            con.controlTransfer(0x01, 0x0B, 0, 1, null, 0, 1000)
            con.releaseInterface(streaming)
            return "reloj: " + reloj + " · configuración: " + alt + " · " + resultado
        } finally {
            con.close()
        }
    }
}
