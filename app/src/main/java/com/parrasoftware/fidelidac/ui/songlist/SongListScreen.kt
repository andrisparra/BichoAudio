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
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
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
    val gridStates = listState.gridStates
    val pulse: () -> Float = { if (nowPlaying != null) beatLevel() else 0f }

    BackHandler(enabled = pagerState.currentPage != 0) {
        scope.launch { pagerState.animateScrollToPage(0) }
    }

    val miniPlayerSpace by animateDpAsState(
        targetValue = if (nowPlaying != null) 84.dp else 0.dp,
        animationSpec = spring(stiffness = Spring.StiffnessMediumLow),
        label = "miniPlayerSpace",
    )

    Box(modifier.fillMaxSize().background(FidelColors.ListBg)) {
        Column(Modifier.fillMaxSize()) {
            Header(beat = pulse)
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
private fun Header(beat: () -> Float) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 14.dp, bottom = 8.dp),
        contentAlignment = Alignment.Center,
    ) {
        Image(
            painter = painterResource(R.drawable.fidelidac_logo),
            contentDescription = "BichoAudio",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(120.dp)
                // El latido solo cambia la escala al dibujar: no recompone la pantalla.
                .graphicsLayer {
                    val s = 1f + 0.06f * beat()
                    scaleX = s
                    scaleY = s
                },
        )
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
        modifier = Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 10.dp),
        contentPadding = PaddingValues(horizontal = 16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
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

private val TabTextOnGold = Color(0xFF1C1C1E)

/**
 * Pestaña en cápsula. La cápsula dorada aparece según la selección (0..1), que se lee al dibujar,
 * así que sigue el dedo al deslizar sin recomponer la fila.
 */
@Composable
private fun TabLabel(text: String, selection: () -> Float, onClick: () -> Unit) {
    BasicText(
        text = text,
        maxLines = 1,
        softWrap = false,
        style = TextStyle(fontSize = 20.sp, fontWeight = FontWeight.SemiBold, letterSpacing = (-0.2).sp),
        color = { lerp(FidelColors.TabIdle, TabTextOnGold, selection()) },
        modifier = Modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .drawBehind {
                val a = selection()
                if (a > 0f) {
                    drawRoundRect(
                        color = FidelColors.Gold,
                        cornerRadius = CornerRadius(size.height / 2f),
                        alpha = a,
                    )
                }
            }
            .padding(horizontal = 18.dp, vertical = 9.dp),
    )
}
