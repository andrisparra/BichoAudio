package com.parrasoftware.fidelidac.ui.songlist

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.ImageRequest

/** Minireproductor: solo existe (con animación) cuando hay una canción en reproducción. */
@Composable
fun MiniPlayer(
    nowPlaying: NowPlayingUi?,
    progress: () -> Float,
    onClick: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    modifier: Modifier = Modifier,
) {
    // Conserva la última canción para que la animación de salida no se quede vacía.
    var last by remember { mutableStateOf(nowPlaying) }
    LaunchedEffect(nowPlaying) { if (nowPlaying != null) last = nowPlaying }
    val item = nowPlaying ?: last

    AnimatedVisibility(
        visible = nowPlaying != null,
        modifier = modifier,
        enter = slideInVertically(spring(dampingRatio = 0.8f, stiffness = Spring.StiffnessMediumLow)) { it } + fadeIn(tween(200)),
        exit = slideOutVertically(tween(240)) { it } + fadeOut(tween(180)),
    ) {
        if (item == null) return@AnimatedVisibility
        val shape = RoundedCornerShape(22.dp)
        Box(
            Modifier
                .fillMaxWidth()
                .height(66.dp)
                .pressable(pressedScale = 0.985f, onClick = onClick)
                .clip(shape)
                .background(FidelColors.Surface)
                .border(1.dp, Color(0x22FFFFFF), shape)
        ) {
            Row(
                Modifier.fillMaxSize().padding(start = 9.dp, end = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                // Cambia de canción con fundido; pausar/reanudar NO dispara la animación.
                AnimatedContent(
                    targetState = item.copy(isPlaying = false),
                    modifier = Modifier.weight(1f),
                    transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(140)) },
                    label = "miniSong",
                ) { song -> SongInfo(song) }

                PlayPauseButton(isPlaying = item.isPlaying, onClick = onPlayPause)
                NextButton(onClick = onNext)
            }
            // Progreso: se lee en la fase de dibujo, cero recomposiciones por tick.
            Box(
                Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 18.dp)
                    .fillMaxWidth()
                    .height(2.dp)
                    .drawBehind {
                        drawRoundRect(Color(0x33FFFFFF), size = size, cornerRadius = CornerRadius(size.height))
                        drawRoundRect(
                            FidelColors.Gold,
                            size = Size(size.width * progress().coerceIn(0f, 1f), size.height),
                            cornerRadius = CornerRadius(size.height),
                        )
                    }
            )
        }
    }
}

@Composable
private fun SongInfo(song: NowPlayingUi) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        val context = LocalContext.current
        val request = remember(song.cover) {
            ImageRequest.Builder(context).data(song.cover).size(160).crossfade(150).build()
        }
        AsyncImage(
            model = request,
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.size(48.dp).clip(RoundedCornerShape(10.dp)).background(FidelColors.SurfaceHigh),
        )
        Column(Modifier.padding(start = 12.dp)) {
            BasicText(
                text = song.title,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(color = FidelColors.TextPrimary, fontSize = 15.sp, fontWeight = FontWeight.Bold),
            )
            BasicText(
                text = song.artist,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                style = TextStyle(color = FidelColors.TextSecondary, fontSize = 12.sp),
            )
        }
    }
}

@Composable
private fun PlayPauseButton(isPlaying: Boolean, onClick: () -> Unit) {
    val morph by animateFloatAsState(if (isPlaying) 1f else 0f, tween(220), label = "playPause")
    Box(Modifier.size(46.dp).pressable(0.88f, onClick), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(26.dp)) {
            val w = size.width
            val h = size.height
            val m = morph
            // Play (se desvanece al pasar a pausa)
            val play = Path().apply {
                moveTo(w * .26f, h * .14f); lineTo(w * .86f, h * .5f); lineTo(w * .26f, h * .86f); close()
            }
            drawPath(play, Color.White.copy(alpha = 1f - m))
            // Pausa
            val bar = CornerRadius(w * .06f)
            drawRoundRect(Color.White.copy(alpha = m), Offset(w * .22f, h * .15f), Size(w * .2f, h * .7f), bar)
            drawRoundRect(Color.White.copy(alpha = m), Offset(w * .58f, h * .15f), Size(w * .2f, h * .7f), bar)
        }
    }
}

@Composable
private fun NextButton(onClick: () -> Unit) {
    Box(Modifier.size(46.dp).pressable(0.88f, onClick), contentAlignment = Alignment.Center) {
        Canvas(Modifier.size(24.dp)) {
            val w = size.width
            val h = size.height
            val tri = Path().apply {
                moveTo(w * .12f, h * .16f); lineTo(w * .68f, h * .5f); lineTo(w * .12f, h * .84f); close()
            }
            drawPath(tri, Color.White)
            drawRoundRect(Color.White, Offset(w * .76f, h * .16f), Size(w * .12f, h * .68f), CornerRadius(w * .05f))
        }
    }
}
