package com.parrasoftware.fidelidac.ui.songlist

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.unit.Constraints
import kotlin.math.roundToInt
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.parraanimation.parraamp.Quality
import com.parraanimation.parraamp.R
import com.parraanimation.parraamp.quality
import com.parraanimation.parraamp.rememberAudioInfo
import kotlinx.coroutines.delay

private val CellMin = 84.dp
private val BadgeSize = 30.dp

/** Cuadrícula de portadas: cada celda muestra la portada, la insignia Hi-Res y el título con su artista. */
@Composable
internal fun SongListPage(
    tab: ListTab,
    content: TabContent?,
    listState: LazyGridState,
    playingSongId: Long?,
    bottomPadding: Dp,
    onEntryClick: (GridEntry) -> Unit,
    modifier: Modifier = Modifier,
) {
    Box(modifier.fillMaxSize()) {
        if (content == null) return@Box

        if (content.entries.isEmpty()) {
            BasicText(
                text = tab.emptyText,
                style = TextStyle(color = FidelColors.TextSecondary, fontSize = 16.sp, fontFamily = FontFamily.Default),
                modifier = Modifier.align(Alignment.Center),
            )
            return@Box
        }

        val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyVerticalGrid(
            columns = GridCells.Adaptive(minSize = CellMin),
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 12.dp,
                end = 30.dp, // espacio para el índice alfabético
                top = 6.dp,
                bottom = bottomPadding + navBar + 12.dp,
            ),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp),
        ) {
            items(items = content.entries, key = { it.key }, contentType = { "cell" }) { entry ->
                GridCell(
                    entry = entry,
                    isPlaying = entry.songId != null && entry.songId == playingSongId,
                    onClick = { onEntryClick(entry) },
                )
            }
        }

        if (tab.alphabetical) {
            AlphabetScroller(
                content = content,
                listState = listState,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(bottom = bottomPadding),
            )
        }
    }
}

@Composable
private fun GridCell(entry: GridEntry, isPlaying: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(
        targetValue = if (isPlaying) FidelColors.PlayingRow else Color.Transparent,
        label = "cellBg",
    )
    Column(
        Modifier
            .fillMaxWidth()
            .longPressDemo(songId = entry.songId, onClick = onClick)
            .clip(RoundedCornerShape(14.dp))
            .background(bg)
            .padding(4.dp),
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(FidelColors.SurfaceHigh),
        ) {
            CoverImage(uri = entry.cover, px = 360, modifier = Modifier.fillMaxSize())
            if (entry.songId != null) {
                HiResBadge(
                    songId = entry.songId,
                    mime = entry.mime,
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(5.dp),
                )
            }
        }
        MarqueeText(
            text = entry.title,
            style = TextStyle(
                color = FidelColors.TextPrimary,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                fontFamily = FontFamily.Default,
            ),
            modifier = Modifier.padding(top = 6.dp),
        )
        MarqueeText(
            text = entry.subtitle,
            style = TextStyle(color = FidelColors.TextSecondary, fontSize = 11.sp, fontFamily = FontFamily.Default),
            modifier = Modifier.padding(top = 1.dp),
        )
    }
}

/** Insignia Hi-Res sobre la portada; solo aparece si la canción es HiRes. */
@Composable
private fun HiResBadge(songId: Long?, mime: String?, modifier: Modifier = Modifier) {
    if (songId == null) return
    val info = rememberAudioInfo(songId, mime)
    val show = info?.quality == Quality.HIRES
    val badgeScale by animateFloatAsState(
        targetValue = if (show) 1f else 0.6f,
        animationSpec = spring(dampingRatio = 0.6f),
        label = "badgeScale",
    )
    val badgeAlpha by animateFloatAsState(
        targetValue = if (show) 1f else 0f,
        animationSpec = tween(250),
        label = "badgeAlpha",
    )
    if (badgeAlpha <= 0f) return
    Image(
        painter = painterResource(R.drawable.hires_audio),
        contentDescription = "Hi-Res Audio",
        contentScale = ContentScale.Fit,
        modifier = modifier
            .size(BadgeSize)
            .graphicsLayer {
                scaleX = badgeScale
                scaleY = badgeScale
                alpha = badgeAlpha
            },
    )
}

/**
 * Texto de una línea. Se mide sin límite de ancho para conocer su largo real: si no cabe,
 * pausa al inicio, se lee completo, pausa al final, regresa suave al principio y vuelve a empezar.
 */
@Composable
private fun MarqueeText(
    text: String,
    style: TextStyle,
    modifier: Modifier = Modifier,
) {
    val scrollX = remember(text) { Animatable(0f) }
    var viewportPx by remember { mutableIntStateOf(0) }
    var textPx by remember { mutableIntStateOf(0) }

    LaunchedEffect(text, viewportPx, textPx) {
        val overflow = (textPx - viewportPx).toFloat()
        scrollX.snapTo(0f)
        if (overflow <= 0f) return@LaunchedEffect
        val readMs = (overflow * 14).toInt().coerceIn(1400, 9000)
        while (true) {
            delay(1500)                                         // pausa al inicio
            scrollX.animateTo(overflow, tween(durationMillis = readMs, easing = LinearEasing))
            delay(1200)                                         // pausa al final, para leer completo
            scrollX.animateTo(0f, tween(durationMillis = 700))  // regreso suave al principio
            delay(800)
        }
    }

    Box(
        modifier
            .fillMaxWidth()
            .clipToBounds()
            .onSizeChanged { viewportPx = it.width },
    ) {
        BasicText(
            text = text,
            style = style,
            maxLines = 1,
            softWrap = false,
            modifier = Modifier.layout { measurable, constraints ->
                // Medimos el texto completo, sin el límite del ancho visible.
                val p = measurable.measure(Constraints(maxWidth = Constraints.Infinity, maxHeight = constraints.maxHeight))
                textPx = p.width
                val w = if (constraints.hasBoundedWidth) constraints.maxWidth else p.width
                layout(w, p.height) {
                    p.placeRelative(-scrollX.value.roundToInt(), 0)
                }
            },
        )
    }
}
