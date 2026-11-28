package com.parrasoftware.fidelidac.ui.songlist

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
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
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.parraanimation.parraamp.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.math.absoluteValue
import kotlin.math.roundToInt

private const val SelectedScale = 1.55f

/**
 * Estado de la pantalla, pensado para vivir arriba (en HiFiApp): así al abrir el reproductor y volver,
 * la lista queda en la misma sección y en el mismo punto de scroll, sin recalcular nada.
 */
@Stable
class SongListState internal constructor(
    val pagerState: PagerState,
    val gridStates: List<LazyGridState>,
) {
    var content by mutableStateOf<Map<ListTab, TabContent>>(emptyMap())
        internal set
}

@Composable
fun rememberSongListState(songs: List<UiSong>): SongListState {
    val pager = rememberPagerState(pageCount = { ListTab.entries.size })
    val grids = ListTab.entries.map { rememberLazyGridState() }
    val state = remember(pager, grids) { SongListState(pager, grids) }
    // Ordenar y agrupar fuera del hilo principal, una sola vez por cambio de biblioteca.
    LaunchedEffect(songs) {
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
    onEqualizerClick: () -> Unit,
    onMiniPlayerClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onNextClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = ListTab.entries
    val scope = rememberCoroutineScope()
    val pagerState = listState.pagerState
    val gridStates = listState.gridStates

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
            Header(onEqualizerClick)
            TabsRow(
                pagerState = pagerState,
                tabs = tabs,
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
                SongGridPage(
                    tab = tab,
                    content = tabContent,
                    gridState = gridStates[page],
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

@Composable
private fun Header(onEqualizerClick: () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(start = 24.dp, end = 24.dp, top = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Image(
            painter = painterResource(R.drawable.fidelidac_logo),
            contentDescription = "fideliDAC",
            contentScale = ContentScale.Fit,
            modifier = Modifier.height(46.dp),
        )
        EqualizerKnobButton(onClick = onEqualizerClick)
    }
}

@Composable
private fun TabsRow(pagerState: PagerState, tabs: List<ListTab>, onTabClick: (Int) -> Unit) {
    val listState = rememberLazyListState()

    // La fila de pestañas sigue al pager para que la sección activa siempre quede visible.
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.targetPage }.collect { listState.animateScrollToItem(it) }
    }

    LazyRow(
        state = listState,
        modifier = Modifier.fillMaxWidth().padding(top = 18.dp, bottom = 6.dp),
        contentPadding = PaddingValues(horizontal = 24.dp),
        horizontalArrangement = Arrangement.spacedBy(20.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        itemsIndexed(tabs, key = { _, tab -> tab.name }) { index, tab ->
            TabLabel(
                text = tab.label,
                selection = {
                    1f - (pagerState.currentPage + pagerState.currentPageOffsetFraction - index)
                        .absoluteValue.coerceIn(0f, 1f)
                },
                onClick = { onTabClick(index) },
            )
        }
    }
}

/**
 * Tamaño y color siguen el dedo mientras se desliza (interpolación continua).
 * Todo se lee en medición/dibujo, así que no hay recomposición por frame.
 */
@Composable
private fun TabLabel(text: String, selection: () -> Float, onClick: () -> Unit) {
    BasicText(
        text = text,
        maxLines = 1,
        softWrap = false,
        style = TextStyle(fontSize = 22.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.3).sp),
        color = { lerp(FidelColors.TabIdle, FidelColors.Gold, selection()) },
        modifier = Modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .layout { measurable, constraints ->
                val p = measurable.measure(constraints)
                val s = 1f + (SelectedScale - 1f) * selection()
                val w = (p.width * s).roundToInt()
                val h = (p.height * SelectedScale).roundToInt() // alto fijo: la fila no "salta"
                layout(w, h) {
                    p.placeWithLayer(0, (h - p.height) / 2) {
                        scaleX = s
                        scaleY = s
                        transformOrigin = TransformOrigin(0f, 0.5f)
                    }
                }
            },
    )
}
