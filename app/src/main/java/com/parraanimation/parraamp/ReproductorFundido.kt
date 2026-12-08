package com.parraanimation.parraamp

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale

// Estilo 3: portada que suena a pantalla completa, nítida arriba y fundida hasta los controles
@Composable
internal fun FadeCover(art: ImageBitmap?, modifier: Modifier = Modifier) {
    Box(modifier.background(Color.Black)) {
        if (art != null) {
            Image(
                bitmap = art,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                alignment = Alignment.TopCenter,
                contentScale = ContentScale.Crop
            )
        }
        Box(
            Modifier.fillMaxSize().background(
                Brush.verticalGradient(
                    0f to Color.Transparent,
                    0.40f to Color.Black.copy(alpha = 0.15f),
                    0.75f to Color.Black.copy(alpha = 0.85f),
                    1f to Color.Black
                )
            )
        )
    }
}
