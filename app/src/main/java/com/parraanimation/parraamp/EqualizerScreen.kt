package com.parraanimation.parraamp

import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.spring
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.awaitHorizontalTouchSlopOrCancellation
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicText
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin


// ------------------------------- Luces que laten con la música -------------------------------

/** Niveles suavizados de las 40 bandas del analizador. Se actualizan en cada cuadro de pantalla (60-120 Hz). */
private class LiveLevels {
    val bars = FloatArray(SpectrumTap.BANDS)
    var tick by mutableLongStateOf(0L)
    var slow = 0f

    fun avg(from: Int, to: Int): Float {
        val n = bars.size
        val a = from.coerceIn(0, n - 1)
        val z = to.coerceIn(a, n - 1)
        var s = 0f
        for (i in a..z) s += bars[i]
        return s / (z - a + 1)
    }

    fun overall() = avg(0, bars.size - 1)
}

@Composable
private fun rememberLiveLevels(isPlaying: Boolean): LiveLevels {
    val lv = remember { LiveLevels() }
    LaunchedEffect(isPlaying) {
        val raw = FloatArray(SpectrumTap.BANDS)
        var last = 0L
        while (true) {
            val now = withFrameNanos { it }
            val dt = if (last == 0L) 1f / 60f else ((now - last) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            last = now
            SpectrumTap.heartbeat()
            val has = isPlaying && SpectrumTap.sample(raw, true)
            if (!has) java.util.Arrays.fill(raw, 0f)
            val attack = 1f - exp(-dt * 30f)
            val release = 1f - exp(-dt * 7f)
            var energy = 0f
            for (i in raw.indices) {
                val b = lv.bars[i]
                lv.bars[i] = b + (raw[i] - b) * (if (raw[i] > b) attack else release)
                energy += lv.bars[i]
            }
            lv.slow += (lv.overall() - lv.slow) * (1f - exp(-dt * 2.5f)) // la reverb "respira" más lento
            lv.tick = now
            if (!isPlaying && energy < 0.01f && lv.slow < 0.01f) break
        }
    }
    return lv
}

/** Banda del analizador (0-39) que corresponde a una frecuencia en Hz. */
private fun bandOf(freq: Float): Int =
    ((ln(freq / 32f) / ln(500f)) * SpectrumTap.BANDS - 0.5f).roundToInt().coerceIn(0, SpectrumTap.BANDS - 1)

private fun glow(x: Float) = (x * 1.3f).coerceIn(0f, 1f)

// ------------------------------- Página del ecualizador (a la derecha de "reproduciendo") -------------------------------

/**
 * El ecualizador es una página a pantalla completa colocada a la DERECHA de la pantalla actual.
 * [progress]: 0 = cerrado, 1 = abierto. Al deslizar, la pantalla de atrás se va a la izquierda y el
 * ecualizador entra por la derecha, pegados como páginas de un libro. Al soltar, termina solo con un resorte.
 */
@Stable
class EqualizerDrawer(private val scope: CoroutineScope) {
    var progress by mutableFloatStateOf(0f)
        private set
    private var job: Job? = null

    fun dragBy(fraction: Float) {
        job?.cancel()
        progress = (progress + fraction).coerceIn(0f, 1f)
    }

    fun settle(open: Boolean, velocity: Float = 0f) {
        job?.cancel()
        job = scope.launch {
            animate(
                initialValue = progress,
                targetValue = if (open) 1f else 0f,
                initialVelocity = velocity,
                animationSpec = spring(dampingRatio = 0.92f, stiffness = Spring.StiffnessMediumLow)
            ) { v, _ -> progress = v.coerceIn(0f, 1f) }
        }
    }

    fun open() = settle(true)
    fun close() = settle(false)
}

/**
 * Gesto horizontal de la página del ecualizador.
 * [opening] = true: se arrastra hacia la IZQUIERDA y entra el ecualizador (se usa abajo en "reproduciendo").
 * [opening] = false: se arrastra hacia la DERECHA y el ecualizador se va (se usa dentro del ecualizador).
 * Solo reacciona a deslizamientos horizontales que nadie más haya tomado: la barra de progreso y el
 * carrusel de portadas siguen funcionando igual que siempre.
 */
fun Modifier.drawerSwipe(drawer: EqualizerDrawer, opening: Boolean): Modifier = pointerInput(drawer, opening) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val tracker = VelocityTracker()
        tracker.addPosition(down.uptimeMillis, down.position)
        var overshoot = 0f
        val first = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
            if ((opening && over < 0f) || (!opening && over > 0f)) {
                overshoot = over
                change.consume()
            }
        } ?: return@awaitEachGesture
        val w = size.width.toFloat()
        drawer.dragBy(-overshoot / w) // dedo a la izquierda = el progreso sube
        tracker.addPosition(first.uptimeMillis, first.position)
        horizontalDrag(first.id) { change ->
            tracker.addPosition(change.uptimeMillis, change.position)
            drawer.dragBy(-change.positionChange().x / w)
            change.consume()
        }
        val vx = tracker.calculateVelocity().x
        val open = when {
            vx < -900f -> true  // un empujón rápido hacia la izquierda lo abre
            vx > 900f -> false  // y hacia la derecha lo cierra
            else -> drawer.progress > 0.5f
        }
        drawer.settle(open, -vx / w)
    }
}

/** La página en sí: entra desde la derecha según el progreso y tapa lo que hay detrás. */
@Composable
fun EqualizerOverlay(state: PlayerState, drawer: EqualizerDrawer) {
    BackHandler { drawer.close() } // el botón atrás cierra la página antes que cualquier otra cosa
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { translationX = (1f - drawer.progress) * size.width }
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { } } // absorbe los toques para que no lleguen a la pantalla de atrás
    ) {
        EqualizerScreen(state, drawer)
    }
}

// ------------------------------- Pantalla -------------------------------

// ------------------------------- Luces que laten con la música -------------------------------

/** Niveles suavizados de las 40 bandas del analizador. Se actualizan en cada cuadro de pantalla (60-120 Hz). */
private class LiveLevels {
    val bars = FloatArray(SpectrumTap.BANDS)
    var tick by mutableLongStateOf(0L)
    var slow = 0f

    fun avg(from: Int, to: Int): Float {
        val n = bars.size
        val a = from.coerceIn(0, n - 1)
        val z = to.coerceIn(a, n - 1)
        var s = 0f
        for (i in a..z) s += bars[i]
        return s / (z - a + 1)
    }

    fun overall() = avg(0, bars.size - 1)
}

@Composable
private fun rememberLiveLevels(isPlaying: Boolean): LiveLevels {
    val lv = remember { LiveLevels() }
    LaunchedEffect(isPlaying) {
        val raw = FloatArray(SpectrumTap.BANDS)
        var last = 0L
        while (true) {
            val now = withFrameNanos { it }
            val dt = if (last == 0L) 1f / 60f else ((now - last) / 1_000_000_000f).coerceIn(0.001f, 0.05f)
            last = now
            SpectrumTap.heartbeat()
            val has = isPlaying && SpectrumTap.sample(raw, true)
            if (!has) java.util.Arrays.fill(raw, 0f)
            val attack = 1f - exp(-dt * 30f)
            val release = 1f - exp(-dt * 7f)
            var energy = 0f
            for (i in raw.indices) {
                val b = lv.bars[i]
                lv.bars[i] = b + (raw[i] - b) * (if (raw[i] > b) attack else release)
                energy += lv.bars[i]
            }
            lv.slow += (lv.overall() - lv.slow) * (1f - exp(-dt * 2.5f)) // la reverb "respira" más lento
            lv.tick = now
            if (!isPlaying && energy < 0.01f && lv.slow < 0.01f) break
        }
    }
    return lv
}

/** Banda del analizador (0-39) que corresponde a una frecuencia en Hz. */
private fun bandOf(freq: Float): Int =
    ((ln(freq / 32f) / ln(500f)) * SpectrumTap.BANDS - 0.5f).roundToInt().coerceIn(0, SpectrumTap.BANDS - 1)

private fun glow(x: Float) = (x * 1.3f).coerceIn(0f, 1f)

// ------------------------------- Página del ecualizador (a la derecha de "reproduciendo") -------------------------------

/**
 * El ecualizador es una página a pantalla completa colocada a la DERECHA de la pantalla actual.
 * [progress]: 0 = cerrado, 1 = abierto. Al deslizar, la pantalla de atrás se va a la izquierda y el
 * ecualizador entra por la derecha, pegados como páginas de un libro. Al soltar, termina solo con un resorte.
 */
@Stable
class EqualizerDrawer(private val scope: CoroutineScope) {
    var progress by mutableFloatStateOf(0f)
        private set
    private var job: Job? = null

    fun dragBy(fraction: Float) {
        job?.cancel()
        progress = (progress + fraction).coerceIn(0f, 1f)
    }

    fun settle(open: Boolean, velocity: Float = 0f) {
        job?.cancel()
        job = scope.launch {
            animate(
                initialValue = progress,
                targetValue = if (open) 1f else 0f,
                initialVelocity = velocity,
                animationSpec = spring(dampingRatio = 0.92f, stiffness = Spring.StiffnessMediumLow)
            ) { v, _ -> progress = v.coerceIn(0f, 1f) }
        }
    }

    fun open() = settle(true)
    fun close() = settle(false)
}

/**
 * Gesto horizontal de la página del ecualizador.
 * [opening] = true: se arrastra hacia la IZQUIERDA y entra el ecualizador (se usa abajo en "reproduciendo").
 * [opening] = false: se arrastra hacia la DERECHA y el ecualizador se va (se usa dentro del ecualizador).
 * Solo reacciona a deslizamientos horizontales que nadie más haya tomado: la barra de progreso y el
 * carrusel de portadas siguen funcionando igual que siempre.
 */
fun Modifier.drawerSwipe(drawer: EqualizerDrawer, opening: Boolean): Modifier = pointerInput(drawer, opening) {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        val tracker = VelocityTracker()
        tracker.addPosition(down.uptimeMillis, down.position)
        var overshoot = 0f
        val first = awaitHorizontalTouchSlopOrCancellation(down.id) { change, over ->
            if ((opening && over < 0f) || (!opening && over > 0f)) {
                overshoot = over
                change.consume()
            }
        } ?: return@awaitEachGesture
        val w = size.width.toFloat()
        drawer.dragBy(-overshoot / w) // dedo a la izquierda = el progreso sube
        tracker.addPosition(first.uptimeMillis, first.position)
        horizontalDrag(first.id) { change ->
            tracker.addPosition(change.uptimeMillis, change.position)
            drawer.dragBy(-change.positionChange().x / w)
            change.consume()
        }
        val vx = tracker.calculateVelocity().x
        val open = when {
            vx < -900f -> true  // un empujón rápido hacia la izquierda lo abre
            vx > 900f -> false  // y hacia la derecha lo cierra
            else -> drawer.progress > 0.5f
        }
        drawer.settle(open, -vx / w)
    }
}

/** La página en sí: entra desde la derecha según el progreso y tapa lo que hay detrás. */
@Composable
fun EqualizerOverlay(state: PlayerState, drawer: EqualizerDrawer) {
    BackHandler { drawer.close() } // el botón atrás cierra la página antes que cualquier otra cosa
    Box(
        Modifier
            .fillMaxSize()
            .graphicsLayer { translationX = (1f - drawer.progress) * size.width }
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { } } // absorbe los toques para que no lleguen a la pantalla de atrás
    ) {
        EqualizerScreen(state, drawer)
    }
}

// ------------------------------- Pantalla -------------------------------

// ------------------------------- Equalizer -------------------------------

private val EqYellow = Color(0xFFFDE471)
private val EqInk = Color(0xFFFFFFFF)
private val EqDim = Color(0xFF7A7A82)
private val EqTrack = Color(0xFF26262B)
private val EqPill = Color(0xFF141417)
private val EqIdle = Color(0xFFCFCFD4)

private class EqPreset(val name: String, val gains: FloatArray)

private val EQ_PRESETS = listOf(
    EqPreset("Flat", floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    EqPreset("Bass", floatArrayOf(6f, 5f, 3f, 1f, 0f, 0f, 0f, 0f, 0f, 0f)),
    EqPreset("Rock", floatArrayOf(4f, 3f, -1f, -2f, 1f, 3f, 4f, 4f, 3f, 2f)),
    EqPreset("Pop", floatArrayOf(-1f, 2f, 4f, 4f, 2f, 0f, -1f, -1f, 0f, 1f)),
    EqPreset("Jazz", floatArrayOf(3f, 2f, 1f, 2f, -2f, -2f, 0f, 1f, 2f, 3f)),
    EqPreset("Vocal", floatArrayOf(-3f, -2f, 0f, 3f, 4f, 3f, 1f, 0f, -1f, -2f)),
    EqPreset("Classic", floatArrayOf(3f, 2f, 0f, 0f, -1f, -1f, 0f, 2f, 3f, 4f)),
    EqPreset("Electro", floatArrayOf(5f, 4f, 1f, 0f, -2f, 1f, 3f, 5f, 5f, 4f)),
)

/** Presets de sonido de sala: ajustan reverb, atmósfera, graves, agudos y mono. */
private class RoomPreset(
    val name: String,
    val reverb: Float,
    val atmos: Float,
    val bass: Float,
    val treble: Float,
    val mono: Boolean,
)

private val ROOM_PRESETS = listOf(
    RoomPreset("Auditorio", 0.45f, 0.35f, 1f, 0f, false),
    RoomPreset("Estudio", 0f, 0f, 0f, 0f, false),
    RoomPreset("Iglesia", 0.85f, 0.5f, 0f, 0f, false),
    RoomPreset("Concierto", 0.35f, 0.7f, 3f, 2f, false),
    RoomPreset("Audio Mono", 0f, 0f, 0f, 0f, true),
)

private val EQ_TYPES = listOf("Bell", "Low Shelf", "High Shelf", "Low Pass", "High Pass", "Notch")
private val EQ_BAND_LABELS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

private fun eqDbText(v: Float) = String.format(Locale.US, "%+.1f", v)
private fun eqLog2(x: Float) = ln(x) / ln(2f)

@Composable
private fun EqLabel(text: String) {
    BasicText(text, style = TextStyle(color = EqDim, fontSize = 10.sp, letterSpacing = 2.sp))
}

@Composable
private fun EqPill(text: String, on: Boolean, onClick: () -> Unit) {
    BasicText(
        text.uppercase(),
        style = TextStyle(
            color = if (on) Color.Black else EqInk,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
            letterSpacing = 0.5.sp,
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (on) EqYellow else EqPill)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
    )
}

/** Respuesta aproximada del ecualizador. La línea dorada late con el nivel general de la música. */
@Composable
private fun EqCurve(eq: List<Float>, types: List<Int>, qs: List<Float>, levels: LiveLevels, modifier: Modifier) {
    Canvas(modifier) {
        @Suppress("UNUSED_VARIABLE") val redraw = levels.tick
        val w = size.width
        val h = size.height
        fun yOf(db: Float) = h / 2f - db / 12f * (h * 0.42f)
        for (db in listOf(-12f, -6f, 0f, 6f, 12f)) {
            drawLine(EqTrack, Offset(0f, yOf(db)), Offset(w, yOf(db)), 1.dp.toPx())
        }
        for (f in listOf(100f, 1000f, 10000f)) {
            val x = w * (eqLog2(f) - eqLog2(20f)) / (eqLog2(20000f) - eqLog2(20f))
            drawLine(EqTrack, Offset(x, 0f), Offset(x, h), 1.dp.toPx())
        }
        val path = Path()
        val n = 160
        for (k in 0..n) {
            val t = k / n.toFloat()
            val lf = eqLog2(20f) + t * (eqLog2(20000f) - eqLog2(20f))
            var db = 0f
            for (i in eq.indices) {
                val d = lf - eqLog2(FidelidacFx.EQ_FREQS[i])
                val bell = 1f / (1f + (2f * qs[i] * d) * (2f * qs[i] * d))
                db += when (types[i]) {
                    FidelidacFx.TYPE_LOW_SHELF -> eq[i] / (1f + 2f.pow(2f * d))
                    FidelidacFx.TYPE_HIGH_SHELF -> eq[i] / (1f + 2f.pow(-2f * d))
                    FidelidacFx.TYPE_LOW_PASS -> -12f / (1f + 2f.pow(-3f * d))
                    FidelidacFx.TYPE_HIGH_PASS -> -12f / (1f + 2f.pow(3f * d))
                    FidelidacFx.TYPE_NOTCH -> -12f * bell
                    else -> eq[i] * bell
                }
            }
            val y = yOf(db.coerceIn(-14f, 14f))
            if (k == 0) path.moveTo(0f, y) else path.lineTo(t * w, y)
        }
        val pulse = levels.overall().coerceIn(0f, 1f)
        drawPath(path, EqYellow.copy(alpha = 0.18f + 0.35f * pulse), style = Stroke(6.dp.toPx(), cap = StrokeCap.Round))
        drawPath(path, EqYellow, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
    }
}

/**
 * Diez bandas. Cada zona dorada (desde el centro hasta el deslizador) late con la energía de su
 * frecuencia: se enciende y se apaga con los golpes de la música. Arrastrar cambia la ganancia.
 */
@Composable
private fun EqBands(
    eq: SnapshotStateList<Float>,
    sel: Int,
    levels: LiveLevels,
    onSelect: (Int) -> Unit,
    onDb: (Int, Float) -> Unit,
) {
    Row(Modifier.fillMaxWidth()) {
        for (i in 0 until FidelidacFx.EQ_BANDS) {
            val db = eq[i]
            val isSel = i == sel
            val band = bandOf(FidelidacFx.EQ_FREQS[i])
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                BasicText(
                    eqDbText(db),
                    style = TextStyle(color = if (isSel) EqYellow else EqDim, fontSize = 9.sp),
                )
                Spacer(Modifier.height(4.dp))
                Canvas(
                    Modifier
                        .fillMaxWidth()
                        .height(150.dp)
                        .pointerInput(i) {
                            detectVerticalDragGestures { _, drag ->
                                onDb(i, (eq[i] - drag / size.height * 24f).coerceIn(-12f, 12f))
                            }
                        }
                        .pointerInput(i) {
                            detectTapGestures(onTap = { onSelect(i) }, onDoubleTap = { onDb(i, 0f) })
                        }
                ) {
                    @Suppress("UNUSED_VARIABLE") val redraw = levels.tick
                    val lvl = (levels.avg(band, band + 3) * 2.4f).coerceIn(0f, 1f)
                    val cx = size.width / 2f
                    val mid = size.height / 2f
                    val travel = size.height / 2f - 10.dp.toPx()
                    val hy = mid - db / 12f * travel
                    val hw = 26.dp.toPx()
                    // Zona dorada: parpadea con la música entre el centro y el deslizador
                    val top = minOf(mid, hy)
                    val bottom = maxOf(mid, hy)
                    drawRect(
                        EqYellow.copy(alpha = 0.08f + 0.6f * lvl),
                        Offset(cx - hw / 2f, top),
                        Size(hw, bottom - top),
                    )
                    drawLine(EqTrack, Offset(cx, 0f), Offset(cx, size.height), 2.dp.toPx(), StrokeCap.Round)
                    val hh = 9.dp.toPx() * (1f + 0.8f * lvl)
                    val glowPad = 5.dp.toPx() * lvl + 2.dp.toPx()
                    drawRoundRect(
                        EqYellow.copy(alpha = 0.15f + 0.7f * lvl),
                        Offset(cx - hw / 2f - glowPad, hy - hh / 2f - glowPad),
                        Size(hw + glowPad * 2f, hh + glowPad * 2f),
                        CornerRadius((hh + glowPad * 2f) / 2f),
                    )
                    drawRoundRect(
                        if (isSel) EqYellow else EqIdle,
                        Offset(cx - hw / 2f, hy - hh / 2f),
                        Size(hw, hh),
                        CornerRadius(hh / 2f),
                    )
                }
                Spacer(Modifier.height(4.dp))
                BasicText(
                    EQ_BAND_LABELS[i],
                    style = TextStyle(color = if (isSel) EqInk else EqDim, fontSize = 10.sp),
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() }, indication = null,
                    ) { onSelect(i) },
                )
            }
        }
    }
}

/** Perilla: arrastrar arriba/abajo la sube o la baja; doble toque la reinicia. */
@Composable
private fun EqKnob(
    label: String,
    valueText: String,
    norm: Float,
    onNorm: (Float) -> Unit,
    onReset: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val cur by rememberUpdatedState(norm)
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Canvas(
            Modifier
                .size(50.dp)
                .pointerInput(Unit) {
                    detectVerticalDragGestures { _, drag -> onNorm((cur - drag / 200f).coerceIn(0f, 1f)) }
                }
                .pointerInput(Unit) { detectTapGestures(onDoubleTap = { onReset() }) }
        ) {
            val r = size.minDimension / 2f - 4.dp.toPx()
            val c = Offset(size.width / 2f, size.height / 2f)
            val stroke = Stroke(4.dp.toPx(), cap = StrokeCap.Round)
            val tl = Offset(c.x - r, c.y - r)
            val box = Size(r * 2f, r * 2f)
            drawArc(EqTrack, startAngle = 135f, sweepAngle = 270f, useCenter = false, topLeft = tl, size = box, style = stroke)
            drawArc(EqYellow, startAngle = 135f, sweepAngle = 270f * norm, useCenter = false, topLeft = tl, size = box, style = stroke)
            val a = Math.toRadians(135.0 + 270.0 * norm)
            drawLine(
                EqInk,
                Offset(c.x + cos(a).toFloat() * r * 0.35f, c.y + sin(a).toFloat() * r * 0.35f),
                Offset(c.x + cos(a).toFloat() * r * 0.85f, c.y + sin(a).toFloat() * r * 0.85f),
                2.dp.toPx(), StrokeCap.Round,
            )
        }
        Spacer(Modifier.height(6.dp))
        BasicText(valueText, style = TextStyle(color = EqInk, fontSize = 14.sp, fontWeight = FontWeight.SemiBold))
        BasicText(label.uppercase(), style = TextStyle(color = EqDim, fontSize = 9.sp, letterSpacing = 1.sp))
    }
}

/** Deslizador horizontal: arrastrar o tocar cambia el valor entre 0 y [max]. */
@Composable
private fun EqSlider(value: Float, max: Float, onChange: (Float) -> Unit, modifier: Modifier = Modifier) {
    val cur by rememberUpdatedState(value)
    Canvas(
        modifier
            .height(30.dp)
            .pointerInput(Unit) {
                detectHorizontalDragGestures { change, _ ->
                    onChange((change.position.x / size.width * max).coerceIn(0f, max))
                }
            }
            .pointerInput(Unit) {
                detectTapGestures(onTap = { o -> onChange((o.x / size.width * max).coerceIn(0f, max)) })
            }
    ) {
        val y = size.height / 2f
        val tx = size.width * (cur / max).coerceIn(0f, 1f)
        drawLine(EqTrack, Offset(0f, y), Offset(size.width, y), 4.dp.toPx(), StrokeCap.Round)
        drawLine(EqYellow, Offset(0f, y), Offset(tx, y), 4.dp.toPx(), StrokeCap.Round)
        drawCircle(EqInk, radius = 9.dp.toPx(), center = Offset(tx, y))
    }
}

/** Tres válvulas en tiempo real (graves, medios, agudos). */
@Composable
private fun EqTubes(levels: LiveLevels, modifier: Modifier) {
    Canvas(modifier) {
        @Suppress("UNUSED_VARIABLE") val redraw = levels.tick
        val lv = floatArrayOf(levels.avg(0, 8), levels.avg(9, 25), levels.avg(26, 39))
        val slot = size.width / 3f
        for (k in 0 until 3) {
            val level = (lv[k] * 1.4f).coerceIn(0.05f, 1f)
            val cx = slot * (k + 0.5f)
            val w = slot * 0.4f
            val h = size.height * 0.92f
            val top = (size.height - h) / 2f
            drawRoundRect(EqTrack, Offset(cx - w / 2f, top), Size(w, h), CornerRadius(w / 2f), style = Stroke(1.5.dp.toPx()))
            val fh = h * level
            drawRoundRect(
                Brush.verticalGradient(listOf(Color(0xFFFFF6C8), EqYellow, Color(0x00FDE471)),
                    startY = top + h - fh, endY = top + h),
                Offset(cx - w * 0.14f, top + h - fh), Size(w * 0.28f, fh), CornerRadius(w * 0.14f),
            )
        }
    }
}

/** Engranaje de configuraciones, en una esquina. Por ahora solo se ve; su pantalla se hace después. */
@Composable
private fun EqGear(modifier: Modifier) {
    Canvas(
        modifier
            .size(34.dp)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) { }
            .padding(6.dp)
    ) {
        val c = Offset(size.width / 2f, size.height / 2f)
        val r = size.minDimension / 2f
        drawCircle(EqIdle, radius = r * 0.62f, center = c, style = Stroke(2.2.dp.toPx()))
        drawCircle(EqIdle, radius = r * 0.22f, center = c, style = Stroke(2.2.dp.toPx()))
        for (k in 0 until 8) {
            val a = Math.toRadians(k * 45.0)
            drawLine(
                EqIdle,
                Offset(c.x + cos(a).toFloat() * r * 0.62f, c.y + sin(a).toFloat() * r * 0.62f),
                Offset(c.x + cos(a).toFloat() * r * 0.92f, c.y + sin(a).toFloat() * r * 0.92f),
                3.dp.toPx(), StrokeCap.Round,
            )
        }
    }
}

@Composable
fun EqualizerScreen(state: PlayerState, drawer: EqualizerDrawer) {
    val levels = rememberLiveLevels(state.isPlaying)
    val eq = remember { mutableStateListOf(*FidelidacFx.eqDb.toTypedArray()) }
    val types = remember { mutableStateListOf(*FidelidacFx.eqType.toTypedArray()) }
    val qs = remember { mutableStateListOf(*FidelidacFx.eqQ.toTypedArray()) }
    var sel by remember { mutableIntStateOf(0) }
    var preset by remember { mutableIntStateOf(0) }
    var room by remember { mutableIntStateOf(-1) }
    var bass by remember { mutableFloatStateOf(FidelidacFx.bassDb) }
    var treble by remember { mutableFloatStateOf(FidelidacFx.trebleDb) }
    var atmos by remember { mutableFloatStateOf(FidelidacFx.stereo) }
    var reverb by remember { mutableFloatStateOf(FidelidacFx.reverb) }
    var music by remember { mutableFloatStateOf(FidelidacFx.musicGain) }
    var studio by remember { mutableStateOf(false) }
    var voiceLevel by remember { mutableFloatStateOf(0f) }

    BackHandler { drawer.close() }

    fun setDb(i: Int, v: Float) {
        eq[i] = v
        FidelidacFx.setEq(i, v)
        preset = -1
    }

    fun setType(i: Int, t: Int) {
        types[i] = t
        FidelidacFx.setBandType(i, t)
        preset = -1
    }

    fun applyRoom(i: Int) {
        room = i
        val r = ROOM_PRESETS[i]
        reverb = r.reverb; FidelidacFx.setReverb(r.reverb)
        atmos = r.atmos; FidelidacFx.setStereo(r.atmos)
        bass = r.bass; FidelidacFx.setBass(r.bass)
        treble = r.treble; FidelidacFx.setTreble(r.treble)
        FidelidacFx.setMono(r.mono)
    }

    Box(Modifier.fillMaxSize().background(Color.Black)) {
        Column(
            Modifier
                .fillMaxSize()
                .statusBarsPadding()
                .drawerSwipe(drawer, opening = false)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 18.dp)
        ) {
            Spacer(Modifier.height(12.dp))

            Image(
                painter = painterResource(R.drawable.eq_banner),
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxWidth().padding(horizontal = 7.dp).height(150.dp),
            )

            Spacer(Modifier.height(14.dp))

            Row(Modifier.padding(horizontal = 7.dp), verticalAlignment = Alignment.CenterVertically) {
                Image(
                    painter = painterResource(R.drawable.bichoaudio_logo),
                    contentDescription = "BichoAudio",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(width = 80.dp, height = 38.dp),
                )
                Spacer(Modifier.width(12.dp))
                Image(
                    painter = painterResource(R.drawable.hires_audio),
                    contentDescription = "Hi-Res Audio",
                    contentScale = ContentScale.Fit,
                    modifier = Modifier.size(31.dp),
                )
                Spacer(Modifier.width(14.dp))
                Column {
                    BasicText("HIGH-RES MUSIC", style = TextStyle(color = EqInk, fontSize = 17.sp, fontWeight = FontWeight.Bold))
                    BasicText("CONNECT YOUR DAC!", style = TextStyle(color = EqInk, fontSize = 14.sp))
                }
            }

            Spacer(Modifier.height(18.dp))

            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EQ_PRESETS.forEachIndexed { pi, p ->
                    EqPill(p.name, pi == preset) {
                        preset = pi
                        room = -1
                        FidelidacFx.setMono(false)
                        for (i in 0 until FidelidacFx.EQ_BANDS) {
                            eq[i] = p.gains[i]
                            FidelidacFx.setEq(i, p.gains[i])
                            types[i] = FidelidacFx.TYPE_PEAK
                            FidelidacFx.setBandType(i, FidelidacFx.TYPE_PEAK)
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))
            EqLabel("RESPONSE")
            Spacer(Modifier.height(6.dp))
            EqCurve(eq.toList(), types.toList(), qs.toList(), levels, Modifier.fillMaxWidth().height(90.dp))

            Spacer(Modifier.height(16.dp))
            EqLabel("BANDS")
            Spacer(Modifier.height(4.dp))
            EqBands(eq, sel, levels, onSelect = { sel = it }, onDb = { i, v -> setDb(i, v) })

            Spacer(Modifier.height(14.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                EQ_TYPES.forEachIndexed { ti, label ->
                    EqPill(label, types[sel] == ti) { setType(sel, ti) }
                }
            }

            // Primera línea de perillas: Bass, Treble, Reverb y ATMOS
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
                EqKnob(
                    label = "bass",
                    valueText = eqDbText(bass),
                    norm = (bass + 10f) / 20f,
                    onNorm = { q -> bass = q * 20f - 10f; FidelidacFx.setBass(bass); room = -1 },
                    onReset = { bass = 0f; FidelidacFx.setBass(0f) },
                )
                EqKnob(
                    label = "treble",
                    valueText = eqDbText(treble),
                    norm = (treble + 10f) / 20f,
                    onNorm = { q -> treble = q * 20f - 10f; FidelidacFx.setTreble(treble); room = -1 },
                    onReset = { treble = 0f; FidelidacFx.setTreble(0f) },
                )
                EqKnob(
                    label = "reverb",
                    valueText = "${(reverb * 100).roundToInt()}%",
                    norm = reverb,
                    onNorm = { q -> reverb = q; FidelidacFx.setReverb(q); room = -1 },
                    onReset = { reverb = 0f; FidelidacFx.setReverb(0f) },
                )
                EqKnob(
                    label = "atmos",
                    valueText = "${(atmos * 100).roundToInt()}%",
                    norm = atmos,
                    onNorm = { q -> atmos = q; FidelidacFx.setStereo(q); room = -1 },
                    onReset = { atmos = 0f; FidelidacFx.setStereo(0f) },
                )
            }

            // Modo Creación en Estudio: quita la voz y el deslizador la sube o baja
            Spacer(Modifier.height(22.dp))
            EqPill("Modo Creación en Estudio", studio) {
                studio = !studio
                FidelidacFx.setVoice(if (studio) voiceLevel else 1f)
            }
            Spacer(Modifier.height(10.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                BasicText(
                    "VOICE ${(voiceLevel * 100).roundToInt()}%",
                    style = TextStyle(color = if (studio) EqInk else EqDim, fontSize = 11.sp, letterSpacing = 1.sp),
                    modifier = Modifier.width(92.dp),
                )
                EqSlider(
                    value = voiceLevel,
                    max = 1.5f,
                    onChange = { v ->
                        voiceLevel = v
                        if (studio) FidelidacFx.setVoice(v)
                    },
                    modifier = Modifier.weight(1f).graphicsLayer { alpha = if (studio) 1f else 0.35f },
                )
            }

            Spacer(Modifier.height(14.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.Center) {
                EqKnob(
                    label = "music",
                    valueText = "${(music * 100).roundToInt()}%",
                    norm = music / 1.5f,
                    onNorm = { q -> music = q * 1.5f; FidelidacFx.setMusic(music) },
                    onReset = { music = 1f; FidelidacFx.setMusic(1f) },
                )
            }

            // Presets de sala y sonido
            Spacer(Modifier.height(18.dp))
            EqLabel("ROOM")
            Spacer(Modifier.height(8.dp))
            Row(
                Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                ROOM_PRESETS.forEachIndexed { ri, r ->
                    EqPill(r.name, ri == room) { applyRoom(ri) }
                }
            }

            Spacer(Modifier.navigationBarsPadding().height(28.dp))
        }

        // Configuraciones del reproductor, en la esquina superior derecha
        EqGear(
            Modifier
                .align(Alignment.TopEnd)
                .statusBarsPadding()
                .padding(top = 6.dp, end = 12.dp)
        )
    }
}
