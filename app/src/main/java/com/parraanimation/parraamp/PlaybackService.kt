package com.parraanimation.parraamp

import android.content.Context
import android.content.Intent
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.exoplayer.DefaultLoadControl
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.decent.usbaudio.media3.UsbAudioSink

class PlaybackService : MediaSessionService() {
    private var session: MediaSession? = null
    // Solo existe en modo DAC USB directo (bit-perfect real, sin pasar por Android)
    private var usbSink: UsbAudioSink? = null

    override fun onCreate() {
        super.onCreate()
        FidelidacFx.init(this)
        // Una sola vez: borra los ajustes viejos guardados (música, mono, voz, etc.) que pudieron quedar activos
        val fxPrefs = getSharedPreferences("fx", Context.MODE_PRIVATE)
        if (!fxPrefs.getBoolean("reset_v7", false)) {
            FidelidacFx.resetAll()
            fxPrefs.edit().putBoolean("reset_v7", true).apply()
        }
        // Se lee al iniciar el servicio: el cambio de modo se aplica al cerrar y volver a abrir la app
        val usbMode = FidelidacFx.loadPref("usb_bp") == "1"
        // Bitácora nueva en cada inicio del reproductor
        java.io.File(filesDir, "bitacora.txt").delete()
        CrashLog.paso(this, "onCreate usbMode=$usbMode")
        if (usbMode) CrashLog.paso(this, BitPerfect.pedirPermisoDac(this))

        val renderers = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioTrackPlaybackParams: Boolean
            ): AudioSink? {
                val delegate = DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(FidelidacFx.hiResFloat)
                    .setEnableAudioTrackPlaybackParams(false)
                    .setAudioProcessors(arrayOf<AudioProcessor>(FidelidacFx.processor))
                    .build()
                if (usbMode) {
                    // Modo DAC USB: el audio sale directo al DAC; el EQ y los efectos no suenan en este modo
                    CrashLog.paso(context, "creando UsbAudioSink")
                    return UsbAudioSink(delegate, context).also { usbSink = it }
                }
                // Modo normal: ecualizador, graves, agudos, reverb y estéreo sin conversión a float
                return FidelidacAudioSink(delegate, FidelidacFx.hiResFloat)
            }
        }
        renderers.setEnableAudioFloatOutput(FidelidacFx.hiResFloat)
        // La velocidad la hace la plataforma (funciona también con salida en float y con alta resolución)
        renderers.setEnableAudioTrackPlaybackParams(false)

        val builder = ExoPlayer.Builder(this, renderers)
            .setAudioAttributes(
                AudioAttributes.Builder()
                    .setUsage(C.USAGE_MEDIA)
                    .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
                    .build(),
                true
            )
            .setHandleAudioBecomingNoisy(true)
        if (usbMode) {
            // Mientras el motor USB está activo, el lector de archivos no debe adelantarse
            builder.setLoadControl(
                UsbAudioSink.wrapLoadControl(DefaultLoadControl()) { usbSink?.isNativeEngineActive == true }
            )
        }
        val player = builder.build()
        player.addListener(object : Player.Listener {
            override fun onPlaybackStateChanged(playbackState: Int) {
                CrashLog.paso(this@PlaybackService, "estado=$playbackState")
                CrashLog.exportar(this@PlaybackService, "bichoaudio_log.txt", CrashLog.bitacora(this@PlaybackService))
            }
            override fun onPlayerError(error: PlaybackException) {
                val causa = error.cause
                val trazas = causa?.stackTrace?.take(10)?.joinToString("\n") { "   at $it" } ?: "   sin traza"
                CrashLog.paso(this@PlaybackService,
                    "ERROR ${error.errorCodeName}: ${error.message}\n causa=${causa?.javaClass?.name}: ${causa?.message}\n$trazas")
                CrashLog.exportar(this@PlaybackService, "bichoaudio_log.txt", CrashLog.bitacora(this@PlaybackService))
            }
        })
        usbSink?.attachToPlayer(player)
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
