package com.parrasoftware.bichoaudio

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.BoxWithConstraintsScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource

/**
 * Logo Hi-Res dentro de la portada, esquina inferior derecha.
 * Va en la misma capa que la portada: respira, se encoge en pausa y se mueve con su canción.
 * Medidas relativas al ancho de la portada (maxWidth).
 */
@Composable
fun BoxWithConstraintsScope.CoverHiResBadge(visible: Boolean, cd: Boolean = false) {
    val w = maxWidth
    AnimatedVisibility(
        visible = visible,
        modifier = Modifier.align(Alignment.BottomEnd).padding(end = w * 0.049f, bottom = w * 0.036f),
        enter = fadeIn(tween(700, easing = FastOutSlowInEasing)),
        exit = fadeOut(tween(450, easing = FastOutSlowInEasing))
    ) {
        Image(
            painter = painterResource(if (cd) R.drawable.cd_quality_logo else R.drawable.hires_audio),
            contentDescription = "Hi-Res Audio",
            contentScale = ContentScale.Fit,
            modifier = Modifier.size(w * 0.105f)
        )
    }
}
