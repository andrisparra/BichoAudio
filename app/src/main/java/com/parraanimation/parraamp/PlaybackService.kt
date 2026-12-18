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
    @Volatile private var automixStop = false
    private var session: MediaSession? = null

    // Automix con superposición: la siguiente canción suena en un segundo reproductor durante el fundido
    private var xfadePlayer: ExoPlayer? = null
    private var xfadeExpectedId: String? = null
    private var xfadeStartMs = 0L
    private val fadeMs = 4000L
    private var xfadeSpeed = 1f
    private var speedFor: String? = null

    // Ritmo de cada canción, calculado en segundo plano antes de que suene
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

    private fun endXfade() {
        xfadePlayer?.let { try { it.stop(); it.release() } catch (e: Exception) { } }
        xfadePlayer = null
        xfadeExpectedId = null
    }

    private fun startXfade(main: Player) {
        val next = main.getMediaItemAt(main.nextMediaItemIndex)
        val x = ExoPlayer.Builder(this)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                false
            )
            .build()
        val g = grids[next.mediaId]
        x.setMediaItem(next, g?.firstBeatMs ?: 0L)
        x.volume = 0f
        // Igualar el tempo: la canción que entra va a la misma velocidad que la que sale (solo entre 80 % y 125 %)
        val outTempo = (grids[main.currentMediaItem?.mediaId ?: ""]?.bpm ?: 0.0) * main.playbackParameters.speed
        val inTempo = g?.bpm ?: 0.0
        var ratio = 1.0
        if (outTempo > 0 && inTempo > 0) {
            val r = outTempo / inTempo
            if (r in 0.8..1.25) ratio = r
        }
        x.setPlaybackSpeed(ratio.toFloat())
        xfadeSpeed = ratio.toFloat()
        x.prepare()
        x.play()
        xfadePlayer = x
        xfadeExpectedId = next.mediaId
        xfadeStartMs = System.currentTimeMillis()
    }

    override fun onCreate() {
        super.onCreate()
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

        // Automix: cuando quedan 4 s, la siguiente canción empieza en un segundo reproductor y se hace fundido cruzado
        val automixHandler = android.os.Handler(android.os.Looper.getMainLooper())
        var automixFading = false
        val automixTick = object : Runnable {
            override fun run() {
                if (automixStop) return
                try {
                    val x = xfadePlayer
                    if (x != null) {
                        if (!player.isPlaying) {
                            endXfade()
                            player.volume = 1f
                        } else {
                            val k = ((System.currentTimeMillis() - xfadeStartMs).toFloat() / fadeMs).coerceIn(0f, 1f)
                            player.volume = 1f - k
                            x.volume = k
                            if (k >= 1f) {
                                val pos = x.currentPosition
                                speedFor = xfadeExpectedId
                                player.setPlaybackSpeed(xfadeSpeed)
                                player.seekTo(player.nextMediaItemIndex, pos)
                                player.volume = 1f
                                endXfade()
                                automixFading = false
                            }
                        }
                    } else if (player.isPlaying && player.playbackState == Player.STATE_READY) {
                        val dur = player.duration
                        val pos = player.currentPosition
                        val rem = dur - pos
                        val g = grids[player.currentMediaItem?.mediaId ?: ""]
                        val target = if (g != null && dur != C.TIME_UNSET) outBeatMs(g, dur) else dur - fadeMs
                        if (dur != C.TIME_UNSET && dur > 2 * fadeMs && pos >= target &&
                            player.hasNextMediaItem() && player.repeatMode != Player.REPEAT_MODE_ONE) {
                            startXfade(player)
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
                // Canción que no viene de la mezcla vuelve a velocidad normal
                if (mediaItem?.mediaId != speedFor) player.setPlaybackSpeed(1f)
                // Si el usuario cambió de canción durante el fundido, se cancela la superposición
                if (xfadePlayer != null && mediaItem?.mediaId != xfadeExpectedId) {
                    endXfade()
                    player.volume = 1f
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
        automixStop = true
        endXfade()
        FidelidacFx.player = null
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }
}
