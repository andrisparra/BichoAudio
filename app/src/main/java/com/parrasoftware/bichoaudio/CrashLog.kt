package com.parrasoftware.bichoaudio

import android.content.ContentValues
import android.content.Context
import android.provider.MediaStore
import android.util.Log
import java.io.File

/**
 * Registro sin computadora. Los archivos quedan en Descargas y se leen desde Termux
 * en ~/storage/downloads/.
 */
object CrashLog {
    private const val NAME = "bichoaudio_error.txt"
    private var installed = false

    fun install(ctx: Context) {
        if (installed) return
        installed = true
        val app = ctx.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler(Thread.UncaughtExceptionHandler { t, e ->
            try {
                val bitacora = bitacora(app)
                exportar(app, NAME, "CIERRE INESPERADO en hilo ${t.name}\n" +
                        Log.getStackTraceString(e) + "\n--- bitacora ---\n" + bitacora)
            } catch (_: Throwable) {
            }
            previous?.uncaughtException(t, e)
        })
    }

    /** Anota un paso en la bitácora interna. */
    fun paso(ctx: Context, texto: String) {
        try {
            File(ctx.applicationContext.filesDir, "bitacora.txt")
                .appendText("${System.currentTimeMillis()} $texto\n")
        } catch (_: Throwable) {
        }
    }

    fun bitacora(ctx: Context): String =
        File(ctx.applicationContext.filesDir, "bitacora.txt").takeIf { it.exists() }?.readText().orEmpty()

    /** Escribe un archivo de texto en Descargas (sobrescribe el anterior con el mismo nombre). */
    fun exportar(ctx: Context, nombre: String, texto: String) {
        try {
            val app = ctx.applicationContext
            File(app.filesDir, nombre).writeText(texto)
            val resolver = app.contentResolver
            resolver.delete(
                MediaStore.Downloads.EXTERNAL_CONTENT_URI,
                "${MediaStore.Downloads.DISPLAY_NAME}=?",
                arrayOf(nombre)
            )
            val values = ContentValues().apply {
                put(MediaStore.Downloads.DISPLAY_NAME, nombre)
                put(MediaStore.Downloads.MIME_TYPE, "text/plain")
                put(MediaStore.Downloads.IS_PENDING, 1)
            }
            val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return
            resolver.openOutputStream(uri)?.use { it.write(texto.toByteArray()) }
            values.clear()
            values.put(MediaStore.Downloads.IS_PENDING, 0)
            resolver.update(uri, values, null, null)
        } catch (_: Throwable) {
        }
    }
}
