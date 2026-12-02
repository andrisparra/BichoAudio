package com.parrasoftware.fidelidac.ui.songlist

import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.layout.offset
import androidx.compose.ui.unit.IntOffset
import kotlin.math.roundToInt
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.parraanimation.parraamp.Quality
import com.parraanimation.parraamp.R
import com.parraanimation.parraamp.quality
import com.parraanimation.parraamp.rememberAudioInfo
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.distinctUntilChanged

private val RowCover = 46.dp
private val BadgeWidth = 72.dp
private val BadgeHeight = 43.dp

/** Lista vertical: portada a la izquierda, título y artista, y el logo Hi-Res solo si la canción lo es. */
@Composable
internal fun SongListPage(
    tab: ListTab,
    content: TabContent?,
    listState: LazyListState,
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
                style = TextStyle(color = FidelColors.TextSecondary, fontSize = 16.sp),
                modifier = Modifier.align(Alignment.Center),
            )
            return@Box
        }

        val navBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
        LazyColumn(
            state = listState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(
                start = 8.dp,
                end = 26.dp, // espacio para el índice alfabético
                top = 4.dp,
                bottom = bottomPadding + navBar + 12.dp,
            ),
        ) {
            items(items = content.entries, key = { it.key }, contentType = { "row" }) { entry ->
                SongRow(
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
private fun SongRow(entry: GridEntry, isPlaying: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(
        targetValue = if (isPlaying) FidelColors.PlayingRow else Color.Transparent,
        label = "rowBg",
    )
    Row(
        Modifier
            .fillMaxWidth()
            .pressable(pressedScale = 0.98f, onClick = onClick)
            .clip(RoundedCornerShape(12.dp))
            .background(bg)
            .padding(horizontal = 8.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        CoverImage(
            uri = entry.cover,
            px = 180,
            modifier = Modifier
                .size(RowCover)
                .clip(RoundedCornerShape(8.dp))
                .background(FidelColors.SurfaceHigh),
        )
        Column(Modifier.weight(1f).padding(start = 12.dp)) {
            MarqueeText(
                text = entry.title,
                style = TextStyle(color = FidelColors.TextPrimary, fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
            )
            MarqueeText(
                text = entry.subtitle,
                style = TextStyle(color = FidelColors.TextSecondary, fontSize = 13.sp),
                modifier = Modifier.padding(top = 2.dp),
            )
        }
        HiResBadge(songId = entry.songId, mime = entry.mime)
    }
}

/** Logo Hi-Res a la derecha; solo aparece si la canción es HiRes. Los grupos (artista, álbum...) no lo muestran. */
@Composable
private fun HiResBadge(songId: Long?, mime: String?) {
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
        modifier = Modifier
            .padding(start = 8.dp)
            .size(width = BadgeWidth, height = BadgeHeight)
            .graphicsLayer {
                scaleX = badgeScale
                scaleY = badgeScale
                alpha = badgeAlpha
            },
    )
}

/**
 * Texto de una línea. Si no cabe: pausa al inicio, se lee completo, pausa al final,
 * regresa suave al principio y vuelve a empezar, en bucle. Si cabe, queda quieto.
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
        val readMs = (overflow * 14).roundToInt().coerceIn(1400, 9000)
        while (true) {
            delay(1500)                                   // pausa al inicio
            scrollX.animateTo(overflow, tween(durationMillis = readMs, easing = LinearEasing))
            delay(1200)                                   // pausa al final, para leer completo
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
            onTextLayout = { textPx = it.size.width },
            modifier = Modifier.offset { IntOffset(-scrollX.value.roundToInt(), 0) },
        )
    }
}
