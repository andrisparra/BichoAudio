package com.parrasoftware.bichoaudio.ui.songlist

import android.net.Uri
import android.util.LruCache
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import com.parrasoftware.bichoaudio.coverGate
import com.parrasoftware.bichoaudio.loadArt
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

private val coverCache = object : LruCache<String, ImageBitmap>(64 * 1024 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
}

/** Portada con el mismo cargador que ya usa el reproductor (loadArt); aparece con un fundido suave. */
@Composable
internal fun CoverImage(uri: Uri?, px: Int, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current
    val bitmap = produceState<ImageBitmap?>(uri?.let { coverCache.get("$it@$px") }, uri, px) {
        value = if (uri == null) null else {
            val key = "$uri@$px"
            coverCache.get(key) ?: coverGate.withPermit { withContext(Dispatchers.IO) { loadArt(ctx, uri, px) } }
                ?.also { coverCache.put(key, it) }
        }
    }.value
    val alpha by animateFloatAsState(if (bitmap != null) 1f else 0f, tween(180), label = "coverFade")

    Box(modifier) {
        if (bitmap == null) {
            Image(
                painter = rememberVectorPainter(Icons.Rounded.MusicNote),
                contentDescription = null,
                colorFilter = ColorFilter.tint(Color(0xFF55555A)),
                modifier = Modifier.align(Alignment.Center).size(32.dp),
            )
        } else {
            Image(
                bitmap = bitmap,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize().graphicsLayer { this.alpha = alpha },
            )
        }
    }
}
