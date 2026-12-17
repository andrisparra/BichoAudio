package com.parrasoftware.fidelidac.ui.songlist

import android.content.ContentUris
import android.net.Uri
import android.provider.MediaStore
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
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
    return shift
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

/** Muestra el clip de la canción sobre su portada, a partir de los 5 segundos de reproducción. */
@Composable
fun ClipOverlay(songId: String, isFront: Boolean, playing: Boolean) {
    val context = LocalContext.current
    val file = remember(songId) { ClipStore.fileFor(context, songId) }
    val hasClip = file.exists()

    var elapsedMs by remember(songId) { mutableLongStateOf(0L) }
    var showClip by remember(songId) { mutableStateOf(false) }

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

    LaunchedEffect(showClip, isFront, hasClip) {
        if (isFront) ClipUi.visible = showClip && hasClip
    }

    AnimatedVisibility(
        visible = showClip && isFront && hasClip,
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
