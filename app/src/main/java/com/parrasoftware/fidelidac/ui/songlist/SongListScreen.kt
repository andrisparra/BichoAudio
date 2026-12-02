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
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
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
private val LogoWidth = 132.dp
private val LogoHeight = 76.dp

/**
 * Estado de la pantalla, pensado para vivir arriba (en HiFiApp): así al abrir el reproductor y volver,
 * la lista queda en la misma sección y en el mismo punto de scroll, sin recalcular nada.
 */
@Stable
class SongListState internal constructor(
    val pagerState: PagerState,
    val listStates: List<LazyListState>,
) {
    var content by mutableStateOf<Map<ListTab, TabContent>>(emptyMap())
        internal set
}

@Composable
fun rememberSongListState(songs: List<UiSong>): SongListState {
    val pager = rememberPagerState(pageCount = { ListTab.entries.size })
    val lists = ListTab.entries.map { rememberLazyListState() }
    val state = remember(pager, lists) { SongListState(pager, lists) }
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

/**
 * Barra superior: logo a la izquierda y las secciones a su lado.
 * Al alejarte de "all songs" el logo sale hacia la derecha con un resorte; al volver, regresa.
 */
@Composable
private fun TopBar(
    pagerState: PagerState,
    tabs: List<ListTab>,
    beat: () -> Float,
    onTabClick: (Int) -> Unit,
) {
    val tabsState = rememberLazyListState()

    // La fila de pestañas sigue a la página destino para que la sección activa siempre quede visible.
    LaunchedEffect(pagerState) {
        snapshotFlow { pagerState.targetPage }.collect { tabsState.animateScrollToItem(it) }
    }

    val onFirstPage by remember { derivedStateOf { pagerState.targetPage == 0 } }
    val logoWidth by animateDpAsState(
        targetValue = if (onFirstPage) LogoWidth else 0.dp,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "logoWidth",
    )
    val logoAlpha by animateFloatAsState(
        targetValue = if (onFirstPage) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow),
        label = "logoAlpha",
    )

    Row(
        Modifier
            .fillMaxWidth()
            .statusBarsPadding()
            .padding(top = 10.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .width(logoWidth)
                .height(LogoHeight)
                .clipToBounds(),
            contentAlignment = Alignment.CenterStart,
        ) {
            Image(
                painter = painterResource(R.drawable.fidelidac_logo),
                contentDescription = "BichoAudio",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .size(LogoWidth, LogoHeight)
                    // El latido y el desplazamiento se leen al dibujar: no recomponen la barra.
                    .graphicsLayer {
                        val s = 1f + 0.06f * beat()
                        scaleX = s
                        scaleY = s
                        alpha = logoAlpha
                        translationX = (1f - logoAlpha) * 90.dp.toPx()
                    },
            )
        }

        LazyRow(
            state = tabsState,
            modifier = Modifier.weight(1f),
            contentPadding = PaddingValues(start = 10.dp, end = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            itemsIndexed(tabs, key = { _, tab -> tab.name }) { index, tab ->
                TabPill(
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
}

/**
 * Pestaña en cápsula con la tipografía Troika en mayúsculas. La selección (0..1) se lee al dibujar,
 * así que la cápsula dorada sigue el dedo al deslizar sin recomponer la fila.
 */
@Composable
private fun TabPill(text: String, selection: () -> Float, onClick: () -> Unit) {
    BasicText(
        text = text.uppercase(),
        maxLines = 1,
        softWrap = false,
        style = TextStyle(fontFamily = TroikaFamily, fontSize = 17.sp),
        color = { lerp(FidelColors.TabIdle, FidelColors.TabSelectedText, selection()) },
        modifier = Modifier
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClick = onClick,
            )
            .drawBehind {
                val a = selection()
                if (a > 0f) {
                    val r = CornerRadius(size.height / 2f)
                    drawRoundRect(color = FidelColors.TabSelectedFill, cornerRadius = r, alpha = a)
                    drawRoundRect(
                        color = FidelColors.TabSelectedBorder,
                        cornerRadius = r,
                        style = Stroke(width = 1.5.dp.toPx()),
                        alpha = a,
                    )
                }
            }
            .padding(horizontal = 14.dp, vertical = 7.dp),
    )
}
