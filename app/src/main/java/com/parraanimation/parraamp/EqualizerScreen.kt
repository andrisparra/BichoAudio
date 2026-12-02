package com.parraanimation.parraamp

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

private val EqGold = Color(0xFFFCE373)
private val EqGray = Color(0xFFB0B0B6)
private val BassColor = Color(0xFFFF6B4A)
private val TrebleColor = Color(0xFF4AD6FF)
private val StereoColor = Color(0xFFB36BFF)
private val SpeedColor = Color(0xFF5CE08A)
private val ReverbColor = Color(0xFF4A7CFF)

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

private val BichoGold = Color(0xFFFDE471)

private class Preset(val name: String, val gains: FloatArray)
private val PRESETS = listOf(
    Preset("Flat", floatArrayOf(0f, 0f, 0f, 0f, 0f, 0f, 0f, 0f)),
    Preset("Bass", floatArrayOf(6f, 5f, 3f, 1f, 0f, 0f, 0f, 0f)),
    Preset("Rock", floatArrayOf(4f, 3f, -1f, -2f, 1f, 3f, 4f, 4f)),
    Preset("Pop", floatArrayOf(-1f, 2f, 4f, 4f, 2f, 0f, -1f, -1f)),
    Preset("Jazz", floatArrayOf(3f, 2f, 1f, 2f, -2f, -2f, 0f, 2f)),
    Preset("Vocal", floatArrayOf(-3f, -2f, 0f, 3f, 4f, 3f, 1f, 0f)),
    Preset("Classic", floatArrayOf(3f, 2f, 0f, 0f, -1f, -1f, 0f, 2f)),
    Preset("Electro", floatArrayOf(5f, 4f, 1f, 0f, -2f, 1f, 3f, 5f)),
)

@Composable
private fun PresetRow(selected: Int, onSelect: (Int) -> Unit) {
    Row(
        Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        PRESETS.forEachIndexed { i, p ->
            val on = i == selected
            BasicText(
                p.name.uppercase(),
                style = TextStyle(
                    color = if (on) Color.Black else Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.SemiBold,
                ),
                modifier = Modifier
                    .clip(RoundedCornerShape(50))
                    .background(if (on) BichoGold else Color(0xFF141416))
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        onSelect(i)
                    }
                    .padding(horizontal = 14.dp, vertical = 8.dp),
            )
        }
    }
}

/** Tres válvulas (graves, medios, agudos) cuyo filamento se enciende con el nivel de la música. */
@Composable
private fun ValveMeters(levels: LiveLevels, modifier: Modifier = Modifier) {
    Canvas(modifier) {
        @Suppress("UNUSED_VARIABLE") val redraw = levels.tick
        val lv = floatArrayOf(levels.avg(0, 8), levels.avg(9, 25), levels.avg(26, 39))
        val slot = size.width / 3f
        for (k in 0 until 3) {
            val level = (lv[k] * 1.4f).coerceIn(0.05f, 1f)
            val cx = slot * (k + 0.5f)
            val w = slot * 0.46f
            val h = size.height * 0.94f
            val top = (size.height - h) / 2f
            // Ampolla de cristal
            drawRoundRect(
                Color(0x33FFFFFF), Offset(cx - w / 2f, top), Size(w, h),
                CornerRadius(w / 2f), style = Stroke(2.dp.toPx()),
            )
            // Filamento que sube con la música
            val fh = h * level
            drawRoundRect(
                Brush.verticalGradient(listOf(Color(0xFFFFF6C8), BichoGold, Color(0x00FDE471)),
                    startY = top + h - fh, endY = top + h),
                Offset(cx - w * 0.16f, top + h - fh), Size(w * 0.32f, fh), CornerRadius(w * 0.16f),
            )
            // Resplandor en la base
            drawCircle(BichoGold.copy(alpha = 0.10f + 0.45f * level), radius = w * 0.9f,
                center = Offset(cx, top + h))
        }
    }
}

@Composable
fun EqualizerScreen(state: PlayerState, drawer: EqualizerDrawer) {
    val levels = rememberLiveLevels(state.isPlaying)
    val eq = remember { mutableStateListOf(*FidelidacFx.eqDb.toTypedArray()) }
    var bass by remember { mutableFloatStateOf(FidelidacFx.bassDb) }
    var treble by remember { mutableFloatStateOf(FidelidacFx.trebleDb) }
    var stereo by remember { mutableFloatStateOf(FidelidacFx.stereo) }
    var reverb by remember { mutableFloatStateOf(FidelidacFx.reverb) }
    var voice by remember { mutableFloatStateOf(FidelidacFx.voiceGain) }
    var music by remember { mutableFloatStateOf(FidelidacFx.musicGain) }
    var presetIdx by remember { mutableIntStateOf(0) }
    val speed = state.speed

    Column(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .statusBarsPadding()
            .drawerSwipe(drawer, opening = false)
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp)
    ) {
        // Cabecera
        Row(Modifier.fillMaxWidth().padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(
                Modifier.size(48.dp).clickable(
                    interactionSource = remember { MutableInteractionSource() }, indication = null, onClick = { drawer.close() }
                ),
                contentAlignment = Alignment.Center
            ) {
                Canvas(Modifier.size(22.dp)) {
                    val s = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round)
                    drawLine(Color.White, Offset(size.width * .65f, size.height * .1f), Offset(size.width * .25f, size.height * .5f), s.width, StrokeCap.Round)
                    drawLine(Color.White, Offset(size.width * .25f, size.height * .5f), Offset(size.width * .65f, size.height * .9f), s.width, StrokeCap.Round)
                }
            }
            BasicText(
                "Equalizer",
                style = TextStyle(color = Color.White, fontSize = 28.sp, fontWeight = FontWeight.Bold),
                modifier = Modifier.weight(1f).padding(start = 4.dp)
            )
            BasicText(
                "reset",
                style = TextStyle(color = BichoGold, fontSize = 16.sp, fontWeight = FontWeight.SemiBold),
                modifier = Modifier
                    .clickable(interactionSource = remember { MutableInteractionSource() }, indication = null) {
                        FidelidacFx.resetAll()
                        for (i in eq.indices) eq[i] = 0f
                        bass = 0f; treble = 0f; stereo = 0f; reverb = 0f; voice = 1f; music = 1f
                        presetIdx = 0
                        state.changeSpeed(1f)
                    }
                    .padding(12.dp)
            )
        }

        Spacer(Modifier.height(14.dp))

        // Presets preconfigurados
        PresetRow(presetIdx) { i ->
            presetIdx = i
            PRESETS[i].gains.forEachIndexed { b, g -> eq[b] = g; FidelidacFx.setEq(b, g) }
        }

        Spacer(Modifier.height(18.dp))

        // Ecualizador de 8 bandas, en amarillo BichoAudio
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            val labels = listOf("63", "160", "400", "1k", "2.5k", "6.3k", "10k", "16k")
            for (i in 0 until FidelidacFx.EQ_BANDS) {
                EqSlider(
                    label = labels[i],
                    db = eq[i],
                    color = BichoGold,
                    levels = levels,
                    band = bandOf(FidelidacFx.EQ_FREQS[i]),
                    onDb = { v -> eq[i] = v; FidelidacFx.setEq(i, v); presetIdx = -1 },
                    modifier = Modifier.weight(1f)
                )
            }
        }

        Spacer(Modifier.height(16.dp))

        // Logo BichoAudio al centro
        Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
            Image(
                painter = painterResource(R.drawable.bichoaudio_logo),
                contentDescription = "BichoAudio",
                contentScale = ContentScale.Fit,
                modifier = Modifier.size(width = 180.dp, height = 86.dp),
            )
        }

        Spacer(Modifier.height(10.dp))

        // Válvulas en tiempo real
        ValveMeters(levels, Modifier.fillMaxWidth().height(96.dp))

        Spacer(Modifier.height(22.dp))

        // Ruedas: tono
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            FlatWheel(
                label = "bass", valueText = fmtDb(bass), norm = (bass + 10f) / 20f, bipolar = true, steps = 40,
                color = BassColor, levels = levels, glowOf = { glow(it.avg(0, 10)) },
                onNorm = { q -> bass = q * 20f - 10f; FidelidacFx.setBass(bass); presetIdx = -1 },
                onReset = { bass = 0f; FidelidacFx.setBass(0f) }
            )
            FlatWheel(
                label = "treble", valueText = fmtDb(treble), norm = (treble + 10f) / 20f, bipolar = true, steps = 40,
                color = TrebleColor, levels = levels, glowOf = { glow(it.avg(31, 39)) },
                onNorm = { q -> treble = q * 20f - 10f; FidelidacFx.setTreble(treble); presetIdx = -1 },
                onReset = { treble = 0f; FidelidacFx.setTreble(0f) }
            )
            FlatWheel(
                label = "stereo", valueText = "${(stereo * 100).roundToInt()}%", norm = stereo, bipolar = false, steps = 50,
                color = StereoColor, levels = levels, glowOf = { glow(it.avg(18, 30)) },
                onNorm = { q -> stereo = q; FidelidacFx.setStereo(q) },
                onReset = { stereo = 0f; FidelidacFx.setStereo(0f) }
            )
        }
        Spacer(Modifier.height(18.dp))
        // Ruedas: velocidad y reverb
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            FlatWheel(
                label = "speed", valueText = String.format(Locale.US, "%.2fx", speed),
                norm = ((ln(speed) / ln(2f)) + 1f) / 2f, bipolar = true, steps = 30,
                color = SpeedColor, levels = levels, glowOf = { glow(it.overall()) },
                onNorm = { q -> state.changeSpeed((2f.pow(2f * q - 1f) * 1000f).roundToInt() / 1000f) },
                onReset = { state.changeSpeed(1f) }
            )
            FlatWheel(
                label = "reverb", valueText = "${(reverb * 100).roundToInt()}%", norm = reverb, bipolar = false, steps = 50,
                color = ReverbColor, levels = levels, glowOf = { glow(it.slow) },
                onNorm = { q -> reverb = q; FidelidacFx.setReverb(q) },
                onReset = { reverb = 0f; FidelidacFx.setReverb(0f) }
            )
        }
        Spacer(Modifier.height(18.dp))
        // Ruedas: voz y música (karaoke / acapella)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
            FlatWheel(
                label = "voz", valueText = "${(voice * 100).roundToInt()}%", norm = voice / 1.5f, bipolar = false, steps = 50,
                color = BichoGold, levels = levels, glowOf = { glow(it.avg(0, 12)) },
                onNorm = { q -> voice = q * 1.5f; FidelidacFx.setVoice(voice) },
                onReset = { voice = 1f; FidelidacFx.setVoice(1f) }
            )
            FlatWheel(
                label = "música", valueText = "${(music * 100).roundToInt()}%", norm = music / 1.5f, bipolar = false, steps = 50,
                color = BichoGold, levels = levels, glowOf = { glow(it.avg(13, 39)) },
                onNorm = { q -> music = q * 1.5f; FidelidacFx.setMusic(music) },
                onReset = { music = 1f; FidelidacFx.setMusic(1f) }
            )
        }

        Spacer(Modifier.height(16.dp))
        BasicText(
            "Arrastra una rueda para subirla o bajarla. Doble toque para reiniciar. Desliza a la derecha para volver.",
            style = TextStyle(color = Color(0xFF6E6E73), fontSize = 12.sp, textAlign = TextAlign.Center),
            modifier = Modifier.fillMaxWidth()
        )
        Spacer(Modifier.navigationBarsPadding().height(24.dp))
    }
}

private fun fmtDb(v: Float) = String.format(Locale.US, "%+.1f dB", v)

// ------------------------------- Deslizador de una banda -------------------------------

@Composable
private fun EqSlider(
    label: String,
    db: Float,
    color: Color,
    levels: LiveLevels,
    band: Int,
    onDb: (Float) -> Unit,
    modifier: Modifier = Modifier,
) {
    val haptics = LocalHapticFeedback.current
    val onDbState = rememberUpdatedState(onDb)
    val lastStep = remember { intArrayOf(Int.MIN_VALUE) }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        BasicText(
            if (abs(db) < 0.05f) "0" else String.format(Locale.US, "%+.0f", db),
            style = TextStyle(color = if (abs(db) < 0.05f) EqGray else color, fontSize = 11.sp, fontWeight = FontWeight.Medium)
        )
        Spacer(Modifier.height(6.dp))
        Canvas(
            Modifier
                .width(34.dp)
                .height(190.dp)
                .pointerInput(Unit) { detectTapGestures(onDoubleTap = { onDbState.value(0f) }) }
                .pointerInput(Unit) {
                    val r = 12.dp.toPx()
                    fun dbAt(y: Float): Float {
                        val f = ((y - r) / (size.height - 2 * r)).coerceIn(0f, 1f)
                        val raw = 12f - f * 24f
                        return (raw * 2f).roundToInt() / 2f // pasos de 0.5 dB
                    }
                    fun apply(y: Float) {
                        val v = dbAt(y)
                        val step = (v * 2).roundToInt()
                        if (step != lastStep[0]) {
                            lastStep[0] = step
                            haptics.performHapticFeedback(if (step == 0) HapticFeedbackType.LongPress else HapticFeedbackType.TextHandleMove)
                            onDbState.value(v)
                        }
                    }
                    awaitEachGesture {
                        val down = awaitFirstDown(requireUnconsumed = false)
                        lastStep[0] = Int.MIN_VALUE
                        apply(down.position.y)
                        while (true) {
                            val change = awaitPointerEvent().changes.firstOrNull { it.id == down.id } ?: break
                            if (!change.pressed) break
                            if (change.positionChanged()) {
                                apply(change.position.y)
                                change.consume()
                            }
                        }
                    }
                }
        ) {
            @Suppress("UNUSED_VARIABLE") val redraw = levels.tick
            val g = glow(levels.avg(band - 2, band + 2))
            val w = size.width
            val h = size.height
            val x = w / 2f
            val trackW = 6.dp.toPx()
            val thumbR = 12.dp.toPx()
            val y = thumbR + (1f - (db + 12f) / 24f) * (h - 2 * thumbR)
            // carril
            drawRoundRect(Color(0xFF1C1C1F), Offset(x - trackW / 2, 0f), Size(trackW, h), CornerRadius(trackW / 2))
            // luz en vivo: sube desde abajo con la música
            val meterH = g * h
            drawRoundRect(color.copy(alpha = 0.16f), Offset(x - 11.dp.toPx(), h - meterH), Size(22.dp.toPx(), meterH), CornerRadius(11.dp.toPx()))
            // línea de 0 dB
            drawLine(Color(0x55FFFFFF), Offset(x - 12.dp.toPx(), h / 2), Offset(x + 12.dp.toPx(), h / 2), 1.5.dp.toPx())
            // barra de ganancia (del centro al pulgar)
            drawRoundRect(color, Offset(x - trackW / 2, min(y, h / 2)), Size(trackW, abs(y - h / 2)), CornerRadius(trackW / 2))
            // pulgar
            drawCircle(color.copy(alpha = 0.12f + 0.40f * g), thumbR + 3.dp.toPx(), Offset(x, y))
            drawCircle(Color.White, 8.dp.toPx(), Offset(x, y))
        }
        Spacer(Modifier.height(6.dp))
        BasicText(label, style = TextStyle(color = EqGray, fontSize = 11.sp))
    }
}

// ------------------------------- Rueda plana -------------------------------

/**
 * Rueda minimalista y plana. Se arrastra hacia arriba o a la derecha para subir; doble toque para volver a cero.
 * El anillo de puntitos de afuera se enciende con la música (cada rueda escucha una zona distinta del sonido).
 */
@Composable
private fun FlatWheel(
    label: String,
    valueText: String,
    norm: Float,
    bipolar: Boolean,
    steps: Int,
    color: Color,
    levels: LiveLevels,
    glowOf: (LiveLevels) -> Float,
    onNorm: (Float) -> Unit,
    onReset: () -> Unit,
    size: Dp = 96.dp,
) {
    val haptics = LocalHapticFeedback.current
    val normState = rememberUpdatedState(norm)
    val onNormState = rememberUpdatedState(onNorm)
    val onResetState = rememberUpdatedState(onReset)
    val acc = remember { floatArrayOf(0f, Float.NaN) } // [valor acumulado, último paso]

    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .size(size)
                .pointerInput(Unit) {
                    detectTapGestures(onDoubleTap = {
                        haptics.performHapticFeedback(HapticFeedbackType.LongPress)
                        onResetState.value()
                    })
                }
                .pointerInput(Unit) {
                    val range = 240.dp.toPx() // lo que hay que arrastrar para recorrer toda la rueda
                    detectDragGestures(
                        onDragStart = { acc[0] = normState.value; acc[1] = Float.NaN },
                        onDrag = { change, drag ->
                            change.consume()
                            acc[0] = (acc[0] + (drag.x - drag.y) / range).coerceIn(0f, 1f)
                            val q = (acc[0] * steps).roundToInt() / steps.toFloat()
                            if (q != acc[1]) {
                                acc[1] = q
                                haptics.performHapticFeedback(
                                    if (bipolar && abs(q - 0.5f) < 0.001f) HapticFeedbackType.LongPress
                                    else HapticFeedbackType.TextHandleMove
                                )
                                onNormState.value(q)
                            }
                        }
                    )
                },
            contentAlignment = Alignment.Center
        ) {
            Canvas(Modifier.size(size)) {
                @Suppress("UNUSED_VARIABLE") val redraw = levels.tick
                val g = glowOf(levels)
                val c = center
                val outer = this.size.minDimension / 2f
                // halo plano
                drawCircle(color.copy(alpha = 0.05f + 0.13f * g), outer, c)
                // anillo de luces
                val dots = 36
                val ringR = outer - 5.dp.toPx()
                for (i in 0 until dots) {
                    val a = Math.toRadians(135.0 + 270.0 * i / (dots - 1))
                    val lit = (g * dots - i).coerceIn(0f, 1f)
                    drawCircle(
                        color.copy(alpha = 0.12f + 0.88f * lit),
                        2.2.dp.toPx(),
                        Offset(c.x + cos(a).toFloat() * ringR, c.y + sin(a).toFloat() * ringR)
                    )
                }
                // cuerpo
                val bodyR = outer - 17.dp.toPx()
                drawCircle(Color(0xFF111113), bodyR, c)
                drawCircle(color.copy(alpha = 0.20f + 0.50f * g), bodyR, c, style = Stroke(1.5.dp.toPx()))
                // arco del valor
                val arcR = bodyR - 8.dp.toPx()
                val tl = Offset(c.x - arcR, c.y - arcR)
                val sz = Size(arcR * 2, arcR * 2)
                val sw = 4.dp.toPx()
                drawArc(Color(0xFF2A2A2E), 135f, 270f, false, tl, sz, style = Stroke(sw, cap = StrokeCap.Round))
                if (bipolar) {
                    val sweep = (norm - 0.5f) * 270f
                    if (abs(sweep) > 0.5f) drawArc(color, 270f, sweep, false, tl, sz, style = Stroke(sw, cap = StrokeCap.Round))
                } else if (norm > 0.002f) {
                    drawArc(color, 135f, norm * 270f, false, tl, sz, style = Stroke(sw, cap = StrokeCap.Round))
                }
                // marca del valor actual
                val ang = Math.toRadians((135f + 270f * norm).toDouble())
                drawLine(
                    Color.White,
                    Offset(c.x + cos(ang).toFloat() * (arcR - 13.dp.toPx()), c.y + sin(ang).toFloat() * (arcR - 13.dp.toPx())),
                    Offset(c.x + cos(ang).toFloat() * (arcR - 3.dp.toPx()), c.y + sin(ang).toFloat() * (arcR - 3.dp.toPx())),
                    3.dp.toPx(), StrokeCap.Round
                )
            }
            BasicText(
                valueText,
                style = TextStyle(color = Color.White, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, textAlign = TextAlign.Center)
            )
        }
        Spacer(Modifier.height(6.dp))
        BasicText(label, style = TextStyle(color = EqGray, fontSize = 13.sp, fontWeight = FontWeight.Medium))
    }
}
