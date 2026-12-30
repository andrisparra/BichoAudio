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

internal fun coverFrac(t: Float): Float = 0.79f - 0.07f * t

// Cuánto se acerca a la cámara la portada que suena
internal const val FRONT_BOOST = 0.06f

// Fondo: la portada que suena, reducida y muy suavizada, ocupando toda la pantalla.
// Al cambiar de canción, el fondo nuevo entra con un fundido lento y un leve acercamiento.
@Composable
internal fun CoverBackdrop(art: ImageBitmap?, modifier: Modifier = Modifier) {
    var shown by remember { mutableStateOf<ImageBitmap?>(null) }
    LaunchedEffect(art) {
        if (art != null) {
            // Solo cambia cuando el fondo de la portada nueva ya está listo (nunca parpadea a negro)
            shown = withContext(Dispatchers.Default) { blurredBackdrop(art) }
        } else {
            delay(700)
            shown = null
        }
    }
    Box(modifier) {
        AnimatedContent(
            targetState = shown,
            modifier = Modifier.fillMaxSize(),
            transitionSpec = {
                (fadeIn(tween(1000, easing = FastOutSlowInEasing)) +
                    scaleIn(initialScale = 1.08f, animationSpec = tween(1400, easing = FastOutSlowInEasing))) togetherWith
                    fadeOut(tween(1000, easing = FastOutSlowInEasing))
            },
            label = "coverBackdrop"
        ) { bmp ->
            if (bmp != null) {
                Image(bmp, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.Medium)
            } else {
                Box(Modifier.fillMaxSize().background(Color(0xFF101012)))
            }
        }
        // Oscurece un poco todo el fondo y más hacia abajo, para que los controles siempre se lean
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Black.copy(alpha = 0.14f),
                    0.55f to Color.Black.copy(alpha = 0.20f),
                    1f to Color.Black.copy(alpha = 0.45f)
                )
            )
        )
    }
}

// Reduce la portada a unos 48 px y la suaviza con tres pasadas de desenfoque: queda un fondo muy desenfocado
// y casi gratis de dibujar (funciona igual en cualquier versión de Android).
private fun blurredBackdrop(src: ImageBitmap): ImageBitmap {
    return runCatching {
        var bmp: Bitmap = src.asAndroidBitmap()
        if (bmp.config == Bitmap.Config.HARDWARE) bmp = bmp.copy(Bitmap.Config.ARGB_8888, false)
        var w = bmp.width
        var h = bmp.height
        while (w > 96 && h > 96) {
            w /= 2
            h /= 2
            bmp = Bitmap.createScaledBitmap(bmp, w, h, true)
        }
        val tiny = Bitmap.createScaledBitmap(bmp, 48, 48, true)
        val px = IntArray(48 * 48)
        tiny.getPixels(px, 0, 48, 0, 0, 48, 48)
        repeat(3) { boxBlur(px, 48, 48, 3) }
        val out = Bitmap.createBitmap(48, 48, Bitmap.Config.ARGB_8888)
        out.setPixels(px, 0, 48, 0, 0, 48, 48)
        out.asImageBitmap()
    }.getOrDefault(src)
}

private fun boxBlur(px: IntArray, w: Int, h: Int, r: Int) {
    val tmp = IntArray(px.size)
    // Horizontal
    for (y in 0 until h) {
        for (x in 0 until w) {
            var a = 0; var rr = 0; var g = 0; var b = 0; var c = 0
            for (k in -r..r) {
                val xx = (x + k).coerceIn(0, w - 1)
                val v = px[y * w + xx]
                a += v ushr 24; rr += (v shr 16) and 255; g += (v shr 8) and 255; b += v and 255; c++
            }
            tmp[y * w + x] = ((a / c) shl 24) or ((rr / c) shl 16) or ((g / c) shl 8) or (b / c)
        }
    }
    // Vertical
    for (y in 0 until h) {
        for (x in 0 until w) {
            var a = 0; var rr = 0; var g = 0; var b = 0; var c = 0
            for (k in -r..r) {
                val yy = (y + k).coerceIn(0, h - 1)
                val v = tmp[yy * w + x]
                a += v ushr 24; rr += (v shr 16) and 255; g += (v shr 8) and 255; b += v and 255; c++
            }
            px[y * w + x] = ((a / c) shl 24) or ((rr / c) shl 16) or ((g / c) shl 8) or (b / c)
        }
    }
}
