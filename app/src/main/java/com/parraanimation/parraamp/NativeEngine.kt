package com.parraanimation.parraamp

import android.content.Context
import java.io.File

object NativeEngine {
    init { System.loadLibrary("fidelidac_native") }

    // Modo archivo
    external fun create(): Long
    external fun load(handle: Long, path: String): Boolean
    external fun play(handle: Long)
    external fun pause(handle: Long)
    external fun stop(handle: Long)
    external fun positionMs(handle: Long): Long
    external fun release(handle: Long)

    // Modo puente: audio en tiempo real desde Media3
    external fun openOutput(handle: Long, rate: Int, channels: Int, isFloat: Boolean): Boolean
    external fun closeOutput(handle: Long)
    external fun writeOutput(handle: Long, data: ByteArray, len: Int): Int
    external fun freeOutput(handle: Long): Int
    external fun pendingOutput(handle: Long): Int
    external fun flushOutput(handle: Long)
    external fun setOutputVolume(handle: Long, v: Float)
    external fun pauseOutput(handle: Long)
    external fun resumeOutput(handle: Long)

    // Abre un archivo (WAV, MP3, FLAC, etc.) y lo reproduce. Llamar desde un hilo de fondo.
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
