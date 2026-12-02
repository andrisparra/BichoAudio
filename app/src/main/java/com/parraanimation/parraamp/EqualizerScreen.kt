package com.parraanimation.parraamp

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

// ------------------------------- Ecualizador -------------------------------

private val EqAccent = Color(0xFFFDE471)
private val Ink = Color(0xFFE8E8EC)
private val Dim = Color(0xFF6B6B73)
private val Hair = Color(0xFF1F1F24)
private val Chip = Color(0xFF151518)

private class Preset(val name: String, val gains: FloatArray)

private val PRESETS = listOf(
    Preset("Flat", floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    Preset("Bass", floatArrayOf(6f, 5f, 3f, 1f, 0f, 0f, 0f, 0f, 0f, 0f)),
    Preset("Rock", floatArrayOf(4f, 3f, -1f, -2f, 1f, 3f, 4f, 4f, 3f, 2f)),
    Preset("Pop", floatArrayOf(-1f, 2f, 4f, 4f, 2f, 0f, -1f, -1f, 0f, 1f)),
    Preset("Jazz", floatArrayOf(3f, 2f, 1f, 2f, -2f, -2f, 0f, 1f, 2f, 3f)),
    Preset("Vocal", floatArrayOf(-3f, -2f, 0f, 3f, 4f, 3f, 1f, 0f, -1f, -2f)),
    Preset("Classic", floatArrayOf(3f, 2f, 0f, 0f, -1f, -1f, 0f, 2f, 3f, 4f)),
    Preset("Electro", floatArrayOf(5f, 4f, 1f, 0f, -2f, 1f, 3f, 5f, 5f, 4f)),
)

private val TYPE_LABELS = listOf("BELL", "LOW SHELF", "HIGH SHELF", "LOW PASS", "HIGH PASS", "NOTCH")
private val BAND_LABELS = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

private fun eqFmtDb(v: Float) = String.format(Locale.US, "%+.1f", v)
private fun log2f(x: Float) = ln(x) / ln(2f)

/** Respuesta aproximada del ecualizador completo, dibujada como curva. */
@Composable
private fun CurveView(eq: List<Float>, types: List<Int>, qs: List<Float>, modifier: Modifier) {
    Canvas(modifier) {
        val w = size.width
        val h = size.height
        fun yOf(db: Float) = h / 2f - db / 12f * (h * 0.42f)
        for (db in listOf(-12f, -6f, 0f, 6f, 12f)) {
            drawLine(if (db == 0f) Ink.copy(alpha = 0.35f) else Hair, Offset(0f, yOf(db)), Offset(w, yOf(db)), 1.dp.toPx())
        }
        for (f in listOf(100f, 1000f, 10000f)) {
            val x = w * (log2f(f) - log2f(20f)) / (log2f(20000f) - log2f(20f))
            drawLine(Hair, Offset(x, 0f), Offset(x, h), 1.dp.toPx())
        }
        val path = Path()
        val n = 160
        for (k in 0..n) {
            val t = k / n.toFloat()
            val lf = log2f(20f) + t * (log2f(20000f) - log2f(20f))
            var db = 0f
            for (i in eq.indices) {
                val d = lf - log2f(FidelidacFx.EQ_FREQS[i])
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
        drawPath(path, EqAccent, style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
    }
}

/** Una banda: deslizar arriba/abajo cambia la ganancia; doble toque la deja en 0 dB. */
@Composable
private fun BandStrip(
    eq: SnapshotStateList<Float>,
    sel: Int,
    onSelect: (Int) -> Unit,
    onDb: (Int, Float) -> Unit,
) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        for (i in 0 until FidelidacFx.EQ_BANDS) {
            val db = eq[i]
            Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                BasicText(
                    eqFmtDb(db),
                    style = TextStyle(color = if (i == sel) EqAccent else Dim, fontSize = 10.sp),
                )
                Spacer(Modifier.height(6.dp))
                Box(
                    Modifier
                        .fillMaxWidth()
                        .height(180.dp)
                        .pointerInput(i) {
                            detectVerticalDragGestures { _, drag ->
                                onDb(i, (eq[i] - drag / size.height * 24f).coerceIn(-12f, 12f))
                            }
                        }
                        .pointerInput(i) {
                            detectTapGestures(
                                onTap = { onSelect(i) },
                                onDoubleTap = { onDb(i, 0f) },
                            )
                        },
                ) {
                    Canvas(Modifier.fillMaxSize()) {
                        val cx = size.width / 2f
                        val mid = size.height / 2f
                        val travel = size.height / 2f - 10.dp.toPx()
                        val hy = mid - db / 12f * travel
                        drawLine(Hair, Offset(cx, 0f), Offset(cx, size.height), 2.dp.toPx(), StrokeCap.Round)
                        drawLine(
                            EqAccent.copy(alpha = if (i == sel) 0.9f else 0.45f),
                            Offset(cx, mid), Offset(cx, hy), 2.dp.toPx(), StrokeCap.Round,
                        )
                        drawRoundRect(
                            if (i == sel) EqAccent else Ink.copy(alpha = 0.85f),
                            Offset(cx - 14.dp.toPx(), hy - 5.dp.toPx()),
                            Size(28.dp.toPx(), 10.dp.toPx()),
                            CornerRadius(5.dp.toPx()),
                        )
                    }
                }
                Spacer(Modifier.height(6.dp))
                BasicText(
                    BAND_LABELS[i],
                    style = TextStyle(color = if (i == sel) Ink else Dim, fontSize = 10.sp),
                    modifier = Modifier.clickable(
                        interactionSource = remember { MutableInteractionSource() }, indication = null,
                    ) { onSelect(i) },
                )
            }
        }
    }
}

@Composable
private fun Pill(text: String, on: Boolean, onClick: () -> Unit) {
    BasicText(
        text,
        style = TextStyle(
            color = if (on) Color.Black else Ink,
            fontSize = 12.sp,
            fontWeight = FontWeight.SemiBold,
        ),
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(if (on) EqAccent else Chip)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp),
    )
}

/** Perilla de giro: arrastrar arriba/abajo la sube o la baja; doble toque la reinicia. */
@Composable
private fun Knob(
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
                .size(62.dp)
                .pointerInput(Unit) {
                    detectVerticalDragGestures { _, drag -> onNorm((cur - drag / 220f).coerceIn(0f, 1f)) }
                }
                .pointerInput(Unit) { detectTapGestures(onDoubleTap = { onReset() }) }
        ) {
            val r = size.minDimension / 2f - 5.dp.toPx()
            val c = Offset(size.width / 2f, size.height / 2f)
            val start = 135f
            val sweep = 270f
            val stroke = Stroke(4.dp.toPx(), cap = StrokeCap.Round)
            val box = Size(r * 2f, r * 2f)
            val tl = Offset(c.x - r, c.y - r)
            drawArc(Hair, start, sweep, useCenter = false, topLeft = tl, size = box, style = stroke)
            drawArc(EqAccent, start, sweep * norm, useCenter = false, topLeft = tl, size = box, style = stroke)
            val a = Math.toRadians((start + sweep * norm).toDouble())
            drawLine(
                Ink,
                Offset(c.x + cos(a).toFloat() * r * 0.35f, c.y + sin(a).toFloat() * r * 0.35f),
                Offset(c.x + cos(a).toFloat() * r * 0.8f, c.y + sin(a).toFloat() * r * 0.8f),
                2.dp.toPx(), StrokeCap.Round,
            )
        }
        Spacer(Modifier.height(4.dp))
        BasicText(valueText, style = TextStyle(color = Ink, fontSize = 12.sp, fontWeight = FontWeight.SemiBold))
        BasicText(label.uppercase(), style = TextStyle(color = Dim, fontSize = 9.sp, letterSpacing = 1.sp))
    }
}

/** Tres válvulas en tiempo real: el filamento dorado sube con los graves, medios y agudos. */
@Composable
private fun TubeMeters(levels: LiveLevels, modifier: Modifier = Modifier) {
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
            drawRoundRect(
                Hair, Offset(cx - w / 2f, top), Size(w, h), CornerRadius(w / 2f),
                style = Stroke(1.5.dp.toPx()),
            )
            val fh = h * level
            drawRoundRect(
                Brush.verticalGradient(listOf(Color(0xFFFFF6C8), EqAccent, Color(0x00FDE471)),
                    startY = top + h - fh, endY = top + h),
                Offset(cx - w * 0.14f, top + h - fh), Size(w * 0.28f, fh), CornerRadius(w * 0.14f),
            )
            drawCircle(EqAccent.copy(alpha = 0.08f + 0.35f * level), radius = w * 0.8f, center = Offset(cx, top + h))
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
    var enabled by remember { mutableStateOf(FidelidacFx.enabled) }
    var bass by remember { mutableFloatStateOf(FidelidacFx.bassDb) }
    var treble by remember { mutableFloatStateOf(FidelidacFx.trebleDb) }
    var stereo by remember { mutableFloatStateOf(FidelidacFx.stereo) }
    var reverb by remember { mutableFloatStateOf(FidelidacFx.reverb) }
    var voice by remember { mutableFloatStateOf(FidelidacFx.voiceGain) }
    var music by remember { mutableFloatStateOf(FidelidacFx.musicGain) }
    val speed = state.speed

    fun setDb(i: Int, v: Float) {
        eq[i] = v
        FidelidacFx.setEq(i, v)
        preset = -1
    }

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .drawerSwipe(drawer, opening = false)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 18.dp)
    ) {
        // Cabecera
        Row(Modifier.fillMaxWidth().padding(top = 6.dp), verticalAlignment = Alignment.CenterVertically) {
            Canvas(
                Modifier
                    .size(44.dp)
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        drawer.close()
                    }
                    .padding(10.dp)
            ) {
                drawLine(Ink, Offset(size.width * .7f, size.height * .1f), Offset(size.width * .3f, size.height * .5f), 2.dp.toPx(), StrokeCap.Round)
                drawLine(Ink, Offset(size.width * .3f, size.height * .5f), Offset(size.width * .7f, size.height * .9f), 2.dp.toPx(), StrokeCap.Round)
            }
            BasicText(
                "EQUALIZER",
                style = TextStyle(color = Ink, fontSize = 17.sp, fontWeight = FontWeight.Bold, letterSpacing = 2.sp),
                modifier = Modifier.weight(1f).padding(start = 6.dp),
            )
            Pill(if (enabled) "ON" else "BYPASS", enabled) {
                enabled = !enabled
                FidelidacFx.setEnabled(enabled)
            }
            Spacer(Modifier.width(8.dp))
            Pill("RESET", false) {
                FidelidacFx.resetAll()
                for (i in 0 until FidelidacFx.EQ_BANDS) {
                    eq[i] = 0f; types[i] = FidelidacFx.TYPE_PEAK; qs[i] = 1.1f
                }
                enabled = true
                bass = 0f; treble = 0f; stereo = 0f; reverb = 0f; voice = 1f; music = 1f
                preset = 0
                state.changeSpeed(1f)
            }
        }

        Spacer(Modifier.height(14.dp))

        // Presets
        Row(
            Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PRESETS.forEachIndexed { pi, p ->
                Pill(p.name.uppercase(), pi == preset) {
                    preset = pi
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
        BasicText("RESPONSE", style = TextStyle(color = Dim, fontSize = 10.sp, letterSpacing = 2.sp))
        Spacer(Modifier.height(6.dp))
        CurveView(eq.toList(), types.toList(), qs.toList(), Modifier.fillMaxWidth().height(110.dp))

        Spacer(Modifier.height(16.dp))
        BasicText("BANDS", style = TextStyle(color = Dim, fontSize = 10.sp, letterSpacing = 2.sp))
        Spacer(Modifier.height(6.dp))
        BandStrip(eq, sel, onSelect = { sel = it }, onDb = { i, v -> setDb(i, v) })

        // Tipo y Q de la banda seleccionada
        Spacer(Modifier.height(14.dp))
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Row(
                Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                TYPE_LABELS.forEachIndexed { ti, label ->
                    Pill(label, types[sel] == ti) {
                        types[sel] = ti
                        FidelidacFx.setBandType(sel, ti)
                        preset = -1
                    }
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Knob(
                label = "Q  band ${BAND_LABELS[sel]}",
                valueText = String.format(Locale.US, "%.2f", qs[sel]),
                norm = (qs[sel] - 0.2f) / 7.8f,
                onNorm = { q -> val v = 0.2f + q * 7.8f; qs[sel] = v; FidelidacFx.setBandQ(sel, v) },
                onReset = { qs[sel] = 1.1f; FidelidacFx.setBandQ(sel, 1.1f) },
            )
            Knob(
                label = "bass",
                valueText = eqFmtDb(bass),
                norm = (bass + 10f) / 20f,
                onNorm = { q -> bass = q * 20f - 10f; FidelidacFx.setBass(bass) },
                onReset = { bass = 0f; FidelidacFx.setBass(0f) },
            )
            Knob(
                label = "treble",
                valueText = eqFmtDb(treble),
                norm = (treble + 10f) / 20f,
                onNorm = { q -> treble = q * 20f - 10f; FidelidacFx.setTreble(treble) },
                onReset = { treble = 0f; FidelidacFx.setTreble(0f) },
            )
            Knob(
                label = "stereo",
                valueText = "${(stereo * 100).roundToInt()}%",
                norm = stereo,
                onNorm = { q -> stereo = q; FidelidacFx.setStereo(q) },
                onReset = { stereo = 0f; FidelidacFx.setStereo(0f) },
            )
        }

        Spacer(Modifier.height(18.dp))
        BasicText("MIX", style = TextStyle(color = Dim, fontSize = 10.sp, letterSpacing = 2.sp))
        Spacer(Modifier.height(10.dp))
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            Knob(
                label = "voz",
                valueText = "${(voice * 100).roundToInt()}%",
                norm = voice / 1.5f,
                onNorm = { q -> voice = q * 1.5f; FidelidacFx.setVoice(voice) },
                onReset = { voice = 1f; FidelidacFx.setVoice(1f) },
            )
            Knob(
                label = "música",
                valueText = "${(music * 100).roundToInt()}%",
                norm = music / 1.5f,
                onNorm = { q -> music = q * 1.5f; FidelidacFx.setMusic(music) },
                onReset = { music = 1f; FidelidacFx.setMusic(1f) },
            )
            Knob(
                label = "reverb",
                valueText = "${(reverb * 100).roundToInt()}%",
                norm = reverb,
                onNorm = { q -> reverb = q; FidelidacFx.setReverb(q) },
                onReset = { reverb = 0f; FidelidacFx.setReverb(0f) },
            )
            Knob(
                label = "speed",
                valueText = String.format(Locale.US, "%.2fx", speed),
                norm = ((ln(speed) / ln(2f)) + 1f) / 2f,
                onNorm = { q -> state.changeSpeed((2f.pow(2f * q - 1f) * 1000f).roundToInt() / 1000f) },
                onReset = { state.changeSpeed(1f) },
            )
        }

        Spacer(Modifier.height(18.dp))
        TubeMeters(levels, Modifier.fillMaxWidth().height(84.dp))

        Spacer(Modifier.height(10.dp))
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Image(
                painter = painterResource(R.drawable.bichoaudio_logo),
                contentDescription = "BichoAudio",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(width = 160.dp, height = 77.dp),
            )
        }

        Spacer(Modifier.height(12.dp))
        BasicText(
            "Arrastra una banda o una perilla · doble toque para reiniciar · desliza a la derecha para volver",
            style = TextStyle(color = Dim, fontSize = 11.sp, textAlign = TextAlign.Center),
            modifier = Modifier.fillMaxWidth(),
        )
        Spacer(Modifier.navigationBarsPadding().height(24.dp))
    }
}
