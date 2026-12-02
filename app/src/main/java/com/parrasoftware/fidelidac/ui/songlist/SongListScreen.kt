package com.parrasoftware.fidelidac.ui.songlist

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.ui.platform.LocalContext
import com.parraanimation.parraamp.preloadAudioInfo
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.parraanimation.parraamp.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.absoluteValue


private val TroikaFamily = FontFamily(Font(R.font.troika))
private val LogoWidth = 150.dp
private val LogoHeight = 71.9.dp

/**
 * Estado de la pantalla, pensado para vivir arriba (en HiFiApp): así al abrir el reproductor y volver,
 * la lista queda en la misma sección y en el mismo punto de scroll, sin recalcular nada.
 */
@Stable
class SongListState internal constructor(
    val pagerState: PagerState,
    val listStates: List<LazyGridState>,
) {
    var content by mutableStateOf<Map<ListTab, TabContent>>(emptyMap())
        internal set
}

@Composable
fun rememberSongListState(songs: List<UiSong>): SongListState {
    val pager = rememberPagerState(pageCount = { ListTab.entries.size })
    val lists = ListTab.entries.map { rememberLazyGridState() }
    val state = remember(pager, lists) { SongListState(pager, lists) }
    val ctx = LocalContext.current
    var qualityTick by remember { mutableIntStateOf(0) }

    // Analiza en segundo plano la calidad de cada canción (para HiRes y Lossless) y refresca cada tanto.
    LaunchedEffect(songs) {
        songs.forEachIndexed { i, s ->
            preloadAudioInfo(ctx, s.id)
            if ((i + 1) % 60 == 0) qualityTick++
        }
        qualityTick++
    }
    LaunchedEffect(songs, qualityTick) {
        state.content = withContext(Dispatchers.Default) {
            ListTab.entries.associateWith { buildTabContent(it, songs) }
        }
    }
    return state
}

@Composable
fun SongListScreen(
    listState: SongListState,
    nowPlaying: NowPlayingUi?,
    playbackProgress: () -> Float,
    onSongClick: (songId: Long, queue: List<Long>) -> Unit,
    onGroupClick: (tab: ListTab, groupKey: String) -> Unit,
    onMiniPlayerClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onNextClick: () -> Unit,
    /** Intensidad del golpe de percusión (0..1). Solo se lee al dibujar; sin música devuelve 0. */
    beatLevel: () -> Float = { 0f },
    modifier: Modifier = Modifier,
) {
    val tabs = ListTab.entries
    val scope = rememberCoroutineScope()
    val pagerState = listState.pagerState
    val listStates = listState.listStates
    val pulse: () -> Float = { if (nowPlaying != null) beatLevel() else 0f }

    BackHandler(enabled = pagerState.currentPage != 0) {
        scope.launch { pagerState.animateScrollToPage(0) }
    }

    val miniPlayerSpace by animateDpAsState(
        targetValue = if (nowPlaying != null) 84.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "miniPlayerSpace",
    )

    Box(modifier.fillMaxSize().background(FidelColors.Amoled)) {
        Column(Modifier.fillMaxSize()) {
            TopBar(
                pagerState = pagerState,
                listStates = listStates,
                tabs = tabs,
                beat = pulse,
                onTabClick = { scope.launch { pagerState.animateScrollToPage(it) } },
            )
            HorizontalPager(
                state = pagerState,
                modifier = Modifier.weight(1f),
                beyondViewportPageCount = 1,
                key = { tabs[it].name },
                flingBehavior = PagerDefaults.flingBehavior(
                    state = pagerState,
                    snapAnimationSpec = spring(dampingRatio = 0.9f, stiffness = Spring.StiffnessMediumLow),
                ),
            ) { page ->
                val tab = tabs[page]
                val tabContent = listState.content[tab]
                SongListPage(
                    tab = tab,
                    content = tabContent,
                    listState = listStates[page],
                    playingSongId = nowPlaying?.songId,
                    bottomPadding = miniPlayerSpace,
                    onEntryClick = { entry ->
                        if (entry.songId != null) {
                            // La cola es la lista de la sección donde tocaste (favoritos, recientes, etc.)
                            val queue = tabContent?.entries?.mapNotNull { it.songId } ?: listOf(entry.songId)
                            onSongClick(entry.songId, queue)
                        } else if (entry.groupKey != null) {
                            onGroupClick(tab, entry.groupKey)
                        }
                    },
                    modifier = Modifier.graphicsLayer {
                        // Las páginas vecinas se atenúan y encogen un poco al deslizar.
                        val offset = ((pagerState.currentPage - page) + pagerState.currentPageOffsetFraction)
                            .absoluteValue.coerceIn(0f, 1f)
                        alpha = 1f - 0.4f * offset
                        val s = 1f - 0.04f * offset
                        scaleX = s; scaleY = s
                    },
                )
            }
        }

        MiniPlayer(
            nowPlaying = nowPlaying,
            progress = playbackProgress,
            onClick = onMiniPlayerClick,
            onPlayPause = onPlayPauseClick,
            onNext = onNextClick,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .navigationBarsPadding()
                .padding(horizontal = 10.dp, vertical = 8.dp),
        )
    }
}

private val HeaderHeight = 104.dp
private val ArrowSize = 38.dp

/**
 * Encabezado: logo a la izquierda, el nombre de la categoría actual al centro (en Troika, 31 sp)
 * y una flecha a la derecha. La flecha parpadea en la primera categoría para indicar que hay más;
 * al cambiar de categoría desaparece para siempre en esta sesión.
 * El encabezado completo se oculta solo al deslizar la lista hacia arriba.
 */
@Composable
private fun TopBar(
    pagerState: PagerState,
    listStates: List<LazyGridState>,
    tabs: List<ListTab>,
    beat: () -> Float,
    onTabClick: (Int) -> Unit,
) {
    val scrolledDown by remember {
        derivedStateOf {
            val list = listStates[pagerState.targetPage]
            list.firstVisibleItemIndex > 0 || list.firstVisibleItemScrollOffset > 0
        }
    }
    val shown by animateFloatAsState(
        targetValue = if (scrolledDown) 0f else 1f,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = Spring.StiffnessMediumLow),
        label = "headerShown",
    )

    // La pista de la flecha se apaga para siempre en cuanto el usuario cambia de categoría.
    var arrowHintSeen by remember { mutableStateOf(false) }
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.currentPage }.collect { if (it != 0) arrowHintSeen = true }
    }
    val arrowShown by animateFloatAsState(
        targetValue = if (!arrowHintSeen && pagerState.currentPage == 0) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "arrowShown",
    )
    val transition = rememberInfiniteTransition(label = "arrowPulse")
    val pulse by transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 900, easing = FastOutSlowInEasing),
            repeatMode = RepeatMode.Reverse,
        ),
        label = "pulse",
    )

    Box(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .height(HeaderHeight * shown)
            .clipToBounds(),
    ) {
        Row(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    alpha = shown
                    translationY = -(1f - shown) * 60.dp.toPx()
                },
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Image(
                painter = painterResource(R.drawable.bichoaudio_logo),
                contentDescription = "BichoAudio",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .padding(start = 12.dp)
                    .size(LogoWidth, LogoHeight)
                    .graphicsLayer {
                        val s = 1f + 0.03f * beat()
                        scaleX = s
                        scaleY = s
                    },
            )

            Box(
                Modifier
                    .weight(1f)
                    .padding(start = 16.dp)
                    .clipToBounds(),
                contentAlignment = Alignment.CenterStart,
            ) {
                AnimatedContent(
                    targetState = pagerState.currentPage,
                    transitionSpec = {
                        val forward = targetState > initialState
                        (slideInHorizontally(tween(320)) { w -> if (forward) w else -w } + fadeIn(tween(260)))
                            .togetherWith(
                                slideOutHorizontally(tween(320)) { w -> if (forward) -w else w } + fadeOut(tween(200)),
                            )
                    },
                    label = "headerTitle",
                ) { page ->
                    BasicText(
                        text = tabs[page].label.uppercase(),
                        maxLines = 1,
                        softWrap = false,
                        style = TextStyle(fontFamily = TroikaFamily, fontSize = 31.sp),
                        color = { FidelColors.TabIdle },
                    )
                }
            }

            Image(
                painter = painterResource(R.drawable.next_arrow),
                contentDescription = "Siguiente categoría",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .padding(end = 16.dp)
                    .size(ArrowSize)
                    .graphicsLayer {
                        alpha = arrowShown * (0.25f + 0.75f * pulse)
                        translationX = pulse * 4.dp.toPx()
                    }
                    .then(
                        if (arrowShown > 0.5f) Modifier.clickable { onTabClick(pagerState.currentPage + 1) }
                        else Modifier
                    ),
            )
        }
    }
}
