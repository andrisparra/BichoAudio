package com.parraanimation.parraamp

import android.media.AudioManager
import android.media.AudioDeviceInfo
import android.media.AudioDeviceCallback
import androidx.media3.common.Player
import androidx.media3.common.MediaItem
import android.content.Context
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import java.util.concurrent.ConcurrentHashMap

class PlaybackService : MediaSessionService() {
    companion object {
        @Volatile var instance: PlaybackService? = null
    }

    @Volatile private var automixStop = false
    private var session: MediaSession? = null

    // Automix: la siguiente canción se prepara antes y arranca exactamente en el golpe
    private var xfadePlayer: ExoPlayer? = null
    private var xfadeExpectedId: String? = null
    private var xfadeIndex = -1
    private var xfadeStartMs = 0L    // 0 = lista pero aún no suena
    private var xfadeTarget = 0L     // posición de la canción que sale donde empieza la mezcla
    private var xfadeSpeed = 1f
    private var speedFor: String? = null
    private var rampFrom = 1f        // velocidad de la que vuelve a la normal después de la mezcla
    private var rampStartMs = 0L
    private val rampMs = 8000L
    private val fadeMs = 4000L

    private val grids = ConcurrentHashMap<String, BeatGrid>()
    private val pendingGrids = ConcurrentHashMap.newKeySet<String>()

    private fun prefetch(item: MediaItem?) {
        val id = item?.mediaId ?: return
        val uri = item.localConfiguration?.uri ?: return
        if (grids.containsKey(id) || !pendingGrids.add(id)) return
        Thread {
            try {
                BpmAnalyzer.grid(this, uri)?.let { grids[id] = it }
            } catch (e: Throwable) { }
            pendingGrids.remove(id)
        }.start()
    }

    private fun prefetchAround(p: Player) {
        prefetch(p.currentMediaItem)
        if (p.hasNextMediaItem()) prefetch(p.getMediaItemAt(p.nextMediaItemIndex))
    }

    // Último golpe antes de dejar 4 s para el fundido, alineado al ritmo de la canción
    private fun outBeatMs(g: BeatGrid, dur: Long): Long {
        val limit = dur - fadeMs - g.firstBeatMs
        if (limit < 0) return dur - fadeMs
        val n = limit / g.periodMs
        return g.firstBeatMs + n * g.periodMs
    }

    // Primer golpe que cae después de la posición dada
    private fun nextBeatMs(g: BeatGrid, pos: Long): Long {
        if (pos <= g.firstBeatMs) return g.firstBeatMs
        val n = (pos - g.firstBeatMs) / g.periodMs + 1
        return g.firstBeatMs + n * g.periodMs
    }

    private fun endXfade() {
        xfadePlayer?.let { try { it.stop(); it.release() } catch (e: Exception) { } }
        xfadePlayer = null
        xfadeExpectedId = null
        xfadeIndex = -1
        xfadeStartMs = 0L
    }

    private fun startXfade(main: Player, index: Int, target: Long) {
        val next = main.getMediaItemAt(index)
        val g = grids[next.mediaId]
        // Igualar el tempo: solo si la diferencia está entre 80 % y 125 %
        val outTempo = (grids[main.currentMediaItem?.mediaId ?: ""]?.bpm ?: 0.0) * main.playbackParameters.speed
        val inTempo = g?.bpm ?: 0.0
        var ratio = 1.0
        if (outTempo > 0 && inTempo > 0) {
            val r = outTempo / inTempo
            if (r in 0.8..1.25) ratio = r
        }
        xfadeSpeed = ratio.toFloat()
        val x = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                false
            )
            .build()
        x.setMediaItem(next, g?.firstBeatMs ?: 0L)
        x.setPlaybackSpeed(xfadeSpeed)
        x.volume = 0f
        x.prepare()
        xfadePlayer = x
        xfadeExpectedId = next.mediaId
        xfadeIndex = index
        xfadeTarget = target
        xfadeStartMs = 0L
    }

    // Llamado desde la pantalla cuando el usuario elige otra canción mientras suena una
    fun requestMix(index: Int): Boolean {
        val p = session?.player ?: return false
        if (xfadePlayer != null || !p.isPlaying || p.playbackState != Player.STATE_READY) return false
        if (index < 0 || index >= p.mediaItemCount || index == p.currentMediaItemIndex) return false
        val pos = p.currentPosition
        val g = grids[p.currentMediaItem?.mediaId ?: ""]
        val target = if (g != null) nextBeatMs(g, pos) else pos
        startXfade(p, index, target)
        return true
    }

    override fun onCreate() {
        super.onCreate()
        instance = this
        NativeAudioBridge.load(this)
        FidelidacFx.init(this)
        // Una sola vez: borra los ajustes viejos guardados (música, mono, voz, etc.) que pudieron quedar activos
        val fxPrefs = getSharedPreferences("fx", Context.MODE_PRIVATE)
        if (!fxPrefs.getBoolean("reset_v7", false)) {
            FidelidacFx.resetAll()
            fxPrefs.edit().putBoolean("reset_v7", true).apply()
        }
        // Ecualizador, graves, agudos, reverb y estéreo SIN conversión a float (la conversión causaba la distorsión en 16 bits)
        val renderers = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink? =
                FidelidacAudioSink( // efectos en alta resolución + visualizador de espectro
                    BitnampAudio(DefaultAudioSink.Builder(context)
                        .setEnableFloatOutput(FidelidacFx.hiResFloat)
                        .setEnableAudioTrackPlaybackParams(false)
                        .setAudioProcessors(arrayOf<AudioProcessor>(FidelidacFx.processor))
                        .build()),
                    FidelidacFx.hiResFloat
                )
        }
        renderers.setEnableAudioFloatOutput(FidelidacFx.hiResFloat)
        // La velocidad la hace la plataforma (funciona también con salida en float y con alta resolución)
        renderers.setEnableAudioTrackPlaybackParams(false)
        val player = ExoPlayer.Builder(this, renderers)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                false  // no pausar cuando otra app (TikTok, vídeos...) pide el sonido
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        session = MediaSession.Builder(this, player).build()
        FidelidacFx.player = player

        val automixHandler = android.os.Handler(android.os.Looper.getMainLooper())
        var automixFading = false
        val automixTick = object : Runnable {
            override fun run() {
                if (automixStop) return
                try {
                    val now = System.currentTimeMillis()
                    // Después de la mezcla, la velocidad vuelve a la normal poco a poco
                    if (rampFrom != 1f) {
                        val k = ((now - rampStartMs).toFloat() / rampMs).coerceIn(0f, 1f)
                        player.setPlaybackSpeed(rampFrom + (1f - rampFrom) * k)
                        if (k >= 1f) rampFrom = 1f
                    }
                    val x = xfadePlayer
                    if (x != null) {
                        if (xfadeStartMs == 0L) {
                            // Esperando el golpe: la siguiente arranca cuando la actual llegue a él
                            if (!player.isPlaying) {
                                endXfade()
                                player.volume = 1f
                            } else if (x.playbackState == Player.STATE_READY && player.currentPosition >= xfadeTarget) {
                                x.play()
                                xfadeStartMs = now
                            }
                        } else if (!player.isPlaying) {
                            endXfade()
                            player.volume = 1f
                        } else {
                            val k = ((now - xfadeStartMs).toFloat() / fadeMs).coerceIn(0f, 1f)
                            player.volume = 1f - k
                            x.volume = k
                            if (k >= 1f) {
                                val pos = x.currentPosition
                                val idx = xfadeIndex
                                speedFor = xfadeExpectedId
                                player.setPlaybackSpeed(xfadeSpeed)
                                rampFrom = xfadeSpeed
                                rampStartMs = now
                                player.seekTo(idx, pos)
                                player.volume = 1f
                                endXfade()
                                automixFading = false
                            }
                        }
                    } else if (player.isPlaying && player.playbackState == Player.STATE_READY) {
                        val dur = player.duration
                        val pos = player.currentPosition
                        val g = grids[player.currentMediaItem?.mediaId ?: ""]
                        val target = if (g != null && dur != C.TIME_UNSET) outBeatMs(g, dur) else dur - fadeMs
                        if (dur != C.TIME_UNSET && dur > 2 * fadeMs && pos >= target - 3000 &&
                            player.hasNextMediaItem() && player.repeatMode != Player.REPEAT_MODE_ONE) {
                            startXfade(player, player.nextMediaItemIndex, target)
                        } else {
                            // Primer fundido de entrada al empezar la canción
                            var v = 1f
                            if (pos < fadeMs) v = (pos.toFloat() / fadeMs).coerceIn(0f, 1f)
                            if (v < 1f || automixFading) {
                                player.volume = v
                                automixFading = v < 1f
                            }
                        }
                    }
                } catch (e: Exception) { }
                automixHandler.postDelayed(this, 50)
            }
        }
        automixHandler.post(automixTick)

        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                prefetchAround(player)
                // Si el usuario cambió de canción durante la preparación o el fundido, se cancela la mezcla
                if (xfadePlayer != null && (mediaItem?.mediaId != xfadeExpectedId || xfadeStartMs == 0L)) {
                    endXfade()
                    player.volume = 1f
                }
                // Cambio manual sin mezcla: la velocidad vuelve a la normal de inmediato
                if (mediaItem?.mediaId != speedFor) {
                    rampFrom = 1f
                    player.setPlaybackSpeed(1f)
                }
                FidelidacFx.applyProfileFor(
                    mediaItem?.mediaId,
                    mediaItem?.mediaMetadata?.albumTitle?.toString(),
                    FidelidacFx.outputKey(this@PlaybackService)
                )
            }
        })
        val am = getSystemService(Context.AUDIO_SERVICE) as AudioManager
        am.registerAudioDeviceCallback(object : AudioDeviceCallback() {
            override fun onAudioDevicesAdded(addedDevices: Array<out AudioDeviceInfo>) {
                FidelidacFx.applyProfileFor(null, null, FidelidacFx.outputKey(this@PlaybackService))
            }
            override fun onAudioDevicesRemoved(removedDevices: Array<out AudioDeviceInfo>) {
                FidelidacFx.applyProfileFor(null, null, FidelidacFx.outputKey(this@PlaybackService))
            }
        }, null)
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        if (instance === this) instance = null
        automixStop = true
        endXfade()
        FidelidacFx.player = null
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }
}
