package com.parrasoftware.bichoaudio.ui.songlist

import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.window.Dialog
import com.parrasoftware.bichoaudio.ClipScreen

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.longPressDemo(songId: Any?, onClick: () -> Unit): Modifier {
    val context = LocalContext.current
    var showMenu by remember { mutableStateOf(false) }
    var clipUri by remember { mutableStateOf<Uri?>(null) }

    val picker = rememberLauncherForActivityResult(
        ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) clipUri = uri
    }

    if (showMenu) {
        AlertDialog(
            onDismissRequest = { showMenu = false },
            title = { Text("Clip de la canción") },
            text = { Text("¿Quieres agregar un video corto de 8 segundos a esta canción?") },
            confirmButton = {
                TextButton(onClick = {
                    showMenu = false
                    picker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.VideoOnly))
                }) { Text("Agregar video") }
            },
            dismissButton = {
                TextButton(onClick = { showMenu = false }) { Text("Cancelar") }
            }
        )
    }

    val uri = clipUri
    if (uri != null && songId != null) {
        Dialog(onDismissRequest = { clipUri = null }) {
            Surface(Modifier.fillMaxSize()) {
                ClipScreen(
                    videoUri = uri,
                    onUse = {
                        val saved = ClipStore.save(context, songId, uri)
                        Toast.makeText(
                            context,
                            if (saved) "Clip guardado" else "No se pudo guardar el clip",
                            Toast.LENGTH_SHORT
                        ).show()
                        clipUri = null
                    }
                )
            }
        }
    }

    return this.combinedClickable(
        onClick = onClick,
        onLongClick = {
            if (songId == null) {
                Toast.makeText(context, "Solo se pueden agregar clips a canciones", Toast.LENGTH_SHORT).show()
            } else {
                showMenu = true
            }
        }
    )
}
