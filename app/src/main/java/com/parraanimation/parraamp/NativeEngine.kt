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

    // Prueba del paso 1: copia assets/test16.wav a caché y lo reproduce.
    // Devuelve el handle para poder pausar o liberar después, o 0 si falló.
    fun playTest(context: Context): Long {
        val file = File(context.cacheDir, "test16.wav")
        context.assets.open("test16.wav").use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        val h = create()
        return if (load(h, file.absolutePath)) {
            play(h)
            h
        } else {
            release(h)
            0L
        }
    }
}
