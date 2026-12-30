package com.parrasoftware.bichoaudio.ui.home

import androidx.compose.runtime.Composable

// Temporizador de sugerencias: cada 20 s elige una cancion distinta y la muestra 5 s
// (se conecta en PlayerScreen; aqui solo esta la logica)
@Composable
fun rememberSuggestionTimer(playing: Boolean, currentId: String?, candidates: () -> List<Long>): Long? = null
