package com.parrasoftware.bichoaudio.ui.songlist
import com.parrasoftware.bichoaudio.CrashLog

import android.content.ContentUris
import android.graphics.Matrix
import android.net.Uri
import android.provider.MediaStore
import android.view.TextureView
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.VideoSize
import androidx.media3.exoplayer.ExoPlayer
import androidx.compose.foundation.layout.padding
import kotlinx.coroutines.delay
import java.io.File

/** Estado compartido: indica si hay un clip visible en la canción de adelante. */
object ClipUi {
    var visible by mutableStateOf(false)
}

/** Desplazamiento de los títulos: se corren a la derecha cuando aparece la miniatura. */
@Composable
fun clipShift(): Dp {
    val target = if (ClipUi.visible) 72.dp else 0.dp
    val shift by animateDpAsState(
        targetValue = target,
        animationSpec = spring(dampingRatio = 0.6f, stiffness = Spring.StiffnessMediumLow),
        label = "clipShift"
    )
    return shift.coerceAtLeast(0.dp)
}

/** Miniatura de la portada, junto a los títulos, mientras el clip está visible. */
@Composable
fun BoxScope.MiniClipSlot(mediaId: String) {
    val id = mediaId.toLongOrNull()
    AnimatedVisibility(
        visible = ClipUi.visible && id != null,
        modifier = Modifier.align(Alignment.CenterStart),
        enter = fadeIn(tween(420)) +
            slideInHorizontally(tween(520)) { -it / 2 } +
            scaleIn(tween(520), initialScale = 0.7f),
        exit = fadeOut(tween(300)) +
            slideOutHorizontally(tween(300)) { -it / 2 } +
            scaleOut(tween(300), targetScale = 0.7f)
    ) {
        val uri = remember(id) {
            ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, id ?: 0L)
        }
        CoverImage(uri = uri, px = 180, modifier = Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)))
    }
}

/**
 * Clip sobre la portada.
 * Segundo 5: el video empieza debajo. Segundo 7: la portada se desvanece y deja ver el video.
 * Al pausar o cambiar de canción, la portada vuelve con fade.
 */
@Composable
fun ClipOverlay(songId: String, isFront: Boolean, playing: Boolean) {
    val context = LocalContext.current
    val file = remember(songId) { ClipStore.fileFor(context, songId) }
    val hasClip = file.exists()
    CrashLog.install(context)

    var elapsedMs by remember { mutableLongStateOf(0L) }
    var showClip by remember { mutableStateOf(false) }
    var coverHidden by remember { mutableStateOf(false) }
    var ready by remember { mutableStateOf(false) }
    var clipFile by remember { mutableStateOf<File?>(null) }
    val fade = remember { Animatable(0f) }

    val coverUri = remember(songId) {
        songId.toLongOrNull()?.let { ContentUris.withAppendedId(MediaStore.Audio.Media.EXTERNAL_CONTENT_URI, it) }
    }

    val active = showClip && hasClip && isFront

    // Al cambiar de canción, empieza de nuevo el conteo.
    LaunchedEffect(songId) {
        elapsedMs = 0L
        showClip = false
        coverHidden = false
    }

    // Cuenta el tiempo solo mientras suena la canción de adelante.
    LaunchedEffect(songId, isFront, playing) {
        if (!isFront) {
            elapsedMs = 0L
            showClip = false
            coverHidden = false
            return@LaunchedEffect
        }
        while (playing && elapsedMs < 7_000L) {
            delay(100L)
            elapsedMs += 100L
        }
        showClip = elapsedMs >= 5_000L
        coverHidden = elapsedMs >= 7_000L
    }

    // El clip se prepara en el segundo 5, mientras la portada sigue visible.
    LaunchedEffect(active) {
        if (active) {
            clipFile = file
        } else {
            ready = false
        }
    }

    // La portada se desvanece en el segundo 7 si suena; vuelve al pausar o al salir.
    LaunchedEffect(active, ready, coverHidden, playing) {
        val showVideo = active && ready && coverHidden && playing
        fade.animateTo(if (showVideo) 1f else 0f, tween(900))
        if (!active) clipFile = null
    }

    // La miniatura junto a los títulos aparece cuando el video ya está listo.
    LaunchedEffect(isFront, active, ready) {
        if (isFront) ClipUi.visible = active && ready
    }

    clipFile?.let { f ->
        Box(Modifier.fillMaxSize()) {
            ClipPlayer(
                file = f,
                playing = playing,
                modifier = Modifier.fillMaxSize(),
                onReady = { ready = true }
            )
            // La portada queda encima y se desvanece para revelar el video
            CoverImage(
                uri = coverUri,
                px = 800,
                modifier = Modifier.fillMaxSize().graphicsLayer { alpha = 1f - fade.value }
            )
        }
    }
}

/** Datos compartidos entre el reproductor y la vista de video. */
private class ClipViewHolder {
    var texture: TextureView? = null
    var videoW = 0
    var videoH = 0
}

/** Escala el video para llenar la vista sin deformarlo (recorte centrado). */
private fun cropFill(tv: TextureView, holder: ClipViewHolder) {
    val vw = tv.width.toFloat()
    val vh = tv.height.toFloat()
    if (vw <= 0f || vh <= 0f || holder.videoW <= 0 || holder.videoH <= 0) return
    val scale = maxOf(vw / holder.videoW, vh / holder.videoH)
    val sx = holder.videoW * scale / vw
    val sy = holder.videoH * scale / vh
    tv.setTransform(Matrix().apply { setScale(sx, sy, vw / 2f, vh / 2f) })
}

@Composable
private fun ClipPlayer(
    file: File,
    playing: Boolean,
    modifier: Modifier,
    onReady: () -> Unit
) {
    val context = LocalContext.current
    val holder = remember(file) { ClipViewHolder() }
    val player = remember(file) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ONE
            addListener(object : Player.Listener {
                override fun onRenderedFirstFrame() {
                    onReady()
                }

                override fun onVideoSizeChanged(videoSize: VideoSize) {
                    holder.videoW = videoSize.width
                    holder.videoH = videoSize.height
                    holder.texture?.let { cropFill(it, holder) }
                }
            })
            prepare()
        }
    }
    DisposableEffect(player) {
        onDispose {
            player.stop()
            player.release()
        }
    }
    LaunchedEffect(playing) {
        if (playing) player.play() else player.pause()
    }

    // TextureView respeta el orden de capas de Compose: la portada puede taparlo y desvanecerse.
    AndroidView(
        factory = { ctx ->
            TextureView(ctx).apply {
                isOpaque = false
                holder.texture = this
                player.setVideoTextureView(this)
                addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> cropFill(this, holder) }
            }
        },
        modifier = modifier
    )
}
