package com.parraanimation.parraamp

import android.content.Context
import java.io.File

object NativeEngine {
    init { System.loadLibrary("fidelidac_native") }

    external fun create(): Long
    external fun load(handle: Long, path: String): Boolean
    external fun play(handle: Long)
    external fun pause(handle: Long)
    external fun stop(handle: Long)
    external fun positionMs(handle: Long): Long
    external fun release(handle: Long)

    // Abre un archivo de audio (WAV, MP3, FLAC, etc.) y lo reproduce.
    // Llamar desde un hilo de fondo, porque la carga decodifica el archivo completo.
    // Devuelve el handle, o 0 si falló.
    fun playPath(path: String): Long {
        val h = create()
        return if (load(h, path)) {
            play(h)
            h
        } else {
            release(h)
            0L
        }
    }

    // Prueba: copia assets/test16.wav a caché y lo reproduce.
    fun playTest(context: Context): Long {
        val file = File(context.cacheDir, "test16.wav")
        context.assets.open("test16.wav").use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        return playPath(file.absolutePath)
    }
}
