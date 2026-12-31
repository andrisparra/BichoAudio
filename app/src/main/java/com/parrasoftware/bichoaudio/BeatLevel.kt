package com.parrasoftware.bichoaudio

import androidx.compose.runtime.mutableFloatStateOf
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

/** Nivel de percusión (0..1): sube con cada golpe y baja suavemente. Lo lee el fondo del reproductor. */
object BeatLevel {
    val level = mutableFloatStateOf(0f)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var started = false

    fun hit(strength: Float) {
        level.floatValue = maxOf(level.floatValue, strength.coerceIn(0f, 1f))
        if (!started) {
            started = true
            scope.launch {
                while (true) {
                    delay(16)
                    level.floatValue = level.floatValue * 0.92f
                }
            }
        }
    }
}
