package com.parrasoftware.bichoaudio.ui.equalizer

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.awaitPointerEvent
import androidx.compose.ui.input.pointer.awaitPointerEventScope
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.parrasoftware.bichoaudio.R
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.roundToInt
import kotlin.math.sin

// Paleta tomada de la referencia visual
private val Black = Color(0xFF000000)
private val Surface = Color(0xFF141414)
private val Accent = Color(0xFFFFE066)
private val AccentOff = Color(0xFF5A5A5A)
private val Muted = Color(0xFF8A8A8A)
private val SwitchOn = Color(0xFF2E8BE6)
private val SwitchOff = Color(0xFF3A3A3A)

private const val BANNER_RATIO = 2560f / 946f // proporción original de la imagen, sin estirar

private val Presets = listOf("FLAT", "BASS", "ROCK", "POP", "JAZZ", "VOCAL")
private val FilterTypes = listOf("BELL", "LOW SHELF", "HIGH SHELF", "LOW PASS", "HIGH PASS")
private val BandLabels = listOf("31", "62", "125", "250", "500", "1k", "2k", "4k", "8k", "16k")

@Composable
fun EqualizerScreen(modifier: Modifier = Modifier) {
    var enabled by remember { mutableStateOf(true) }
    var presetIndex by remember { mutableIntStateOf(0) }
    var filterIndex by remember { mutableIntStateOf(0) }
    val gains = remember { mutableStateListOf<Float>().apply { repeat(10) { add(0f) } } }
    var bass by remember { mutableFloatStateOf(0f) }
    var treble by remember { mutableFloatStateOf(0f) }
    var reverb by remember { mutableFloatStateOf(0f) }
    var atmos by remember { mutableFloatStateOf(0f) }

    // t = 1 encendido, 0 apagado. Controla color, gris y opacidad de todo el ecualizador.
    val t by animateFloatAsState(if (enabled) 1f else 0f, tween(450), label = "eqMaster")
    val accent = lerp(AccentOff, Accent, t)

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Black)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Banner(
            saturation = t,
            enabled = enabled,
            onToggle = { enabled = !enabled }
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
                    PillChip(name, selected = i == presetIndex, accent = accent) { presetIndex = i }
                }
            }

            SectionLabel("RESPONSE")
            ResponseCurve(gains = gains, accent = accent)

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
                        onChange = { gains[i] = it }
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
                    PillChip(name, selected = i == filterIndex, accent = accent) { filterIndex = i }
                }
            }

            Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                Knob("Bass", bass, accent) { bass = it }
                Knob("Treble", treble, accent) { treble = it }
            }
            Row(Modifier.fillMaxWidth(), Arrangement.SpaceEvenly) {
                Knob("Reverb", reverb, accent) { reverb = it }
                Knob("Atmos", atmos, accent) { atmos = it }
            }
        }
    }
}

// Banner con esquinas redondeadas, sin estirar, y switch Premium en la esquina inferior derecha.
@Composable
private fun Banner(saturation: Float, enabled: Boolean, onToggle: () -> Unit) {
    val colorMatrix = ColorMatrix().apply { setToSaturation(saturation) }
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(BANNER_RATIO)
            .clip(RoundedCornerShape(24.dp))
    ) {
        Image(
            painter = painterResource(R.drawable.eq_banner),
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
            fontWeight = FontWeight.SemiBold
        )
    }
}

@Composable
private fun ResponseCurve(gains: List<Float>, accent: Color) {
    Canvas(Modifier.fillMaxWidth().height(120.dp)) {
        val w = size.width
        val h = size.height
        for (i in 0..4) {
            val y = h * i / 4f
            drawLine(Color(0xFF1E1E1E), Offset(0f, y), Offset(w, y), strokeWidth = 1.dp.toPx())
        }
        val path = Path()
        val steps = 120
        for (s in 0..steps) {
            val u = s / steps.toFloat()
            val x = w * u
            val y = h / 2f - (curveGain(gains, u) / 12f) * (h / 2f) * 0.9f
            if (s == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        drawPath(
            path = path,
            color = accent,
            style = Stroke(width = 3.dp.toPx(), cap = StrokeCap.Round)
        )
    }
}

// Interpolación suave entre bandas para dibujar la curva.
private fun curveGain(gains: List<Float>, u: Float): Float {
    val pos = u * (gains.size - 1)
    val i = floor(pos).toInt().coerceIn(0, gains.size - 2)
    val f = pos - i
    val smooth = f * f * (3f - 2f * f)
    return gains[i] + (gains[i + 1] - gains[i]) * smooth
}

@Composable
private fun BandSlider(label: String, value: Float, accent: Color, onChange: (Float) -> Unit) {
    val currentValue by rememberUpdatedState(value)
    val currentOnChange by rememberUpdatedState(onChange)
    var heightPx by remember { mutableFloatStateOf(1f) }
    val shown by animateFloatAsState(
        targetValue = value,
        animationSpec = spring(dampingRatio = 0.85f, stiffness = 400f),
        label = "band"
    )
    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(String.format("%+.1f", value), color = accent, fontSize = 9.sp)
        Canvas(
            Modifier
                .width(28.dp)
                .height(180.dp)
                .onSizeChanged { heightPx = it.height.toFloat() }
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, drag ->
                        change.consume()
                        currentOnChange((currentValue - drag / heightPx * 24f).coerceIn(-12f, 12f))
                    }
                }
        ) {
            val cx = size.width / 2f
            drawLine(Color(0xFF2A2A2A), Offset(cx, 0f), Offset(cx, size.height), strokeWidth = 2.dp.toPx(), cap = StrokeCap.Round)
            val y = size.height * (1f - (shown + 12f) / 24f)
            drawRoundRect(
                color = accent,
                topLeft = Offset(0f, y - 6.dp.toPx()),
                size = Size(size.width, 12.dp.toPx()),
                cornerRadius = CornerRadius(6.dp.toPx())
            )
        }
        Text(label, color = Muted, fontSize = 10.sp)
    }
}

@Composable
private fun Knob(name: String, value: Float, accent: Color, onChange: (Float) -> Unit) {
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
                .pointerInput(Unit) {
                    detectVerticalDragGestures { change, drag ->
                        change.consume()
                        currentOnChange((currentValue - drag / 3f).coerceIn(-10f, 10f))
                    }
                }
        ) {
            val r = size.minDimension / 2f
            val c = Offset(size.width / 2f, size.height / 2f)
            drawCircle(color = Color(0xFF0E0E0E), radius = r, center = c)
            drawCircle(color = Color(0xFF2E2E2E), radius = r * 0.82f, center = c)
            // -135° a +135°, 0 apunta arriba
            val angle = Math.toRadians((-135.0 + (shown + 10.0) / 20.0 * 270.0) - 90.0)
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
        Text(
            if (value.roundToInt() == 0) "0" else String.format("%+d", value.roundToInt()),
            color = Color.White,
            fontSize = 12.sp
        )
        Text(name, color = Muted, fontSize = 14.sp)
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
