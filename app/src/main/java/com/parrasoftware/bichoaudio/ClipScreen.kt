package com.parrasoftware.bichoaudio

import android.net.Uri
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

@Composable
fun ClipScreen(videoUri: Uri, onUse: () -> Unit) {
    val context = LocalContext.current
    val player = remember {
        ExoPlayer.Builder(context).build().apply {
            setMediaItem(
                MediaItem.Builder()
                    .setUri(videoUri)
                    .setClippingConfiguration(
                        MediaItem.ClippingConfiguration.Builder()
                            .setStartPositionMs(0)
                            .setEndPositionMs(8_000)
                            .build()
                    )
                    .build()
            )
            volume = 0f
            repeatMode = Player.REPEAT_MODE_ONE
            prepare()
            play()
        }
    }
    DisposableEffect(Unit) {
        onDispose { player.release() }
    }

    Column(Modifier.padding(16.dp)) {
        Text("Así se verá tu clip (primeros 8 segundos)")
        AndroidView(
            factory = {
                PlayerView(it).apply {
                    this.player = player
                    useController = false
                }
            },
            modifier = Modifier.weight(1f)
        )
        Button(onClick = onUse) {
            Text("Usar este clip")
        }
    }
}
