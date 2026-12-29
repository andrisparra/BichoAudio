package com.parrasoftware.bichoaudio.ui.songlist

import android.content.Context
import android.net.Uri
import java.io.File

/** Guarda el clip de cada canción dentro de la app: filesDir/clips/<songId>.mp4 */
object ClipStore {
    private fun dir(context: Context): File =
        File(context.filesDir, "clips").apply { mkdirs() }

    fun fileFor(context: Context, songId: Any): File =
        File(dir(context), "$songId.mp4")

    fun hasClip(context: Context, songId: Any): Boolean =
        fileFor(context, songId).exists()

    fun save(context: Context, songId: Any, source: Uri): Boolean {
        return try {
            val input = context.contentResolver.openInputStream(source) ?: return false
            input.use { inp ->
                fileFor(context, songId).outputStream().use { out -> inp.copyTo(out) }
            }
            true
        } catch (e: Exception) {
            false
        }
    }
}
