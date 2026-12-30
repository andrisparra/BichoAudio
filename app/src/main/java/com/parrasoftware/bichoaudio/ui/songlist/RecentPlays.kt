package com.parrasoftware.bichoaudio.ui.songlist

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Guarda cuándo se escuchó por última vez cada canción (para la sección "Reproducido recientemente"). */
class RecentPlays(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("recent_plays", Context.MODE_PRIVATE)

    var times by mutableStateOf<Map<Long, Long>>(
        prefs.all.mapNotNull { (k, v) ->
            val id = k.toLongOrNull()
            val t = v as? Long
            if (id != null && t != null) id to t else null
        }.toMap()
    )
        private set

    fun record(id: Long) {
        val now = System.currentTimeMillis()
        times = times + (id to now)
        prefs.edit().putLong(id.toString(), now).apply()
    }
}
