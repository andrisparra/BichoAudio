package com.parrasoftware.bichoaudio

import android.content.Context
import java.io.File

object NativeEngine {
    init { System.loadLibrary("bichoaudio_native") }

    // Modo archivo
    external fun create(): Long
    external fun load(handle: Long, path: String): Boolean
    external fun play(handle: Long)
    external fun pause(handle: Long)
    external fun stop(handle: Long)
    external fun positionMs(handle: Long): Long
    external fun release(handle: Long)

    // Modo puente: audio en tiempo real desde Media3
    external fun openOutput(handle: Long, rate: Int, channels: Int, isFloat: Boolean, exclusive: Boolean): Boolean
    external fun isExclusive(handle: Long): Boolean
    external fun probeExclusive(rate: Int, channels: Int, isFloat: Boolean): String
    external fun closeOutput(handle: Long)
    external fun writeOutput(handle: Long, data: ByteArray, len: Int): Int
    external fun freeOutput(handle: Long): Int
    external fun pendingOutput(handle: Long): Int
    external fun flushOutput(handle: Long)
    external fun setOutputVolume(handle: Long, v: Float)
    external fun pauseOutput(handle: Long)
    external fun resumeOutput(handle: Long)

    // Tono de prueba por USB directo
    external fun startTone(fd: Int, endpoint: Int, maxPacket: Int): Boolean
    external fun stopTone()

    // USB directo: flujo continuo de la música al DAC
    external fun usbOpen(fd: Int, endpoint: Int, rate: Int, intf: Int, alt: Int): Boolean
    external fun usbClose()
    external fun usbWrite(data: ByteArray, len: Int): Int
    external fun usbFree(): Int
    external fun usbPending(): Int
    external fun usbFlush()
    external fun usbPause(paused: Boolean)
    external fun usbStatus(): String
    external fun usbActive(): Boolean
    external fun usbFrames(): Long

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

    fun playTest(context: Context): Long {
        val file = File(context.cacheDir, "test16.wav")
        context.assets.open("test16.wav").use { input ->
            file.outputStream().use { input.copyTo(it) }
        }
        return playPath(file.absolutePath)
    }
}
