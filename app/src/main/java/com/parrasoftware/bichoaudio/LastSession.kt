package com.parrasoftware.bichoaudio

import android.content.Context

/** Guarda la cola, la canción y la posición para reabrir la app justo donde se quedó. */
class LastSession(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("last_session", Context.MODE_PRIVATE)

    class Saved(val ids: List<Long>, val index: Int, val positionMs: Long)

    fun saveIds(ids: List<Long>) {
        prefs.edit().putString("ids", ids.joinToString(",")).apply()
    }

    fun saveIndex(index: Int) {
        val e = prefs.edit()
        // Si cambió de canción, la posición vuelve a 0; si es la misma, se conserva la guardada.
        if (prefs.getInt("index", -1) != index) e.putLong("pos", 0L)
        e.putInt("index", index).apply()
    }

    fun savePosition(ms: Long) {
        prefs.edit().putLong("pos", ms.coerceAtLeast(0L)).apply()
    }

    fun load(): Saved? {
        val raw = prefs.getString("ids", null)?.takeIf { it.isNotEmpty() } ?: return null
        val ids = raw.split(",").mapNotNull { it.toLongOrNull() }
        if (ids.isEmpty()) return null
        return Saved(ids, prefs.getInt("index", 0), prefs.getLong("pos", 0L))
    }
}
