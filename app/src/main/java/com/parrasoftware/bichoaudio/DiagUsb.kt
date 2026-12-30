package com.parrasoftware.bichoaudio

import android.content.ContentValues
import android.content.Context
import android.provider.MediaStore

// Diagnóstico del USB directo: guarda el registro y el estado en Descargas
object DiagUsb {
    fun guardar(ctx: Context, texto: String, onResultado: (String) -> Unit) {
        val nombre = "diagnostico_usb.txt"
        val resolver = ctx.contentResolver
        val valores = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, nombre)
            put(MediaStore.Downloads.MIME_TYPE, "text/plain")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, valores)
            ?: return onResultado("No se pudo crear el archivo en Descargas")
        resolver.openOutputStream(uri)?.use { it.write(texto.toByteArray()) }
        valores.clear()
        valores.put(MediaStore.Downloads.IS_PENDING, 0)
        resolver.update(uri, valores, null, null)
        onResultado("Guardado en Descargas: $nombre")
    }
}
