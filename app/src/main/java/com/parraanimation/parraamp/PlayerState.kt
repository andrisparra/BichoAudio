package com.parraanimation.parraamp
import androidx.media3.common.PlaybackException
import android.util.Log

import android.content.ComponentName
import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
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

    // Fundido de volumen suave: al pausar, al reanudar y al cambiar de canción
    private val main = Handler(Looper.getMainLooper())
    private var fadeTick: Runnable? = null
    private var vol = 1f
    private var pausing = false
    var appContext: android.content.Context? = null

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
        override fun onPlayerError(error: PlaybackException) {
            android.util.Log.e("FIDELIDAC_ERROR",
                "Error de reproducción: " + error.errorCodeName + " (" + error.errorCode + ") " + error.message,
                error)
        }
        override fun onEvents(player: Player, events: Player.Events) {
            if (events.contains(Player.EVENT_TIMELINE_CHANGED)) syncQueue(player)
            sync(player)
        }
    }

    fun connect(ctx: Context) {
        val token = SessionToken(ctx, ComponentName(ctx, PlaybackService::class.java))
        appContext = ctx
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
        fadeTick?.let { main.removeCallbacks(it) }
        fadeTick = null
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

    // Calcula el BPM de la canción que suena y lo muestra en pantalla (solo para pruebas)
    private fun analizarBpm(c: Player) {
        val uri0 = c.currentMediaItem?.localConfiguration?.uri ?: return
        val ctx0 = appContext ?: return
        Thread {
            val bpm = try { BpmAnalyzer.analyzeUri(ctx0, uri0) } catch (e: Throwable) { android.util.Log.e("BPM", "error", e); null }
            val texto = "BPM: " + (bpm?.let { Math.round(it).toString() } ?: "no detectado")
            main.post {
                try {
                    val ctx = appContext ?: throw Exception("sin contexto")
                    android.widget.Toast.makeText(ctx, texto, android.widget.Toast.LENGTH_LONG).show()
                } catch (e: Exception) {
                    Log.d("BPM", texto)
                }
            }
        }.start()
    }

    fun play(tracks: List<Track>, index: Int) {
        val c = controller ?: return
        if (c.isPlaying && !pausing) {
            val tid = tracks.getOrNull(index)?.toMediaItem()?.mediaId
            if (tid != null) {
                for (j in 0 until c.mediaItemCount) {
                    if (c.getMediaItemAt(j).mediaId == tid && PlaybackService.instance?.requestMix(j) == true) return
                }
            }
        }
        val start = {
            setVol(c, 0f)
            c.setMediaItems(tracks.map { it.toMediaItem() }, index, 0L)
            c.prepare()
            c.play()
            analizarBpm(c)
            fadeTo(1f, 450)
        }
        if (c.isPlaying && !pausing) fadeTo(0f, 180) { start() } else start()
    }

    // Saltar a otra pista conservando el estado: si estaba en pausa, sigue en pausa
    fun jumpTo(i: Int) {
        val c = controller ?: return
        if (c.isPlaying && !pausing && PlaybackService.instance?.requestMix(i) == true) return
        changeTrack { it.seekToDefaultPosition(i) }
    }

    fun removeAt(i: Int) { controller?.removeMediaItem(i) }
    fun togglePlay() {
        val c = controller ?: return
        val willPause = c.isPlaying && !pausing
        if (willPause) {
            // Baja el volumen suavemente y después pausa; si se vuelve a tocar, cancela la pausa
            pausing = true
            fadeTo(0f, 320) {
                pausing = false
                c.pause()
                setVol(c, 1f)
            }
        } else if (pausing) {
            pausing = false
            fadeTo(1f, 260)
        } else {
            setVol(c, 0f)
            c.play()
            fadeTo(1f, 450)
        }
    }
    fun next() { changeTrack { it.seekToNext() } }
    fun prev() { changeTrack { it.seekToPrevious() } }
    fun seekTo(ms: Long) { controller?.seekTo(ms); positionMs = ms }

    // Cambio de canción: si está sonando, baja el volumen, cambia y vuelve a subir
    private fun changeTrack(action: (Player) -> Unit) {
        val c = controller ?: return
        if (!c.isPlaying || pausing) { action(c); return }
        fadeTo(0f, 180) {
            action(c)
            fadeTo(1f, 300)
        }
    }

    private fun setVol(c: Player, v: Float) {
        vol = v.coerceIn(0f, 1f)
        c.volume = vol
    }

    // Anima el volumen desde el actual hasta target con curva suave (smoothstep); cancela el fundido anterior
    private fun fadeTo(target: Float, ms: Long, onEnd: (() -> Unit)? = null) {
        val c = controller ?: return
        fadeTick?.let { main.removeCallbacks(it) }
        val from = vol
        val start = SystemClock.uptimeMillis()
        val tick = object : Runnable {
            override fun run() {
                val t = ((SystemClock.uptimeMillis() - start).toFloat() / ms).coerceIn(0f, 1f)
                val e = t * t * (3f - 2f * t)
                setVol(c, from + (target - from) * e)
                if (t < 1f) {
                    main.postDelayed(this, 16)
                } else {
                    fadeTick = null
                    onEnd?.invoke()
                }
            }
        }
        fadeTick = tick
        main.post(tick)
    }
    fun seekToFraction(f: Float) {
        val c = controller ?: return
        if (c.duration != C.TIME_UNSET) seekTo((c.duration * f).toLong())
    }
    // Aleatorio: al activarlo suena una canción al azar de la cola (la pila se barajea)
    fun toggleShuffle() {
        val c = controller ?: return
        c.shuffleModeEnabled = !c.shuffleModeEnabled
        shuffle = c.shuffleModeEnabled // el botón se pinta al instante
        if (c.shuffleModeEnabled && c.mediaItemCount > 1) {
            var i = kotlin.random.Random.nextInt(c.mediaItemCount)
            if (i == c.currentMediaItemIndex) i = (i + 1) % c.mediaItemCount
            c.seekToDefaultPosition(i)
            c.play()
        }
    }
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
