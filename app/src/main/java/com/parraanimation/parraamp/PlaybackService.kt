package com.parraanimation.parraamp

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
    private var session: MediaSession? = null

    override fun onCreate() {
        super.onCreate()
        // Salida en float para preservar audio de alta resolución (24 bit) cuando el dispositivo lo soporta
        FidelidacFx.init(this)
        // Una sola vez: borra los ajustes viejos guardados (música, mono, voz, etc.) que pudieron quedar activos
        val fxPrefs = getSharedPreferences("fx", Context.MODE_PRIVATE)
        if (!fxPrefs.getBoolean("reset_v7", false)) {
            FidelidacFx.resetAll()
            fxPrefs.edit().putBoolean("reset_v7", true).apply()
        }
        // Salida en float (para no perder 24 bit) y con el procesador de graves, agudos, reverb y estéreo
        val renderers = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink? =
                FidelidacAudioSink( // efectos en alta resolución + visualizador de espectro
                    DefaultAudioSink.Builder(context)
                        .setEnableFloatOutput(enableFloatOutput)
                        .setEnableAudioTrackPlaybackParams(enableAudioTrackPlaybackParams)
                        .setAudioProcessors(arrayOf<AudioProcessor>(FidelidacFx.processor))
                        .build(),
                    enableFloatOutput
                )
        }
        renderers.setEnableAudioFloatOutput(true)
        // La velocidad la hace la plataforma (funciona también con salida en float y con alta resolución)
        renderers.setEnableAudioTrackPlaybackParams(true)
        val player = ExoPlayer.Builder(this, renderers)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
            .build()
        session = MediaSession.Builder(this, player).build()
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = session

    override fun onTaskRemoved(rootIntent: Intent?) {
        val p = session?.player
        if (p == null || !p.playWhenReady || p.mediaItemCount == 0) stopSelf()
    }

    override fun onDestroy() {
        session?.run { player.release(); release() }
        session = null
        super.onDestroy()
    }
}
