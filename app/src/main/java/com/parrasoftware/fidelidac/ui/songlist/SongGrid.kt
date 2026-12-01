package com.parrasoftware.fidelidac.ui.songlist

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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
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

@Composable
internal fun SongGridPage(
    tab: ListTab,
    content: TabContent?,
    gridState: LazyGridState,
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
        LazyVerticalGrid(
            columns = GridCells.Adaptive(116.dp),
            state = gridState,
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = 10.dp, end = 10.dp, top = 6.dp, bottom = bottomPadding + navBar + 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(items = content.entries, key = { it.key }, contentType = { "cover" }) { entry ->
                CoverCell(
                    entry = entry,
                    isPlaying = entry.songId != null && entry.songId == playingSongId,
                    onClick = { onEntryClick(entry) },
                )
            }
        }

        if (tab.alphabetical) {
            AlphabetScroller(
                content = content,
                gridState = gridState,
                modifier = Modifier
                    .align(Alignment.CenterEnd)
                    .padding(bottom = bottomPadding),
            )
        }
    }
}

@Composable
private fun CoverCell(entry: GridEntry, isPlaying: Boolean, onClick: () -> Unit) {
    val bg by animateColorAsState(
        targetValue = if (isPlaying) FidelColors.SurfaceHigh else Color.Transparent,
        label = "playingBg",
    )
    Column(
        Modifier
            .pressable(pressedScale = 0.96f, onClick = onClick)
            .clip(RoundedCornerShape(18.dp))
            .background(bg)
            .padding(8.dp)
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .aspectRatio(1f)
                .clip(RoundedCornerShape(12.dp))
                .background(FidelColors.SurfaceHigh)
        ) {
            CoverImage(uri = entry.cover, px = 360, modifier = Modifier.fillMaxSize())

            // HiRes se detecta con el mismo análisis que ya usa tu app; el logo aparece con un pequeño "pop".
            val info = if (entry.songId != null) rememberAudioInfo(entry.songId, entry.mime) else null
            val showBadge = info?.quality == Quality.HIRES
            val badgeScale by animateFloatAsState(
                targetValue = if (showBadge) 1f else 0.6f,
                animationSpec = spring(dampingRatio = 0.6f),
                label = "badgeScale",
            )
            val badgeAlpha by animateFloatAsState(
                targetValue = if (showBadge) 1f else 0f,
                animationSpec = tween(250),
                label = "badgeAlpha",
            )
            if (badgeAlpha > 0f) {
                Image(
                    painter = painterResource(R.drawable.hires_audio_badge),
                    contentDescription = "Hi-Res Audio",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .padding(6.dp)
                        .fillMaxWidth(0.27f)
                        .aspectRatio(1f)
                        .graphicsLayer {
                            scaleX = badgeScale
                            scaleY = badgeScale
                            alpha = badgeAlpha
                        },
                )
            }
        }
        MarqueeText(
            text = entry.title,
            style = TextStyle(color = FidelColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold),
            modifier = Modifier.padding(top = 10.dp, start = 4.dp),
        )
        MarqueeText(
            text = entry.subtitle,
            style = TextStyle(color = FidelColors.TextSecondary, fontSize = 12.sp),
            modifier = Modifier.padding(top = 1.dp, start = 4.dp),
        )
    }
}

/**
 * Texto de una línea. Si no cabe, se desplaza despacio de lado a lado para leerlo completo;
 * si cabe, queda quieto. Usa scroll programático, así que el usuario no lo mueve con el dedo.
 */
@Composable
private fun MarqueeText(text: String, style: TextStyle, modifier: Modifier = Modifier) {
    val scroll = rememberScrollState()
    LaunchedEffect(text) {
        snapshotFlow { scroll.maxValue }
            .distinctUntilChanged()
            .collectLatest { max ->
                scroll.scrollTo(0)
                if (max <= 0) return@collectLatest
                while (true) {
                    delay(1600)
                    scroll.animateScrollTo(
                        max,
                        tween(durationMillis = (max * 14).coerceIn(1400, 9000), easing = LinearEasing),
                    )
                    delay(1200)
                    scroll.scrollTo(0)
                }
            }
    }
    Box(
        modifier
            .fillMaxWidth()
            .clipToBounds()
            .horizontalScroll(scroll, enabled = false),
    ) {
        BasicText(
            text = text,
            style = style,
            maxLines = 1,
            softWrap = false,
        )
    }
}
