package com.parrasoftware.bichoaudio.ui.equalizer

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.parrasoftware.bichoaudio.AjustesState

// Texto "Ajustes" al final de la pantalla del ecualizador: abre la pantalla de ajustes
@Composable
fun AjustesEntry(accent: Color) {
    Text(
        "Ajustes",
        color = accent,
        fontSize = 14.sp,
        textAlign = TextAlign.Center,
        modifier = Modifier.fillMaxWidth().clickable { AjustesState.visible = true }.padding(vertical = 16.dp)
    )
}
