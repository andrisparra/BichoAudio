package com.parraanimation.parraamp

import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.max
import kotlin.math.min
import kotlin.math.roundToInt
import kotlin.math.sqrt

// Medidas de la imagen base (cassette_base.jpg) y de sus piezas, en píxeles de esa imagen
private const val CW = 1568f
private const val CH = 2354f

private const val HUB_X = 740f
private const val HUB_TOP_Y = 690f
private const val HUB_BOTTOM_Y = 1670f

// Ventana de cristal donde se ve la cinta
private const val WX0 = 602f
private const val WX1 = 880f
private const val WY0 = 910f
private const val WY1 = 1444f

private const val TAPE_MIN_R = 135f   // cinta casi vacía: apenas rodea el cubo
private const val TAPE_MAX_R = 470f   // cinta llena
private const val SPIN_DEG_PER_SEC = 330f
private const val SPIN_REF_R = 346f   // radio medio: ahí gira a 330°/s; más chico gira más rápido

private val TickYs = floatArrayOf(938f, 996f, 1056f, 1116f, 1176f, 1236f, 1296f, 1356f, 1412f)

private val LabelInk = Color(0xFF1B1B1D)

/** La cinta es la misma cantidad siempre: lo que pierde un carrete lo gana el otro. */
private fun tapeRadiusLeft(p: Float): Float =
    sqrt(TAPE_MIN_R * TAPE_MIN_R + (TAPE_MAX_R * TAPE_MAX_R - TAPE_MIN_R * TAPE_MIN_R) * (1f - p))

private fun tapeRadiusRight(p: Float): Float =
    sqrt(TAPE_MIN_R * TAPE_MIN_R + (TAPE_MAX_R * TAPE_MAX_R - TAPE_MIN_R * TAPE_MIN_R) * p)

private class CassetteAnim {
    var ready = false
    var progress = 0f
    var angLeft = 0f
    var angRight = 0f
}

/**
 * Pantalla del casete: es la canción que suena, hecha casete. Muestra título, artista, álbum, el logo y la calidad.
 * La cinta de adentro se acaba de verdad: el carrete izquierdo se vacía y el derecho se llena con el avance de la canción.
 * El casete mantiene su proporción (no se estira) y nunca se agranda más allá de su tamaño original.
 */
@Composable
fun CassettePage(
    title: String,
    artist: String,
    album: String,
    quality: String,
    position: () -> Long,
    duration: () -> Long,
    isPlaying: Boolean,
    modifier: Modifier = Modifier,
) {
    val ctx = LocalContext.current
    val density = LocalDensity.current
    val textMeasurer = rememberTextMeasurer()
    val logo = painterResource(R.drawable.fidelidac_logo)

    // La imagen se decodifica fuera del hilo principal para que abrir la página no trabe
    val base by produceState<ImageBitmap?>(null) {
        value = withContext(Dispatchers.IO) {
            val o = BitmapFactory.Options().apply { inScaled = false }
            BitmapFactory.decodeResource(ctx.resources, R.drawable.cassette_base, o)?.asImageBitmap()
        }
    }
    val fade by animateFloatAsState(if (base != null) 1f else 0f, tween(360), label = "cassetteFade")

    val playing = rememberUpdatedState(isPlaying)
    val positionNow = rememberUpdatedState(position)
    val durationNow = rememberUpdatedState(duration)
    val anim = remember { CassetteAnim() }
    var tick by remember { mutableLongStateOf(0L) }

    // Un cuadro por cada cuadro de pantalla mientras algo se mueve; en reposo casi no gasta nada
    LaunchedEffect(Unit) {
        var last = 0L
        while (true) {
            val dur = durationNow.value().coerceAtLeast(1L)
            val target = (positionNow.value().toFloat() / dur).coerceIn(0f, 1f)
            if (!anim.ready) {
                anim.progress = target
                anim.ready = true
                tick = 1L
            }
            val moving = playing.value || abs(target - anim.progress) > 0.0004f
            if (!moving) {
                last = 0L
                delay(120)
                continue
            }
            val now = withFrameNanos { it }
            val dt = if (last == 0L) 1f / 60f else ((now - last) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            last = now
            anim.progress += (target - anim.progress) * (1f - exp(-dt * 6f)) // al saltar en la barra, la cinta corre suave
            if (playing.value) {
                val p = anim.progress
                anim.angLeft = (anim.angLeft - SPIN_DEG_PER_SEC * SPIN_REF_R / tapeRadiusLeft(p) * dt) % 360f
                anim.angRight = (anim.angRight - SPIN_DEG_PER_SEC * SPIN_REF_R / tapeRadiusRight(p) * dt) % 360f
            }
            tick = now
        }
    }

    BoxWithConstraints(modifier, contentAlignment = Alignment.Center) {
        val fit = min(1f, min(constraints.maxWidth / CW, constraints.maxHeight / CH))
        val wDp = with(density) { (CW * fit).toDp() }
        val hDp = with(density) { (CH * fit).toDp() }
        Canvas(Modifier.size(wDp, hDp).graphicsLayer { alpha = fade }) {
            @Suppress("UNUSED_VARIABLE") val redraw = tick // leerlo aquí redibuja solo esta capa
            val bmp = base ?: return@Canvas
            drawImage(
                bmp,
                dstSize = IntSize(size.width.roundToInt(), size.height.roundToInt()),
                filterQuality = FilterQuality.High
            )
            withTransform({ scale(fit, fit, Offset.Zero) }) {
                drawTapeWindow(anim)
                drawHub(HUB_X, HUB_TOP_Y, anim.angLeft)
                drawHub(HUB_X, HUB_BOTTOM_Y, anim.angRight)
                drawLabel(textMeasurer, logo, title, artist, album, quality)
            }
        }
    }
}

/** El casete dentro de una pantalla negra AMOLED, como un proyector. Los toques no pasan a lo que hay detrás. */
@Composable
fun CassetteOverlay(
    state: PlayerState,
    title: String,
    artist: String,
    album: String,
    quality: String,
    modifier: Modifier = Modifier,
) {
    Box(
        modifier
            .fillMaxSize()
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { } }
    ) {
        CassettePage(
            title = title,
            artist = artist,
            album = album,
            quality = quality,
            position = { state.positionMs },
            duration = { state.durationMs },
            isPlaying = state.isPlaying,
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .fillMaxWidth()
                .fillMaxHeight(0.78f)
                .padding(horizontal = 16.dp)
        )
    }
}

// ------------------------------- Dibujo -------------------------------

private fun DrawScope.drawTapeWindow(anim: CassetteAnim) {
    val p = anim.progress
    clipRect(WX0, WY0, WX1, WY1) {
        drawTapePack(HUB_X, HUB_TOP_Y, tapeRadiusLeft(p), anim.angLeft)
        drawTapePack(HUB_X, HUB_BOTTOM_Y, tapeRadiusRight(p), anim.angRight)

        // Sombra interior: la cinta se ve hundida detrás del cristal
        val sh = 46f
        drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = 0.55f), Color.Transparent), startY = WY0, endY = WY0 + sh),
            Offset(WX0, WY0), Size(WX1 - WX0, sh))
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.55f)), startY = WY1 - sh, endY = WY1),
            Offset(WX0, WY1 - sh), Size(WX1 - WX0, sh))
        drawRect(Brush.horizontalGradient(listOf(Color.Black.copy(alpha = 0.45f), Color.Transparent), startX = WX0, endX = WX0 + 34f),
            Offset(WX0, WY0), Size(34f, WY1 - WY0))
        drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.45f)), startX = WX1 - 34f, endX = WX1),
            Offset(WX1 - 34f, WY0), Size(34f, WY1 - WY0))

        // Marcas de la ventana (van por encima de la cinta, como en un casete de verdad)
        for ((i, y) in TickYs.withIndex()) {
            val w = if (i == 4) 88f else 47f
            val tl = Offset(738f - w / 2f, y - 5.5f)
            drawRoundRect(Color(0xFF8E8E93).copy(alpha = 0.50f), tl, Size(w, 11f), CornerRadius(5.5f))
            drawRoundRect(Color(0xFFE6E6E8).copy(alpha = 0.85f), tl, Size(w, 11f), CornerRadius(5.5f), style = Stroke(2.5f))
        }

        // Reflejo del cristal
        drawRect(
            Brush.linearGradient(
                listOf(Color.White.copy(alpha = 0.08f), Color.Transparent, Color.White.copy(alpha = 0.04f)),
                start = Offset(WX0, WY0), end = Offset(WX1, WY1)
            ),
            Offset(WX0, WY0), Size(WX1 - WX0, WY1 - WY0)
        )
    }
}

private fun DrawScope.drawTapePack(cx: Float, cy: Float, r: Float, spin: Float) {
    val c = Offset(cx, cy)
    val body = Brush.horizontalGradient(
        0f to Color(0xFF2B2220), 0.35f to Color(0xFF6A5A55), 0.62f to Color(0xFF3A2F2C), 1f to Color(0xFF1E1816),
        startX = WX0, endX = WX1
    )
    drawCircle(body, r, c)
    // Capas de cinta enrollada
    var rr = TAPE_MIN_R + 6f
    var i = 0
    while (rr < r) {
        drawCircle(Color.Black.copy(alpha = if (i % 2 == 0) 0.16f else 0.05f), rr, c, style = Stroke(1.6f))
        rr += 9f
        i++
    }
    // Borde brillante y un destello que gira con el carrete (se nota que la cinta se mueve)
    drawCircle(Color.White.copy(alpha = 0.16f), r - 1.5f, c, style = Stroke(3f))
    val ar = r - 8f
    drawArc(
        Color.White.copy(alpha = 0.10f), spin, 34f, false,
        topLeft = Offset(cx - ar, cy - ar), size = Size(ar * 2, ar * 2), style = Stroke(10f)
    )
}

private fun DrawScope.drawHub(cx: Float, cy: Float, angle: Float) {
    val c = Offset(cx, cy)
    drawCircle(Color(0xFFDCDCD6), 123f, c, style = Stroke(15f))
    drawCircle(Color.White.copy(alpha = 0.35f), 127f, c, style = Stroke(3f))
    for (k in 0 until 6) {
        rotate(angle + k * 60f, pivot = c) {
            val tl = Offset(cx - 18f, cy - 117f)
            drawRoundRect(Color(0xFFE4E4DE), tl, Size(36f, 44f), CornerRadius(5f))
            drawRoundRect(Color(0xFF9A9A94).copy(alpha = 0.5f), tl, Size(36f, 44f), CornerRadius(5f), style = Stroke(2f))
        }
    }
}

private fun DrawScope.drawLabel(
    tm: TextMeasurer,
    logo: Painter,
    title: String,
    artist: String,
    album: String,
    quality: String,
) {
    val cy = 1178f // centro de la etiqueta (el texto va centrado)
    rotatedText(tm, title, 232f, cy, 118f, FontWeight.Medium, LabelInk, 1750f)
    rotatedText(tm, artist, 347f, cy, 104f, FontWeight.Medium, LabelInk, 1750f)
    rotatedText(tm, album, 462f, cy, 64f, FontWeight.Normal, LabelInk, 1750f)
    rotatedText(tm, quality, 1035f, cy, 62f, FontWeight.Medium, Color(0xFF2B2B2D), 1500f)

    // Logo de fideliDAC sobre la franja azul (acostado, igual que el texto)
    val lw = 240f
    val lh = lw * 541f / 1023f
    val lcx = 755f
    val lcy = 2030f
    rotate(-90f, pivot = Offset(lcx, lcy)) {
        translate(lcx - lw / 2f, lcy - lh / 2f) {
            with(logo) { draw(Size(lw, lh)) }
        }
    }
}

/** Texto acostado (se lee de abajo hacia arriba, como en el casete). Si no cabe, se achica y al final lleva puntos suspensivos. */
private fun DrawScope.rotatedText(
    tm: TextMeasurer,
    text: String,
    cx: Float,
    cy: Float,
    sizePx: Float,
    weight: FontWeight,
    color: Color,
    maxLen: Float,
) {
    if (text.isBlank()) return
    fun style(px: Float) = TextStyle(color = color, fontSize = px.toSp(), fontWeight = weight)
    var px = sizePx
    var layout = tm.measure(text, style(px), softWrap = false, maxLines = 1)
    if (layout.size.width > maxLen) {
        px = max(sizePx * 0.62f, px * maxLen / layout.size.width)
        layout = tm.measure(
            text, style(px), overflow = TextOverflow.Ellipsis, softWrap = false, maxLines = 1,
            constraints = Constraints(maxWidth = maxLen.toInt())
        )
    }
    rotate(-90f, pivot = Offset(cx, cy)) {
        drawText(layout, topLeft = Offset(cx - layout.size.width / 2f, cy - layout.size.height / 2f))
    }
}
