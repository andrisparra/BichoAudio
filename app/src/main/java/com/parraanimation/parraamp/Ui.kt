package com.parraanimation.parraamp

import androidx.compose.foundation.layout.BoxScope

import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.graphics.asComposeRenderEffect
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable

import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.RectangleShape

import androidx.compose.ui.layout.positionInParent

import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.onGloballyPositioned

import androidx.compose.runtime.State

import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.Image
import androidx.compose.ui.unit.IntOffset

import androidx.compose.ui.graphics.nativeCanvas

import androidx.compose.ui.graphics.toArgb

import androidx.compose.ui.draw.drawBehind

import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collectLatest

import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.res.imageResource

import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableIntStateOf
import kotlin.math.cos
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.runtime.mutableFloatStateOf
import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaExtractor
import android.media.MediaFormat
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.util.LruCache
import android.util.Size
import androidx.activity.compose.BackHandler
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.min
import kotlin.math.round
import kotlin.math.sign
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.async
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.Deferred
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import kotlin.math.abs
import kotlin.math.roundToInt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.snap
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import kotlinx.coroutines.launch
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.foundation.*
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.*
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.TileMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.zIndex
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.media3.common.MediaItem
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlin.math.sin
import com.parrasoftware.fidelidac.ui.songlist.NowPlayingUi
import com.parrasoftware.fidelidac.ui.songlist.ClipOverlay
import com.parrasoftware.fidelidac.ui.songlist.clipShift
import com.parrasoftware.fidelidac.ui.songlist.MiniClipSlot
import com.parrasoftware.fidelidac.ui.songlist.PlayCounts
import com.parrasoftware.fidelidac.ui.songlist.SongListScreen
import com.parrasoftware.fidelidac.ui.songlist.UiSong
import com.parrasoftware.fidelidac.ui.songlist.rememberSongListState
import com.parrasoftware.fidelidac.ui.songlist.songsInGroup

// ---- Paleta: negro profundo, naranja de acento, dorado Hi-Res ----
val Bg = Color(0xFF0A0A0B)
val Panel = Color(0xFF151517)
val Accent = Color(0xFFFF6A00)
val Gold = Color(0xFFE6C068)
val Muted = Color(0xFF8E8E93)
val Light = Color(0xFFD0D0D6)

@Composable
fun ParraTheme(content: @Composable () -> Unit) {
    MaterialTheme(
        colorScheme = darkColorScheme(
            primary = Light, background = Bg, surface = Panel,
            onSurface = Color.White, onBackground = Color.White
        ),
        content = content
    )
}

private enum class Screen { SONGS, PLAYER }

@Composable
fun HiFiApp(state: PlayerState, tracks: List<Track>, granted: Boolean, onRequestPermission: () -> Unit) {
    val ctx = LocalContext.current
    // La app abre en el reproductor. Con el gesto/barra "atrás" se pasa a la lista de canciones y otro "atrás" sale.
    val stack = remember { mutableStateListOf(Screen.SONGS, Screen.PLAYER) }
    val screen = stack.last()
    val go: (Screen) -> Unit = { s -> if (stack.last() != s) stack.add(s) }
    val openLibrary: () -> Unit = {
        if (stack.size > 1 && stack[stack.lastIndex - 1] == Screen.SONGS) stack.removeAt(stack.lastIndex)
        else go(Screen.SONGS)
    }

    LaunchedEffect(state.isPlaying) {
        while (state.isPlaying) { state.refreshPosition(); delay(250) }
        state.refreshPosition()
    }
    BackHandler(enabled = stack.size > 1) { stack.removeAt(stack.lastIndex) }

    // ---- Página del ecualizador (a la derecha: se abre deslizando a la izquierda abajo en "reproduciendo" o con la perilla de la lista) ----
    val eqScope = rememberCoroutineScope()
    val eqDrawer = remember { EqualizerDrawer(eqScope) }
    val eqVisible by remember { derivedStateOf { eqDrawer.progress > 0f } }

    // ---- Arranque: entrar directo al reproductor con la última canción ----
    val lastSession = remember { LastSession(ctx) }
    var startupDone by remember { mutableStateOf(false) }
    var restoreCalled by remember { mutableStateOf(false) }
    LaunchedEffect(state.ready, granted, tracks, state.item) {
        if (startupDone || !state.ready) return@LaunchedEffect
        when {
            state.item != null -> startupDone = true        // la música siguió sonando: solo se reconecta
            !granted -> startupDone = true
            restoreCalled -> Unit                           // esperando a que aparezca la canción
            else -> {
                val saved = lastSession.load()
                if (saved == null) startupDone = true       // primera vez: no hay nada guardado
                else if (tracks.isNotEmpty()) {
                    val byId = tracks.associateBy { it.id }
                    val queue = saved.ids.mapNotNull { byId[it] }
                    if (queue.isEmpty()) startupDone = true
                    else {
                        val currentId = saved.ids.getOrNull(saved.index)
                        val idx = queue.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
                        restoreCalled = true
                        state.restore(queue, idx, saved.positionMs)
                    }
                }
            }
        }
    }
    // Plan B por si algo tarda demasiado
    LaunchedEffect(Unit) { delay(3000); startupDone = true }
    // Si de verdad no hay nada que reproducir, se abre la lista en vez de una pantalla vacía
    LaunchedEffect(startupDone, state.item) {
        if (startupDone && state.item == null && stack.last() == Screen.PLAYER) stack.removeAt(stack.lastIndex)
    }
    // Guardar la sesión (nunca se guarda una cola vacía)
    LaunchedEffect(state.queue) {
        if (state.queue.isNotEmpty()) lastSession.saveIds(state.queue.mapNotNull { it.mediaId.toLongOrNull() })
    }
    LaunchedEffect(state.index, startupDone) {
        if (startupDone && state.queue.isNotEmpty()) lastSession.saveIndex(state.index)
    }
    LaunchedEffect(state.isPlaying) {
        if (state.isPlaying) {
            while (true) { delay(5000); lastSession.savePosition(state.positionMs) }
        } else if (state.queue.isNotEmpty()) {
            lastSession.savePosition(state.positionMs)
        }
    }

    // ---- Datos de la lista de canciones (favoritos y "más escuchadas") ----
    val favs = remember { Favorites(ctx) }
    val playCounts = remember { PlayCounts(ctx) }
    // El reproductor tiene su propio botón de favorito: al volver a la lista se relee.
    LaunchedEffect(screen) { if (screen == Screen.SONGS) favs.reload() }
    // Cuenta una reproducción cuando una canción suena al menos 10 segundos.
    val currentId = state.item?.mediaId
    LaunchedEffect(currentId) {
        val id = currentId?.toLongOrNull() ?: return@LaunchedEffect
        delay(10_000)
        if (state.isPlaying) playCounts.increment(id)
    }

    val favIds = favs.ids
    val counts = playCounts.counts
    val songs = remember(tracks, favIds, counts) {
        tracks.map { t ->
            UiSong(
                id = t.id, title = t.title, artist = t.artist, album = t.album,
                year = t.year.takeIf { it > 0 }, genre = t.genre, cover = t.uri, mime = t.mime,
                dateAddedSec = t.dateAdded, playCount = counts[t.id] ?: 0,
                isFavorite = t.id.toString() in favIds
            )
        }
    }
    val listState = rememberSongListState(songs)

    val playQueue: (List<Long>, Int) -> Unit = { ids, start ->
        val byId = tracks.associateBy { it.id }
        val queue = ids.mapNotNull { byId[it] }
        if (queue.isNotEmpty()) {
            state.play(queue, start.coerceIn(0, queue.lastIndex))
            go(Screen.PLAYER)
        }
    }

    val nowPlaying = remember(state.item, state.isPlaying) {
        val item = state.item
        val id = item?.mediaId?.toLongOrNull()
        if (item == null || id == null) null else NowPlayingUi(
            songId = id,
            title = item.mediaMetadata.title?.toString() ?: "",
            artist = item.mediaMetadata.artist?.toString() ?: "",
            cover = ContentUris.withAppendedId(audioCollection(), id),
            isPlaying = state.isPlaying
        )
    }
    // Se lee al dibujar (no recompone la pantalla en cada avance de la barra)
    val progress: () -> Float = remember(state) {
        { (state.positionMs.toFloat() / state.durationMs.coerceAtLeast(1L)).coerceIn(0f, 1f) }
    }

    Column(Modifier.fillMaxSize().background(Bg)) {
        Box(Modifier.weight(1f)) {
            // La pantalla actual se desliza a la izquierda mientras entra el ecualizador por la derecha
            Box(Modifier.fillMaxSize()) {
            AnimatedContent(
                targetState = screen,
                transitionSpec = {
                    // La lista vive a la izquierda del reproductor: entra desde la izquierda; al volver, se va hacia ella
                    if (targetState == Screen.SONGS) {
                        (slideInHorizontally(tween(440, easing = FastOutSlowInEasing)) { -it } + fadeIn(tween(300))) togetherWith
                            (slideOutHorizontally(tween(440, easing = FastOutSlowInEasing)) { it / 4 } + fadeOut(tween(260)))
                    } else {
                        (slideInHorizontally(tween(440, easing = FastOutSlowInEasing)) { it / 4 } + fadeIn(tween(300))) togetherWith
                            (slideOutHorizontally(tween(440, easing = FastOutSlowInEasing)) { -it } + fadeOut(tween(260)))
                    }
                },
                label = "screenSwap"
            ) { current ->
            when (current) {
                Screen.SONGS -> if (granted) {
                    SongListScreen(
                        listState = listState,
                        nowPlaying = nowPlaying,
                        playbackProgress = progress,
                        onSongClick = { id, queue -> playQueue(queue, queue.indexOf(id)) },
                        onGroupClick = { tab, key -> playQueue(songsInGroup(tab, key, songs).map { it.id }, 0) },
                        onMiniPlayerClick = { go(Screen.PLAYER) },
                        onPlayPauseClick = { state.togglePlay() },
                        onNextClick = { state.next() },
                    )
                } else {
                    PermissionScreen(onRequestPermission)
                }
                Screen.PLAYER -> NowPlayingScreen(state, tracks, openLibrary, eqDrawer)
            }
            }
            }
            // Ecualizador: página que entra desde la derecha, pegada a la pantalla actual
            if (eqVisible) EqualizerOverlay(state, eqDrawer)
            if (DacState.visible) DacScreen()
            if (AjustesState.visible) AjustesOverlay()
            VizNameBanner(
                style = VizLive.style,
                changed = VizLive.changed,
                modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding().padding(top = 12.dp)
            )
        }
    }
}

@Composable
private fun PermissionScreen(onRequestPermission: () -> Unit) {
    Box(Modifier.fillMaxSize().statusBarsPadding(), contentAlignment = Alignment.Center) {
        Column(horizontalAlignment = Alignment.CenterHorizontally) {
            Text("I need access to your music", color = Muted)
            Spacer(Modifier.height(12.dp))
            Button(onClick = onRequestPermission, colors = ButtonDefaults.buttonColors(containerColor = Light)) {
                Text("Grant permission", color = Color.Black)
            }
        }
    }
}

// ------------------------------- Biblioteca -------------------------------

// ------------------------------ Reproduciendo ------------------------------

private val PlayerBg = Color(0xFF000000)
private val GoldStops = listOf(Color(0xFFFFE08A), Color(0xFFF3C94E), Color(0xFFFFF0B3), Color(0xFFE2B33C))
private val SilverStops = listOf(Color(0xFFF1F3F5), Color(0xFFB9BFC6), Color(0xFFFFFFFF), Color(0xFFA2A9B1))

private data class TrackText(val title: String, val artist: String, val album: String)
private enum class InfoKind { GOLD, SILVER, GRAY }
private data class InfoState(val line: String, val kind: InfoKind)

// ---------------------------- Carrusel vertical ----------------------------

// Posición continua del carrusel (en "pistas"): 0.0 = primera, 1.0 = segunda, etc. Es infinito: da la vuelta.
// La posición se guarda en un estado que solo se lee al colocar y dibujar, así que no recompone la pantalla.
private class CarouselState(initial: Float) {
    var pos by mutableFloatStateOf(initial)
        private set
    private val anim = Animatable(initial)
    private var job: Job? = null

    fun dragBy(items: Float) { pos += items }
    fun cancel() { job?.cancel(); job = null }
    fun jump(target: Float) { cancel(); pos = target }
    // Barrido rápido entre portadas hasta llegar al destino, con curva suave
    fun sweep(scope: CoroutineScope, target: Float, durationMs: Int) {
        cancel()
        job = scope.launch {
            anim.snapTo(pos)
            anim.animateTo(target, tween(durationMs, easing = FastOutSlowInEasing)) { pos = value }
            pos = target
        }
    }
    // Barajeo: pasa por portadas al azar y al final se asienta en la que va a sonar
    fun barajeo(scope: CoroutineScope, target: Float, steps: List<Float>) {
        cancel()
        job = scope.launch {
            anim.snapTo(pos)
            for (st in steps) anim.animateTo(st, tween(150, easing = LinearEasing)) { pos = value }
            if (abs(target - pos) > 3f) {
                pos = target
            } else {
                anim.animateTo(target, spring(dampingRatio = 0.82f, stiffness = 140f)) { pos = value }
            }
            pos = target
        }
    }
    fun settle(scope: CoroutineScope, target: Float, velocity: Float) {
        cancel()
        job = scope.launch {
            anim.snapTo(pos)
            anim.animateTo(target, spring(dampingRatio = 0.82f, stiffness = 140f), velocity) { pos = value }
            pos = target
        }
    }
}

@Composable
private fun NowPlayingScreen(state: PlayerState, tracks: List<Track>, onOpenLibrary: () -> Unit, drawer: EqualizerDrawer) {
    val ctx = LocalContext.current
    val favs = remember { Favorites(ctx) }

    if (state.item == null) {
        // Sin canción: negro un instante. HiFiApp abre la lista si de verdad no hay nada que reproducir.
        Box(Modifier.fillMaxSize().background(PlayerBg))
        return
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(PlayerBg)) {
        PlayerScreen(state, tracks, favs, maxWidth, maxHeight, drawer, onOpenLibrary)
    }
}

@Composable
private fun PlayerScreen(
    state: PlayerState, tracks: List<Track>, favs: Favorites, screenW: Dp, screenH: Dp, drawer: EqualizerDrawer, onOpenLibrary: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    // Modo búsqueda (botón de lista): la portada de adelante se echa atrás y el carrusel muestra la lista para buscar
    var browse by remember { mutableStateOf(false) }
    // Visualizador a pantalla completa (botón 4): los controles siguen encima
    var vizHero by remember { mutableStateOf(false) }
    // Pantalla oscura del predeterminado: el botón de visualizador apaga y enciende los visualizadores
    var vizOff by remember { mutableStateOf(false) }
    // Mantener presionado el botón de visualizador (carrusel clásico): fondo negro con visualizador, y de vuelta al desenfocado
    var fondoNegro by remember { mutableStateOf(false) }
    val fondoA by animateFloatAsState(if (fondoNegro) 0f else 1f, tween(420), label = "fondoA")
    // Modo protagonista del visualizador: el carrusel se oculta con animación
    val heroT by animateFloatAsState(if (vizHero) 1f else 0f, tween(480, easing = FastOutSlowInEasing), label = "heroT")
    val carouselAlpha by animateFloatAsState(
        1f, tween(450), label = "carouselAlpha"
    )
    var query by remember { mutableStateOf("") }
    // Carrusel: 0 = plano (fondo desenfocado), 1 = clásico (con visualizador de fondo, predeterminado)
    val styleCtx = LocalContext.current
    val stylePrefs = remember { styleCtx.getSharedPreferences("player_prefs", Context.MODE_PRIVATE) }
    // Se abre siempre en el clásico, que lleva el visualizador de fondo; deslizar lleva al plano (desenfocado)
    var level by remember { mutableIntStateOf(3) }
    val flat = level == 0 || level == 3
    val flatT = animateFloatAsState(if (flat) 1f else 0f, tween(420, easing = FastOutSlowInEasing), label = "flatT")
    // Estilo largo (level 2): la pila baja hasta el borde inferior
    val longT = animateFloatAsState(if (level == 2) 1f else 0f, tween(420, easing = FastOutSlowInEasing), label = "longT")
    val extT = animateFloatAsState(if (level == 3) 1f else 0f, tween(420, easing = FastOutSlowInEasing), label = "extT")
    val setLevel: (Int) -> Unit = { v ->
        if (v != level) {
            level = v
            stylePrefs.edit().putInt("carousel_style", v).apply()
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
    // Deslizar de derecha a izquierda avanza de estilo; de izquierda a derecha regresa
    // Deslizamiento infinito entre los dos carruseles: clásico y plano
    val swipeTo: (Int) -> Unit = { d -> val keep = listOf(0, 3, 4); setLevel(keep[Math.floorMod(keep.indexOf(level).coerceAtLeast(0) + d, keep.size)]) }
    val swipeToU = rememberUpdatedState(swipeTo)
    // Precarga: las portadas de toda la cola se cargan una sola vez, en segundo plano, y quedan en caché
    val preCtx = LocalContext.current
    LaunchedEffect(state.queue) {
        val gate = Semaphore(3)
        state.queue.forEach { item ->
            launch(Dispatchers.IO) {
                gate.withPermit {
                    val u = item.mediaId.toLongOrNull()?.let { ContentUris.withAppendedId(audioCollection(), it) }
                    if (u != null && artCache.get("$u@800") == null) {
                        loadArt(preCtx, u, 800)?.let { artCache.put("$u@800", it) }
                    }
                }
            }
        }
    }
    val covers = remember(browse, query, state.queue, tracks) {
        val base = tracks.map { it.toMediaItem() }
        if (!browse || query.isBlank()) base else base.filter { matchesQuery(it, query) }
    }
    val n = covers.size
    val md = state.item?.mediaMetadata
    val mediaId = state.item?.mediaId ?: ""
    val isFav = mediaId in favs.ids

    // Visualizador de espectro: modelo elegido
    val ctx = LocalContext.current
    val viz = remember { SpectrumSettings(ctx) }
    // Color más intenso de la portada que suena: tiñe todos los visualizadores (cambia suave entre canciones)
    val vizArt = rememberArt(
        remember(state.item?.mediaId) {
            state.item?.mediaId?.toLongOrNull()?.let { ContentUris.withAppendedId(audioCollection(), it) }
        },
        800
    )
    val vizTarget by produceState(Color.White, vizArt) {
        value = vizArt?.let { kotlinx.coroutines.withContext(Dispatchers.Default) { vividColorOf(it) } } ?: Color.White
    }
    val vizColor by androidx.compose.animation.animateColorAsState(vizTarget, tween(700), label = "vizColor")
    androidx.compose.runtime.LaunchedEffect(viz.style, viz.changed, vizColor, state.isPlaying) {
        VizLive.style = viz.style
        VizLive.changed = viz.changed
        VizLive.color = vizColor
        VizLive.playing = state.isPlaying
    }

    // Calidad del archivo
    val probed = rememberAudioInfo(state.item?.mediaId?.toLongOrNull(), null)
    val live = state.format
    val liveMime = live?.sampleMimeType
    val info: AudioInfo? = if (live != null && liveMime != null)
        AudioInfo(codecName(liveMime), losslessMime(liveMime) ?: false, live.sampleRate, probed?.bits, live.bitrate)
    else probed
    val q = info?.quality
    val hiRes = info?.hiRes == true
    val infoState = InfoState(
        if (info != null) qualityLine(info) else "",
        when (q) {
            Quality.HIRES -> InfoKind.GOLD
            Quality.LOSSLESS -> InfoKind.SILVER
            else -> InfoKind.GRAY
        }
    )

    // Carrusel y su sincronía con el reproductor
    val carousel = remember { CarouselState(state.index.coerceAtLeast(0).toFloat()) }
    var commanded by remember { mutableIntStateOf(state.index) }
    var forward by remember { mutableStateOf(true) }
    val focusItem by remember(covers) {
        derivedStateOf { covers.getOrNull(Math.floorMod(round(carousel.pos).toInt(), covers.size.coerceAtLeast(1))) }
    }
    // Subir controles: solo queda la portada (carrusel oculto, predeterminado)
    var awakeR by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        snapshotFlow { carousel.pos }.collectLatest {
            awakeR = true
            delay(3000)
            awakeR = false
        }
    }
    // Visualizadores con fade del predeterminado: aparecen cuando desaparece el carrusel
    val vizFade by animateFloatAsState(1f, tween(900, easing = FastOutSlowInEasing), label = "vizFade")
    // Subida con retraso de dos segundos: después de que desaparece el carrusel, los controles suben
    var riseGo by remember { mutableStateOf(false) }
    LaunchedEffect(awakeR) {
        if (awakeR) riseGo = false else { delay(1000); riseGo = true }
    }
    val riseS = animateFloatAsState(
        0f,
        spring(dampingRatio = 0.5f, stiffness = 200f),
        label = "rise"
    )
    val riseT by riseS
    val shownMd = if (browse) focusItem?.mediaMetadata ?: md else md

    // Cambios que no vienen del dedo (termina una canción, notificación...): el carrusel se mueve solo
    LaunchedEffect(state.index, n) {
        if (browse) return@LaunchedEffect
        if (n > 1 && state.index != commanded) {
            commanded = state.index
            val cur = Math.floorMod(round(carousel.pos).toInt(), n)
            val d = Math.floorMod(state.index - cur + n / 2, n) - n / 2
            forward = d >= 0
            val target = round(carousel.pos) + d
            if (state.shuffle) {
                // Aleatorio: la pila se barajea entre portadas antes de quedarse con la que suena
                val from = round(carousel.pos)
                val steps = List(6) { from + kotlin.random.Random.nextInt(-3, 4).toFloat() }
                carousel.barajeo(scope, target, steps)
            } else if (abs(d) <= 3) carousel.settle(scope, target, 0f) else carousel.jump(target)
        }
    }

    // Al escribir en el buscador, el carrusel se pone en el primer resultado
    LaunchedEffect(query) {
        if (browse) {
            val at = covers.indexOfFirst { it.mediaId == state.item?.mediaId }
            carousel.jump((if (at >= 0) at else 0).toFloat())
        }
    }

    // Al soltar el dedo: se cambia de pista y el carrusel se asienta con un rebote suave
    val onSettle: (Int) -> Unit = { targetAbs ->
        if (n > 1 && !browse) {
            val idx = Math.floorMod(targetAbs, n)
            forward = targetAbs >= round(carousel.pos).toInt()
            if (idx != state.index) {
                commanded = idx
                state.play(tracks, idx)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
    }

    // Portadas grandes de ±6 canciones alrededor de la posición, en segundo plano
    val ctxGrandes = LocalContext.current
    LaunchedEffect(round(carousel.pos).toInt(), covers.size) {
        val uris = covers.mapNotNull { m ->
            m.mediaId.toLongOrNull()?.let { id -> ContentUris.withAppendedId(audioCollection(), id) }
        }
        PortadasCache.precargarGrandes(ctxGrandes, uris, round(carousel.pos).toInt())
    }

    // Entrar a búsqueda: el carrusel avanza una portada; la que suena se va hacia atrás y se junta con las demás
    fun enterBrowse() {
        browse = true
        if (n > 1) {
            val target = round(carousel.pos) + 1f
            carousel.settle(scope, target, 0f)
        }
    }

    // Salir sin elegir: la portada que suena vuelve al frente
    fun exitBrowse() {
        browse = false
        query = ""
        val q = state.queue.size
        if (q > 1) {
            val cur = round(carousel.pos)
            val steps = Math.floorMod(state.index - cur.toInt() + q / 2, q) - q / 2
            val target = cur + steps
            carousel.sweep(scope, target, (260 + 30 * abs(steps)).coerceIn(260, 1100))
        }
    }

    // Elegir una canción de la búsqueda: suena esa y se vuelve al carrusel normal
    fun confirmBrowse() {
        val item = focusItem
        val full = if (item == null) -1 else state.queue.indexOfFirst { it.mediaId == item.mediaId }
        if (full < 0) {
            exitBrowse()
            return
        }
        commanded = full
        state.jumpTo(full)
        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        browse = false
        query = ""
        carousel.jump(full.toFloat())
    }

    // Pausa: la portada de adelante se encoge un poco
    val pauseScale = animateFloatAsState(
        if (state.isPlaying) 1f else 0.93f,
        spring(dampingRatio = 0.7f, stiffness = Spring.StiffnessMediumLow),
        label = "pauseScale"
    )
    // Destello del icono al tocar la portada
    val pulseAlpha = remember { Animatable(0f) }
    val pulseScale = remember { Animatable(0.8f) }
    var pulsePlay by remember { mutableStateOf(false) }
    val onTapFront: () -> Unit = {
        if (browse) {
            confirmBrowse()
        } else {
            pulsePlay = !state.isPlaying
            state.togglePlay()
            scope.launch {
                pulseAlpha.snapTo(1f)
                pulseScale.snapTo(0.8f)
                launch { pulseScale.animateTo(1.3f, tween(450, easing = FastOutSlowInEasing)) }
                pulseAlpha.animateTo(0f, tween(450))
            }
        }
    }

    // El logo solo aparece cuando el carrusel está quieto
    val settled by remember { derivedStateOf { abs(carousel.pos - round(carousel.pos)) < 0.03f } }

    val coverS = screenW * 0.79f
    // Centro de la portada que suena: en el clásico (79 % del ancho) y en el plano (ancho completo)
    val cy = screenW * coverFrac(flatT.value) * 0.95f
    // Distancia de subida medida: desde la posición real del bloque hasta justo debajo de la portada (se adapta a cada pantalla)
    var colTopPx by remember { mutableFloatStateOf(0f) }
    val coverBottomPx = with(LocalDensity.current) { (cy + coverS / 2f + 14.dp).toPx() }
    val riseDistPx = max(0f, colTopPx - coverBottomPx)

    // Canción Hi-Res: el logo aparece sobre la portada desenfocada, baja a su esquina y los títulos quedan en oro
    var blurOn by remember { mutableStateOf(false) }
    val blurR by animateDpAsState(if (blurOn && level != 3) 22.dp else 0.dp, tween(650, easing = FastOutSlowInEasing), label = "blur")
    var logoSeq by remember { mutableStateOf(false) }
    val logoAppear = remember { Animatable(0f) }
    val logoZoom = remember { Animatable(0f) }
    var logoOverlay by remember { mutableStateOf(false) }
    var shownHiResFor by remember { mutableStateOf("") }
    var badgeReady by remember { mutableStateOf(false) }
    val badgeId = if (hiRes && badgeReady && level != 3) mediaId else ""

    LaunchedEffect(mediaId, hiRes) {
        badgeReady = false
        blurOn = false
        logoSeq = false
        logoOverlay = false
        logoAppear.snapTo(0f)
        logoZoom.snapTo(0f)
        if (!hiRes || mediaId.isEmpty()) return@LaunchedEffect
        if (shownHiResFor == mediaId) { delay(1000); badgeReady = true; return@LaunchedEffect }
        shownHiResFor = mediaId
        logoSeq = true
        snapshotFlow { settled }.first { it }
        delay(2000)
        logoOverlay = true
        badgeReady = true
        blurOn = true
        logoAppear.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
        delay(400)
        logoZoom.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
        logoOverlay = false
        logoSeq = false
        blurOn = false
        delay(1000)
        badgeReady = true
    }

    // Canción 16 bits (CD): tras 3 s sonando, el disco CD gira en pantalla y luego aparece la insignia 10 s
    val cdQuality = q == Quality.LOSSLESS && !hiRes
    var cdOverlay by remember { mutableStateOf(false) }
    val cdAppear = remember { Animatable(0f) }
    val cdZoom = remember { Animatable(0f) }
    var cdBadgeFor by remember { mutableStateOf("") }
    var shownCdFor by remember { mutableStateOf("") }
    LaunchedEffect(mediaId, cdQuality) {
        blurOn = false
        cdOverlay = false
        cdBadgeFor = ""
        cdAppear.snapTo(0f)
        cdZoom.snapTo(0f)
        if (!cdQuality || mediaId.isEmpty() || shownCdFor == mediaId) return@LaunchedEffect
        shownCdFor = mediaId
        snapshotFlow { settled && state.isPlaying }.first { it }
        delay(3000)
        cdOverlay = true
        blurOn = true
        cdAppear.animateTo(1f, tween(500, easing = FastOutSlowInEasing))
        delay(400)
        cdZoom.animateTo(1f, tween(450, easing = FastOutSlowInEasing))
        cdOverlay = false
        cdBadgeFor = mediaId
        blurOn = false
    }

    val carouselH = screenH * 0.74f


    Box(Modifier.fillMaxSize().background(Color.Black)) {
        // Estilo 2: fondo con la portada que suena, muy desenfocada, de arriba a abajo
        if (level == 0 || level == 3) CoverBackdrop(vizArt, Modifier.fillMaxSize().then(if (level == 3) Modifier.blur(24.dp) else Modifier).graphicsLayer { alpha = (if (level == 3) 0.15f else fondoA) * carouselAlpha })
        // Visualizador de fondo: va detrás de las portadas en los dos carruseles
        Crossfade(targetState = viz.style, modifier = Modifier.fillMaxSize(), animationSpec = tween(700, easing = FastOutSlowInEasing), label = "vizFade") { st ->
            if (st.full && (level == 0 || (level == 3 && !vizOff)) && st != SpectrumStyle.OFF && st != SpectrumStyle.OFF_BLUR) SpectrumView(style = st, isPlaying = state.isPlaying, color = vizColor, modifier = Modifier.fillMaxSize().blur(blurR).graphicsLayer { alpha = SPECTRUM_OPACITY * (if (level == 3) vizFade else 1f) })
        }
        // Miniaturas de todas las canciones, en segundo plano
        val ctxMini = LocalContext.current
        LaunchedEffect(covers) {
            val pares = covers.mapNotNull { m ->
                m.mediaId.toLongOrNull()?.let { id -> id to ContentUris.withAppendedId(audioCollection(), id) }
            }
            PortadasCache.precargarMinis(ctxMini, pares, round(carousel.pos).toInt())
        }
        // Carrusel de portadas: la de adelante es la que suena
        Box(
            // En el estilo plano el área de portadas baja hasta el borde de la pantalla: la portada de abajo queda debajo de los textos
            Modifier.fillMaxWidth().height(carouselH + (screenH - carouselH) * max(flatT.value, longT.value))
                .blur(blurR)
                // Deslizar de derecha a izquierda pasa al estilo plano; de izquierda a derecha, al clásico
                
                .pointerInput(Unit) { detectStyleSwipe(90.dp.toPx()) { d -> swipeToU.value(d) } }
                .graphicsLayer { alpha = carouselAlpha * (1f - heroT); val k = 1f - 0.08f * heroT; scaleX = k; scaleY = k }
        ) {
            if (level != 4) CoverStack(covers, carousel, pauseScale, flatT, state.isPlaying, onSettle, onTapFront, scope, badgeId, Modifier.fillMaxSize(), inputOn = !vizHero, cdBadgeId = cdBadgeFor, longT = longT, extT = extT, clasico = true, impacto = riseS, oscurecer = level == 3)
            // Destello de pausa o reproducción
            Box(
                Modifier.offset(x = screenW / 2 - 38.dp, y = cy - 38.dp).size(76.dp)
                    .graphicsLayer {
                        alpha = pulseAlpha.value
                        scaleX = pulseScale.value
                        scaleY = pulseScale.value
                    }
                    .clip(CircleShape).background(Color.Black.copy(alpha = 0.35f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    if (pulsePlay) Icons.Rounded.PlayArrow else Icons.Rounded.Pause, null,
                    tint = Color.White, modifier = Modifier.size(40.dp)
                )
            }
        }

        // Logo Hi-Res de la animación: aparece en el centro y se acerca rápido a la pantalla
        if (logoOverlay && level != 3) {
            val big = coverS * 0.62f
            Image(
                painter = painterResource(R.drawable.hires_logo_gold),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .zIndex(2f)
                    .offset(x = screenW / 2 - big / 2, y = cy - big / 2)
                    .size(big)
                    .graphicsLayer {
                        val a = logoAppear.value
                        val z = logoZoom.value
                        alpha = a * (1f - z)
                        val sc = (0.6f + 0.4f * a) * (1f + 2.6f * z)
                        scaleX = sc
                        scaleY = sc
                    }
            )
        }

        // Disco CD 16 bits: aparece en el centro, gira, se acerca a la pantalla y se desvanece
        if (cdOverlay && level != 3) {
            if (flatT.value < 0.5f) {
                val big = coverS * 0.62f
                CdDiscOverlay(
                    appear = cdAppear.asState(),
                    zoom = cdZoom.asState(),
                    size = big,
                    modifier = Modifier.align(Alignment.TopStart).zIndex(2f).offset(x = screenW / 2 - big / 2, y = cy - big / 2)
                )
            } else {
                // Estilo 2: el disco ocupa toda la pantalla; el fondo se oscurece suave mientras gira y se acerca
                Box(
                    Modifier.fillMaxSize().zIndex(2f)
                        .graphicsLayer { alpha = cdAppear.value * (1f - cdZoom.value) }
                        .background(Color.Black.copy(alpha = 0.5f))
                )
                // Mismo tamaño y centro que la portada de adelante en el estilo plano
                val coverFlat = screenW * coverFrac(1f) * (1f + FRONT_BOOST)
                val cyFlat = screenW * coverFrac(1f) * 0.95f
                CdDiscOverlay(
                    appear = cdAppear.asState(),
                    zoom = cdZoom.asState(),
                    size = coverFlat,
                    modifier = Modifier.align(Alignment.TopStart).zIndex(2f).offset(x = screenW / 2 - coverFlat / 2, y = cyFlat - coverFlat / 2)
                )
            }
        }

        BackHandler(enabled = browse) { exitBrowse() }
        BackHandler(enabled = vizHero) { vizHero = false }

        // El modo OFF ya no existe: si quedó guardado, se salta al siguiente estilo
        LaunchedEffect(Unit) { var g = 0; while (sinVisualizador(viz.style) && g < 8) { viz.step(1); g++ } }
        val vizStyle = viz.style
        // Visualizador pegado al borde inferior de la pantalla, por detrás de los textos (no intercepta toques)
        if (!vizStyle.full && (level == 0 || level == 3)) SpectrumView(
            style = vizStyle,
            isPlaying = state.isPlaying,
            color = vizColor,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(screenH * 0.30f)
                .graphicsLayer { alpha = SPECTRUM_OPACITY }
        )
        // Nombre del visualizador al cambiar (se muestra 2 segundos)
        
        // Viñeta: oscurece la zona de los textos para que se lean bien sobre las barras
        if (vizStyle == SpectrumStyle.OFF_BLUR) {
            CoverBackdrop(vizArt, Modifier.fillMaxSize().blur(24.dp))
        }
        if (!vizStyle.silent) {
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(screenH * 0.30f)
                    
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.55f to Color.Black.copy(alpha = 0.40f),
                            1f to Color.Black.copy(alpha = 0.62f)
                        )
                    )
            )
        }

        // Buscador del modo lista: filtra el carrusel mientras suena la canción
        AnimatedVisibility(
            visible = browse,
            modifier = Modifier.align(Alignment.TopCenter).statusBarsPadding()
                .padding(top = 10.dp, start = 40.dp, end = 40.dp),
            enter = slideInVertically(tween(420, easing = FastOutSlowInEasing)) { -it } +
                fadeIn(tween(420)),
            exit = slideOutVertically(tween(320, easing = FastOutSlowInEasing)) { -it } +
                fadeOut(tween(320))
        ) {
            Box(
                Modifier.fillMaxWidth().clip(RoundedCornerShape(50)).background(Color(0xE61C1C1E))
                    .padding(horizontal = 16.dp, vertical = 9.dp)
            ) {
                BasicTextField(
                    value = query,
                    onValueChange = { query = it },
                    singleLine = true,
                    textStyle = TextStyle(color = Color.White, fontSize = 15.sp),
                    cursorBrush = SolidColor(Color.White),
                    decorationBox = { inner ->
                        if (query.isEmpty()) {
                            Text("Buscar en la lista", color = Color(0xFF8E8E93), fontSize = 15.sp)
                        }
                        inner()
                    },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        // Degradado oscuro bajo los textos para que se lean sobre cualquier color de portada
        // Sombra desvanecida sin desenfoque, para que los controles se lean
        if (level != 3) Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(screenH * 0.42f)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.45f to Color.Black.copy(alpha = if (level == 3) 0.75f else 0.5f),
                        1f to Color.Black.copy(alpha = if (level == 3) 0.97f else 0.85f)
                    )
                )
        )
        // Estilo vertical (nivel 4)
        if (level == 4) VerticalPlayer(state, covers, screenW, screenH, swipeTo)
        // Datos, título y barra
        // Viñeta del predeterminado: degradado detrás de los controles para que se lean
        if (level == 3) Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(screenH * 0.45f)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        0.5f to Color.Black.copy(alpha = 0.55f),
                        1f to Color.Black.copy(alpha = 0.92f)
                    )
                )
        )
        // Botones de abajo: siempre visibles en los dos estilos
        if (level != 4) Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .zIndex(3f)
                .navigationBarsPadding().padding(bottom = 20.dp)
                .onGloballyPositioned { colTopPx = it.positionInParent().y },
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Corrección: sube solo la información (título, me gusta, karaoke, progreso y calidad)
            Box(Modifier.fillMaxWidth().offset { IntOffset(0, -(riseT * riseDistPx).roundToInt()) }) {
            Column(Modifier.fillMaxWidth()) {
                // Estilo 2: calidad y títulos a la izquierda, logo Hi-Res a la derecha
                StyleTwoInfo(
                    text = TrackText(shownMd?.title?.toString() ?: "", shownMd?.artist?.toString() ?: "", shownMd?.albumTitle?.toString() ?: ""),
                    mediaId = mediaId,
                    forward = forward,
                    info = infoState,
                    hiRes = hiRes,
                    cd = cdQuality,
                    isFav = isFav,
                    onFav = { favs.toggle(mediaId) },
                    vizStyle = viz.style,
                    vizChanged = viz.changed
                )
            Spacer(Modifier.height(18.dp))
            SlimProgressBar(state)
            Box(Modifier.offset(y = (-6).dp)) { QualityRow(info = infoState, hiRes = hiRes) }
            }
            }
            Spacer(Modifier.height(16.dp))
            // Lista, ecualizador, repetir y aleatorio: siempre visibles, debajo de la barra de progreso
            PlayerIconRow(
                browseOn = browse,
                vizOn = false,
                eqOn = false,
                shuffle = state.shuffle,
                repeatMode = state.repeatMode,
                onSearch = { if (browse) exitBrowse() else enterBrowse() },
                onEqualizer = { drawer.open() },
                onViz = { if (level == 3) { viz.step(1); var g = 0; while (viz.style == SpectrumStyle.OFF_BLUR && g < 8) { viz.step(1); g++ } } else if (level == 0) { viz.step(1); var g = 0; while (sinVisualizador(viz.style) && g < 8) { viz.step(1); g++ } } },
                onVizLong = { if (level == 0 || level == 3) fondoNegro = !fondoNegro },
                onRepeat = { state.cycleRepeat() },
                onShuffle = { state.toggleShuffle() },
            )

        }
    }
}

// Coincide si el texto está en el título, el artista o el álbum (sin distinguir mayúsculas)
private fun matchesQuery(item: MediaItem, q: String): Boolean {
    val md = item.mediaMetadata
    return listOfNotNull(md.title, md.artist, md.albumTitle).any { it.toString().contains(q, ignoreCase = true) }
}

// Pila vertical de portadas, estilo coverflow: la de adelante es grande y las vecinas se achican, se oscurecen
// y quedan detrás. Se coloca con una Layout propia para leer la posición solo al colocar y dibujar.
@Composable
private fun CoverStack(
    queue: List<MediaItem>,
    carousel: CarouselState,
    pauseScale: State<Float>,
    flatT: State<Float>,
    playing: Boolean,
    onSettle: (Int) -> Unit,
    onTapFront: () -> Unit,
    scope: CoroutineScope,
    badgeId: String,
    modifier: Modifier,
    inputOn: Boolean = true,
    cdBadgeId: String = "",
    longT: State<Float>,
    extT: State<Float>,
    clasico: Boolean = false,
    impacto: State<Float>? = null,
    oscurecer: Boolean = false
) {
    val n = queue.size
    if (n == 0) return
    val settleU = rememberUpdatedState(onSettle)
    val tapU = rememberUpdatedState(onTapFront)
    val base by remember { derivedStateOf { floor(carousel.pos).toInt() } }
    // Alcance de portadas: 4 a cada lado normalmente, 8 en el estilo largo
    // Opacidad de atrás: 100% al deslizar o cambiar de pista; tras 3 s, 50% con transición suave
    var awake by remember { mutableStateOf(true) }
    LaunchedEffect(Unit) {
        snapshotFlow { carousel.pos }.collectLatest {
            awake = true
            delay(3000)
            awake = false
        }
    }
    val backAlpha = animateFloatAsState(
        if (awake) 1f else 0f,
        tween(900, easing = FastOutSlowInEasing),
        label = "backAlpha"
    )
    val reach by remember { derivedStateOf { if (extT.value > 0.5f) 16 else if (longT.value > 0.5f) 8 else 4 } }
    val count = if (n >= 2) reach * 2 + 2 else 1
    val first = if (n >= 2) base - reach else 0

    Layout(
        modifier = modifier.pointerInput(n, inputOn) {
            if (!inputOn) return@pointerInput
            val tracker = VelocityTracker()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                carousel.cancel()
                tracker.resetTracking()
                tracker.addPosition(down.uptimeMillis, down.position)
                // Clásico: portadas al 79 % del ancho; plano: a todo el ancho, una encima de otra
                val t0 = flatT.value
                val s = size.width * coverFrac(t0)
                val pitch = 0.392f * size.width * 0.79f * (1f - t0) + 0.31f * s * t0
                var moved = 0f
                val ok = verticalDrag(down.id) { change ->
                    tracker.addPosition(change.uptimeMillis, change.position)
                    val dy = change.positionChange().y
                    moved += abs(change.positionChange().x) + abs(dy)
                    if (n > 1) carousel.dragBy(-dy / pitch)
                    change.consume()
                }
                if (moved < viewConfiguration.touchSlop) {
                    // Toque: primero se asienta el carrusel; luego, si fue sobre la portada de adelante, pausa o reanuda (o confirma la búsqueda)
                    if (n > 1) {
                        val target = round(carousel.pos)
                        settleU.value(target.toInt())
                        carousel.settle(scope, target, 0f)
                    }
                    val p = down.position
                    if (abs(p.x - size.width / 2f) <= s / 2f && abs(p.y - s * 0.95f) <= s / 2f) tapU.value()
                } else if (n > 1) {
                    val v = if (ok) -tracker.calculateVelocity().y / pitch else 0f
                    val c0 = round(carousel.pos)
                    val target = round(carousel.pos + v * 0.22f).coerceIn(c0 - 6f, c0 + 6f)
                    settleU.value(target.toInt())
                    carousel.settle(scope, target, v)
                }
            }
        },
        content = {
            for (i in first until first + count) {
                key(i) {
                    val item = queue[Math.floorMod(i, n)]
                    StackCover(item, i, carousel, pauseScale, flatT, playing, badgeId, cdBadgeId, hideBack = playing && !awake && !clasico, oscurecer = oscurecer)
                }
            }
        }
    ) { measurables, constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val s = (w * coverFrac(flatT.value)).roundToInt()
        val cyPx = s * 0.95f
        val placeables = measurables.map { it.measure(Constraints.fixed(s, s)) }
        layout(w, h) {
            val pos = carousel.pos
            val ps = pauseScale.value
            val t = flatT.value
            val lt = longT.value
            // Choque: cuando los controles pasan de largo y empujan la portada
            val imp = max(0f, (impacto?.value ?: 0f) - 1f) * 4f
            val et = extT.value
            val limit = 4.8f + 3.2f * lt + 11.2f * et
            placeables.forEachIndexed { idx, pl ->
                val p = (first + idx) - pos
                val ap = abs(p)
                if (ap < limit) {
                    // Clásico: pila vertical con perspectiva
                    val cSc0 = 1f / (1f + 0.38f * ap)
                    val cDy0 = sign(p) * s * (0.392f * ap / (1f + 0.1536f * ap))
                    // Largo: la pila baja hasta el borde inferior y las portadas se achican más despacio
                    val lSc = 1f / (1f + 0.14f * ap)
                    val lDy = sign(p) * s * 0.28f * ap
                    val cSc = cSc0 + (lSc - cSc0) * lt
                    val cDy = cDy0 + (lDy - cDy0) * lt
                    val cAlpha = ((limit - ap) / 1.4f).coerceIn(0f, 1f)
                    // Estilo 2: pila con perspectiva; cada portada asoma como una franja que se achica con la distancia
                    val fSc = 1f / (1f + 0.22f * ap)
                    val fDy = sign(p) * s * (0.39f * ap / (1f + 0.266f * ap))
                    // Al cambiar de estilo, cada portada se mueve y cambia de tamaño poco a poco
                    val scBase = cSc + (fSc - cSc) * t
                    val tailK = 1f
                    val sc = if (p > 0f) scBase + (Math.pow(0.9, ap.toDouble()).toFloat() - scBase) * et else scBase * tailK
                    val dyBase = cDy + (fDy - cDy) * t
                    val eDy = if (p > 0f) sign(p) * s * 4.2f * (1f - Math.pow(0.9, ap.toDouble()).toFloat()) else sign(p) * s * (0.39f * ap / (1f + 0.266f * ap) + 0.05f * ap)
                    val dy = dyBase + (eDy - dyBase) * et
                    val layerAlpha = cAlpha
                    // La portada de adelante respira: crece y decrece muy poco
                    val front = max(0f, 1f - ap)
                    // La de adelante respira; las vecinas no (en el plano su respiración ya está apagada)
                    val k = sc * (1f + FRONT_BOOST * front) * (1f + 0.12f * front) * (1f - (1f - ps) * front)
                    pl.placeWithLayer((w - s) / 2, (cyPx - s / 2f + dy - front * 0.05f * s + imp * front * s * 0.10f).roundToInt(), if (ap < 0.5f) 100f else -ap) {
                        val pulso = 1f
                        scaleX = k * pulso
                        scaleY = k * pulso
                        this.alpha = layerAlpha
                    }
                }
            }
        }
    }
}

@Composable
private fun StackCover(
    item: MediaItem,
    index: Int,
    carousel: CarouselState,
    pauseScale: State<Float>,
    flatT: State<Float>,
    playing: Boolean,
    badgeId: String,
    cdBadgeId: String,
    hideBack: Boolean,
    oscurecer: Boolean = false
) {
    val uri = item.mediaId.toLongOrNull()?.let { ContentUris.withAppendedId(audioCollection(), it) }
    val bmp = rememberArt(uri, 800) { abs(index - round(carousel.pos).toInt()) }
    // Esquinas: redondeadas en el estilo plano; el clásico se queda como estaba
    val cornerShape = RoundedCornerShape(16.dp)
    // Levitación y respiración: cada portada tiene su propio ritmo (solo en el estilo 2)
    val lev = rememberInfiniteTransition(label = "lev$index")
    val levY by lev.animateFloat(
        -1f, 1f,
        infiniteRepeatable(
            tween(2900 + index.mod(7) * 310, easing = FastOutSlowInEasing), RepeatMode.Reverse,
            initialStartOffset = androidx.compose.animation.core.StartOffset(
                index.mod(9) * 370, androidx.compose.animation.core.StartOffsetType.FastForward
            )
        ),
        label = "levY"
    )
    val breath by lev.animateFloat(
        0f, 1f,
        infiniteRepeatable(
            tween(3300 + index.mod(5) * 430, easing = FastOutSlowInEasing), RepeatMode.Reverse,
            initialStartOffset = androidx.compose.animation.core.StartOffset(
                index.mod(6) * 530, androidx.compose.animation.core.StartOffsetType.FastForward
            )
        ),
        label = "breath"
    )
    // Desvanecer en cascada: la más cercana primero; al pausar, todas aparecen y se quedan
    val dist = abs(index - round(carousel.pos).toInt())
    val hide by animateFloatAsState(
        if (hideBack && dist > 0) 1f else 0f,
        if (hideBack && dist > 0) tween(380, delayMillis = dist * 90, easing = FastOutSlowInEasing)
        else if (!playing) tween(300, delayMillis = 1500, easing = FastOutSlowInEasing)
        else tween(300, easing = FastOutSlowInEasing),
        label = "hide$index"
    )
    Box(
        Modifier.fillMaxSize()
            // Sombra realista de la portada que suena (cae sobre las de atrás) y portadas al 20 % (solo predeterminado)
            .drawBehind {
                val f = max(0f, 1f - abs(index - carousel.pos))
                if (oscurecer && f > 0.01f) {
                    val p = android.graphics.Paint().apply {
                        isAntiAlias = true
                        color = android.graphics.Color.argb((255 * 0.55f * f).toInt(), 0, 0, 0)
                        maskFilter = android.graphics.BlurMaskFilter(size.minDimension * 0.10f, android.graphics.BlurMaskFilter.Blur.NORMAL)
                    }
                    val corner = 16.dp.toPx()
                    drawContext.canvas.nativeCanvas.drawRoundRect(
                        0f, size.height * 0.06f, size.width, size.height * 1.06f, corner, corner, p
                    )
                }
            }
            .drawWithContent {
                drawContent()
                val dist = max(0f, min(1f, abs(index - carousel.pos) - 0.3f))
                // Sin capa negra: todas las portadas se ven
            }
            .graphicsLayer {
                // Órbita y respiración en los dos carruseles
                val amp = if (playing) max(0f, 1f - abs(index - carousel.pos)) else 0f
                translationY = levY * 7.dp.toPx() * amp
                val br = 1f + 0.012f * breath * amp
                alpha = 1f - hide
                scaleX = br
                scaleY = br
                // Fondo desenfocado del predeterminado: esquinas redondeadas en las cercanas; las lejanas cuadradas
                shape = cornerShape
                clip = !oscurecer || abs(index - carousel.pos) < 4f
            }
            // Esquinas reales del predeterminado: fondo y portada recortados; las lejanas quedan cuadradas
            .background(Panel, if (oscurecer && abs(index - carousel.pos) >= 4f) RectangleShape else cornerShape)
            .drawWithContent {
                val near = !oscurecer || abs(index - carousel.pos) < 4f
                if (near) {
                    val path = Path().apply { addRoundRect(RoundRect(Rect(0f, 0f, size.width, size.height), CornerRadius(16.dp.toPx()))) }
                    clipPath(path) { this@drawWithContent.drawContent() }
                } else {
                    drawContent()
                }
                val ap = abs(index - carousel.pos)
                // Las vecinas se oscurecen con la distancia; en pausa la de adelante también baja un poco
                val paused = (1f - pauseScale.value) / 0.07f * 0.18f * max(0f, 1f - ap)
                val dim = ((0.28f * min(ap, 3.2f) + paused) * (1f - flatT.value)).coerceIn(0f, 0.9f)
                if (dim > 0.005f) drawRect(Color.Black.copy(alpha = dim))
            }
    ) {
        if (bmp != null) {
            Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.MusicNote, null, tint = Muted, modifier = Modifier.size(64.dp))
            }
        }
        BoxWithConstraints(Modifier.fillMaxSize()) {
            ClipOverlay(songId = item.mediaId, isFront = index == round(carousel.pos).toInt(), playing = playing)
            CoverHiResBadge(visible = item.mediaId == badgeId)
        }
    }
}

// Logo Hi-Res en la esquina inferior izquierda de la portada de adelante: entra suave y sale suave
// Disco CD que gira mientras aparece y se acerca a la pantalla (solo existe mientras se muestra)
@Composable
private fun CdDiscOverlay(appear: State<Float>, zoom: State<Float>, size: Dp, modifier: Modifier) {
    val spin = rememberInfiniteTransition(label = "cdSpin").animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "spin"
    )
    Image(
        painter = painterResource(R.drawable.cd_disc),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size).graphicsLayer {
            val a = appear.value
            val z = zoom.value
            alpha = a * (1f - z)
            val sc = (0.6f + 0.4f * a) * (1f + 2.6f * z)
            scaleX = sc
            scaleY = sc
            rotationZ = spin.value
        }
    )
}

// ---------------------------- Información de calidad ----------------------------

private fun qualityLine(info: AudioInfo): String {
    val sr = info.sampleRate
    val rate = when {
        sr <= 0 -> null
        sr >= 100000 -> "${(sr / 1000.0).roundToInt()} kHz"
        else -> rateText(sr)
    }
    val bitsText = info.bits?.takeIf { it > 0 && info.lossless }?.let { "$it bit" }
    val tail = listOfNotNull(rate, bitsText).joinToString(" / ")
    return listOf(info.codec.takeIf { it != "—" } ?: "", tail).filter { it.isNotEmpty() }.joinToString(" ")
}

// Línea de calidad con brillo en bucle: dorado para Hi-Res, plateado para CD
@Composable
private fun ShimmerLine(text: String, stops: List<Color>) {
    val shimmer = rememberInfiniteTransition(label = "qualityShimmer").animateFloat(
        0f, 900f,
        infiniteRepeatable(tween(2600, easing = LinearEasing), RepeatMode.Restart),
        label = "qualityBrush"
    )
    val s = shimmer.value
    Text(
        text,
        style = TextStyle(
            brush = Brush.linearGradient(stops, Offset(s, 0f), Offset(s + 300f, 0f), TileMode.Mirror),
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    )
}

// Oro (HiRes) y plata (calidad CD) aparecen con un fundido y un leve ascenso; con pérdida, solo gris y sin animación
@Composable
private fun QualityInfo(info: InfoState, onClick: () -> Unit = {}) {
    Box(
        Modifier.height(30.dp).clickable(
            interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick
        ),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = info,
            transitionSpec = {
                if (targetState.kind == InfoKind.GRAY) {
                    EnterTransition.None togetherWith ExitTransition.None
                } else {
                    (fadeIn(tween(600, delayMillis = 150)) +
                        slideInVertically(tween(600, easing = FastOutSlowInEasing)) { it / 2 }) togetherWith
                        fadeOut(tween(250))
                }
            },
            label = "quality"
        ) { st ->
            when (st.kind) {
                InfoKind.GOLD -> ShimmerLine(st.line, GoldStops)
                InfoKind.SILVER -> ShimmerLine(st.line, SilverStops)
                InfoKind.GRAY -> Text(st.line, color = Color(0xFF8E8E93), fontSize = 12.sp, fontWeight = FontWeight.Medium)
            }
        }
    }
}

// ---------------------------- Barra de progreso ----------------------------


// ------------------------------- Favoritos -------------------------------

class Favorites(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("favorites", Context.MODE_PRIVATE)
    var ids by mutableStateOf<Set<String>>(prefs.getStringSet("ids", emptySet())?.toSet() ?: emptySet())
        private set

    fun toggle(id: String) {
        val n = ids.toMutableSet()
        if (!n.add(id)) n.remove(id)
        ids = n
        prefs.edit().putStringSet("ids", n).apply()
    }

    fun reload() {
        ids = prefs.getStringSet("ids", emptySet())?.toSet() ?: emptySet()
    }
}

// ------------------------------- Utilidades -------------------------------

fun fmt(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}

fun codecName(mime: String?): String = when (mime) {
    null -> "—"
    "audio/flac" -> "FLAC"
    "audio/mpeg" -> "MP3"
    "audio/mp4a-latm" -> "AAC"
    "audio/alac" -> "ALAC"
    "audio/raw", "audio/wav", "audio/x-wav" -> "WAV"
    "audio/aiff", "audio/x-aiff" -> "AIFF"
    "audio/x-flac" -> "FLAC"
    "audio/aac" -> "AAC"
    "audio/ogg" -> "OGG"
    "audio/vorbis" -> "OGG"
    "audio/opus" -> "OPUS"
    else -> mime.substringAfter('/').uppercase()
}

// ------------------------- Calidad del audio -------------------------

data class AudioInfo(val codec: String, val lossless: Boolean, val sampleRate: Int, val bits: Int?, val bitrate: Int) {
    // Hi-Res: sin pérdida y por encima de calidad CD (24 bit o 88.2 kHz o más)
    val hiRes: Boolean get() = lossless && (sampleRate >= 88200 || (bits ?: 0) >= 24)
}

enum class Quality { HIRES, LOSSLESS, LOSSY }

val AudioInfo.quality: Quality
    get() = when {
        hiRes -> Quality.HIRES
        lossless -> Quality.LOSSLESS
        else -> Quality.LOSSY
    }


fun losslessMime(mime: String?): Boolean? = when (mime) {
    null -> null
    "audio/flac", "audio/x-flac", "audio/alac", "audio/raw", "audio/wav", "audio/x-wav",
    "audio/aiff", "audio/x-aiff" -> true
    "audio/mpeg", "audio/mp4a-latm", "audio/aac", "audio/vorbis", "audio/opus", "audio/ogg",
    "audio/x-ms-wma", "audio/amr" -> false
    else -> null
}

private fun hintInfo(mime: String?): AudioInfo? {
    val l = losslessMime(mime) ?: return null
    return AudioInfo(codecName(mime), l, -1, null, -1)
}

private val infoCache = LruCache<Long, AudioInfo>(3000)

// Al arrancar se piden muchas portadas y análisis de archivos a la vez y el teléfono se satura (se siente trabado).
// Estas compuertas dejan pasar pocas tareas a la vez; el resto espera su turno.
internal val coverGate = Semaphore(4)
private val probeGate = Semaphore(2)

/** Calidad ya analizada de una canción, o null si aún no se ha analizado (la usa la lista de canciones). */
internal fun cachedQuality(id: Long): Quality? = infoCache.get(id)?.quality

@Composable
internal fun rememberAudioInfo(id: Long?, hintMime: String?): AudioInfo? {
    val ctx = LocalContext.current
    return produceState<AudioInfo?>(id?.let { infoCache.get(it) } ?: hintInfo(hintMime), id) {
        if (id != null) {
            val cached = infoCache.get(id)
            if (cached != null) {
                value = cached
            } else {
                val loaded = probeGate.withPermit {
                    withContext(Dispatchers.IO) {
                        probeAudio(ctx, ContentUris.withAppendedId(audioCollection(), id))
                    }
                }
                if (loaded != null) {
                    infoCache.put(id, loaded)
                    value = loaded
                }
            }
        }
    }.value
}

/** Analiza una canción en segundo plano y la guarda en caché, sin pintar nada. */
internal suspend fun preloadAudioInfo(ctx: Context, id: Long) {
    if (infoCache.get(id) != null) return
    val loaded = probeGate.withPermit {
        withContext(Dispatchers.IO) { probeAudio(ctx, ContentUris.withAppendedId(audioCollection(), id)) }
    }
    if (loaded != null) infoCache.put(id, loaded)
}

private fun probeBits(ctx: Context, uri: Uri): Int? {
    if (Build.VERSION.SDK_INT < 31) return null
    return runCatching {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(ctx, uri)
            r.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITS_PER_SAMPLE)?.toIntOrNull()
        } finally { r.release() }
    }.getOrNull()
}

private fun probeAudio(ctx: Context, uri: Uri): AudioInfo? = runCatching {
    val ex = MediaExtractor()
    try {
        ex.setDataSource(ctx, uri, null)
        var fmt: MediaFormat? = null
        for (i in 0 until ex.trackCount) {
            val f = ex.getTrackFormat(i)
            if (f.getString(MediaFormat.KEY_MIME)?.startsWith("audio/") == true) { fmt = f; break }
        }
        val f = fmt
        if (f == null) null else {
            val mime = f.getString(MediaFormat.KEY_MIME)
            val sr = if (f.containsKey(MediaFormat.KEY_SAMPLE_RATE)) f.getInteger(MediaFormat.KEY_SAMPLE_RATE) else -1
            val br = if (f.containsKey(MediaFormat.KEY_BIT_RATE)) f.getInteger(MediaFormat.KEY_BIT_RATE) else -1
            AudioInfo(codecName(mime), losslessMime(mime) ?: false, sr, probeBits(ctx, uri), br)
        }
    } finally { ex.release() }
}.getOrNull()

private fun rateText(sr: Int): String? = when {
    sr <= 0 -> null
    sr % 1000 == 0 -> "${sr / 1000} kHz"
    else -> String.format(java.util.Locale.US, "%.1f kHz", sr / 1000.0)
}



internal val artCache = object : LruCache<String, ImageBitmap>(96 * 1024 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
}

private val artInFlight = java.util.concurrent.ConcurrentHashMap<String, Deferred<ImageBitmap?>>()
private val artScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/**
 * Pide una portada. La carga vive en su propio alcance: si la portada sale de pantalla
 * durante un deslizado, la carga termina igual y queda en el caché (no se vuelve a cargar).
 */
internal fun requestArt(ctx: Context, uri: Uri, px: Int): Deferred<ImageBitmap?> {
    val key = "$uri@$px"
    artInFlight[key]?.let { return it }
    val d = artScope.async {
        coverGate.withPermit { loadArt(ctx.applicationContext, uri, px) }?.also { artCache.put(key, it) }
    }
    artInFlight[key] = d
    d.invokeOnCompletion { artInFlight.remove(key, d) }
    return d
}

@Composable
private fun rememberArt(uri: Uri?, px: Int, distance: () -> Int = { 0 }): ImageBitmap? {
    val ctx = LocalContext.current
    return produceState<ImageBitmap?>(uri?.let { artCache.get("$it@$px") ?: PortadasCache.miniEnMemoria(it) }, uri, px) {
        value = if (uri == null) null else {
            val cached = artCache.get("$uri@$px")
            if (cached != null) cached else {
                val d = distance()
                // sin espera fija: la cola de carga ya ordena las portadas
                requestArt(ctx, uri, px).await()
            }
        }
    }.value
}

internal fun loadArt(ctx: Context, uri: Uri, px: Int): ImageBitmap? = runCatching {
    if (Build.VERSION.SDK_INT >= 29) {
        ctx.contentResolver.loadThumbnail(uri, Size(px, px), null).asImageBitmap()
    } else {
        val r = MediaMetadataRetriever()
        try {
            r.setDataSource(ctx, uri)
            r.embeddedPicture?.let {
                var bmp: Bitmap = BitmapFactory.decodeByteArray(it, 0, it.size)
                if (bmp.width > px * 2) bmp = Bitmap.createScaledBitmap(bmp, px, px, true)
                bmp.asImageBitmap()
            }
        } finally { r.release() }
    }
}.getOrNull()

// Deslizar horizontal sobre el carrusel: si el movimiento es sobre todo horizontal, avisa el estilo
// (dx negativo = de derecha a izquierda = plano). Escucha en la fase Initial sin consumir eventos,
// así las portadas siguen recibiendo el arrastre vertical.
private suspend fun PointerInputScope.detectStyleSwipe(minDx: Float, onSwipe: (Int) -> Unit) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false, pass = PointerEventPass.Initial)
        var dx = 0f
        var dy = 0f
        var done = false
        while (!done) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            val d = change.positionChange()
            dx += d.x
            dy += d.y
            if (!change.pressed) done = true
        }
        if (abs(dx) >= minDx && abs(dx) > abs(dy) * 1.6f) onSwipe(if (dx < 0f) 1 else -1)
    }
}


// ============================ Estilo 2 (carrusel 2) ============================

// Ancho de las portadas respecto a la pantalla: clásico 79 %, estilo 2 72 %
private fun coverFrac(t: Float): Float = 0.79f - 0.07f * t

// Cuánto se acerca a la cámara la portada que suena
private const val FRONT_BOOST = 0.06f

// Fondo: la portada que suena, reducida y muy suavizada, ocupando toda la pantalla.
// Al cambiar de canción, el fondo nuevo entra con un fundido lento y un leve acercamiento.
@Composable
private fun CoverBackdrop(art: ImageBitmap?, modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(art) {
        if (art != null) {
            // Solo cambia cuando el fondo de la portada nueva ya está listo (nunca parpadea a negro)
            shown = withContext(Dispatchers.Default) { blurredBackdrop(art) }
        } else {
            delay(700)
            shown = null
        }
    }
    Box(modifier) {
        AnimatedContent(
            targetState = shown,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                (fadeIn(tween(1000, easing = FastOutSlowInEasing)) +
                    scaleIn(initialScale = 1.08f, animationSpec = tween(1400, easing = FastOutSlowInEasing))) togetherWith
                    fadeOut(tween(1000, easing = FastOutSlowInEasing))
            },
            label = "coverBackdrop"
        ) { bmp ->
            if (bmp != null) {
                Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.Medium)
            } else {
                Box(Modifier.fillMaxSize().background(Color(0xFF101012)))
            }
        }
        // Oscurece un poco todo el fondo y más hacia abajo, para que los controles siempre se lean
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.14f),
                    0.55f to Color.Black.copy(alpha = 0.20f),
                    1f to Color.Black.copy(alpha = 0.45f)
                )
            )
        )
    }
}

// Reduce la portada a unos 48 px y la suaviza con tres pasadas de desenfoque: queda un fondo muy desenfocado
// y casi gratis de dibujar (funciona igual en cualquier versión de Android).
private fun blurredBackdrop(src: ImageBitmap): ImageBitmap {
    return runCatching {
        var bmp: Bitmap = src.asAndroidBitmap()
        if (bmp.config == Bitmap.Config.HARDWARE) bmp = bmp.copy(Bitmap.Config.ARGB_8888, false)
        var w = bmp.width
        var h = bmp.height
        while (w > 96 && h > 96) {
            w /= 2
            h /= 2
            bmp = Bitmap.createScaledBitmap(bmp, w, h, true)
        }
        val tiny = Bitmap.createScaledBitmap(bmp, 48, 48, true)
        val px = IntArray(48 * 48)
        tiny.getPixels(px, 0, 48, 0, 0, 48, 48)
        repeat(3) { boxBlur(px, 48, 48, 3) }
        val out = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
        out.setPixels(px, 0, 48, 0, 0, 48, 48)
        out.asImageBitmap()
    }.getOrDefault(src)
}

private fun boxBlur(px: IntArray, w: Int, h: Int, r: Int) {
    val tmp = IntArray(px.size)
    // Horizontal
    for (y in 0 until h) {
        for (x in 0 until w) {
            var a = 0; var rr = 0; var g = 0; var b = 0; var c = 0
            for (k in -r..r) {
                val xx = (x + k).coerceIn(0, w - 1)
                val v = px[y * w + xx]
                a += v ushr 24; rr += (v shr 16) and 255; g += (v shr 8) and 255; b += v and 255; c++
            }
            tmp[y * w + x] = ((a / c) shl 24) or ((rr / c) shl 16) or ((g / c) shl 8) or (b / c)
        }
    }
    // Vertical
    for (y in 0 until h) {
        for (x in 0 until w) {
            var a = 0; var rr = 0; var g = 0; var b = 0; var c = 0
            for (k in -r..r) {
                val yy = (y + k).coerceIn(0, h - 1)
                val v = tmp[yy * w + x]
                a += v ushr 24; rr += (v shr 16) and 255; g += (v shr 8) and 255; b += v and 255; c++
            }
            px[y * w + x] = ((a / c) shl 24) or ((rr / c) shl 16) or ((g / c) shl 8) or (b / c)
        }
    }
}

// Calidad arriba, títulos a la izquierda y logo Hi-Res a la derecha de los títulos
@Composable
private fun StyleTwoInfo(
    text: TrackText,
    mediaId: String,
    forward: Boolean,
    info: InfoState,
    hiRes: Boolean,
    cd: Boolean,
    isFav: Boolean,
    onFav: () -> Unit,
    vizStyle: SpectrumStyle,
    vizChanged: Int
) {
    Box(Modifier.fillMaxWidth().padding(horizontal = 28.dp)) {
        MiniClipSlot(mediaId = mediaId)
        Column(Modifier.align(Alignment.BottomStart).fillMaxWidth().padding(start = clipShift(), end = 100.dp)) {
            AnimatedContent(
                targetState = text,
                modifier = Modifier.fillMaxWidth(),
                transitionSpec = {
                    val dir = if (forward) 1 else -1
                    (fadeIn(tween(520, delayMillis = 120)) +
                        slideInVertically(tween(520, easing = FastOutSlowInEasing)) { h -> dir * h / 3 }) togetherWith
                        (fadeOut(tween(260)) + slideOutVertically(tween(260)) { h -> -dir * h / 3 })
                },
                label = "textTwo"
            ) { t ->
                val titleSize = when {
                    t.title.length <= 16 -> 23.sp
                    t.title.length <= 24 -> 20.sp
                    else -> 17.sp
                }
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.Start) {
                    Text(
                        t.title, color = Color.White, fontSize = titleSize, fontWeight = FontWeight.Bold,
                        lineHeight = 28.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Start
                    )
                    Text(
                        t.artist, color = Color.White, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                        lineHeight = 22.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Start
                    )
                    
                }
            }
        }
        var vozAbierta by remember { mutableStateOf(false) }
        // Deslizador de voz, debajo del corazón
        Box(Modifier.align(Alignment.BottomEnd).padding(end = 4.dp).size(44.dp, 130.dp)) {
            VoiceSlider(trackKey = mediaId, modifier = Modifier.align(Alignment.BottomEnd), onAbierto = { vozAbierta = it })
        }
        // Me gusta: corazón de ondas. Sin me gusta solo contorno; al darlo se pinta rojo, rebota y queda blanco
        val likeScale = remember { androidx.compose.animation.core.Animatable(1f) }
        val likeMix = remember { androidx.compose.animation.core.Animatable(if (isFav) 1f else 0f) }
        var likeVisto by remember { mutableStateOf(isFav) }
        androidx.compose.runtime.LaunchedEffect(isFav) {
            if (isFav == likeVisto) return@LaunchedEffect
            likeVisto = isFav
            if (isFav) {
                likeMix.snapTo(1f)
                likeScale.snapTo(0.6f)
                launch {
                    likeScale.animateTo(1.25f, androidx.compose.animation.core.tween(180))
                    likeScale.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.35f, stiffness = 300f))
                }
            } else {
                likeMix.snapTo(0f)
            }
        }
        val likeTint = androidx.compose.ui.graphics.lerp(Color.White.copy(alpha = 0.8f), Color(0xFFFF1A1A), likeMix.value)
        androidx.compose.animation.AnimatedVisibility(
            visible = !vozAbierta,
            modifier = Modifier.align(Alignment.BottomEnd).padding(end = 56.dp, bottom = 8.dp),
            enter = androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(350)),
            exit = androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(250))
        ) {
        IconButton(onClick = onFav, modifier = Modifier.size(40.dp)) {
            androidx.compose.material3.Icon(
                imageVector = if (isFav) androidx.compose.material.icons.Icons.Rounded.Favorite else androidx.compose.material.icons.Icons.Outlined.FavoriteBorder,
                contentDescription = null,
                tint = likeTint,
                modifier = Modifier.size(26.dp).graphicsLayer { scaleX = likeScale.value; scaleY = likeScale.value }
            )
        }
        }
    }
}

// Barra de progreso del estilo 2: pista redondeada con relleno blanco y perilla; tiempos debajo (izquierda y derecha).
// Se toca o se arrastra para adelantar o retroceder.
@Composable
private fun SlimProgressBar(state: PlayerState) {
    val bichoImg = ImageBitmap.imageResource(LocalContext.current.resources, R.drawable.bicho_caminando_1)
    val bichoImg2 = ImageBitmap.imageResource(LocalContext.current.resources, R.drawable.bicho_caminando_2)
    var livePos by remember { mutableLongStateOf(state.positionMs) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { }
            livePos = state.positionMs
        }
    }
    var drag by remember { mutableStateOf<Float?>(null) }
    val dur = state.durationMs.coerceAtLeast(1L)
    val elapsed by remember(dur) {
        derivedStateOf {
            val f = (drag ?: (livePos.toFloat() / dur)).coerceIn(0f, 1f)
            fmt((f * dur).toLong())
        }
    }
    val thumb by animateDpAsState(if (drag != null) 22.dp else 14.dp, tween(160), label = "thumb")

    Column(Modifier.fillMaxWidth().padding(horizontal = 28.dp)) {
        Box(
            Modifier.fillMaxWidth().height(22.dp)
                .pointerInput(Unit) {
                    val inset = 8.dp.toPx()
                    detectTapGestures { o ->
                        state.seekToFraction(((o.x - inset) / (size.width - 2 * inset)).coerceIn(0f, 1f))
                    }
                }
                .pointerInput(Unit) {
                    val inset = 8.dp.toPx()
                    var last = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { o ->
                            last = ((o.x - inset) / (size.width - 2 * inset)).coerceIn(0f, 1f)
                            drag = last
                        },
                        onDragEnd = { state.seekToFraction(last); drag = null },
                        onDragCancel = { drag = null },
                        onHorizontalDrag = { change, _ ->
                            last = ((change.position.x - inset) / (size.width - 2 * inset)).coerceIn(0f, 1f)
                            drag = last
                        }
                    )
                }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val f = (drag ?: (livePos.toFloat() / dur)).coerceIn(0f, 1f)
                val inset = 8.dp.toPx()
                val trackH = 8.dp.toPx()
                val r = trackH / 2f
                val left = inset
                val width = size.width - 2 * inset
                val y = size.height / 2f
                // Barra estilo imagen: pista gris, parte reproducida blanca, bolita blanca y el bicho encima
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.30f),
                    topLeft = Offset(left, y - r),
                    size = androidx.compose.ui.geometry.Size(width, trackH),
                    cornerRadius = CornerRadius(r, r)
                )
                val kx = left + f * width
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.45f),
                    topLeft = Offset(left, y - r),
                    size = androidx.compose.ui.geometry.Size(max(kx - left, trackH), trackH),
                    cornerRadius = CornerRadius(r, r)
                )
                // Bicho caminando sobre la bolita blanca
                val tam = 26.dp.toPx()
                drawImage(
                    image = if ((livePos / 350L) % 2L == 0L) bichoImg else bichoImg2,
                    dstOffset = androidx.compose.ui.unit.IntOffset((kx - tam / 2f).toInt(), (y - tam / 2f).toInt()),
                    dstSize = androidx.compose.ui.unit.IntSize(tam.toInt(), tam.toInt())
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                elapsed, color = Color.White.copy(alpha = 0.92f), fontSize = 13.sp,
                fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f)
            )
            Text(
                fmt(state.durationMs), color = Color.White.copy(alpha = 0.92f), fontSize = 13.sp,
                fontWeight = FontWeight.Medium, textAlign = TextAlign.End, modifier = Modifier.weight(1f)
            )
        }
    }
}


// Fila de botones bajo la barra de progreso: buscar, ecualizador, DAC, visualizador, información, repetir y aleatorio
@Composable
private fun PlayerIconRow(
    browseOn: Boolean,
    vizOn: Boolean,
    eqOn: Boolean,
    shuffle: Boolean,
    repeatMode: Int,
    onSearch: () -> Unit,
    onEqualizer: () -> Unit,
    onViz: () -> Unit,
    onVizLong: () -> Unit,
    onRepeat: () -> Unit,
    onShuffle: () -> Unit,
) {
    val gold = Color(0xFFFFD54F)
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PremiumIcon(R.drawable.ic_player_search, browseOn, onSearch)
        PremiumIcon(R.drawable.ic_player_viz, false, onViz, onLong = onVizLong, press = false)
        PremiumIcon(R.drawable.ic_player_eq, eqOn, onEqualizer)
        PremiumIcon(R.drawable.ic_player_repeat, repeatMode != androidx.media3.common.Player.REPEAT_MODE_OFF, onRepeat, badge = if (repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE) "1" else null)
        PremiumIcon(R.drawable.ic_player_shuffle, shuffle, onShuffle)
    }
}

// Botón con animación Premium: se hunde al tocar con rebote, y se ilumina en dorado cuando está activo
@Composable
private fun PremiumIcon(res: Int, active: Boolean, onClick: () -> Unit, onLong: (() -> Unit)? = null, badge: String? = null, press: Boolean = true) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        if (pressed) 0.82f else 1f,
        spring(dampingRatio = 0.45f, stiffness = 420f),
        label = "iconScale"
    )
    val activeT by animateFloatAsState(
        if (active) 1f else 0f,
        tween(360, easing = FastOutSlowInEasing),
        label = "iconActive"
    )
    val tint = lerp(Color.White, Color(0xFFFFD54F), activeT)
    Box(
        Modifier.size(48.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale; alpha = 0.55f + 0.45f * activeT }
            .pointerInput(res) {
                detectTapGestures(
                    onPress = {
                        if (press) pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { onClick() },
                    onLongPress = { onLong?.invoke() }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(res),
            contentDescription = null,
            colorFilter = ColorFilter.tint(tint),
            modifier = Modifier.size(30.dp)
        )
        if (badge != null) Text(badge, color = tint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

// Estados del visualizador sin visualizador: se saltan al presionar el botón
private fun sinVisualizador(st: SpectrumStyle): Boolean =
    st == SpectrumStyle.OFF || st == SpectrumStyle.OFF_BLUR


// Subir controles: fila de calidad con el logo Hi-Res dorado al lado del texto
@Composable
private fun QualityRow(info: InfoState, hiRes: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 28.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (hiRes) {
            Image(
                painter = painterResource(R.drawable.hires_logo_gold),
                contentDescription = null,
                modifier = Modifier.height(26.dp)
            )
            Spacer(Modifier.width(10.dp))
        }
        QualityInfo(info)
    }
}


// ===== Estilo vertical (nivel 4): portada grande, anterior arriba, siguientes abajo, píldora de cristal =====
// Estilo vertical v3
@Composable
private fun VerticalPlayer(
    state: PlayerState,
    covers: List<MediaItem>,
    screenW: Dp,
    screenH: Dp,
    onStyleSwipe: (Int) -> Unit
) {
    val n = covers.size
    if (n == 0) return
    val scope = rememberCoroutineScope()
    var dragPx by remember { mutableFloatStateOf(0f) }
    val anim = remember { Animatable(0f) }
    val frontS = screenW * 0.86f
    val spacingPx = with(LocalDensity.current) { (frontS + 14.dp).toPx() }
    val cyDp = screenH * 0.27f

    Box(
        Modifier.fillMaxSize()
            .pointerInput(n) {
                detectVerticalDragGestures(
                    onDragEnd = {
                        scope.launch {
                            val paso = when {
                                dragPx < -spacingPx * 0.3f && state.index < n - 1 -> 1
                                dragPx > spacingPx * 0.3f && state.index > 0 -> -1
                                else -> 0
                            }
                            anim.snapTo(dragPx)
                            if (paso == 0) {
                                anim.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 380f)) { dragPx = value }
                            } else {
                                anim.animateTo(-paso * spacingPx, tween(300, easing = FastOutSlowInEasing)) { dragPx = value }
                                if (paso == 1) state.next() else state.prev()
                                dragPx = 0f
                            }
                        }
                    },
                    onDragCancel = {
                        scope.launch {
                            anim.snapTo(dragPx)
                            anim.animateTo(0f, spring(dampingRatio = 0.7f, stiffness = 380f)) { dragPx = value }
                        }
                    }
                ) { _, dy ->
                    dragPx += dy
                }
            }
            .pointerInput(Unit) { detectStyleSwipe(90.dp.toPx()) { d -> onStyleSwipe(d) } }
    ) {
        VerticalStack(state, covers, frontS, spacingPx, dragPx, cyDp, Modifier.fillMaxSize())
        PillaCristal(state, covers, frontS, spacingPx, dragPx, cyDp, screenW)
    }
}

// Estilo vertical v3: portadas con toque y píldora de cristal realista
@Composable
private fun VerticalStack(
    state: PlayerState,
    covers: List<MediaItem>,
    frontS: Dp,
    spacingPx: Float,
    dragPx: Float,
    cyDp: Dp,
    modifier: Modifier
) {
    val n = covers.size
    Box(modifier) {
        for (k in -2..3) {
            val idx = state.index + k
            if (idx < 0 || idx >= n) continue
            key(idx) {
                val rel = k + dragPx / spacingPx
                val escala = 1f + 0.08f * max(0f, 1f - abs(rel))
                val art = rememberArt(uriDeItem(covers[idx]), 800)
                val forma = RoundedCornerShape(22.dp)
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                    Box(
                        Modifier
                            .offset(y = cyDp - frontS / 2)
                            .size(frontS)
                            .graphicsLayer {
                                translationY = rel * spacingPx
                                scaleX = escala
                                scaleY = escala
                            }
                            .shadow(if (k == 0) 28.dp else 10.dp, forma, ambientColor = Color.Black, spotColor = Color.Black)
                            .clip(forma)
                            .then(if (k == 0) Modifier.clickable { state.togglePlay() } else Modifier)
                    ) {
                        if (art != null) {
                            Image(bitmap = art, contentDescription = null, modifier = Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
                        } else {
                            Box(Modifier.fillMaxSize().background(Color(0xFF1E1E1E)))
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BoxScope.PillaCristal(
    state: PlayerState,
    covers: List<MediaItem>,
    frontS: Dp,
    spacingPx: Float,
    dragPx: Float,
    cyDp: Dp,
    screenW: Dp
) {
    val forma = RoundedCornerShape(50)
    val art = rememberArt(uriDeItem(state.item), 800)
    var posPill by remember { mutableStateOf(Offset.Zero) }
    var anchoBarra by remember { mutableFloatStateOf(1f) }
    val fraccion = if (state.durationMs > 0L) (state.positionMs.toFloat() / state.durationMs).coerceIn(0f, 1f) else 0f
    val titulo = state.item?.mediaMetadata?.title?.toString() ?: ""
    val artista = state.item?.mediaMetadata?.artist?.toString() ?: ""

    Box(
        Modifier.align(Alignment.BottomCenter)
            .padding(bottom = 26.dp)
            .width(screenW * 0.72f)
            .height(112.dp)
            .shadow(26.dp, forma, ambientColor = Color.Black, spotColor = Color.Black)
            .clip(forma)
            .onGloballyPositioned { posPill = it.positionInParent() }
    ) {
        if (Build.VERSION.SDK_INT >= 31) {
            Box(
                Modifier.matchParentSize().graphicsLayer {
                    renderEffect = android.graphics.RenderEffect.createBlurEffect(
                        36f, 36f, android.graphics.Shader.TileMode.CLAMP
                    ).asComposeRenderEffect()
                }
            ) {
                VerticalStack(state, covers, frontS, spacingPx, dragPx, cyDp,
                    Modifier.fillMaxSize().offset { IntOffset(-posPill.x.roundToInt(), -posPill.y.roundToInt()) })
            }
        } else {
            CoverBackdrop(art, Modifier.fillMaxSize())
        }
        // Cuerpo de cristal: tinte, luz superior y sombra interior hacia abajo
        Box(Modifier.matchParentSize().background(Color.Black.copy(alpha = 0.26f)))
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(0f to Color.White.copy(alpha = 0.22f), 0.45f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.30f))
            )
        )
        // Reflejo diagonal (luz que cae sobre el cristal)
        Box(
            Modifier.matchParentSize().background(
                Brush.linearGradient(0f to Color.White.copy(alpha = 0.18f), 0.35f to Color.Transparent)
            )
        )
        // Borde brillante: más claro arriba, casi invisible abajo
        Box(
            Modifier.matchParentSize().border(
                1.dp,
                Brush.verticalGradient(0f to Color.White.copy(alpha = 0.65f), 1f to Color.White.copy(alpha = 0.08f)),
                forma
            )
        )

        Column(
            Modifier.matchParentSize().padding(horizontal = 20.dp, vertical = 12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                titulo, color = Color.White, fontSize = 15.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
            )
            Text(
                artista, color = Color.White.copy(alpha = 0.75f), fontSize = 12.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(8.dp))
            Box(
                Modifier.fillMaxWidth().height(14.dp)
                    .onSizeChanged { anchoBarra = it.width.toFloat().coerceAtLeast(1f) }
                    .pointerInput(Unit) {
                        detectTapGestures { o -> state.seekToFraction((o.x / anchoBarra).coerceIn(0f, 1f)) }
                    }
                    .pointerInput(Unit) {
                        detectHorizontalDragGestures { ch, _ -> state.seekToFraction((ch.position.x / anchoBarra).coerceIn(0f, 1f)) }
                    },
                contentAlignment = Alignment.CenterStart
            ) {
                Box(Modifier.fillMaxWidth().height(3.dp).background(Color.White.copy(alpha = 0.30f), RoundedCornerShape(2.dp)))
                Box(Modifier.fillMaxWidth(fraccion).height(3.dp).background(Color.White, RoundedCornerShape(2.dp)))
            }
            Spacer(Modifier.height(6.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly, verticalAlignment = Alignment.CenterVertically) {
                val repetirActivo = state.repeatMode != androidx.media3.common.Player.REPEAT_MODE_OFF
                Text(
                    if (state.repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE) "↻1" else "↻",
                    color = if (repetirActivo) Color(0xFFFFD54F) else Color.White.copy(alpha = 0.7f),
                    fontSize = 18.sp,
                    modifier = Modifier.clickable { state.cycleRepeat() }.padding(horizontal = 12.dp)
                )
                Text(
                    "⤮",
                    color = if (state.shuffle) Color(0xFFFFD54F) else Color.White.copy(alpha = 0.7f),
                    fontSize = 18.sp,
                    modifier = Modifier.clickable { state.toggleShuffle() }.padding(horizontal = 12.dp)
                )
            }
        }
    }
}

private fun uriDeItem(item: MediaItem?): Uri? =
    item?.mediaId?.toLongOrNull()?.let { ContentUris.withAppendedId(audioCollection(), it) }

private fun tiempoV(ms: Long): String {
    val s = (ms / 1000).coerceAtLeast(0)
    return "%d:%02d".format(s / 60, s % 60)
}
