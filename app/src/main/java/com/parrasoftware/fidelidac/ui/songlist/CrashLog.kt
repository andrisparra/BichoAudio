package com.parrasoftware.fidelidac.ui.songlist

import android.content.ContentValues
import android.content.Context
import android.provider.MediaStore
import java.io.PrintWriter
import java.io.StringWriter

/** Si la app se cierra por un error, guarda el detalle en Descargas/crash_parraamp.txt */
object CrashLog {
    private var installed = false
    private const val FILE_NAME = "crash_parraamp.txt"

    fun install(context: Context) {
        if (installed) return
        installed = true
        val appContext = context.applicationContext
        val previous = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { thread, throwable ->
            try {
                val sw = StringWriter()
                throwable.printStackTrace(PrintWriter(sw))
                write(appContext, "Hilo: ${thread.name}\n\n$sw")
            } catch (e: Exception) {
                // Si falla el registro, no bloqueamos el cierre normal.
            }
            previous?.uncaughtException(thread, throwable)
        }
    }

    private fun write(context: Context, text: String) {
        val resolver = context.contentResolver
        val collection = MediaStore.Downloads.EXTERNAL_CONTENT_URI
        resolver.delete(collection, "${MediaStore.Downloads.DISPLAY_NAME} = ?", arrayOf(FILE_NAME))
        val values = ContentValues().apply {
            put(MediaStore.Downloads.DISPLAY_NAME, FILE_NAME)
            put(MediaStore.Downloads.MIME_TYPE, "text/plain")
            put(MediaStore.Downloads.IS_PENDING, 1)
        }
        val uri = resolver.insert(collection, values) ?: return
        resolver.openOutputStream(uri)?.use { it.write(text.toByteArray()) }
        val done = ContentValues().apply { put(MediaStore.Downloads.IS_PENDING, 0) }
        resolver.update(uri, done, null, null)
    }
}
