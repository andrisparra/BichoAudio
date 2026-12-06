package com.parraanimation.parraamp

import androidx.compose.animation.Crossfade
import androidx.compose.ui.zIndex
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
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.StartOffset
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.asImageBitmap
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
            Box(Modifier.fillMaxSize().graphicsLayer { translationX = -eqDrawer.progress * size.width }) {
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
                Screen.PLAYER -> NowPlayingScreen(state, openLibrary, eqDrawer)
            }
            }
            }
            // Ecualizador: página que entra desde la derecha, pegada a la pantalla actual
            if (eqVisible) EqualizerOverlay(state, eqDrawer)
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
private fun NowPlayingScreen(state: PlayerState, onOpenLibrary: () -> Unit, drawer: EqualizerDrawer) {
    val ctx = LocalContext.current
    val favs = remember { Favorites(ctx) }

    if (state.item == null) {
        // Sin canción: negro un instante. HiFiApp abre la lista si de verdad no hay nada que reproducir.
        Box(Modifier.fillMaxSize().background(PlayerBg))
        return
    }

    BoxWithConstraints(Modifier.fillMaxSize().background(PlayerBg)) {
        PlayerScreen(state, favs, maxWidth, maxHeight, drawer, onOpenLibrary)
    }
}

@Composable
private fun PlayerScreen(
    state: PlayerState, favs: Favorites, screenW: Dp, screenH: Dp, drawer: EqualizerDrawer, onOpenLibrary: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val haptic = LocalHapticFeedback.current
    // Modo búsqueda (botón de lista): la portada de adelante se echa atrás y el carrusel muestra la lista para buscar
    var browse by remember { mutableStateOf(false) }
    var query by remember { mutableStateOf("") }
    // Estilo del carrusel: 1 = clásico (pila vertical), 2 = plano (fila horizontal). Se recuerda para la próxima vez
    val styleCtx = LocalContext.current
    val stylePrefs = remember { styleCtx.getSharedPreferences("player_prefs", Context.MODE_PRIVATE) }
    var level by remember {
        mutableIntStateOf(stylePrefs.getInt("carousel_style", if (stylePrefs.getBoolean("flat_carousel", false)) 1 else 0))
    }
    val flat = level == 1
    val flatT = animateFloatAsState(if (flat) 1f else 0f, tween(420, easing = FastOutSlowInEasing), label = "flatT")
    val cassetteT = animateFloatAsState(if (level == 2) 1f else 0f, tween(420, easing = FastOutSlowInEasing), label = "cassetteT")
    // Carrusel 4 (limpio): funciona como el clásico, con fondo translúcido desenfocado de la portada que suena
    val limpioT = animateFloatAsState(if (level == 3) 1f else 0f, tween(420, easing = FastOutSlowInEasing), label = "limpioT")
    // Casetera: ángulo de los carretes compartido por todos (solo el de adelante lo muestra) y dirección de búsqueda
    val reelAngle = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (last == 0L) 0f else (now - last) / 1_000_000_000f
                last = now
                if (state.isPlaying) reelAngle.floatValue = (reelAngle.floatValue + dt * 200f) % 360f
            }
        }
    }
    // Graves de la música para mover el fondo del carrusel 4 (se lee del analizador que ya existe)
    val bassLevel = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        val bands = FloatArray(SpectrumTap.BANDS)
        var smooth = 0f
        while (true) {
            withFrameNanos {
                SpectrumTap.heartbeat()
                val ok = state.isPlaying && SpectrumTap.sample(bands, true)
                val b = if (ok) (bands[0] + bands[1] + bands[2] + bands[3]) / 4f else 0f
                smooth += (b - smooth) * 0.2f
                bassLevel.floatValue = smooth.coerceIn(0f, 1f)
            }
        }
    }
    val setLevel: (Int) -> Unit = { v ->
        if (v != level) {
            level = v
            stylePrefs.edit().putInt("carousel_style", v).apply()
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        }
    }
    // Deslizar de derecha a izquierda avanza de estilo; de izquierda a derecha regresa
    // Deslizamiento infinito entre los tres carruseles: del casete se vuelve al clásico sin pasar por el plano
    val swipeTo: (Int) -> Unit = { d -> setLevel(((level + d) % 5 + 5) % 5) }
    val swipeToU = rememberUpdatedState(swipeTo)
    // Respiración de la portada: suave y lenta, solo mientras suena
    val breathT = rememberInfiniteTransition(label = "breath")
    val breath = breathT.animateFloat(
        1f, 1.05f,
        infiniteRepeatable(tween(3600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "breath"
    )
    val breathAmt by animateFloatAsState(if (state.isPlaying) 1f else 0f, tween(900), label = "breathAmt")
    val breathScale = remember { derivedStateOf { 1f + (breath.value - 1f) * breathAmt } }
    val covers = remember(browse, query, state.queue) {
        if (!browse || query.isBlank()) state.queue else state.queue.filter { matchesQuery(it, query) }
    }
    val n = covers.size
    val md = state.item?.mediaMetadata
    val mediaId = state.item?.mediaId ?: ""
    val isFav = mediaId in favs.ids

    // Visualizador de espectro: modelo elegido
    val ctx = LocalContext.current
    val viz = remember { SpectrumSettings(ctx) }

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
                state.jumpTo(idx)
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
        }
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
    val cy = (coverS + (screenW - coverS) * flatT.value) * 0.95f

    // Canción Hi-Res: el logo aparece sobre la portada desenfocada, baja a su esquina y los títulos quedan en oro
    var blurOn by remember { mutableStateOf(false) }
    val blurR by animateDpAsState(if (blurOn) 22.dp else 0.dp, tween(650, easing = FastOutSlowInEasing), label = "blur")
    var logoSeq by remember { mutableStateOf(false) }
    val logoAppear = remember { Animatable(0f) }
    val logoZoom = remember { Animatable(0f) }
    var logoOverlay by remember { mutableStateOf(false) }
    var shownHiResFor by remember { mutableStateOf("") }
    var badgeReady by remember { mutableStateOf(false) }
    val badgeId = if (hiRes && badgeReady) mediaId else ""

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
    var shownCdFor by remember { mutableStateOf("") }
    LaunchedEffect(mediaId, cdQuality) {
        blurOn = false
        cdOverlay = false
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
        blurOn = false
    }

    val carouselH = screenH * 0.74f


    Box(Modifier.fillMaxSize().background(Color.Black)) {
        // Fondo translúcido desenfocado con la portada que suena (solo en el carrusel 4)
        val curItem = covers.getOrNull(state.index)
        val bgUri = curItem?.mediaId?.toLongOrNull()?.let { ContentUris.withAppendedId(audioCollection(), it) }
        val bgBmp = rememberArt(bgUri, 256)
        if (limpioT.value > 0.01f) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = limpioT.value }) {
                bgBmp?.let {
                    Image(
                        bitmap = it,
                        contentDescription = null,
                        contentScale = ContentScale.Crop,
                        alpha = 0.6f,
                        modifier = Modifier.fillMaxSize().blur(50.dp).graphicsLayer {
                            // Se mueve y pulsa con los graves de la música que suena
                            val b = bassLevel.floatValue
                            scaleX = 1.08f + 0.08f * b
                            scaleY = 1.08f + 0.08f * b
                        }
                    )
                }
                Box(Modifier.fillMaxSize().background(Color(0xB3000000)))
            }
        }
        if (level == 4) FiveBackground(covers.getOrNull(state.index))
        // Carrusel de portadas: la de adelante es la que suena
        Box(
            // En el estilo plano el área de portadas baja hasta el borde de la pantalla: la portada de abajo queda debajo de los textos
            Modifier.fillMaxWidth().height(carouselH + (screenH - carouselH) * maxOf(flatT.value, if (level == 4) 1f else 0f))
                .blur(if (level == 2) 0.dp else blurR)
                // Deslizar de derecha a izquierda pasa al estilo plano; de izquierda a derecha, al clásico
                .pointerInput(Unit) { detectStyleSwipe(60.dp.toPx()) { d -> if (level != 4) swipeToU.value(d) } }
        ) {
            if (level == 4) CarouselFive(covers, state, onStyle = { swipeTo(1) })
            if (cassetteT.value < 0.99f && level != 4) CoverStack(covers, carousel, pauseScale, breathScale, flatT, state.isPlaying, onSettle, onTapFront, scope, badgeId, Modifier.fillMaxSize().graphicsLayer { alpha = 1f - cassetteT.value })
            if (cassetteT.value > 0.01f) CassetteStack(covers, carousel, { state.positionMs.toFloat() / state.durationMs.coerceAtLeast(1L) }, state.isPlaying, onSettle, scope, badgeId, reelAngle, Modifier.fillMaxSize().graphicsLayer { alpha = cassetteT.value })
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
        if (logoOverlay && level != 2) {
            val big = coverS * 0.62f
            Image(
                painter = painterResource(R.drawable.hires_logo_gold),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .align(Alignment.TopStart)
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
        if (cdOverlay && level != 2) {
            val big = coverS * 0.62f
            CdDiscOverlay(
                appear = cdAppear.asState(),
                zoom = cdZoom.asState(),
                size = big,
                modifier = Modifier.align(Alignment.TopStart).offset(x = screenW / 2 - big / 2, y = cy - big / 2)
            )
        }

        // Página del casete: se abre y se cierra con el botón del casete (o con el botón atrás)
        var cassetteOpen by remember { mutableStateOf(false) }
        BackHandler(enabled = cassetteOpen) { cassetteOpen = false }
        BackHandler(enabled = browse) { exitBrowse() }
        val textAlpha by animateFloatAsState(if (cassetteOpen) 0f else 1f, tween(280), label = "textAlpha")

        val vizStyle = viz.style
        // Visualizador pegado al borde inferior de la pantalla, por detrás de los textos (no intercepta toques)
        if (limpioT.value < 0.99f) SpectrumView(
            style = vizStyle,
            isPlaying = state.isPlaying,
            color = Color.White,
            modifier = Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(screenH * 0.30f)
                .graphicsLayer { alpha = SPECTRUM_OPACITY * (1f - flatT.value) }
        )
        // Viñeta: oscurece la zona de los textos para que se lean bien sobre las barras
        if (vizStyle != SpectrumStyle.OFF) {
            Box(
                Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(screenH * 0.30f)
                    .graphicsLayer { alpha = (1f - flatT.value) * (1f - limpioT.value) }
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.55f to Color.Black.copy(alpha = 0.40f),
                            1f to Color.Black.copy(alpha = 0.62f)
                        )
                    )
            )
        }

        AnimatedVisibility(
            visible = cassetteOpen,
            modifier = Modifier.fillMaxSize(),
            enter = fadeIn(tween(340)) + scaleIn(initialScale = 0.9f, animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow)),
            exit = fadeOut(tween(220)) + scaleOut(targetScale = 0.95f, animationSpec = tween(220))
        ) {
            CassetteOverlay(
                state = state,
                title = md?.title?.toString() ?: "",
                artist = md?.artist?.toString() ?: "",
                album = md?.albumTitle?.toString() ?: "",
                quality = infoState.line,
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
        Box(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth().height(screenH * 0.42f)
                .background(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.7f))))
        )
        // Datos, título y barra
        // Botones de abajo: siempre visibles en los dos estilos
        Column(
            Modifier.align(Alignment.BottomCenter).fillMaxWidth()
                .navigationBarsPadding().padding(bottom = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (flatT.value < 0.5f) {
            // Calidad arriba de los títulos: oro para Hi-Res, plata para 16 bits
            QualityInfo(infoState) {
                if (cassetteOpen) return@QualityInfo
                viz.next()
                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            }
            Spacer(Modifier.height(10.dp))
            // Con el casete abierto los textos se desvanecen (el casete ya los muestra) pero su espacio se conserva
            Column(
                Modifier.graphicsLayer { alpha = textAlpha },
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
            val text = TrackText(shownMd?.title?.toString() ?: "", shownMd?.artist?.toString() ?: "", shownMd?.albumTitle?.toString() ?: "")
            Box(Modifier.fillMaxWidth().padding(horizontal = 36.dp)) {
                AnimatedContent(
                    targetState = text,
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 48.dp),
                    transitionSpec = {
                        val dir = if (forward) 1 else -1
                        (fadeIn(tween(520, delayMillis = 120)) +
                            slideInVertically(tween(520, easing = FastOutSlowInEasing)) { h -> dir * h / 3 }) togetherWith
                            (fadeOut(tween(260)) + slideOutVertically(tween(260)) { h -> -dir * h / 3 })
                    },
                    label = "text"
                ) { t ->
                    val titleSize = when {
                        t.title.length <= 16 -> 27.sp
                        t.title.length <= 24 -> 23.sp
                        else -> 20.sp
                    }
                    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                        Text(
                            t.title, color = Color.White, fontSize = titleSize, fontWeight = FontWeight.Bold,
                            lineHeight = 31.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
                        )
                        Text(
                            t.artist, color = Color.White, fontSize = 21.sp, fontWeight = FontWeight.SemiBold,
                            lineHeight = 25.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
                        )
                        Text(
                            t.album, color = Color.White.copy(alpha = 0.9f), fontSize = 14.sp,
                            lineHeight = 17.sp, maxLines = 1, overflow = TextOverflow.Ellipsis, textAlign = TextAlign.Center
                        )
                    }
                }
                IconButton(onClick = { if (!cassetteOpen) favs.toggle(mediaId) }, modifier = Modifier.align(Alignment.TopEnd)) {
                    Icon(
                        if (isFav) Icons.Rounded.Favorite else Icons.Outlined.FavoriteBorder, null,
                        tint = if (isFav) Color(0xFFF3D468) else Color.White.copy(alpha = 0.8f),
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
            }
            }
            Spacer(Modifier.height(18.dp))
            ProgressBar(state)
            Spacer(Modifier.height(16.dp))
            // Lista, ecualizador, casete, repetir y aleatorio: siempre visibles, debajo de la barra de progreso
            PlayerButtonsRow(
                shuffle = state.shuffle,
                repeatMode = state.repeatMode,
                cassetteOpen = cassetteOpen,
                onList = { if (browse) exitBrowse() else enterBrowse() },
                onEqualizer = { drawer.open() },
                onCassette = { cassetteOpen = !cassetteOpen },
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
    breath: State<Float>,
    flatT: State<Float>,
    playing: Boolean,
    onSettle: (Int) -> Unit,
    onTapFront: () -> Unit,
    scope: CoroutineScope,
    badgeId: String,
    modifier: Modifier
) {
    val n = queue.size
    if (n == 0) return
    val settleU = rememberUpdatedState(onSettle)
    val tapU = rememberUpdatedState(onTapFront)
    val base by remember { derivedStateOf { floor(carousel.pos).toInt() } }
    val count = if (n >= 2) 10 else 1
    val first = if (n >= 2) base - 4 else 0

    Layout(
        modifier = modifier.pointerInput(n) {
            val tracker = VelocityTracker()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                carousel.cancel()
                tracker.resetTracking()
                tracker.addPosition(down.uptimeMillis, down.position)
                // Clásico: portadas al 79 % del ancho; plano: a todo el ancho, una encima de otra
                val t0 = flatT.value
                val s = size.width * (0.79f + 0.21f * t0)
                val pitch = 0.392f * size.width * 0.79f * (1f - t0) + s * t0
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
                    StackCover(item, i, carousel, pauseScale, flatT, playing, badgeId)
                }
            }
        }
    ) { measurables, constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val s = (w * (0.79f + 0.21f * flatT.value)).roundToInt()
        val cyPx = s * 0.95f
        val placeables = measurables.map { it.measure(Constraints.fixed(s, s)) }
        layout(w, h) {
            val pos = carousel.pos
            val ps = pauseScale.value
            val bv = breath.value
            val t = flatT.value
            placeables.forEachIndexed { idx, pl ->
                val p = (first + idx) - pos
                val ap = abs(p)
                if (ap < 4.8f) {
                    // Clásico: pila vertical con perspectiva
                    val cSc = 1f / (1f + 0.38f * ap)
                    val cDy = sign(p) * s * (0.392f * ap / (1f + 0.1536f * ap))
                    val cAlpha = ((4.8f - ap) / 1.4f).coerceIn(0f, 1f)
                    // Plano: pila vertical del mismo tamaño, sin perspectiva y pegadas (sin huecos)
                    val fSc = 1f
                    val fDy = p * s
                    // Al cambiar de estilo, cada portada se mueve y cambia de tamaño poco a poco
                    val sc = cSc + (fSc - cSc) * t
                    val dy = cDy + (fDy - cDy) * t
                    val layerAlpha = cAlpha + (1f - cAlpha) * t
                    // La portada de adelante respira: crece y decrece muy poco
                    val front = max(0f, 1f - ap)
                    // La de adelante respira; las vecinas no (en el plano su respiración ya está apagada)
                    val k = sc * (1f - (1f - ps) * front * (1f - t)) * (1f + (bv - 1f) * front * (1f - t))
                    pl.placeWithLayer((w - s) / 2, (cyPx - s / 2f + dy).roundToInt(), -ap) {
                        scaleX = k
                        scaleY = k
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
    badgeId: String
) {
    // Ritmo y fase propios de cada canción: ninguna respira igual que otra
    val seed = abs(item.mediaId.hashCode())
    val period = 3200 + seed % 2000
    val ownT = rememberInfiniteTransition(label = "ownBreath")
    val own = ownT.animateFloat(
        1f, 1.05f,
        infiniteRepeatable(
            tween(period, easing = FastOutSlowInEasing),
            RepeatMode.Reverse,
            initialStartOffset = StartOffset(seed % period)
        ),
        label = "own"
    )
    val ownAmt by animateFloatAsState(if (playing) 1f else 0f, tween(900), label = "ownAmt")
    // Levitación propia de cada portada, en un ritmo distinto al de la respiración
    val floatT = rememberInfiniteTransition(label = "coverFloat").animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(3400 + (seed / 7) % 2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "coverFloatT"
    )
    val uri = item.mediaId.toLongOrNull()?.let { ContentUris.withAppendedId(audioCollection(), it) }
    val bmp = rememberArt(uri, 800) { abs(index - round(carousel.pos).toInt()) }
    // Esquinas: redondeadas en el estilo plano; el clásico se queda como estaba
    val cornerShape by remember { derivedStateOf { RoundedCornerShape(if (flatT.value > 0.5f) 16.dp else 4.dp) } }
    Box(
        Modifier.fillMaxSize()
            .graphicsLayer {
                // Clásico en 3D: respira, levita y se acerca a la cámara (en el estilo plano no aplica)
                val cl = 1f - flatT.value
                val w = min(abs(index - carousel.pos), 1f)
                val k = 1f + (own.value - 1f) * ownAmt * w * cl + 0.05f * floatT.value * cl
                scaleX = k
                scaleY = k
                translationY = (floatT.value - 0.5f) * 14.dp.toPx() * cl
                rotationX = (floatT.value - 0.5f) * 5f * cl
                cameraDistance = 14f * density
            }
            .clip(cornerShape).background(Panel)
            .drawWithContent {
                drawContent()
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

// Pastilla de progreso: avanza sola con la canción y se arrastra para adelantar o retroceder.
// Tiempo transcurrido a la izquierda, Play/Pause en el centro y duración a la derecha.
@Composable
private fun ProgressBar(state: PlayerState) {
    // Posición en vivo: se lee en cada cuadro para que la barra avance mientras suena la canción
    var livePos by remember { mutableLongStateOf(state.positionMs) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { }
            livePos = state.positionMs
        }
    }
    var drag by remember { mutableStateOf<Float?>(null) }
    val dur = state.durationMs.coerceAtLeast(1L)
    val target = (drag ?: (livePos.toFloat() / dur)).coerceIn(0f, 1f)
    val frac by animateFloatAsState(
        target,
        if (drag != null) snap<Float>() else tween<Float>(120, easing = LinearEasing),
        label = "frac"
    )
    Box(
        Modifier
            .fillMaxWidth(0.86f)
            .height(46.dp)
            .clip(RoundedCornerShape(23.dp))
            .background(Color(0xCC1C1C1E))
            .pointerInput(Unit) {
                detectTapGestures { o -> state.seekToFraction(seekFrac(o.x, size.width.toFloat())) }
            }
            .pointerInput(Unit) {
                var last = 0f
                detectHorizontalDragGestures(
                    onDragStart = { o -> last = seekFrac(o.x, size.width.toFloat()); drag = last },
                    onDragEnd = { state.seekToFraction(last); drag = null },
                    onDragCancel = { drag = null },
                    onHorizontalDrag = { change, _ ->
                        last = seekFrac(change.position.x, size.width.toFloat())
                        drag = last
                    }
                )
            }
    ) {
        // Relleno: la parte ya reproducida
        Box(Modifier.fillMaxHeight().fillMaxWidth(frac).background(Color.White.copy(alpha = 0.16f)))
        Row(
            Modifier.fillMaxSize().padding(horizontal = 18.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                fmt((target * dur).toLong()), color = Color.White, fontSize = 13.sp,
                fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f)
            )
            Icon(
                if (state.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow, null,
                tint = Color.White,
                modifier = Modifier.size(34.dp).clickable { state.togglePlay() }
            )
            Text(
                fmt(state.durationMs), color = Color.White, fontSize = 13.sp,
                fontWeight = FontWeight.Medium, textAlign = TextAlign.End, modifier = Modifier.weight(1f)
            )
        }
    }
}

// Posición relativa (0 a 1) de un toque o arrastre dentro de la barra
private fun seekFrac(x: Float, width: Float): Float = if (width <= 0f) 0f else (x / width).coerceIn(0f, 1f)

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
internal val coverGate = Semaphore(3)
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



private val artCache = object : LruCache<String, ImageBitmap>(96 * 1024 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
}

private val artInFlight = java.util.concurrent.ConcurrentHashMap<String, Deferred<ImageBitmap?>>()
private val artScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

/**
 * Pide una portada. La carga vive en su propio alcance: si la portada sale de pantalla
 * durante un deslizado, la carga termina igual y queda en el caché (no se vuelve a cargar).
 */
private fun requestArt(ctx: Context, uri: Uri, px: Int): Deferred<ImageBitmap?> {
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
    return produceState<ImageBitmap?>(uri?.let { artCache.get("$it@$px") }, uri, px) {
        value = if (uri == null) null else {
            val cached = artCache.get("$uri@$px")
            if (cached != null) cached else {
                val d = distance()
                if (d > 0) delay(90L * d) // las portadas de atrás esperan un poco: la de adelante carga primero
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

// ---- Carrusel 3: casetes 3D. Se desliza en vertical igual que el clásico ----
@Composable
private fun CassetteStack(
    queue: List<MediaItem>,
    carousel: CarouselState,
    progress: () -> Float,
    playing: Boolean,
    onSettle: (Int) -> Unit,
    scope: CoroutineScope,
    badgeId: String,
    reel: State<Float>,
    modifier: Modifier
) {
    val n = queue.size
    if (n == 0) return
    val settleU = rememberUpdatedState(onSettle)
    val base by remember { derivedStateOf { floor(carousel.pos).toInt() } }
    val count = if (n >= 2) 9 else 1
    val first = if (n >= 2) base - 4 else 0
    Layout(
        modifier = modifier.pointerInput(n) {
            awaitEachGesture {
                val down = awaitFirstDown()
                val tracker = VelocityTracker()
                // Mismo paso que en la pantalla: 37 % del alto del casete (se montan como en la referencia)
                val pitch = size.width * 0.9f * 0.66f * 0.37f
                val ok = verticalDrag(down.id) { change ->
                    tracker.addPosition(change.uptimeMillis, change.position)
                    val dy = change.positionChange().y
                    if (n > 1) carousel.dragBy(-dy / pitch)
                    change.consume()
                }
                if (n > 1) {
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
                    StackCassette(item, i, carousel, playing, progress, reel, badgeId)
                }
            }
        }
    ) { measurables, constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val cw = (w * 0.9f).roundToInt()
        val ch = (cw * 0.66f).roundToInt()
        val pitch = ch * 0.37f                       // se montan unos sobre otros, como en la referencia
        val placeables = measurables.map { it.measure(Constraints.fixed(cw, ch)) }
        layout(w, h) {
            val pos = carousel.pos
            placeables.forEachIndexed { idx, pl ->
                val p = (first + idx) - pos
                val ap = abs(p)
                if (ap < 3.6f) {
                    val sc = 1f - 0.06f * ap      // los de atrás se ven un poco más chicos
                    val alpha = ((3.6f - ap) / 1.2f).coerceIn(0f, 1f)
                    pl.placeWithLayer((w - cw) / 2, (h / 2f - ch / 2f + p * pitch).roundToInt(), -ap) {
                        scaleX = sc
                        scaleY = sc
                        this.alpha = alpha
                    }
                }
            }
        }
    }
}

@Composable
private fun StackCassette(
    item: MediaItem,
    index: Int,
    carousel: CarouselState,
    playing: Boolean,
    progress: () -> Float,
    reel: State<Float>,
    badgeId: String
) {
    val id = item.mediaId.toLongOrNull()
    val uri = id?.let { ContentUris.withAppendedId(audioCollection(), it) }
    val bmp = rememberArt(uri, 512) { abs(index - round(carousel.pos).toInt()) }
    val hiRes = rememberAudioInfo(id, null)?.hiRes == true
    val cream = Color(0xFFE9E4D2)
    // Respiración suave con ritmo propio para cada casete (adelante y atrás)
    val seed = abs(item.mediaId.hashCode())
    val breath = rememberInfiniteTransition(label = "cassetteBreath").animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(2600 + seed % 2200, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "cassetteBreathT"
    )
    // Levitación: el casete sube y baja y se ladea un poco, en un ritmo distinto al de la respiración
    val float = rememberInfiniteTransition(label = "cassetteFloat").animateFloat(
        0f, 1f,
        infiniteRepeatable(tween(3400 + (seed / 7) % 2600, easing = FastOutSlowInEasing), RepeatMode.Reverse),
        label = "cassetteFloatT"
    )
    // Valores del desgaste generados una sola vez por canción (no cambian en cada cuadro)
    val wearVals = remember(item.mediaId) {
        val r = java.util.Random(item.mediaId.hashCode().toLong())
        FloatArray(40) { r.nextFloat() }
    }
    BoxWithConstraints(Modifier.fillMaxSize().graphicsLayer {
        // Se acerca a la cámara al respirar y al levitar: crece, sube y se inclina hacia el espectador
        val k = 1f + 0.025f * breath.value + 0.05f * float.value
        scaleX = k
        scaleY = k
        translationY = (float.value - 0.5f) * 16.dp.toPx()
        rotationZ = (breath.value - 0.5f) * 0.6f
        rotationX = (float.value - 0.5f) * 5f
        cameraDistance = 14f * density
    }) {
        val w = maxWidth
        val h = maxHeight
        // 1) Carcasa translúcida ahumada, desgaste (rayones, manchas, golpes) y sombra bajo el casete
        Canvas(Modifier.fillMaxSize()) {
            val cw = size.width
            val ch = size.height
            drawRoundRect(
                brush = Brush.verticalGradient(
                    listOf(Color(0xB35A5F67), Color(0xD92E3238), Color(0xF21A1C20)),
                    startY = 0f, endY = ch
                ),
                cornerRadius = CornerRadius(cw * 0.025f)
            )
            drawRoundRect(
                color = Color(0x40FFFFFF),
                cornerRadius = CornerRadius(cw * 0.025f),
                style = androidx.compose.ui.graphics.drawscope.Stroke(width = cw * 0.004f)
            )
            // Parte inferior en trapecio, un poco más oscura
            val bottom = androidx.compose.ui.graphics.Path().apply {
                moveTo(cw * 0.20f, ch * 0.74f)
                lineTo(cw * 0.80f, ch * 0.74f)
                lineTo(cw * 0.84f, ch * 0.97f)
                lineTo(cw * 0.16f, ch * 0.97f)
                close()
            }
            drawPath(bottom, Color(0x9914161A))
            listOf(0.27f to 0.90f, 0.37f to 0.88f, 0.64f to 0.88f, 0.74f to 0.90f).forEach { (x, y) ->
                drawRoundRect(
                    Color(0xFF0A0B0D),
                    topLeft = Offset(cw * x - cw * 0.022f, ch * y - ch * 0.04f),
                    size = androidx.compose.ui.geometry.Size(cw * 0.044f, ch * 0.08f),
                    cornerRadius = CornerRadius(cw * 0.01f)
                )
            }
            listOf(
                Offset(cw * 0.05f, ch * 0.08f), Offset(cw * 0.95f, ch * 0.08f),
                Offset(cw * 0.05f, ch * 0.92f), Offset(cw * 0.95f, ch * 0.92f)
            ).forEach { c ->
                drawCircle(Color(0xFF3A3E45), radius = cw * 0.024f, center = c)
                drawCircle(Color(0xFF8A9099), radius = cw * 0.012f, center = c)
            }
            // Desgaste: rayones finos, manchas de uso y golpes en las esquinas
            var wi = 0
            fun nxt(): Float = wearVals[wi++]
            repeat(6) {
                val x0 = cw * (0.08f + nxt() * 0.84f)
                val y0 = ch * (0.05f + nxt() * 0.9f)
                val ang = nxt() * 3.14f
                val len = cw * (0.04f + nxt() * 0.12f)
                drawLine(
                    Color(0x26FFFFFF), Offset(x0, y0),
                    Offset(x0 + kotlin.math.cos(ang) * len, y0 + kotlin.math.sin(ang) * len),
                    strokeWidth = cw * 0.0015f
                )
            }
            repeat(3) {
                drawCircle(
                    Color(0x0FFFFFFF),
                    radius = cw * (0.06f + nxt() * 0.12f),
                    center = Offset(cw * (0.15f + nxt() * 0.7f), ch * (0.2f + nxt() * 0.6f))
                )
            }
            listOf(Offset(cw * 0.02f, ch * 0.5f), Offset(cw * 0.98f, ch * 0.3f)).forEach { c ->
                drawCircle(Color(0x33FFFFFF), radius = cw * 0.008f, center = c)
            }
        }
        // 2) Carátula: se muestra desde la parte superior de la portada
        Box(
            Modifier
                .offset(x = w * 0.06f, y = h * 0.12f)
                .size(w * 0.88f, h * 0.60f)
                .clip(RoundedCornerShape(w * 0.012f))
        ) {
            bmp?.let {
                Image(
                    bitmap = it,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alignment = Alignment.TopCenter,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
        // 3) Pastilla de los carretes, ventana de la cinta y los carretes con sus dientes
        Canvas(Modifier.fillMaxSize()) {
            val cw = size.width
            val ch = size.height
            // Solo el casete de adelante es el que suena: los de atrás no giran ni gastan cinta
            val front = abs(index - carousel.pos) < 0.5f
            val p = if (front) progress().coerceIn(0f, 1f) else 0.5f
            drawRoundRect(
                Color(0xE61E2126),
                topLeft = Offset(cw * 0.21f, ch * 0.35f),
                size = androidx.compose.ui.geometry.Size(cw * 0.59f, ch * 0.24f),
                cornerRadius = CornerRadius(ch * 0.12f)
            )
            val wx = cw * 0.39f
            val wy = ch * 0.385f
            val ww = cw * 0.23f
            val wh = ch * 0.17f
            drawRect(Color(0xFF0E0D10), topLeft = Offset(wx, wy), size = androidx.compose.ui.geometry.Size(ww, wh))
            val leftW = ww * (0.25f + 0.45f * (1f - p))
            val rightW = ww * (0.25f + 0.45f * p)
            val tape = Color(0xFF4A3A2E)
            drawRect(tape, topLeft = Offset(wx, wy), size = androidx.compose.ui.geometry.Size(leftW, wh))
            drawRect(tape, topLeft = Offset(wx + ww - rightW, wy), size = androidx.compose.ui.geometry.Size(rightW, wh))
            for (k in 1..7) {
                val x = wx + ww * k / 8f
                drawRect(Color(0x33D8D8E0), topLeft = Offset(x, wy + wh * 0.3f), size = androidx.compose.ui.geometry.Size(cw * 0.004f, wh * 0.4f))
            }
            val radius = cw * 0.052f
            val spin = if (front) reel.value else 0f
            listOf(cw * 0.292f, cw * 0.715f).forEach { cx ->
                val c = Offset(cx, ch * 0.47f)
                drawCircle(Color(0xFFB9BDC2), radius = radius * 1.06f, center = c)
                drawCircle(Color(0xFF0B0C0E), radius = radius * 0.9f, center = c)
                for (k in 0 until 6) {
                    val ang = Math.toRadians((spin + k * 60f).toDouble())
                    val tx = c.x + kotlin.math.cos(ang).toFloat() * radius * 0.78f
                    val ty = c.y + kotlin.math.sin(ang).toFloat() * radius * 0.78f
                    drawCircle(cream, radius = radius * 0.15f, center = Offset(tx, ty))
                }
            }
        }
        // 4) Logo Hi-Res al lado del agujero derecho (solo en canciones Hi-Res)
        if (hiRes) {
            Image(
                painter = painterResource(R.drawable.hires_logo_gold),
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.offset(x = w * 0.79f, y = h * 0.44f).size(w * 0.11f, h * 0.12f)
            )
        }
    }
}

// ---- Carrusel 5: pantalla completa. La portada que suena va nítida al centro; las de atrás
// levitan, respiran y se desenfocan según la distancia. Deslizar a los lados cambia de canción.
@Composable
private fun CarouselFive(covers: List<MediaItem>, state: PlayerState, onStyle: () -> Unit) {
    val n = covers.size
    if (n == 0) return
    val idx = state.index.coerceIn(0, n - 1)
    val sway = remember { Animatable(0f) }      // desplazamiento horizontal en fracciones del ancho
    val scope = rememberCoroutineScope()
    val clock = remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        var t0 = 0L
        while (true) {
            withFrameNanos { now ->
                if (t0 == 0L) t0 = now
                clock.floatValue = (now - t0) / 1_000_000_000f
            }
        }
    }
    BoxWithConstraints(
        Modifier.fillMaxSize().pointerInput(n) {
            detectHorizontalDragGestures(
                onDragEnd = {
                    scope.launch {
                        if (sway.value < -0.16f) {
                            state.next()
                            sway.snapTo(sway.value + 1f)
                        } else if (sway.value > 0.16f) {
                            state.prev()
                            sway.snapTo(sway.value - 1f)
                        }
                        sway.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 180f))
                    }
                },
                onDragCancel = { scope.launch { sway.animateTo(0f, spring(dampingRatio = 0.72f, stiffness = 180f)) } },
                onHorizontalDrag = { change, dragAmount ->
                    change.consume()
                    scope.launch { sway.snapTo(sway.value + dragAmount / size.width) }
                }
            )
        }
    ) {
        val w = maxWidth
        val h = maxHeight
        // Portadas alrededor de la que suena (la lista gira en círculo)
        val shown = (-4..4).map { k -> k to (((idx + k) % n) + n) % n }.distinctBy { it.second }
        shown.forEach { (k, i) ->
            val p = k + sway.value
            if (abs(p) < 3.6f) FiveCover(covers[i], p, w, h, clock)
        }
        // Cambiar de estilo (aquí los deslizamientos son de canción)
        Text(
            "Estilo",
            color = Color.White.copy(alpha = 0.8f),
            fontSize = 13.sp,
            modifier = Modifier
                .align(Alignment.TopEnd)
                .padding(top = 12.dp, end = 16.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x55000000))
                .clickable { onStyle() }
                .padding(horizontal = 12.dp, vertical = 6.dp)
        )
    }
}

@Composable
private fun FiveCover(item: MediaItem, p: Float, w: Dp, h: Dp, clock: State<Float>) {
    val uri = item.mediaId.toLongOrNull()?.let { ContentUris.withAppendedId(audioCollection(), it) }
    val bmp = rememberArt(uri, 512)
    val seed = abs(item.mediaId.hashCode())
    val ph = (seed % 628) / 100f
    val side = if (seed % 2 == 0) 1f else -1f
    // Algunas portadas cruzan por delante de la que suena, desenfocadas
    val passing = seed % 5 == 0 && abs(p) > 1.2f
    val d = abs(p)
    val radius = when {
        passing -> 14f
        d < 0.5f -> 0f
        else -> (4f + 3f * d).coerceAtMost(18f)
    }
    // Capa exterior a pantalla completa y centrada: la portada se coloca por diseño, no por desplazamiento absoluto
    Box(
        Modifier.fillMaxSize().zIndex(if (passing) 5f else -d),
        contentAlignment = Alignment.Center
    ) {
        Box(
            Modifier
                .size(w * 0.78f)
                .blur(radius.dp)
                .clip(RoundedCornerShape(18.dp))
                .graphicsLayer {
                    val t = clock.value
                    val front = 1f - d.coerceIn(0f, 1f)
                    val breath = 1f + 0.02f * kotlin.math.sin(t * 1.2f + ph) * (1f + front)
                    val sc = if (passing) 0.72f
                             else (1f - 0.22f * d.coerceAtMost(1f) - 0.05f * (d - 1f).coerceAtLeast(0f)) * breath
                    scaleX = sc
                    scaleY = sc
                    translationX = if (passing) kotlin.math.sin(t * 0.12f + ph) * 0.6f * w.toPx()
                                   else side * d * 0.22f * w.toPx() + kotlin.math.sin(t * 0.35f + ph) * 0.025f * w.toPx()
                    translationY = if (passing) p * 0.2f * h.toPx()
                                   else p * 0.46f * h.toPx() + kotlin.math.sin(t * 0.5f + ph * 1.3f) * 0.02f * h.toPx()
                    alpha = if (passing) 0.85f else 1f - 0.12f * d.coerceAtMost(3f)
                }
        ) {
            bmp?.let {
                Image(bitmap = it, contentDescription = null, contentScale = ContentScale.Crop, modifier = Modifier.fillMaxSize())
            }
        }
    }
}

// Fondo del carrusel 5: la portada que suena, desenfocada y translúcida; cambia suave al cambiar de canción
@Composable
private fun FiveBackground(item: MediaItem?) {
    val uri = item?.mediaId?.toLongOrNull()?.let { ContentUris.withAppendedId(audioCollection(), it) }
    Crossfade(targetState = uri, animationSpec = tween(1600, easing = FastOutSlowInEasing), label = "fiveBg") { u ->
        val bmp = rememberArt(u, 256)
        Box(Modifier.fillMaxSize().background(Color.Black)) {
            bmp?.let {
                Image(
                    bitmap = it,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    alpha = 0.6f,
                    modifier = Modifier.fillMaxSize().blur(60.dp)
                )
            }
            Box(Modifier.fillMaxSize().background(Color(0x99000000)))
        }
    }
}
