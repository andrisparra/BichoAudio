package com.parrasoftware.bichoaudio

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import java.io.File
import kotlin.math.abs
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

// Tamaño de las miniaturas (rápidas) y de las portadas grandes
const val MINI_PX = 160
const val GRANDE_PX = 800

object PortadasCache {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    // Fila propia para las miniaturas: no bloquea lo que el usuario está viendo
    private val miniGate = Semaphore(2)

    // Miniaturas en memoria: 80 canciones x ~100 KB = unos 8 MB; reservamos 16 MB
    private val cacheMini = object : LruCache<String, ImageBitmap>(16 * 1024 * 1024) {
        override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
    }

    // Lo usa el carrusel para mostrar la miniatura al instante mientras llega la grande
    fun miniEnMemoria(uri: Uri): ImageBitmap? = cacheMini.get(uri.toString())

    private fun carpeta(ctx: Context): File =
        File(ctx.cacheDir, "portadas_mini").apply { mkdirs() }

    private fun guardar(f: File, img: ImageBitmap) {
        runCatching {
            f.outputStream().use { img.asAndroidBitmap().compress(Bitmap.CompressFormat.JPEG, 85, it) }
        }
    }

    // Busca la miniatura en memoria, luego en el disco; si no existe, la genera y la guarda
    private fun miniatura(ctx: Context, id: Long, uri: Uri): ImageBitmap? {
        cacheMini.get(uri.toString())?.let { return it }
        val f = File(carpeta(ctx), "$id.jpg")
        val enDisco = if (f.exists()) BitmapFactory.decodeFile(f.absolutePath)?.asImageBitmap() else null
        val img = enDisco ?: loadArt(ctx, uri, MINI_PX)?.also { guardar(f, it) }
        if (img != null) cacheMini.put(uri.toString(), img)
        return img
    }

    // Precarga todas las miniaturas, empezando por la canción actual y alejándose de ella
    fun precargarMinis(ctx: Context, canciones: List<Pair<Long, Uri>>, centro: Int) {
        val app = ctx.applicationContext
        val orden = canciones.indices.sortedBy { abs(it - centro) }
        for (i in orden) {
            val (id, uri) = canciones[i]
            scope.launch { miniGate.withPermit { miniatura(app, id, uri) } }
        }
    }

    // Precarga las portadas grandes de ±6 canciones alrededor de la posición del carrusel
    fun precargarGrandes(ctx: Context, uris: List<Uri>, centro: Int, radio: Int = 6) {
        val n = uris.size
        if (n == 0) return
        val app = ctx.applicationContext
        for (d in 0..radio) {
            for (s in listOf(d, -d).distinct()) {
                val i = Math.floorMod(centro + s, n)
                requestArt(app, uris[i], GRANDE_PX)
            }
        }
    }
}
