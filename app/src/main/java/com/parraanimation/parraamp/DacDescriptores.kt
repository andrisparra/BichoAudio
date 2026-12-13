package com.parraanimation.parraamp

import android.content.Context
import android.hardware.usb.UsbManager
import android.util.Log

// Diagnóstico: escribe los descriptores USB del DAC en el registro (etiqueta DacDescriptores)
object DacDescriptores {
    fun volcar(ctx: Context, onResultado: (String) -> Unit) {
        val um = ctx.getSystemService(Context.USB_SERVICE) as UsbManager
        val dev = um.deviceList.values.firstOrNull { d ->
            (0 until d.interfaceCount).any { d.getInterface(it).interfaceClass == 1 }
        } ?: return onResultado("No hay DAC USB conectado")
        if (!um.hasPermission(dev)) {
            return onResultado("Primero toca 'Probar conexión con el DAC' y acepta el permiso")
        }
        val conn = um.openDevice(dev) ?: return onResultado("No se pudo abrir el DAC")
        val bytes = conn.rawDescriptors ?: ByteArray(0)
        conn.close()

        val hex = bytes.joinToString("") { "%02X".format(it) }
        Log.i("DacDescriptores", "tamaño=${bytes.size} bytes")
        hex.chunked(600).forEachIndexed { i, parte -> Log.i("DacDescriptores", "$i:$parte") }
        onResultado("Descriptores enviados al registro: ${bytes.size} bytes")
    }
}
