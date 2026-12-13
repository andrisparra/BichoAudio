package com.parraanimation.parraamp

import android.content.ContentValues
import android.content.Context
import android.hardware.usb.UsbManager
import android.provider.MediaStore

// Diagnóstico: guarda los descriptores USB del DAC como archivo de texto en Descargas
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

        // Texto legible: hex por líneas de 32 bytes
        val texto = bytes.toList().chunked(32).joinToString("\n") { linea ->
            linea.joinToString(" ") { "%02X".format(it) }
        }
        val nombre = "descriptores_dac.txt"
        guardarEnDescargas(ctx, nombre, texto)
        onResultado("Guardado en Descargas: $nombre (${bytes.size} bytes)")
    }

    private fun guardarEnDescargas(ctx: Context, nombre: String, texto: String) {
        val resolver = ctx.contentResolver
        val valores = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, nombre)
            put(MediaStore.Downloads.MIME_TYPE, "text/plain")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, valores) ?: return
        resolver.openOutputStream(uri)?.use { it.write(texto.toByteArray()) }
        valores.clear()
        valores.put(MediaStore.Downloads.IS_PENDING, 0)
        resolver.update(uri, valores, null, null)
    }
}
