package com.parraanimation.parraamp

import android.content.ContentUris
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.StartOffset
import androidx.compose.animation.core.StartOffsetType
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.verticalDrag
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.State
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import androidx.media3.common.MediaItem
import kotlinx.coroutines.CoroutineScope
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.round
import kotlin.math.roundToInt
import kotlin.math.sign

// ============================ Carrusel de casetes (tercer carrusel) ============================

// Proporción del casete de referencia (ancho / alto) y ancho respecto a la pantalla
private const val CAS_RATIO = 1.59f
private const val CAS_WIDTH = 0.86f
// Altura del centro del carrusel respecto a la pantalla
private const val CAS_CENTER = 0.46f
// Cuánto se separa cada casete del siguiente (fracción de su alto)
private const val CAS_PITCH = 0.36f
// Cuánto crece el casete de adelante al respirar
private const val CAS_FRONT_BOOST = 0.04f

// Orden al deslizar: plano -> casetes -> clásico -> plano (0 = plano, 1 = clásico, 2 = casetes)
internal val LEVEL_ORDER = intArrayOf(0, 2, 1)

@Composable
internal fun CassetteStack(
    queue: List<MediaItem>,
    carousel: CarouselState,
    pauseScale: State<Float>,
    playing: Boolean,
    quality: Quality?,
    progress: () -> Float,
    onSettle: (Int) -> Unit,
    onTapFront: () -> Unit,
    scope: CoroutineScope,
    modifier: Modifier
) {
    val n = queue.size
    if (n == 0) return
    val settleU = rememberUpdatedState(onSettle)
    val tapU = rememberUpdatedState(onTapFront)
    val base by remember { derivedStateOf { floor(carousel.pos).toInt() } }
    val frontIdx by remember { derivedStateOf { round(carousel.pos).toInt() } }
    val count = if (n >= 2) 10 else 1
    val first = if (n >= 2) base - 4 else 0
    // Un solo reloj para los carretes: solo se lee al dibujar el casete de adelante mientras suena
    val reelSpin = rememberInfiniteTransition(label = "reelSpin").animateFloat(
        0f, 360f,
        infiniteRepeatable(tween(1800, easing = LinearEasing), RepeatMode.Restart),
        label = "reelAngle"
    )

    Layout(
        modifier = modifier.pointerInput(n) {
            val tracker = VelocityTracker()
            awaitEachGesture {
                val down = awaitFirstDown(requireUnconsumed = false)
                carousel.cancel()
                tracker.resetTracking()
                tracker.addPosition(down.uptimeMillis, down.position)
                val ch = size.width * CAS_WIDTH / CAS_RATIO
                val pitch = ch * CAS_PITCH
                var moved = 0f
                val ok = verticalDrag(down.id) { change ->
                    tracker.addPosition(change.uptimeMillis, change.position)
                    val dy = change.positionChange().y
                    moved += abs(change.positionChange().x) + abs(dy)
                    if (n > 1) carousel.dragBy(-dy / pitch)
                    change.consume()
                }
                if (moved < viewConfiguration.touchSlop) {
                    if (n > 1) {
                        val target = round(carousel.pos)
                        settleU.value(target.toInt())
                        carousel.settle(scope, target, 0f)
                    }
                    val p = down.position
                    val cw = size.width * CAS_WIDTH
                    val cy = size.height * CAS_CENTER
                    if (abs(p.x - size.width / 2f) <= cw / 2f && abs(p.y - cy) <= ch / 2f) tapU.value()
                } else if (n > 1) {
                    val v = if (ok) -tracker.calculateVelocity().y / pitch else 0f
                    val c0 = round(carousel.pos)
                    val target = round(carousel.pos + v * 0.22f).coerceIn(c0 - 6f, c0 + 6f)
                    settleU.value(target.toInt())
                    carousel.settle(scope, target, v)
                }
            }
        },
        content = {
            for (i in first until first + count) {
                key(i) {
                    val item = queue[Math.floorMod(i, n)]
                    CassetteCard(
                        item = item,
                        index = i,
                        isFront = i == frontIdx,
                        carousel = carousel,
                        playing = playing,
                        quality = if (i == frontIdx) quality else null,
                        progress = progress,
                        reelSpin = reelSpin
                    )
                }
            }
        }
    ) { measurables, constraints ->
        val w = constraints.maxWidth
        val h = constraints.maxHeight
        val cw = (w * CAS_WIDTH).roundToInt()
        val ch = (cw / CAS_RATIO).roundToInt()
        val placeables = measurables.map { it.measure(Constraints.fixed(cw, ch)) }
        layout(w, h) {
            val pos = carousel.pos
            val ps = pauseScale.value
            val cy = h * CAS_CENTER
            placeables.forEachIndexed { idx, pl ->
                val p = (first + idx) - pos
                val ap = abs(p)
                if (ap < 4.8f) {
                    // Pila vertical con perspectiva, igual que las portadas
                    val sc = 1f / (1f + 0.16f * ap)
                    val dy = sign(p) * ch * (CAS_PITCH * ap / (1f + 0.15f * ap))
                    val layerAlpha = ((4.8f - ap) / 1.4f).coerceIn(0f, 1f)
                    val front = max(0f, 1f - ap)
                    val k = sc * (1f + CAS_FRONT_BOOST * front) * (1f - (1f - ps) * front)
                    pl.placeWithLayer(
                        (w - cw) / 2,
                        (cy - ch / 2f + dy).roundToInt(),
                        if (ap < 0.5f) 100f else -ap
                    ) {
                        scaleX = k
                        scaleY = k
                        alpha = layerAlpha
                    }
                }
            }
        }
    }
}

@Composable
private fun CassetteCard(
    item: MediaItem,
    index: Int,
    isFront: Boolean,
    carousel: CarouselState,
    playing: Boolean,
    quality: Quality?,
    progress: () -> Float,
    reelSpin: State<Float>
) {
    val uri = item.mediaId.toLongOrNull()?.let { ContentUris.withAppendedId(audioCollection(), it) }
    val art = rememberArt(uri, 800) { abs(index - round(carousel.pos).toInt()) }
    // Levitación y respiración con ritmo propio, como las portadas
    val lev = rememberInfiniteTransition(label = "casLev$index")
    val levY by lev.animateFloat(
        -1f, 1f,
        infiniteRepeatable(
            tween(3100 + index.mod(7) * 290, easing = FastOutSlowInEasing), RepeatMode.Reverse,
            initialStartOffset = StartOffset(index.mod(9) * 370, StartOffsetType.FastForward)
        ),
        label = "casLevY"
    )
    val breath by lev.animateFloat(
        0f, 1f,
        infiniteRepeatable(
            tween(3500 + index.mod(5) * 410, easing = FastOutSlowInEasing), RepeatMode.Reverse,
            initialStartOffset = StartOffset(index.mod(6) * 530, StartOffsetType.FastForward)
        ),
        label = "casBreath"
    )

    Box(
        Modifier.graphicsLayer {
            translationY = levY * 6.dp.toPx()
            val br = 1f + 0.010f * breath
            scaleX = br
            scaleY = br
        }
    ) {
        BoxWithConstraints(Modifier.fillMaxSize().cassetteBody()) {
            val w = maxWidth
            val h = maxHeight
            // Etiqueta: la portada, mostrando su parte superior
            Box(
                Modifier
                    .offset(x = w * 0.063f, y = h * 0.134f)
                    .size(width = w * 0.905f, height = h * 0.555f)
                    .clip(RoundedCornerShape(2.dp))
                    .background(Color(0xFF101013))
            ) {
                if (art != null) {
                    Image(
                        bitmap = art,
                        contentDescription = null,
                        modifier = Modifier.fillMaxSize(),
                        alignment = Alignment.TopCenter,
                        contentScale = ContentScale.Crop
                    )
                }
            }
            CassetteReels(
                isFront = isFront,
                playing = playing,
                progress = progress,
                reelSpin = reelSpin,
                modifier = Modifier.fillMaxSize()
            )
            // Logo de calidad al lado del agujero derecho (solo en el casete que suena)
            if (quality != null && quality != Quality.LOSSY) {
                Image(
                    painter = painterResource(
                        if (quality == Quality.HIRES) R.drawable.hires_audio else R.drawable.cd_quality_logo
                    ),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .offset(x = w * 0.775f, y = h * 0.865f)
                        .size(width = w * 0.15f, height = h * 0.11f)
                )
            }
        }
    }
}

// Cuerpo del casete: plástico negro con degradado, sombra, tornillos, zona de agarre y agujeros.
// Todo se calcula una vez por tamaño (drawWithCache), así no se recalcula en cada cuadro.
private fun Modifier.cassetteBody(): Modifier = drawWithCache {
    val W = size.width
    val H = size.height
    val corner = CornerRadius(W * 0.025f)

    val grip = Path().apply {
        moveTo(W * 0.20f, H * 0.75f)
        lineTo(W * 0.80f, H * 0.75f)
        lineTo(W * 0.85f, H * 0.97f)
        lineTo(W * 0.15f, H * 0.97f)
        close()
    }
    // Estrías de la zona de agarre
    val ridges = Path()
    val cols = 46
    val rows = 9
    val gx0 = W * 0.22f
    val gy0 = H * 0.79f
    val cellW = (W * 0.56f) / cols
    val cellH = (H * 0.15f) / rows
    for (r in 0 until rows) {
        for (c in 0 until cols) {
            val x = gx0 + c * cellW + cellW * 0.22f
            val y = gy0 + r * cellH + cellH * 0.22f
            ridges.addRect(Rect(x, y, x + cellW * 0.56f, y + cellH * 0.56f))
        }
    }
    val holes = listOf(0.27f to 0.92f, 0.36f to 0.92f, 0.63f to 0.92f, 0.73f to 0.92f)
    val screws = listOf(0.04f to 0.035f, 0.96f to 0.035f, 0.04f to 0.955f, 0.96f to 0.955f)

    onDrawBehind {
        // Sombra y cuerpo
        drawRoundRect(Color(0x88000000), Offset(0f, H * 0.03f), Size(W, H), corner)
        drawRoundRect(
            brush = Brush.verticalGradient(
                listOf(Color(0xFF2F2F34), Color(0xFF1A1A1E), Color(0xFF0E0E11)), 0f, H
            ),
            topLeft = Offset.Zero,
            size = Size(W, H),
            cornerRadius = corner
        )
        // Borde de luz del plástico
        drawRoundRect(Color(0x33FFFFFF), Offset.Zero, Size(W, H), corner, Stroke(W * 0.003f))

        // Zona de agarre
        drawPath(grip, Brush.verticalGradient(listOf(Color(0xFF232327), Color(0xFF0C0C0E)), H * 0.75f, H * 0.97f))
        drawPath(ridges, Color(0x663C3C44))

        // Agujeros
        holes.forEach { (fx, fy) ->
            val c = Offset(W * fx, H * fy)
            val r = W * 0.028f
            drawCircle(Color(0xFF020203), r * 1.15f, c)
            drawCircle(Color(0xFF0B0B0D), r, c)
        }

        // Tornillos con ranura
        screws.forEach { (fx, fy) ->
            val c = Offset(W * fx, H * fy)
            val r = W * 0.013f
            drawCircle(Brush.radialGradient(listOf(Color(0xFF9A9AA2), Color(0xFF3A3A40)), c, r), r, c)
            drawLine(
                Color(0xFF1A1A1E),
                Offset(c.x - r * 0.6f, c.y - r * 0.2f),
                Offset(c.x + r * 0.6f, c.y + r * 0.2f),
                W * 0.003f
            )
        }
    }
}

// Ventana translúcida, carretes y cinta. Lee el progreso y el giro solo al dibujar,
// así cambia esta capa sin recomponer la pantalla.
@Composable
private fun CassetteReels(
    isFront: Boolean,
    playing: Boolean,
    progress: () -> Float,
    reelSpin: State<Float>,
    modifier: Modifier
) {
    Canvas(modifier) {
        val W = size.width
        val H = size.height
        // Ventana del casete
        drawRoundRect(
            brush = Brush.verticalGradient(listOf(Color(0x99000000), Color(0xCC121216)), H * 0.361f, H * 0.571f),
            topLeft = Offset(W * 0.196f, H * 0.361f),
            size = Size(W * 0.608f, H * 0.21f),
            cornerRadius = CornerRadius(W * 0.014f)
        )
        drawRoundRect(
            color = Color(0x33FFFFFF),
            topLeft = Offset(W * 0.196f, H * 0.361f),
            size = Size(W * 0.608f, H * 0.21f),
            cornerRadius = CornerRadius(W * 0.014f),
            style = Stroke(W * 0.002f)
        )

        val p = if (isFront) progress().coerceIn(0f, 1f) else 0f
        val ang = if (isFront && playing) reelSpin.value else 0f
        val cy = H * 0.466f
        val lx = W * 0.286f
        val rx = W * 0.709f

        // Cinta visible entre los carretes
        drawRect(Color(0xFF2A1D11), Offset(lx, cy - H * 0.011f), Size(rx - lx, H * 0.022f))
        // Paquetes de cinta: el izquierdo se vacía y el derecho se llena al avanzar
        drawCircle(Color(0xFF17110C), W * (0.052f - 0.020f * p), Offset(lx, cy))
        drawCircle(Color(0xFF17110C), W * (0.032f + 0.020f * p), Offset(rx, cy))
        drawHub(Offset(lx, cy), W * 0.034f, ang)
        drawHub(Offset(rx, cy), W * 0.034f, ang)

        // Brillo del plástico
        drawRect(
            Brush.linearGradient(listOf(Color(0x12FFFFFF), Color.Transparent), Offset.Zero, Offset(W * 0.7f, H * 0.7f))
        )
    }
}

// Carrete: aro blanco, interior oscuro y seis dientes que giran con la cinta
private fun DrawScope.drawHub(c: Offset, r: Float, angle: Float) {
    drawCircle(Brush.radialGradient(listOf(Color(0xFFF2F2F5), Color(0xFFA9A9B2)), c, r), r, c)
    drawCircle(Color(0xFF060607), r * 0.62f, c)
    for (k in 0 until 6) {
        rotate(degrees = angle + k * 60f, pivot = c) {
            drawRect(Color(0xFFE2E2E7), Offset(c.x - r * 0.09f, c.y - r * 0.62f), Size(r * 0.18f, r * 0.28f))
        }
    }
}
