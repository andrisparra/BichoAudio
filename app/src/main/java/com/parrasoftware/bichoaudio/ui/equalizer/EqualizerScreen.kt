package com.parrasoftware.bichoaudio.ui.equalizer

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.foundation.layout.Spacer
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.painter.BitmapPainter
import android.graphics.BitmapFactory
import android.content.Context
import android.media.AudioManager
import android.media.AudioDeviceInfo
import androidx.compose.ui.window.Dialog
import com.parraanimation.parraamp.AutoEqLibrary
import com.parraanimation.parraamp.AutoEqPreset
import com.parraanimation.parraamp.FidelidacFx
import com.parraanimation.parraamp.biquadMagnitudeDb
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.roundToInt
import com.parraanimation.parraamp.SpectrumView
import com.parraanimation.parraamp.VizLive
import kotlin.math.log10
import kotlin.math.exp
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.foundation.basicMarquee
import com.parraanimation.parraamp.InfoReproduccion
import kotlinx.coroutines.delay
import androidx.compose.material3.LocalTextStyle
import androidx.compose.ui.text.font.DeviceFontFamilyName
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import kotlin.math.sin

// Paleta tomada de la referencia visual
private val Black = Color(0xFF000000)
private val Surface = Color(0xFF141414)
private val Accent = Color(0xFFFFE066)
private val AccentOff = Color(0xFF5A5A5A)
private val Muted = Color(0xFF8A8A8A)
private val SwitchOn = Color(0xFF2E8BE6)
private val SwitchOff = Color(0xFF3A3A3A)
private val LedCyan = Color(0xFF00E5FF)
private val LedBlue = Color(0xFF2E8BE6)
private val LedOff = Color(0xFF2A2A2A)

private const val BANNER_RATIO = 1920f / 822f // proporción original de la imagen, sin estirar

private val Presets = listOf("FLAT", "BASS", "ROCK", "POP", "JAZZ", "VOCAL")

// Ganancias (dB) de cada preset de las 10 bandas. Son valores de ejemplo; se ajustan a tu gusto.
private val PresetGains = listOf(
    FloatArray(10),
    floatArrayOf(6f, 5f, 3f, 1f, 0f, 0f, 0f, 0f, 0f, 0f),
    floatArrayOf(5f, 4f, 2f, -1f, -2f, 0f, 2f, 3f, 4f, 4f),
    floatArrayOf(-1f, 1f, 3f, 4f, 3f, 0f, -1f, -1f, 1f, 2f),
    floatArrayOf(3f, 2f, 1f, 2f, -2f, -2f, 0f, 1f, 2f, 3f),
    floatArrayOf(-3f, -2f, -1f, 1f, 3f, 4f, 3f, 2f, 0f, -1f)
)

private val FilterTypes = listOf("BELL", "LOW SHELF", "HIGH SHELF", "LOW PASS", "HIGH PASS")
private val FilterCodes = intArrayOf(
    FidelidacFx.TYPE_PEAK,
    FidelidacFx.TYPE_LOW_SHELF,
    FidelidacFx.TYPE_HIGH_SHELF,
    FidelidacFx.TYPE_LOW_PASS,
    FidelidacFx.TYPE_HIGH_PASS
)
private val BandLabels = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

// Toda la tipografía del ecualizador usa Roboto Medium (sans-serif-medium en Android).
private val EqFont = FontFamily(Font(DeviceFontFamilyName("sans-serif-medium"), FontWeight.Medium))

@Composable
fun EqualizerScreen(bannerPainter: Painter? = null, modifier: Modifier = Modifier) {
    CompositionLocalProvider(
        LocalTextStyle provides TextStyle(fontFamily = EqFont, fontWeight = FontWeight.Medium)
    ) {
        EqualizerContent(bannerPainter, modifier)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EqualizerContent(bannerPainter: Painter? = null, modifier: Modifier = Modifier) {
    val ctx = LocalContext.current.applicationContext
    // Banner incluido en assets/eq_banner.jpg (no depende de R)
    val bannerBitmap = remember(ctx) {
        ctx.assets.open("eq_banner.jpg").use { BitmapFactory.decodeStream(it) }.asImageBitmap()
    }
    val banner = bannerPainter ?: remember(bannerBitmap) { BitmapPainter(bannerBitmap) }
    // Carga los ajustes guardados del motor (es seguro llamarlo varias veces)
    remember(ctx) {
        FidelidacFx.init(ctx)
        FidelidacFx.restoreAutoEq()
    }

    var enabled by remember { mutableStateOf(FidelidacFx.enabled) }
    var presetIndex by remember { mutableIntStateOf(FidelidacFx.loadPref("eq_chip")?.toIntOrNull() ?: 0) }
    var selectedBand by remember { mutableIntStateOf(0) }
    var filterIndex by remember {
        mutableIntStateOf(FilterCodes.indexOf(FidelidacFx.eqType[0]).coerceAtLeast(0))
    }
    val gains = remember { mutableStateListOf<Float>().apply { FidelidacFx.eqDb.forEach { add(it) } } }
    var bass by remember { mutableFloatStateOf(FidelidacFx.bassDb.coerceIn(0f, 10f)) }
    var treble by remember { mutableFloatStateOf(FidelidacFx.trebleDb.coerceIn(0f, 10f)) }
    var reverb by remember { mutableFloatStateOf(FidelidacFx.reverb * 10f) }
    var atmos by remember { mutableFloatStateOf(FidelidacFx.stereo * 10f) }
    var vocal by remember { mutableFloatStateOf(FidelidacFx.voiceGain.coerceIn(0f, 1f)) }
    var autoEqName by remember { mutableStateOf(FidelidacFx.autoEqName) }
    var showSheet by remember { mutableStateOf(false) }
    var reverbName by remember { mutableStateOf(FidelidacFx.loadPref("reverb_name")) }
    var showReverb by remember { mutableStateOf(false) }
    var presets by remember { mutableStateOf<List<AutoEqPreset>?>(null) }
    // Sube en cada cambio para repintar la curva
    var tick by remember { mutableIntStateOf(0) }

    LaunchedEffect(showSheet) {
        if (showSheet && presets == null) presets = AutoEqLibrary.load(ctx)
    }

    // t = 1 encendido, 0 apagado. Controla color, gris y opacidad de todo el ecualizador.
    val t by animateFloatAsState(if (enabled) 1f else 0f, tween(450), label = "eqMaster")
    val accent = lerp(AccentOff, Accent, t)
    // Con AutoEQ activo, las bandas siguen al perfil y no se tocan a mano
    val locked = autoEqName != null

    fun reloadGains() {
        gains.clear()
        FidelidacFx.eqDb.forEach { gains.add(it) }
    }

    fun setBand(i: Int, v: Float) {
        gains[i] = v
        FidelidacFx.setEq(i, v)
        tick++
    }

    fun clearAuto() {
        if (autoEqName == null) return
        FidelidacFx.clearAutoEq()
        autoEqName = null
        reloadGains()
        filterIndex = FilterCodes.indexOf(FidelidacFx.eqType[selectedBand]).coerceAtLeast(0)
        tick++
    }

    fun resetEq() {
        FidelidacFx.resetEqualizer()
        autoEqName = null
        reloadGains()
        bass = 0f
        treble = 0f
        filterIndex = FilterCodes.indexOf(FidelidacFx.eqType[selectedBand]).coerceAtLeast(0)
        tick++
    }

    fun guardarPerfil(tipo: String): String {
        val item = FidelidacFx.player?.currentMediaItem
        return FidelidacFx.guardarPerfil(
            tipo,
            item?.mediaId,
            item?.mediaMetadata?.albumTitle?.toString(),
            FidelidacFx.outputKey(ctx)
        )
    }

    fun applyReverb(p: ReverbPreset) {
        FidelidacFx.setReverbPreset(p.room, p.damp, p.wet)
        reverbName = if (p.wet <= 0f) null else p.name
        FidelidacFx.savePref("reverb_name", reverbName)
        reverb = p.wet * 10f
        tick++
    }

    fun applyPreset(i: Int) {
        presetIndex = i
        FidelidacFx.savePref("eq_chip", i.toString())
        clearAuto()
        PresetGains[i].forEachIndexed { band, v -> setBand(band, v) }
    }

    fun selectBand(i: Int) {
        selectedBand = i
        filterIndex = FilterCodes.indexOf(FidelidacFx.eqType[i]).coerceAtLeast(0)
    }

    fun pickFilter(i: Int) {
        if (locked) return
        filterIndex = i
        FidelidacFx.setBandType(selectedBand, FilterCodes[i])
        tick++
    }

    val curve = remember(tick, gains.toList(), bass, treble, autoEqName) { buildResponseCurve() }

    Box(Modifier.fillMaxSize().background(Black)) {
    // Visualizador de fondo, opaco para no afectar la lectura
    SpectrumView(
        style = VizLive.style,
        isPlaying = VizLive.playing,
        color = VizLive.color,
        modifier = Modifier.fillMaxSize().alpha(0.25f)
    )
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(start = 16.dp, top = 16.dp, end = 16.dp, bottom = 40.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Banner(
            painter = banner,
            saturation = t,
            enabled = enabled,
            onToggle = {
                enabled = !enabled
                FidelidacFx.setEnabled(enabled)
                tick++
            }
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .alpha(0.4f + 0.6f * t)
                .blockInput(!enabled),
            verticalArrangement = Arrangement.spacedBy(18.dp)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Presets.forEachIndexed { i, name ->
                    PillChip(name, selected = i == presetIndex, accent = accent) { applyPreset(i) }
                }
            }

            SectionLabel("RESPONSE")
            ResponseCurve(curve = curve, accent = accent)

            SectionLabel("BANDS")
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                BandLabels.forEachIndexed { i, label ->
                    BandSlider(
                        label = label,
                        value = gains[i],
                        accent = accent,
                        selected = i == selectedBand,
                        editable = !locked,
                        onSelect = { selectBand(i) },
                        onChange = { setBand(i, it) }
                    )
                }
            }

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterTypes.forEachIndexed { i, name ->
                    PillChip(name, selected = i == filterIndex, accent = accent) { pickFilter(i) }
                }
            }

            Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                AutoEqButton(
                    label = autoEqName ?: "AutoEQ",
                    active = locked,
                    accent = accent,
                    onClick = { showSheet = true }
                )
                AutoEqButton(
                    label = reverbName ?: "AutoReverb",
                    active = reverbName != null,
                    accent = accent,
                    onClick = { showReverb = true }
                )
            }

            Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                Knob("Bass", bass, 0f, 10f, accent) {
                    bass = it
                    FidelidacFx.setBass(it)
                    tick++
                }
                Knob("Treble", treble, 0f, 10f, accent) {
                    treble = it
                    FidelidacFx.setTreble(it)
                    tick++
                }
            }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                Knob("Reverb", reverb, 0f, 10f, accent) {
                    reverb = it
                    reverbName = null
                    FidelidacFx.savePref("reverb_name", null)
                    FidelidacFx.setReverb(it / 10f)
                    tick++
                }
                Knob("Atmos", atmos, 0f, 10f, accent) {
                    atmos = it
                    FidelidacFx.setStereo(it / 10f)
                    tick++
                }
            }

            VocalBar(
                value = vocal,
                accent = accent,
                onChange = {
                    vocal = it
                    FidelidacFx.setVoice(it)
                    tick++
                }
            )
        }
        ExtraControls(accent = accent, onResetEq = { resetEq() })
        EasyTools(accent = accent, onPerfil = { guardarPerfil(it) })
        DacSection(accent = accent)
    }
    Cintillo(Modifier.align(Alignment.BottomCenter))
    }

    if (showSheet) {
        val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
        ModalBottomSheet(
            onDismissRequest = { showSheet = false },
            sheetState = sheetState,
            containerColor = Surface
        ) {
            AutoEqSheet(
                presets = presets,
                activeName = autoEqName,
                onPick = { p ->
                    p.activate()
                    autoEqName = p.name
                    reloadGains()
                    tick++
                    showSheet = false
                },
                onClear = {
                    clearAuto()
                    showSheet = false
                }
            )
        }
    }

    if (showReverb) {
        ReverbDialog(
            onPick = { p ->
                applyReverb(p)
                showReverb = false
            },
            onDismiss = { showReverb = false }
        )
    }
}

private class ReverbPreset(val name: String, val room: Float, val damp: Float, val wet: Float)

// Valores aproximados de cada ambiente: tamaño de sala, amortiguación y mezcla. Se pueden afinar al oído.
private val ReverbPresets = listOf(
    ReverbPreset("Apagado", 0.84f, 0.2f, 0f),
    ReverbPreset("Auditorio", 0.90f, 0.35f, 0.30f),
    ReverbPreset("Eco", 0.80f, 0.10f, 0.25f),
    ReverbPreset("Escenario", 0.86f, 0.25f, 0.25f),
    ReverbPreset("Estadio", 0.93f, 0.15f, 0.35f),
    ReverbPreset("Estudio", 0.60f, 0.50f, 0.15f),
    ReverbPreset("Gran salón", 0.88f, 0.30f, 0.28f),
    ReverbPreset("Ligera reverberación", 0.70f, 0.40f, 0.12f),
    ReverbPreset("Sala pequeña", 0.65f, 0.45f, 0.18f)
)

@Composable
private fun ReverbDialog(onPick: (ReverbPreset) -> Unit, onDismiss: () -> Unit) {
    Dialog(onDismissRequest = onDismiss) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(20.dp))
                .background(Color(0xFF222222))
                .padding(vertical = 12.dp)
        ) {
            ReverbPresets.forEach { p ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { onPick(p) }
                        .padding(horizontal = 24.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Canvas(Modifier.size(28.dp)) {
                        drawCircle(
                            color = Color.White,
                            radius = size.minDimension / 2f * 0.85f,
                            style = Stroke(width = 3.dp.toPx())
                        )
                        drawCircle(color = Color.White, radius = size.minDimension / 6f)
                    }
                    Spacer(Modifier.width(20.dp))
                    Text(p.name, color = Color.White, fontSize = 17.sp)
                }
            }
        }
    }
}

// Curva total del ecualizador: graves, agudos y las 10 bandas, en dB.
private fun buildResponseCurve(points: Int = 120): FloatArray {
    val rate = 48000
    val coefs = ArrayList<DoubleArray>(12)
    coefs += FidelidacFx.coefficients(FidelidacFx.TYPE_LOW_SHELF, rate, 120.0, FidelidacFx.bassDb.toDouble(), 1.0)
    coefs += FidelidacFx.coefficients(FidelidacFx.TYPE_HIGH_SHELF, rate, 6000.0, FidelidacFx.trebleDb.toDouble(), 1.0)
    for (i in 0 until FidelidacFx.EQ_BANDS) {
        coefs += FidelidacFx.coefficients(
            FidelidacFx.eqType[i],
            rate,
            FidelidacFx.eqFreq[i].toDouble(),
            FidelidacFx.eqDb[i].toDouble(),
            FidelidacFx.eqQ[i].toDouble()
        )
    }
    return FloatArray(points) { k ->
        val hz = 20.0 * 1000.0.pow(k / (points - 1.0))
        var sum = 0.0
        for (c in coefs) sum += biquadMagnitudeDb(c, hz, rate)
        sum.toFloat()
    }
}

// Banner con esquinas redondeadas, sin estirar, y switch Premium en la esquina inferior derecha.
@Composable
private fun Banner(painter: Painter, saturation: Float, enabled: Boolean, onToggle: () -> Unit) {
    val colorMatrix = ColorMatrix().apply { setToSaturation(saturation) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(BANNER_RATIO)
            .clip(RoundedCornerShape(24.dp))
    ) {
        Image(
            painter = painter,
            contentDescription = "BichoAudio Premium Equalizer",
            contentScale = ContentScale.FillWidth,
            colorFilter = ColorFilter.colorMatrix(colorMatrix),
            modifier = Modifier.fillMaxSize()
        )
        PremiumSwitch(
            checked = enabled,
            onCheckedChange = { onToggle() },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(14.dp)
        )
    }
}

@Composable
private fun PremiumSwitch(
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val progress by animateFloatAsState(
        targetValue = if (checked) 1f else 0f,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 400f),
        label = "switch"
    )
    val trackColor = lerp(SwitchOff, SwitchOn, progress)
    Box(
        modifier = modifier
            .size(width = 64.dp, height = 36.dp)
            .clip(CircleShape)
            .background(trackColor)
            .toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange)
    ) {
        Box(
            modifier = Modifier
                .padding(4.dp)
                .size(28.dp)
                .offset(x = (28f * progress).dp)
                .clip(CircleShape)
                .background(Color.White)
        )
    }
}

@Composable
private fun SectionLabel(text: String) {
    Text(text, color = Muted, fontSize = 11.sp, letterSpacing = 3.sp)
}

@Composable
private fun PillChip(label: String, selected: Boolean, accent: Color, onClick: () -> Unit) {
    val background by animateColorAsState(
        targetValue = if (selected) accent else Surface,
        animationSpec = tween(300),
        label = "chip"
    )
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(50))
            .background(background)
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 9.dp)
    ) {
        Text(
            label,
            color = if (selected) Black else Color.White,
            fontSize = 12.sp,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
private fun AutoEqButton(label: String, active: Boolean, accent: Color, onClick: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(Surface)
            .border(1.dp, if (active) accent else Color(0xFF3A3A3A), shape)
            .clickable(onClick = onClick)
            .padding(horizontal = 22.dp, vertical = 12.dp)
    ) {
        Text(
            label,
            color = if (active) accent else Color.White,
            fontSize = 15.sp,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
private fun ResponseCurve(curve: FloatArray, accent: Color) {
    Canvas(Modifier.fillMaxWidth().height(120.dp)) {
        val w = size.width
        val h = size.height
        for (i in 0..4) {
            val y = h * i / 4f
            drawLine(Color(0xFF1E1E1E), Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
        }
        val path = Path()
        for (i in curve.indices) {
            val x = w * i / (curve.size - 1f)
            val db = curve[i].coerceIn(-12f, 12f)
            val y = h / 2f - (db / 12f) * (h / 2f) * 0.9f
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = accent,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

@Composable
private fun BandSlider(
    label: String,
    value: Float,
    accent: Color,
    selected: Boolean,
    editable: Boolean,
    onSelect: () -> Unit,
    onChange: (Float) -> Unit
) {
    val currentValue by rememberUpdatedState(value)
    val currentOnChange by rememberUpdatedState(onChange)
    var heightPx by remember { mutableFloatStateOf(1f) }
    val shown by animateFloatAsState(
        targetValue = value,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f),
        label = "band"
    )
    val tint = if (editable) accent else AccentOff
    Column(
        modifier = Modifier.clickable(onClick = onSelect),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Text(String.format("%+.1f", value), color = tint, fontSize = 9.sp)
        Canvas(
            Modifier
                .width(28.dp)
                .height(180.dp)
                .onSizeChanged { heightPx = it.height.toFloat() }
                .pointerInput(editable) {
                    if (editable) {
                        detectVerticalDragGestures { change, drag ->
                            change.consume()
                            currentOnChange((currentValue - drag / heightPx * 24f).coerceIn(-12f, 12f))
                        }
                    }
                }
        ) {
            val cx = size.width / 2f
            // Línea fina gris y manija horizontal plana, como en el boceto
            drawLine(Color(0xFF3A3A3A), Offset(cx, 0f), Offset(cx, size.height), strokeWidth = 2.dp.toPx())
            val y = size.height * (1f - (shown + 12f) / 24f)
            val tw = 26.dp.toPx()
            val th = 10.dp.toPx()
            drawRoundRect(
                color = tint,
                topLeft = Offset(cx - tw / 2f, y - th / 2f),
                size = Size(tw, th),
                cornerRadius = CornerRadius(th / 2f)
            )
        }
        Text(label, color = if (selected) accent else Muted, fontSize = 10.sp)
    }
}

// Barra horizontal plana: pista fina y manija horizontal, igual que las bandas.
@Composable
private fun VocalBar(value: Float, accent: Color, onChange: (Float) -> Unit) {
    val currentValue by rememberUpdatedState(value)
    val currentOnChange by rememberUpdatedState(onChange)
    var widthPx by remember { mutableFloatStateOf(1f) }
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(28.dp)
                .onSizeChanged { widthPx = it.width.toFloat() }
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { o -> currentOnChange((o.x / widthPx).coerceIn(0f, 1f)) })
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, drag ->
                        change.consume()
                        currentOnChange((currentValue + drag / widthPx).coerceIn(0f, 1f))
                    }
                }
        ) {
            val cy = size.height / 2f
            val line = 2.dp.toPx()
            drawRoundRect(
                color = Color(0xFF3A3A3A),
                topLeft = Offset(0f, cy - line / 2f),
                size = Size(size.width, line),
                cornerRadius = CornerRadius(line / 2f)
            )
            val tw = 26.dp.toPx()
            val th = 10.dp.toPx()
            val x = (value * size.width).coerceIn(tw / 2f, size.width - tw / 2f)
            drawRoundRect(
                color = accent,
                topLeft = Offset(x - tw / 2f, cy - th / 2f),
                size = Size(tw, th),
                cornerRadius = CornerRadius(th / 2f)
            )
        }
        Text("vocals", color = Muted, fontSize = 13.sp)
    }
}

@Composable
private fun Knob(
    name: String,
    value: Float,
    min: Float,
    max: Float,
    accent: Color,
    onChange: (Float) -> Unit
) {
    val currentValue by rememberUpdatedState(value)
    val currentOnChange by rememberUpdatedState(onChange)
    val shown by animateFloatAsState(
        targetValue = value,
        animationSpec = spring(dampingRatio = 0.8f, stiffness = 300f),
        label = "knob"
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            Modifier
                .size(110.dp)
                .pointerInput(min, max) {
                    detectVerticalDragGestures { change, drag ->
                        change.consume()
                        // Arrastre suave: 240 px recorren todo el rango
                        currentOnChange((currentValue - drag * (max - min) / 240f).coerceIn(min, max))
                    }
                }
        ) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(color = Color(0xFF0E0E0E), radius = r, center = c)
            drawCircle(color = Color(0xFF2E2E2E), radius = r * 0.82f, center = c)
            // Mínimo abajo a la izquierda, máximo abajo a la derecha, recorriendo arriba
            val fraction = ((shown - min) / (max - min)).toDouble()
            val angle = Math.toRadians(-135.0 + fraction * 270.0 - 90.0)
            val dx = cos(angle).toFloat()
            val dy = sin(angle).toFloat()
            drawLine(
                color = accent,
                start = Offset(c.x + dx * r * 0.2f, c.y + dy * r * 0.2f),
                end = Offset(c.x + dx * r * 0.65f, c.y + dy * r * 0.65f),
                strokeWidth = 4.dp.toPx(),
                cap = StrokeCap.Round
            )
        }
        Text("${value.roundToInt()}", color = Color.White, fontSize = 12.sp)
        Text(name, color = Muted, fontSize = 14.sp)
    }
}

@Composable
private fun AutoEqSheet(
    presets: List<AutoEqPreset>?,
    activeName: String?,
    onPick: (AutoEqPreset) -> Unit,
    onClear: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    val filtered = remember(presets, query) {
        presets?.let { list ->
            if (query.isBlank()) list else list.filter { it.name.contains(query.trim(), ignoreCase = true) }
        }
    }
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .fillMaxHeight(0.9f)
            .padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("AutoEQ", color = Color.White, fontSize = 20.sp, fontWeight = FontWeight.Medium)
        BasicTextField(
            value = query,
            onValueChange = { query = it },
            singleLine = true,
            textStyle = TextStyle(color = Color.White, fontSize = 16.sp, fontFamily = EqFont),
            cursorBrush = SolidColor(Accent),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(16.dp))
                .background(Color(0xFF1E1E1E))
                .padding(horizontal = 16.dp, vertical = 14.dp),
            decorationBox = { inner ->
                Box {
                    if (query.isEmpty()) Text("Buscar audífono", color = Muted, fontSize = 16.sp)
                    inner()
                }
            }
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (filtered == null) "Cargando…" else "${filtered.size} audífonos",
                color = Muted,
                fontSize = 12.sp
            )
            if (activeName != null) {
                Text(
                    "Quitar AutoEQ",
                    color = Accent,
                    fontSize = 13.sp,
                    modifier = Modifier.clickable(onClick = onClear).padding(4.dp)
                )
            }
        }
        if (filtered == null) {
            Box(Modifier.fillMaxWidth().fillMaxHeight(), contentAlignment = Alignment.Center) {
                CircularProgressIndicator(color = Accent)
            }
        } else {
            LazyColumn(Modifier.fillMaxWidth().fillMaxHeight()) {
                items(filtered, key = { it.id }) { preset ->
                    AutoEqRow(preset = preset, active = preset.name == activeName) { onPick(preset) }
                }
            }
        }
    }
}

@Composable
private fun AutoEqRow(preset: AutoEqPreset, active: Boolean, onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Canvas(Modifier.width(72.dp).height(28.dp)) {
            val c = preset.curve
            val w = size.width
            val h = size.height
            drawLine(Color(0xFF3A3A3A), Offset(0f, h / 2f), Offset(w, h / 2f), strokeWidth = 1.dp.toPx())
            val path = Path()
            for (i in c.indices) {
                val x = w * i / (c.size - 1f)
                val y = h / 2f - (c[i] / 12f).coerceIn(-1f, 1f) * h / 2f * 0.9f
                if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
            }
            drawPath(
                path = path,
                color = if (active) Accent else Color(0xFFBDBDBD),
                style = Stroke(width = 1.5.dp.toPx(), cap = StrokeCap.Round)
            )
        }
        Text(
            preset.name,
            color = if (active) Accent else Color.White,
            fontSize = 15.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
    }
}

// Bloquea toques y arrastres en la parte del ecualizador cuando está apagado.
private fun Modifier.blockInput(blocked: Boolean): Modifier =
    if (!blocked) this else pointerInput(Unit) {
        awaitPointerEventScope {
            while (true) {
                awaitPointerEvent(PointerEventPass.Initial).changes.forEach { it.consume() }
            }
        }
    }


// Deslizador plano horizontal, mismo estilo que la barra de vocales.
@Composable
private fun FlatSlider(
    value: Float,
    min: Float,
    max: Float,
    accent: Color,
    label: String,
    onChange: (Float) -> Unit
) {
    val currentValue by rememberUpdatedState(value)
    val currentOnChange by rememberUpdatedState(onChange)
    var widthPx by remember { mutableFloatStateOf(1f) }
    val norm = ((value - min) / (max - min)).coerceIn(0f, 1f)
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(28.dp)
                .onSizeChanged { widthPx = it.width.toFloat() }
                .pointerInput(Unit) {
                    detectTapGestures(onTap = { o ->
                        currentOnChange(min + (o.x / widthPx).coerceIn(0f, 1f) * (max - min))
                    })
                }
                .pointerInput(Unit) {
                    detectHorizontalDragGestures { change, drag ->
                        change.consume()
                        val n = ((currentValue - min) / (max - min)).coerceIn(0f, 1f) + drag / widthPx
                        currentOnChange(min + n.coerceIn(0f, 1f) * (max - min))
                    }
                }
        ) {
            val cy = size.height / 2f
            val line = 2.dp.toPx()
            drawRoundRect(
                color = Color(0xFF3A3A3A),
                topLeft = Offset(0f, cy - line / 2f),
                size = Size(size.width, line),
                cornerRadius = CornerRadius(line / 2f)
            )
            val tw = 26.dp.toPx()
            val th = 10.dp.toPx()
            val x = (norm * size.width).coerceIn(tw / 2f, size.width - tw / 2f)
            drawRoundRect(
                color = accent,
                topLeft = Offset(x - tw / 2f, cy - th / 2f),
                size = Size(tw, th),
                cornerRadius = CornerRadius(th / 2f)
            )
        }
        Text(label, color = Muted, fontSize = 13.sp)
    }
}

@Composable
private fun ExtraControls(accent: Color, onResetEq: () -> Unit) {
    var balance by remember { mutableFloatStateOf(FidelidacFx.balance) }
    var speed by remember { mutableFloatStateOf(FidelidacFx.speed) }
    var mono by remember { mutableStateOf(FidelidacFx.mono) }
    var espacial by remember { mutableFloatStateOf(FidelidacFx.espacial * 10f) }
    val balanceTexto = when {
        balance < -0.01f -> "Izquierda ${(-balance * 100).roundToInt()}%"
        balance > 0.01f -> "Derecha ${(balance * 100).roundToInt()}%"
        else -> "Centro"
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), Arrangement.Center) {
            Knob("Espacial", espacial, 0f, 10f, accent) {
                espacial = it
                FidelidacFx.setEspacial(it / 10f)
            }
        }
        SectionLabel("BALANCE")
        FlatSlider(balance, -1f, 1f, accent, balanceTexto) {
            balance = it
            FidelidacFx.setBalance(it)
        }
        SectionLabel("VELOCIDAD")
        FlatSlider(speed, 0.5f, 2f, accent, String.format("%.2fx", speed)) {
            speed = it
            FidelidacFx.setSpeed(it)
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
            AutoEqButton(
                label = if (mono) "Mono: activo" else "Mono",
                active = mono,
                accent = accent
            ) {
                mono = !mono
                FidelidacFx.setMono(mono)
            }
            AutoEqButton(label = "Restablecer EQ", active = false, accent = accent, onClick = onResetEq)
        }
    }
}

@Composable
private fun DacSection(accent: Color) {
    val ctx = LocalContext.current
    val am = ctx.getSystemService(Context.AUDIO_SERVICE) as AudioManager
    var refresh by remember { mutableIntStateOf(0) }
    val dac = remember(refresh) {
        am.getDevices(AudioManager.GET_DEVICES_OUTPUTS).firstOrNull {
            it.type == AudioDeviceInfo.TYPE_USB_DEVICE ||
                it.type == AudioDeviceInfo.TYPE_USB_HEADSET ||
                it.type == AudioDeviceInfo.TYPE_USB_ACCESSORY
        }
    }
    var dither by remember { mutableStateOf(FidelidacFx.dither) }
    var shaped by remember { mutableStateOf(FidelidacFx.ditherShaped) }
    val rates = dac?.sampleRates?.filter { it > 0 }?.distinct()?.sorted()
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(16.dp))
            .background(Surface)
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        SectionLabel("DAC")
        Text(
            dac?.productName?.toString() ?: "Ningún DAC USB conectado",
            color = Color.White,
            fontSize = 15.sp
        )
        Text(
            if (rates.isNullOrEmpty()) "Frecuencias: no reportadas por el DAC"
            else "Frecuencias: " + rates.joinToString(" · ") { String.format("%.1f kHz", it / 1000f) },
            color = Muted,
            fontSize = 12.sp
        )
        Text("Remuestreador: pendiente de implementar", color = Muted, fontSize = 12.sp)
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
            AutoEqButton(
                label = if (dither) "Dither: activo" else "Dither: apagado",
                active = dither,
                accent = accent
            ) {
                dither = !dither
                FidelidacFx.setDither(dither)
            }
            AutoEqButton(label = if (shaped) "Modelado: sí" else "Modelado: no", active = shaped, accent = accent) {
                shaped = !shaped
                FidelidacFx.setDitherShaped(shaped)
            }
            AutoEqButton(label = "Actualizar DAC", active = false, accent = accent) { refresh++ }
        }
    }
}

// Herramientas: dos UV (pico y RMS), limitador, perfiles, temporizador, tono y descanso.
@Composable
private fun EasyTools(accent: Color, onPerfil: (String) -> String) {
    var peakDb by remember { mutableFloatStateOf(-120f) }
    var uvPico by remember { mutableFloatStateOf(-40f) }
    var uvRms by remember { mutableFloatStateOf(-40f) }
    var clips by remember { mutableIntStateOf(FidelidacFx.clipCount) }
    var minutes by remember { mutableIntStateOf(FidelidacFx.listenMinutes) }
    var sleepIdx by remember { mutableIntStateOf(0) }
    var keepPitch by remember { mutableStateOf(FidelidacFx.keepPitch) }
    var limiter by remember { mutableStateOf(FidelidacFx.limiterOn) }
    var aviso by remember { mutableStateOf("") }
    val sleepOpciones = listOf(0, 15, 30, 60)
    // Se actualiza en cada cuadro de la pantalla: 120 Hz, o 60 Hz si el panel baja
    LaunchedEffect(Unit) {
        var ultimo = 0L
        while (true) {
            withFrameNanos { now ->
                val dt = if (ultimo == 0L) 0.0083f else ((now - ultimo) / 1_000_000_000f).coerceIn(0.001f, 0.1f)
                ultimo = now
                val pk = FidelidacFx.peakNow
                FidelidacFx.peakNow = 0f
                val sumaRms = FidelidacFx.rmsSum
                val nRms = FidelidacFx.rmsN
                FidelidacFx.rmsSum = 0.0
                FidelidacFx.rmsN = 0L
                val pkDb = if (pk <= 0f) -120f else (20f * log10(pk)).coerceIn(-60f, 6f)
                val rmsDb = if (nRms <= 0L) -120f
                else (10.0 * log10((sumaRms / nRms).coerceAtLeast(1e-12))).toFloat().coerceIn(-60f, 6f)
                peakDb = pkDb
                uvPico = suavizar(uvPico, pkDb.coerceAtLeast(-40f), dt, 0.02f, 0.3f)
                uvRms = suavizar(uvRms, rmsDb.coerceAtLeast(-40f), dt, 0.3f, 0.3f)
                clips = FidelidacFx.clipCount
                minutes = FidelidacFx.listenMinutes
            }
        }
    }
    Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        SectionLabel("UV")
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween) {
            UvMeter(valor = uvPico, titulo = "PICO", accent = accent, modifier = Modifier.weight(1f))
            UvMeter(valor = uvRms, titulo = "RMS", accent = accent, modifier = Modifier.weight(1f))
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceBetween, Alignment.CenterVertically) {
            Text(
                if (peakDb <= -120f) "Pico: --" else String.format("Pico: %.1f dB", peakDb),
                color = Muted,
                fontSize = 12.sp
            )
            AutoEqButton(label = "Clips: $clips", active = clips > 0, accent = accent) {
                FidelidacFx.clipCount = 0
                clips = 0
            }
        }
        AutoEqButton(
            label = if (limiter) "Limitador: sí" else "Limitador: no",
            active = limiter,
            accent = accent
        ) {
            limiter = !limiter
            FidelidacFx.setLimiter(limiter)
        }

        SectionLabel("PERFILES")
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
            AutoEqButton(label = "Canción", active = false, accent = accent) { aviso = onPerfil("cancion") }
            AutoEqButton(label = "Álbum", active = false, accent = accent) { aviso = onPerfil("album") }
        }
        Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
            AutoEqButton(label = "Salida", active = false, accent = accent) { aviso = onPerfil("salida") }
            AutoEqButton(label = "General", active = false, accent = accent) { aviso = onPerfil("general") }
        }
        if (aviso.isNotEmpty()) Text(aviso, color = Muted, fontSize = 12.sp)

        SectionLabel("TEMPORIZADOR")
        AutoEqButton(
            label = if (sleepIdx == 0) "Apagado" else "${sleepOpciones[sleepIdx]} min",
            active = sleepIdx != 0,
            accent = accent
        ) {
            sleepIdx = (sleepIdx + 1) % sleepOpciones.size
            FidelidacFx.setSleepTimer(sleepOpciones[sleepIdx])
        }

        AutoEqButton(
            label = if (keepPitch) "Mantener tono: sí" else "Mantener tono: no",
            active = keepPitch,
            accent = accent
        ) {
            keepPitch = !keepPitch
            FidelidacFx.setKeepPitch(keepPitch)
        }

        if (minutes >= 60) {
            Text(
                "Llevas $minutes min escuchando. Haz una pausa de 5 minutos.",
                color = accent,
                fontSize = 13.sp
            )
            AutoEqButton(label = "Ya descansé", active = false, accent = accent) {
                FidelidacFx.resetListenMinutes()
                minutes = 0
            }
        }
    }
}

private fun suavizar(actual: Float, nuevo: Float, dt: Float, tauSubida: Float, tauBajada: Float): Float {
    val tau = if (nuevo > actual) tauSubida else tauBajada
    return actual + (nuevo - actual) * (1f - exp(-dt / tau))
}

// Aguja tipo UV: escala de -30 a +6 dB, zona roja por encima de 0 dB.
@Composable
private fun UvMeter(valor: Float, titulo: String, accent: Color, modifier: Modifier) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Canvas(Modifier.fillMaxWidth().height(90.dp)) {
            val w = size.width
            val h = size.height
            val r = minOf(w * 0.45f, h * 0.95f)
            val cx = w / 2f
            val cy = h * 0.98f
            val caja = Offset(cx - r, cy - r)
            val marco = Size(r * 2f, r * 2f)
            drawArc(Color(0xFF161616), 180f, 180f, false, caja, marco)
            val aRojo = 30f / 36f
            drawArc(
                color = Color(0xFFFF4D4D),
                startAngle = 180f + 180f * aRojo,
                sweepAngle = 180f * (1f - aRojo),
                useCenter = false,
                topLeft = caja,
                size = marco,
                style = Stroke(width = 6f)
            )
            for (t in listOf(-30, -20, -10, -6, -3, 0, 3, 6)) {
                val a = (t + 30f) / 36f
                val rad = Math.toRadians(180.0 + 180.0 * a)
                val c = cos(rad).toFloat()
                val sn = sin(rad).toFloat()
                drawLine(
                    Color(0xFFBDBDBD),
                    Offset(cx + c * r * 0.82f, cy + sn * r * 0.82f),
                    Offset(cx + c * r * 0.97f, cy + sn * r * 0.97f),
                    strokeWidth = 2f
                )
            }
            val a = ((valor + 30f) / 36f).coerceIn(0f, 1f)
            val rad = Math.toRadians(180.0 + 180.0 * a)
            drawLine(
                accent,
                Offset(cx, cy),
                Offset(cx + cos(rad).toFloat() * r * 0.9f, cy + sin(rad).toFloat() * r * 0.9f),
                strokeWidth = 4f,
                cap = StrokeCap.Round
            )
            drawCircle(Color.White, radius = 5f, center = Offset(cx, cy))
        }
        Text("$titulo ${String.format("%+.1f", valor)} dB", color = Muted, fontSize = 11.sp)
    }
}

// Tipografía del cintillo: Roboto Regular (sans-serif en Android)
private val CintilloFont = FontFamily(Font(DeviceFontFamilyName("sans-serif"), FontWeight.Normal))

// Cintillo inferior: fondo negro, desplazamiento continuo de derecha a izquierda, sin pausas.
@Composable
internal fun Cintillo(modifier: Modifier = Modifier, soloTecnico: Boolean = false) {
    val ctx = LocalContext.current.applicationContext
    var texto by remember { mutableStateOf("") }
    LaunchedEffect(Unit) {
        while (true) {
            texto = InfoReproduccion.texto(ctx, soloTecnico)
            delay(1000)
        }
    }
    var anchoTexto by remember { mutableFloatStateOf(0f) }
    val separacion = with(LocalDensity.current) { 48.dp.toPx() }
    // Velocidad constante, unos 60 px por segundo
    val duracion = (((anchoTexto + separacion) / 60f) * 1000f).toInt().coerceAtLeast(4000)
    val mover = rememberInfiniteTransition(label = "cintillo")
    val t by mover.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(duracion, easing = LinearEasing)),
        label = "cintilloT"
    )
    Box(modifier.fillMaxWidth().background(Color.Black).clipToBounds().padding(horizontal = 8.dp, vertical = 5.dp)) {
        Row(
            Modifier.wrapContentWidth(unbounded = true).graphicsLayer { translationX = -t * (anchoTexto + separacion) }
        ) {
            Text(
                text = texto.ifEmpty { "No playback" },
                color = Color.White,
                fontSize = 11.sp,
                fontFamily = CintilloFont,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                softWrap = false,
                modifier = Modifier.onSizeChanged { anchoTexto = it.width.toFloat() }
            )
            Spacer(Modifier.width(48.dp))
            Text(
                text = texto.ifEmpty { "No playback" },
                color = Color.White,
                fontSize = 11.sp,
                fontFamily = CintilloFont,
                fontWeight = FontWeight.Normal,
                maxLines = 1,
                softWrap = false
            )
        }
    }
}
