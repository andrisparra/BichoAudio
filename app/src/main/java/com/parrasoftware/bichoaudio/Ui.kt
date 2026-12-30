package com.parrasoftware.bichoaudio


import androidx.compose.foundation.Canvas


import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.clickable

import androidx.compose.ui.graphics.Path
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.drawscope.clipPath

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




import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import kotlinx.coroutines.flow.collectLatest

import androidx.compose.ui.res.imageResource

import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.geometry.CornerRadius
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
import com.parrasoftware.bichoaudio.ui.songlist.NowPlayingUi
import com.parrasoftware.bichoaudio.ui.songlist.ClipOverlay
import com.parrasoftware.bichoaudio.ui.songlist.clipShift
import com.parrasoftware.bichoaudio.ui.songlist.MiniClipSlot
import com.parrasoftware.bichoaudio.ui.songlist.PlayCounts
import com.parrasoftware.bichoaudio.ui.songlist.RecentPlays
import com.parrasoftware.bichoaudio.ui.songlist.SongListScreen
import com.parrasoftware.bichoaudio.ui.home.HomeScreen
import com.parrasoftware.bichoaudio.ui.songlist.UiSong
import com.parrasoftware.bichoaudio.ui.songlist.rememberSongListState
import com.parrasoftware.bichoaudio.ui.songlist.songsInGroup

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

internal enum class Screen { SONGS, PLAYER }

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
    val recentPlays = remember { RecentPlays(ctx) }
    val recentesList = remember(songs, recentPlays.times) { songs.filter { recentPlays.times.containsKey(it.id) }.sortedByDescending { recentPlays.times[it.id] ?: 0L }.take(20) }
    val addedList = remember(songs) { songs.sortedByDescending { it.dateAddedSec }.take(20) }
    var quickList by remember(songs) { mutableStateOf(songs.shuffled().take(5)) }
    LaunchedEffect(songs) { while (true) { delay(5_000); quickList = songs.shuffled().take(5) } }
    // El reproductor tiene su propio botón de favorito: al volver a la lista se relee.
    LaunchedEffect(screen) { if (screen == Screen.SONGS) favs.reload() }
    // Cuenta una reproducción cuando una canción suena al menos 10 segundos.
    val currentId = state.item?.mediaId
    LaunchedEffect(currentId) {
        val id = currentId?.toLongOrNull() ?: return@LaunchedEffect
        delay(10_000)
        if (state.isPlaying) { playCounts.increment(id); recentPlays.record(id) }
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
                    HomeScreen(
                        recent = recentesList,
                        quick = quickList,
                        added = addedList,
                        onSongClick = { id, queue -> playQueue(queue, queue.indexOf(id)) },
                        onHeartClick = { go(Screen.SONGS) },
                        onViewAll = { _ -> },
                        onShuffle = { quickList = songs.shuffled().take(5) },
                        modifier = Modifier,
                    )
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
internal fun PermissionScreen(onRequestPermission: () -> Unit) {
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

internal val PlayerBg = Color(0xFF000000)
internal val GoldStops = listOf(Color(0xFFFFE08A), Color(0xFFF3C94E), Color(0xFFFFF0B3), Color(0xFFE2B33C))
internal val SilverStops = listOf(Color(0xFFF1F3F5), Color(0xFFB9BFC6), Color(0xFFFFFFFF), Color(0xFFA2A9B1))

internal data class TrackText(val title: String, val artist: String, val album: String)
internal enum class InfoKind { GOLD, SILVER, GRAY }
internal data class InfoState(val line: String, val kind: InfoKind)

// ---------------------------- Carrusel vertical ----------------------------

// Posición continua del carrusel (en "pistas"): 0.0 = primera, 1.0 = segunda, etc. Es infinito: da la vuelta.
// La posición se guarda en un estado que solo se lee al colocar y dibujar, así que no recompone la pantalla.
internal class CarouselState(initial: Float) {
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


// Logo Hi-Res en la esquina inferior izquierda de la portada de adelante: entra suave y sale suave
// Disco CD que gira mientras aparece y se acerca a la pantalla (solo existe mientras se muestra)
@Composable
internal fun CdDiscOverlay(appear: State<Float>, zoom: State<Float>, size: Dp, modifier: Modifier, logo: Int = R.drawable.cd_disc) {
    val spin = rememberInfiniteTransition(label = "cdSpin").animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(1600, easing = LinearEasing), RepeatMode.Restart),
        label = "spin"
    )
    Image(
        painter = painterResource(logo),
        contentDescription = null,
        contentScale = ContentScale.Fit,
        modifier = modifier.size(size).graphicsLayer {
            val a = appear.value
            val z = zoom.value
            alpha = a * (1f - z)
            val sc = (0.6f + 0.4f * a) * (1f + 2.6f * z)
            scaleX = sc
            scaleY = sc
            rotationZ = if (logo == R.drawable.cd_disc) spin.value else 0f
        }
    )
}

// ---------------------------- Información de calidad ----------------------------

internal fun qualityLine(info: AudioInfo): String {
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
internal fun ShimmerLine(text: String, stops: List<Color>) {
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
internal fun QualityInfo(info: InfoState, onClick: () -> Unit = {}) {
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






internal val artCache = object : LruCache<String, ImageBitmap>(96 * 1024 * 1024) {
    override fun sizeOf(key: String, value: ImageBitmap): Int = value.width * value.height * 4
}

internal val artInFlight = java.util.concurrent.ConcurrentHashMap<String, Deferred<ImageBitmap?>>()
internal val artScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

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
internal fun rememberArt(uri: Uri?, px: Int, distance: () -> Int = { 0 }): ImageBitmap? {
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
internal suspend fun PointerInputScope.detectStyleSwipe(minDx: Float, onSwipe: (Int) -> Unit) {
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

// Calidad arriba, títulos a la izquierda y logo Hi-Res a la derecha de los títulos
@Composable
internal fun StyleTwoInfo(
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
        if (false) IconButton(onClick = onFav, modifier = Modifier.size(40.dp)) {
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



// Un solo corazón: aparece con rebote, sube y se desvanece en unos 1.8 s
internal fun corazonPath(cx: Float, cy: Float, s: Float): androidx.compose.ui.graphics.Path =
    androidx.compose.ui.graphics.Path().apply {
        moveTo(cx, cy + s * 0.35f)
        cubicTo(cx - s * 0.9f, cy - s * 0.2f, cx - s * 0.45f, cy - s * 0.8f, cx, cy - s * 0.35f)
        cubicTo(cx + s * 0.45f, cy - s * 0.8f, cx + s * 0.9f, cy - s * 0.2f, cx, cy + s * 0.35f)
        close()
    }

@Composable
internal fun LikeHeartsOverlay(tick: Int) {
    val progreso = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(tick) {
        if (tick == 0) return@LaunchedEffect
        progreso.snapTo(0f)
        progreso.animateTo(1f, androidx.compose.animation.core.tween(1800, easing = androidx.compose.animation.core.LinearEasing))
    }
    val p = progreso.value
    if (p >= 1f) return
    androidx.compose.foundation.Canvas(Modifier.fillMaxSize()) {
        val sc = if (p < 0.3f) 0.3f + 0.95f * (p / 0.3f) else 1.25f - 0.25f * ((p - 0.3f) / 0.7f)
        val subida = size.height * 0.10f * p
        val alfa = if (p < 0.65f) 1f else ((1f - p) / 0.35f).coerceIn(0f, 1f)
        val tam = size.width * 0.22f * sc
        drawPath(corazonPath(size.width / 2f, size.height * 0.5f - subida, tam), Color(0xFFFF4D6D).copy(alpha = alfa))
    }
}
