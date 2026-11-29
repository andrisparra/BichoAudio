package com.parraanimation.parraamp

import android.content.ComponentName
import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture

class PlayerState {
    private var controller: MediaController? = null
    private var future: ListenableFuture<MediaController>? = null

    var isPlaying by mutableStateOf(false); private set
    var item by mutableStateOf<MediaItem?>(null); private set
    var positionMs by mutableLongStateOf(0L); private set
    var durationMs by mutableLongStateOf(0L); private set
    var shuffle by mutableStateOf(false); private set
    var repeatMode by mutableIntStateOf(Player.REPEAT_MODE_OFF); private set
    var format by mutableStateOf<Format?>(null); private set
    var queue by mutableStateOf<List<MediaItem>>(emptyList()); private set
    var index by mutableIntStateOf(0); private set
    var speed by mutableFloatStateOf(1f); private set
    // true cuando ya terminó de conectarse con el servicio de reproducción (con o sin éxito)
    var ready by mutableStateOf(false); private set

    private val listener = object : Player.Listener {
        override fun onEvents(player: Player, events: Player.Events) {
            if (events.contains(Player.EVENT_TIMELINE_CHANGED)) syncQueue(player)
            sync(player)
        }
    }

    fun connect(ctx: Context) {
        val token = SessionToken(ctx, ComponentName(ctx, PlaybackService::class.java))
        val f = MediaController.Builder(ctx, token).buildAsync()
        future = f
        f.addListener({
            val c = runCatching { f.get() }.getOrNull()
            if (c != null) {
                controller = c
                c.addListener(listener)
                syncQueue(c)
                sync(c)
            }
            ready = true
        }, ContextCompat.getMainExecutor(ctx))
    }

    fun release() {
        controller?.removeListener(listener)
        future?.let { MediaController.releaseFuture(it) }
        controller = null
    }

    private fun syncQueue(p: Player) {
        queue = List(p.mediaItemCount) { p.getMediaItemAt(it) }
    }

    private fun sync(p: Player) {
        isPlaying = p.isPlaying
        item = p.currentMediaItem
        index = p.currentMediaItemIndex.coerceAtLeast(0)
        durationMs = if (p.duration == C.TIME_UNSET) 0L else p.duration
        positionMs = p.currentPosition
        shuffle = p.shuffleModeEnabled
        repeatMode = p.repeatMode
        speed = p.playbackParameters.speed
        format = audioFormat(p.currentTracks)
    }

    private fun audioFormat(t: Tracks): Format? {
        for (g in t.groups) {
            if (g.type == C.TRACK_TYPE_AUDIO && g.isSelected) {
                for (i in 0 until g.length) if (g.isTrackSelected(i)) return g.getTrackFormat(i)
            }
        }
        return null
    }

    fun refreshPosition() {
        val c = controller ?: return
        positionMs = c.currentPosition
        if (c.duration != C.TIME_UNSET) durationMs = c.duration
    }

    // Recupera la última sesión: deja la canción cargada en su posición, en pausa (no empieza a sonar sola)
    fun restore(tracks: List<Track>, index: Int, positionMs: Long) {
        val c = controller ?: return
        if (tracks.isEmpty()) return
        c.setMediaItems(tracks.map { it.toMediaItem() }, index.coerceIn(0, tracks.lastIndex), positionMs)
        c.prepare()
    }

    fun play(tracks: List<Track>, index: Int) {
        val c = controller ?: return
        c.setMediaItems(tracks.map { it.toMediaItem() }, index, 0L)
        c.prepare()
        c.play()
    }

    // Aleatorio FM: toda la biblioteca en orden aleatorio, sin fin
    fun playRandom(tracks: List<Track>) {
        val c = controller ?: return
        if (tracks.isEmpty()) return
        c.shuffleModeEnabled = true
        c.repeatMode = Player.REPEAT_MODE_ALL
        c.setMediaItems(tracks.map { it.toMediaItem() }, tracks.indices.random(), 0L)
        c.prepare()
        c.play()
    }

    // Saltar a otra pista conservando el estado: si estaba en pausa, sigue en pausa
    fun jumpTo(i: Int) { controller?.seekToDefaultPosition(i) }

    fun skipTo(i: Int) { controller?.let { it.seekToDefaultPosition(i); it.play() } }
    fun removeAt(i: Int) { controller?.removeMediaItem(i) }
    fun togglePlay() { controller?.let { if (it.isPlaying) it.pause() else it.play() } }
    fun next() { controller?.seekToNext() }
    fun previous() { controller?.seekToPrevious() }
    fun seekTo(ms: Long) { controller?.seekTo(ms); positionMs = ms }
    fun seekToFraction(f: Float) {
        val c = controller ?: return
        if (c.duration != C.TIME_UNSET) seekTo((c.duration * f).toLong())
    }
    // Velocidad de la canción (0.5x a 2.0x) conservando el tono
    fun changeSpeed(s: Float) { controller?.setPlaybackSpeed(s); speed = s }
    fun toggleShuffle() { controller?.let { it.shuffleModeEnabled = !it.shuffleModeEnabled } }
    fun cycleRepeat() {
        controller?.let {
            it.repeatMode = when (it.repeatMode) {
                Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
                Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
                else -> Player.REPEAT_MODE_OFF
            }
        }
    }
}
