package com.parrasoftware.fidelidac.ui.songlist

import android.net.Uri
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import kotlinx.coroutines.delay
import java.io.File

/** Muestra el clip de la canción sobre su portada, a partir de los 5 segundos de reproducción. */
@Composable
fun ClipOverlay(songId: String, isFront: Boolean, playing: Boolean) {
    val context = LocalContext.current
    val file = remember(songId) { ClipStore.fileFor(context, songId) }
    if (!file.exists()) return

    var elapsedMs by remember(songId) { mutableLongStateOf(0L) }
    var showClip by remember(songId) { mutableStateOf(false) }

    // Cuenta el tiempo solo mientras suena la canción de adelante; en pausa se detiene.
    LaunchedEffect(songId, isFront, playing) {
        if (!isFront) {
            elapsedMs = 0L
            showClip = false
            return@LaunchedEffect
        }
        while (playing && elapsedMs < 5_000L) {
            delay(100L)
            elapsedMs += 100L
        }
        if (elapsedMs >= 5_000L) showClip = true
    }

    AnimatedVisibility(
        visible = showClip && isFront,
        enter = fadeIn(tween(400)),
        exit = fadeOut(tween(400))
    ) {
        ClipPlayer(file = file, playing = playing)
    }
}

@Composable
private fun ClipPlayer(file: File, playing: Boolean) {
    val context = LocalContext.current
    val player = remember(file) {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.fromFile(file)))
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
        }
    }
    DisposableEffect(player) {
        onDispose { player.release() }
    }
    LaunchedEffect(playing) {
        if (playing) player.play() else player.pause()
    }

    AndroidView(
        factory = {
            PlayerView(it).apply {
                this.player = player
                useController = false
                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_ZOOM
            }
        },
        modifier = Modifier.fillMaxSize()
    )
}
