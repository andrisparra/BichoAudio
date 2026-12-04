package com.parraanimation.parraamp

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/**
 * Insignia Hi-Res en la esquina inferior izquierda de la portada de adelante.
 * Aparece y desaparece con fundido suave; solo se muestra en canciones Hi-Res.
 * cy = centro vertical de la portada, coverS = lado de la portada.
 */
@Composable
fun BoxScope.HiResCorner(
    visible: Boolean,
    screenW: Dp,
    cy: Dp,
    coverS: Dp,
    modifier: Modifier = Modifier
) {
    val badge = 64.dp
    val pad = 12.dp
    val left = screenW / 2 - coverS / 2 + pad
    val top = cy + coverS / 2 - badge - pad
    AnimatedVisibility(
        visible = visible,
        modifier = modifier.align(Alignment.TopStart).offset(x = left, y = top),
        enter = fadeIn(tween(700, easing = FastOutSlowInEasing)) +
                scaleIn(initialScale = 0.92f, animationSpec = tween(700, easing = FastOutSlowInEasing)),
        exit = fadeOut(tween(450, easing = FastOutSlowInEasing))
    ) {
        Image(
            painter = painterResource(R.drawable.hires_audio),
            contentDescription = "Hi-Res Audio",
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(badge)
        )
    }
}
