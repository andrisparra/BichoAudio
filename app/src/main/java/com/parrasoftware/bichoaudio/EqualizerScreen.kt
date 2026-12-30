package com.parrasoftware.bichoaudio

import com.parrasoftware.bichoaudio.ui.equalizer.EqualizerScreen as BichoEqualizerScreen
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.semantics.Role
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.gestures.detectVerticalDragGestures
import androidx.compose.runtime.snapshots.SnapshotStateList
import androidx.compose.ui.graphics.Path
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.Image
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.clip
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChange
import androidx.compose.ui.input.pointer.util.VelocityTracker
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.math.cos
import kotlin.math.exp
import kotlin.math.ln
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin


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
            .graphicsLayer {
                alpha = drawer.progress
                val s = 0.97f + 0.03f * drawer.progress
                scaleX = s
                scaleY = s
            }
            .background(Color.Black)
            .pointerInput(Unit) { detectTapGestures { } } // absorbe los toques para que no lleguen a la pantalla de atrás
    ) {
        // Fondo: el visualizador activo a pantalla completa, atenuado para que el ecualizador se lea
        Box(Modifier.fillMaxSize().graphicsLayer { alpha = 0.55f }) {
            SpectrumView(style = VizLive.style, isPlaying = VizLive.playing, color = VizLive.color, modifier = Modifier.fillMaxSize())
        }
        Box(Modifier.fillMaxSize().background(Color(0xB3000000)))
        BichoEqualizerScreen()
    }
}
