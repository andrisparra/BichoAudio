package com.parraanimation.parraamp

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.Color as AColor
import android.os.Build
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.activity.SystemBarStyle
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

class MainActivity : ComponentActivity() {
    private val state = PlayerState()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(AColor.TRANSPARENT)
        )
        applyImmersive()
        // Pide la frecuencia de pantalla más alta (120 Hz si el teléfono la tiene) para animaciones más fluidas
        window.attributes = window.attributes.also { it.preferredRefreshRate = 120f }
        FidelidacFx.init(this)
        NativeEngine.playTest(this)
        state.connect(this)
        setContent {
            ParraTheme {
                var showSplash by rememberSaveable { mutableStateOf(true) }
                var appReady by rememberSaveable { mutableStateOf(false) }
                // El reproductor se compone debajo del splash y carga en segundo plano
                Box(Modifier.fillMaxSize()) {
                    Root(state, onReady = { appReady = true })
                    if (showSplash) {
                        SplashScreen(isReady = appReady, onFinished = { showSplash = false })
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        state.release()
        super.onDestroy()
    }

    override fun onWindowFocusChanged(hasFocus: Boolean) {
        super.onWindowFocusChanged(hasFocus)
        if (hasFocus) applyImmersive()
    }

    // Modo inmersivo: oculta solo la barra de notificaciones (estado). La barra de navegación se queda.
    // Se activa o desactiva desde la preferencia "immersive" (la pantalla de Configuración la podrá cambiar)
    private fun applyImmersive() {
        val on = getSharedPreferences("app_prefs", MODE_PRIVATE).getBoolean("immersive", true)
        val c = WindowInsetsControllerCompat(window, window.decorView)
        if (on) {
            c.systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            c.hide(WindowInsetsCompat.Type.statusBars())
        } else {
            c.show(WindowInsetsCompat.Type.statusBars())
        }
    }
}

@Composable
private fun Root(state: PlayerState, onReady: () -> Unit) {
    val ctx = LocalContext.current
    val perm = if (Build.VERSION.SDK_INT >= 33) Manifest.permission.READ_MEDIA_AUDIO
    else Manifest.permission.READ_EXTERNAL_STORAGE
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(ctx, perm) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { res ->
        granted = res[perm] == true
        if (!granted) onReady()
    }
    val request = {
        val list = mutableListOf(perm)
        if (Build.VERSION.SDK_INT >= 33) list += Manifest.permission.POST_NOTIFICATIONS
        launcher.launch(list.toTypedArray())
    }
    LaunchedEffect(Unit) { if (!granted) request() }

    var tracks by remember { mutableStateOf<List<Track>>(emptyList()) }
    LaunchedEffect(granted) {
        if (granted) {
            tracks = withContext(Dispatchers.IO) { loadTracks(ctx) }
            onReady()
        }
    }
    HiFiApp(state, tracks, granted, onRequestPermission = { request() })
}
