package com.parraanimation.parraamp

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.material.icons.rounded.RepeatOne
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.Icon
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.unit.dp
import androidx.media3.common.Player
import kotlinx.coroutines.delay

private val ButtonGold = Color(0xFFFCE373)
private val ButtonDark = Color(0xFF26262A)

/**
 * Los cinco botones de debajo de la barra de progreso (siempre visibles):
 * lista de canciones, ecualizador, casete, repetir y aleatorio.
 * Al abrir la pantalla entran uno tras otro; al tocarlos se encogen y rebotan con un resorte suave.
 */
@Composable
fun PlayerButtonsRow(
    shuffle: Boolean,
    repeatMode: Int,
    cassetteOpen: Boolean,
    onList: () -> Unit,
    onEqualizer: () -> Unit,
    onCassette: () -> Unit,
    onRepeat: () -> Unit,
    onShuffle: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        RoundButton(index = 0, active = true, onClick = onList) { tint ->
            Icon(Icons.Rounded.FormatListBulleted, contentDescription = "Song list", tint = tint, modifier = Modifier.size(24.dp))
        }
        RoundButton(index = 1, active = true, onClick = onEqualizer) { tint ->
            Icon(Icons.Rounded.Tune, contentDescription = "Equalizer", tint = tint, modifier = Modifier.size(24.dp))
        }
        RoundButton(index = 2, active = true, gold = cassetteOpen, onClick = onCassette) { tint ->
            CassetteIcon(tint)
        }
        RoundButton(index = 3, active = repeatMode != Player.REPEAT_MODE_OFF, onClick = onRepeat) { tint ->
            Crossfade(targetState = repeatMode == Player.REPEAT_MODE_ONE, animationSpec = tween(200), label = "repeatIcon") { one ->
                Icon(
                    if (one) Icons.Rounded.RepeatOne else Icons.Rounded.Repeat,
                    contentDescription = "Repeat", tint = tint, modifier = Modifier.size(24.dp)
                )
            }
        }
        RoundButton(index = 4, active = shuffle, onClick = onShuffle) { tint ->
            Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle", tint = tint, modifier = Modifier.size(24.dp))
        }
    }
}

@Composable
private fun RoundButton(
    index: Int,
    active: Boolean,
    onClick: () -> Unit,
    gold: Boolean = false,
    icon: @Composable (Color) -> Unit,
) {
    val haptics = LocalHapticFeedback.current
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(
        targetValue = if (pressed) 0.84f else 1f,
        animationSpec = spring(dampingRatio = 0.42f, stiffness = 520f), // rebote al soltar
        label = "buttonPress",
    )
    val bg by animateColorAsState(
        targetValue = when {
            gold -> ButtonGold
            active -> Color.White
            else -> ButtonDark
        },
        animationSpec = tween(240), label = "buttonBg",
    )
    val fg by animateColorAsState(
        targetValue = if (active || gold) Color.Black else Color.White,
        animationSpec = tween(240), label = "buttonFg",
    )
    // Entrada escalonada: cada botón aparece un poquito después del anterior
    val appear = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        delay(55L * index)
        appear.animateTo(1f, spring(dampingRatio = 0.72f, stiffness = Spring.StiffnessLow))
    }

    Box(
        Modifier
            .size(46.dp)
            .graphicsLayer {
                val a = appear.value
                alpha = a.coerceIn(0f, 1f)
                translationY = (1f - a) * 26.dp.toPx()
                val sc = press * (0.8f + 0.2f * a)
                scaleX = sc
                scaleY = sc
            }
            .liquidGlass(tint = bg, shape = CircleShape, tintAlpha = if (active || gold) 0.62f else 0.40f)
            .clickable(interactionSource = interaction, indication = null) {
                haptics.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) { icon(fg) }
}

/** Icono de casete dibujado a mano (Material no trae uno). */
@Composable
private fun CassetteIcon(tint: Color) {
    Canvas(Modifier.size(26.dp)) {
        val w = size.width
        val h = size.height
        val sw = 2.dp.toPx()
        drawRoundRect(tint, Offset(w * 0.06f, h * 0.2f), Size(w * 0.88f, h * 0.6f), CornerRadius(w * 0.1f), style = Stroke(sw))
        drawCircle(tint, w * 0.1f, Offset(w * 0.34f, h * 0.46f), style = Stroke(sw * 0.8f))
        drawCircle(tint, w * 0.1f, Offset(w * 0.66f, h * 0.46f), style = Stroke(sw * 0.8f))
        val p = Path().apply {
            moveTo(w * 0.26f, h * 0.8f)
            lineTo(w * 0.34f, h * 0.62f)
            lineTo(w * 0.66f, h * 0.62f)
            lineTo(w * 0.74f, h * 0.8f)
        }
        drawPath(p, tint, style = Stroke(sw, cap = StrokeCap.Round, join = StrokeJoin.Round))
    }
}
