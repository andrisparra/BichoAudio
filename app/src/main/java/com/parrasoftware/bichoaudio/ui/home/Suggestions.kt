package com.parrasoftware.bichoaudio.ui.home

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import com.parrasoftware.bichoaudio.PlayerState
import com.parrasoftware.bichoaudio.Track
import kotlinx.coroutines.delay

@Composable
fun rememberSuggestion(state: PlayerState, tracks: List<Track>): State<Track?> {
    val result = remember { mutableStateOf<Track?>(null) }
    LaunchedEffect(state.item?.mediaId, state.isPlaying) {
        result.value = null
        if (!state.isPlaying || tracks.size < 2) return@LaunchedEffect
        while (true) {
            delay(20_000)
            if (!state.isPlaying) break
            val current = state.item?.mediaId
            result.value = tracks.filter { it.id.toString() != current }.randomOrNull()
            delay(5_000)
            result.value = null
        }
    }
    return result
}
