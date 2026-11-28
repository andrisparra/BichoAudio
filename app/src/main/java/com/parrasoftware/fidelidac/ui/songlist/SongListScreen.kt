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
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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

@Composable
fun SongListScreen(
    songs: List<UiSong>,
    nowPlaying: NowPlayingUi?,
    playbackProgress: () -> Float,
    onSongClick: (songId: Long) -> Unit,
    onGroupClick: (tab: ListTab, groupKey: String) -> Unit,
    onEqualizerClick: () -> Unit,
    onMiniPlayerClick: () -> Unit,
    onPlayPauseClick: () -> Unit,
    onNextClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val tabs = ListTab.entries
    val scope = rememberCoroutineScope()

    // Ordenar/agrupar una sola vez y fuera del hilo principal.
    val contentByTab by produceState<Map<ListTab, TabContent>>(emptyMap(), songs) {
        value = withContext(Dispatchers.Default) {
            tabs.associateWith { buildTabContent(it, songs) }
        }
    }

    val pagerState = rememberPagerState(pageCount = { tabs.size })
    val gridStates = tabs.map { rememberLazyGridState() } // cada sección conserva su scroll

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
                SongGridPage(
                    tab = tab,
                    content = contentByTab[tab],
                    gridState = gridStates[page],
                    playingSongId = nowPlaying?.songId,
                    bottomPadding = miniPlayerSpace,
                    onEntryClick = { entry ->
                        if (entry.songId != null) onSongClick(entry.songId)
                        else if (entry.groupKey != null) onGroupClick(tab, entry.groupKey)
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
