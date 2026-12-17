package com.parrasoftware.fidelidac.ui.songlist

import android.widget.Toast
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Modifier.longPressDemo(onClick: () -> Unit): Modifier {
    val context = LocalContext.current
    return this.combinedClickable(
        onClick = onClick,
        onLongClick = {
            Toast.makeText(context, "Agregar video (próximamente)", Toast.LENGTH_SHORT).show()
        }
    )
}
