package com.parraanimation.parraamp

import android.content.ContentValues
import android.content.Context
import android.provider.MediaStore
import android.util.Log
import java.io.File

/**
 * Registro de errores sin computadora: si la app se cierra inesperadamente,
 * guarda el error en Descargas como bichoaudio_error.txt (visible desde Termux
 * en ~/storage/downloads/bichoaudio_error.txt).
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
                val bitacora = File(app.filesDir, "bitacora.txt").takeIf { it.exists() }?.readText().orEmpty()
                save(app, "CIERRE INESPERADO en hilo ${t.name}\n" +
                        Log.getStackTraceString(e) + "\n--- bitácora ---\n" + bitacora)
            } catch (_: Throwable) {
            }
            previous?.uncaughtException(t, e)
        })
    }

    /** Anota un paso en la bitácora interna, para saber hasta dónde llegó la app antes de cerrarse. */
    fun paso(ctx: Context, texto: String) {
        try {
            File(ctx.applicationContext.filesDir, "bitacora.txt")
                .appendText("${System.currentTimeMillis()} $texto\n")
        } catch (_: Throwable) {
        }
    }

    private fun save(app: Context, texto: String) {
        File(app.filesDir, "ultimo_error.txt").writeText(texto)
        // Descargas (Android 10 o superior): sin permisos especiales
        val resolver = app.contentResolver
        resolver.delete(
            MediaStore.Downloads.EXTERNAL_CONTENT_URI,
            "${MediaStore.Downloads.DISPLAY_NAME}=?",
            arrayOf(NAME)
        )
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, NAME)
            put(MediaStore.Downloads.MIME_TYPE, "text/plain")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(MediaStore.Downloads.EXTERNAL_CONTENT_URI, values) ?: return
        resolver.openOutputStream(uri)?.use { it.write(texto.toByteArray()) }
        values.clear()
        values.put(MediaStore.Downloads.IS_PENDING, 0)
        resolver.update(uri, values, null, null)
    }
}
