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
import com.parrasoftware.bichoaudio.ui.songlist.SongListScreen
import com.parrasoftware.bichoaudio.ui.songlist.UiSong
import com.parrasoftware.bichoaudio.ui.songlist.rememberSongListState
import com.parrasoftware.bichoaudio.ui.songlist.songsInGroup

@Composable
internal fun SlimProgressBar(state: PlayerState) {
    val bichoImg = ImageBitmap.imageResource(LocalContext.current.resources, R.drawable.bicho_caminando_1)
    val bichoImg2 = ImageBitmap.imageResource(LocalContext.current.resources, R.drawable.bicho_caminando_2)
    var livePos by remember { mutableLongStateOf(state.positionMs) }
    LaunchedEffect(Unit) {
        while (true) {
            withFrameNanos { }
            livePos = state.positionMs
        }
    }
    var drag by remember { mutableStateOf<Float?>(null) }
    val dur = state.durationMs.coerceAtLeast(1L)
    val elapsed by remember(dur) {
        derivedStateOf {
            val f = (drag ?: (livePos.toFloat() / dur)).coerceIn(0f, 1f)
            fmt((f * dur).toLong())
        }
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = 28.dp)) {
        Box(
            Modifier.fillMaxWidth().height(22.dp)
                .pointerInput(Unit) {
                    val inset = 8.dp.toPx()
                    detectTapGestures { o ->
                        state.seekToFraction(((o.x - inset) / (size.width - 2 * inset)).coerceIn(0f, 1f))
                    }
                }
                .pointerInput(Unit) {
                    val inset = 8.dp.toPx()
                    var last = 0f
                    detectHorizontalDragGestures(
                        onDragStart = { o ->
                            last = ((o.x - inset) / (size.width - 2 * inset)).coerceIn(0f, 1f)
                            drag = last
                        },
                        onDragEnd = { state.seekToFraction(last); drag = null },
                        onDragCancel = { drag = null },
                        onHorizontalDrag = { change, _ ->
                            last = ((change.position.x - inset) / (size.width - 2 * inset)).coerceIn(0f, 1f)
                            drag = last
                        }
                    )
                }
        ) {
            Canvas(Modifier.fillMaxSize()) {
                val f = (drag ?: (livePos.toFloat() / dur)).coerceIn(0f, 1f)
                val inset = 8.dp.toPx()
                val trackH = 8.dp.toPx()
                val r = trackH / 2f
                val left = inset
                val width = size.width - 2 * inset
                val y = size.height / 2f
                // Barra estilo imagen: pista gris, parte reproducida blanca, bolita blanca y el bicho encima
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.30f),
                    topLeft = Offset(left, y - r),
                    size = androidx.compose.ui.geometry.Size(width, trackH),
                    cornerRadius = CornerRadius(r, r)
                )
                val kx = left + f * width
                drawRoundRect(
                    color = Color.White.copy(alpha = 0.45f),
                    topLeft = Offset(left, y - r),
                    size = androidx.compose.ui.geometry.Size(max(kx - left, trackH), trackH),
                    cornerRadius = CornerRadius(r, r)
                )
                // Bicho caminando sobre la bolita blanca
                val tam = 26.dp.toPx()
                drawImage(
                    image = if ((livePos / 350L) % 2L == 0L) bichoImg else bichoImg2,
                    dstOffset = androidx.compose.ui.unit.IntOffset((kx - tam / 2f).toInt(), (y - tam / 2f).toInt()),
                    dstSize = androidx.compose.ui.unit.IntSize(tam.toInt(), tam.toInt())
                )
            }
        }
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(
                elapsed, color = Color.White.copy(alpha = 0.92f), fontSize = 13.sp,
                fontWeight = FontWeight.Medium, modifier = Modifier.weight(1f)
            )
            Text(
                fmt(state.durationMs), color = Color.White.copy(alpha = 0.92f), fontSize = 13.sp,
                fontWeight = FontWeight.Medium, textAlign = TextAlign.End, modifier = Modifier.weight(1f)
            )
        }
    }
}


// Fila de botones bajo la barra de progreso: buscar, ecualizador, DAC, visualizador, información, repetir y aleatorio
@Composable
internal fun PlayerIconRow(
    browseOn: Boolean,
    vizOn: Boolean,
    eqOn: Boolean,
    shuffle: Boolean,
    repeatMode: Int,
    onSearch: () -> Unit,
    onEqualizer: () -> Unit,
    onViz: () -> Unit,
    onVizLong: () -> Unit,
    onRepeat: () -> Unit,
    onShuffle: () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 4.dp),
        horizontalArrangement = Arrangement.SpaceEvenly,
        verticalAlignment = Alignment.CenterVertically
    ) {
        PremiumIcon(R.drawable.ic_player_search, browseOn, onSearch)
        PremiumIcon(R.drawable.ic_player_viz, false, onViz, onLong = onVizLong, press = false)
        PremiumIcon(R.drawable.ic_player_eq, eqOn, onEqualizer)
        PremiumIcon(R.drawable.ic_player_repeat, repeatMode != androidx.media3.common.Player.REPEAT_MODE_OFF, onRepeat, badge = if (repeatMode == androidx.media3.common.Player.REPEAT_MODE_ONE) "1" else null)
        PremiumIcon(R.drawable.ic_player_shuffle, shuffle, onShuffle)
    }
}

// Botón con animación Premium: se hunde al tocar con rebote, y se ilumina en dorado cuando está activo
@Composable
private fun PremiumIcon(res: Int, active: Boolean, onClick: () -> Unit, onLong: (() -> Unit)? = null, badge: String? = null, press: Boolean = true) {
    var pressed by remember { mutableStateOf(false) }
    val scale by animateFloatAsState(
        if (pressed) 0.82f else 1f,
        spring(dampingRatio = 0.45f, stiffness = 420f),
        label = "iconScale"
    )
    val activeT by animateFloatAsState(
        if (active) 1f else 0f,
        tween(360, easing = FastOutSlowInEasing),
        label = "iconActive"
    )
    val tint = lerp(Color.White, Color(0xFFFFD54F), activeT)
    Box(
        Modifier.size(48.dp)
            .graphicsLayer { scaleX = scale; scaleY = scale; alpha = 0.55f + 0.45f * activeT }
            .pointerInput(res) {
                detectTapGestures(
                    onPress = {
                        if (press) pressed = true
                        tryAwaitRelease()
                        pressed = false
                    },
                    onTap = { onClick() },
                    onLongPress = { onLong?.invoke() }
                )
            },
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(res),
            contentDescription = null,
            colorFilter = ColorFilter.tint(tint),
            modifier = Modifier.size(30.dp)
        )
        if (badge != null) Text(badge, color = tint, fontSize = 11.sp, fontWeight = FontWeight.Bold)
    }
}

// Estados del visualizador sin visualizador: se saltan al presionar el botón
internal fun sinVisualizador(st: SpectrumStyle): Boolean =
    st == SpectrumStyle.OFF


// Subir controles: fila de calidad con el logo Hi-Res dorado al lado del texto
@Composable
internal fun QualityRow(info: InfoState, hiRes: Boolean) {
    Row(
        Modifier.fillMaxWidth().padding(horizontal = 28.dp),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (hiRes) {
            Image(
                painter = painterResource(R.drawable.hires_logo_gold),
                contentDescription = null,
                modifier = Modifier.height(26.dp)
            )
            Spacer(Modifier.width(10.dp))
        } else if (info.kind == InfoKind.SILVER) {
            Image(painter = painterResource(R.drawable.lossless_logo), contentDescription = null, modifier = Modifier.height(26.dp))
            Spacer(Modifier.width(10.dp))
        }
        QualityInfo(info)
    }
}
