package com.parrasoftware.fidelidac.ui.songlist

import androidx.compose.runtime.Immutable
import java.text.Normalizer

/** Modelo de UI. Mapea desde tu modelo actual de canción (MediaStore / Media3). */
@Immutable
data class UiSong(
    val id: Long,
    val title: String,
    val artist: String,
    val album: String,
    val year: Int?,
    val genre: String?,
    /** Lo que use tu cargador de portadas (Uri, ByteArray, File...). Se pasa tal cual a Coil. */
    val cover: Any?,
    val isHiRes: Boolean,
    val dateAddedSec: Long,
    val playCount: Int,
    val isFavorite: Boolean,
)

@Immutable
data class NowPlayingUi(
    val songId: Long,
    val title: String,
    val artist: String,
    val cover: Any?,
    val isPlaying: Boolean,
)

/** Secciones de la pantalla. El orden aquí es el orden del deslizamiento. */
enum class ListTab(val label: String, val alphabetical: Boolean, val emptyText: String) {
    ALL("all songs", true, "No songs found"),
    FAVORITES("favorites", true, "No favorites yet"),
    RECENT("recently added", false, "Nothing added recently"),
    ARTISTS("artists", true, "No artists found"),
    ALBUMS("albums", true, "No albums found"),
    YEAR("year", false, "No years found"),
    GENRES("genres", true, "No genres found"),
    MOST_PLAYED("most played", false, "Play some songs first"),
}

/** Una celda de la cuadrícula: canción o grupo (artista, álbum, año, género). */
@Immutable
data class GridEntry(
    val key: String,
    val title: String,
    val subtitle: String,
    val cover: Any?,
    val isHiRes: Boolean,
    val songId: Long?,
    val groupKey: String?,
)

@Immutable
class TabContent(
    val entries: List<GridEntry>,
    /** Letra de cada entrada (solo secciones alfabéticas). */
    val letters: CharArray,
    private val letterStart: Map<Char, Int>,
) {
    private val sortedLetters = letterStart.keys.sorted()

    fun hasLetter(letter: Char) = letterStart.containsKey(letter)

    /** Índice de la primera entrada de [letter]; si no existe, salta a la siguiente letra que sí. */
    fun indexForLetter(letter: Char): Int {
        if (letter == TOP) return 0
        for (c in sortedLetters) if (c >= letter) return letterStart.getValue(c)
        return (entries.size - 1).coerceAtLeast(0)
    }

    companion object {
        const val TOP = '^'
        const val OTHER = '~' // sin letra latina (japonés, símbolos...) va al final como '#'
    }
}

private val diacritics = Regex("\\p{Mn}+")

internal fun String.sortKey(): String =
    Normalizer.normalize(this, Normalizer.Form.NFD)
        .replace(diacritics, "")
        .lowercase()
        .trimStart { !it.isLetterOrDigit() }

internal fun letterOf(key: String): Char {
    val c = key.firstOrNull() ?: return TabContent.OTHER
    return when (c) {
        in 'a'..'z' -> c.uppercaseChar()
        in '0'..'9' -> '0'
        else -> TabContent.OTHER
    }
}
