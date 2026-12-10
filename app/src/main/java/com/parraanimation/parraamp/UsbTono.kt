package com.parraanimation.parraamp

import android.content.Context
import android.hardware.usb.UsbConstants
import android.hardware.usb.UsbManager

// Etapa C1b: configuración y tono por USB en código nativo, con errno exacto.
object UsbTono {
    fun reproducir(ctx: Context): String {
        val um = ctx.getSystemService(Context.USB_SERVICE) as UsbManager
        val d = um.deviceList.values.firstOrNull { dev ->
            (0 until dev.interfaceCount).any { dev.getInterface(it).interfaceClass == UsbConstants.USB_CLASS_AUDIO }
        } ?: return "No hay DAC USB de audio conectado."
        if (!um.hasPermission(d)) return "Primero toca 'Probar USB directo' y acepta el permiso."
        val con = um.openDevice(d) ?: return "No se pudo abrir el DAC."
        try {
            val fd = con.fileDescriptor
            // Reloj 9 a 48 000 Hz, interfaz 1, configuración 3 (32 bits)
            val cfg = try {
                NativeMotor.configurarUsb(fd, 9, 48000, 1, 3)
            } catch (e: Throwable) {
                "error nativo: " + e.message
            }
            val tono = try {
                NativeMotor.tonoUsb(fd, 3)
            } catch (e: Throwable) {
                "error nativo: " + e.message
            }
            val lib = try {
                NativeMotor.liberarUsb(fd, 1)
            } catch (e: Throwable) {
                "error nativo: " + e.message
            }
            return "configurar: " + cfg + "\ntono: " + tono + "\nliberar: " + lib
        } finally {
            con.close()
        }
    }
}
