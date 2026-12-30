package com.parrasoftware.bichoaudio.ui.songlist

import android.content.Context
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

/** Cuenta cuántas veces escuchas cada canción (para la sección "most played"). */
class PlayCounts(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("play_counts", Context.MODE_PRIVATE)

    var counts by mutableStateOf<Map<Long, Int>>(
        prefs.all.mapNotNull { (k, v) ->
            val id = k.toLongOrNull()
            val n = v as? Int
            if (id != null && n != null) id to n else null
        }.toMap()
    )
        private set

    fun increment(id: Long) {
        val n = (counts[id] ?: 0) + 1
        counts = counts + (id to n)
        prefs.edit().putInt(id.toString(), n).apply()
    }
}
