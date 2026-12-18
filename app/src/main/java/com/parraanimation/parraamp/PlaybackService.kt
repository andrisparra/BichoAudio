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

class PlaybackService : MediaSessionService() {
    @Volatile private var automixStop = false
    private var session: MediaSession? = null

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
        // Automix: baja el volumen al final de cada canción y lo sube al inicio de la siguiente
        val automixHandler = android.os.Handler(android.os.Looper.getMainLooper())
        var automixFading = false
        val automixTick = object : Runnable {
            override fun run() {
                if (automixStop) return
                try {
                    val dur = player.duration
                    if (player.isPlaying && dur != androidx.media3.common.C.TIME_UNSET && dur > 0) {
                        val fadeMs = 4000L
                        val pos = player.currentPosition
                        val remaining = dur - pos
                        var v = 1f
                        if (player.hasNextMediaItem() && remaining < fadeMs) v = minOf(v, (remaining.toFloat() / fadeMs).coerceIn(0f, 1f))
                        if (pos < fadeMs) v = minOf(v, (pos.toFloat() / fadeMs).coerceIn(0f, 1f))
                        if (v < 1f || automixFading) {
                            player.volume = v
                            automixFading = v < 1f
                        }
                    }
                } catch (e: Exception) { }
                automixHandler.postDelayed(this, 50)
            }
        }
        automixHandler.post(automixTick)

        player.addListener(object : Player.Listener {
            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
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
        FidelidacFx.player = null
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }
}
