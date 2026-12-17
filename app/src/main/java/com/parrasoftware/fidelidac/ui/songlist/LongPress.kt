package com.parrasoftware.fidelidac.ui.songlist

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.composed
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext

@OptIn(ExperimentalFoundationApi::class)
fun Modifier.longPressDemo(onClick: () -> Unit): Modifier = composed {
    val context = LocalContext.current
    this.combinedClickable(
        onClick = onClick,
        onLongClick = {
            Toast.makeText(context, "Agregar video (próximamente)", Toast.LENGTH_SHORT).show()
        }
    )
}
