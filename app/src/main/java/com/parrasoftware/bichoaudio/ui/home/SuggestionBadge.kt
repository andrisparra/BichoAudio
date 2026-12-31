package com.parrasoftware.bichoaudio.ui.home

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.parrasoftware.bichoaudio.R

@Composable
fun SuggestionBadge(visible: Boolean) {
    AnimatedVisibility(visible = visible, enter = fadeIn(tween(700)), exit = fadeOut(tween(700))) {
        Image(
            painter = painterResource(R.drawable.sugerencia_logo),
            contentDescription = "Suggestion",
            modifier = Modifier.height(44.dp),
        )
    }
}
