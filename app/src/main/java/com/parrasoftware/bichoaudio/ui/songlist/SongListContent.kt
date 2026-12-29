package com.parrasoftware.bichoaudio.ui.songlist

import com.parrasoftware.bichoaudio.Quality
import com.parrasoftware.bichoaudio.cachedQuality
import com.parrasoftware.bichoaudio.losslessMime

/** Calidad de una canción: primero el análisis real del archivo; si aún no existe, el tipo de archivo. */
private fun effectiveQuality(s: UiSong): Quality? =
    cachedQuality(s.id) ?: when (losslessMime(s.mime)) {
        true -> Quality.LOSSLESS
        false -> Quality.LOSSY
        null -> null
    }

/** Se ejecuta en Dispatchers.Default; la UI solo recibe listas ya ordenadas y agrupadas. */
internal fun buildTabContent(tab: ListTab, songs: List<UiSong>): TabContent {
    val entries: List<GridEntry> = when (tab) {
        ListTab.ALL -> songs.sortedByKey { it.title }.map(::songEntry)
        ListTab.FAVORITES -> songs.filter { it.isFavorite }.sortedByKey { it.title }.map(::songEntry)
        ListTab.RECENT -> songs.sortedByDescending { it.dateAddedSec }.take(200).map(::songEntry)
        ListTab.HIRES -> songs.filter { effectiveQuality(it) == Quality.HIRES }
            .sortedByKey { it.title }.map(::songEntry)
        ListTab.LOSSLESS -> songs.filter {
            val q = effectiveQuality(it)
            q == Quality.HIRES || q == Quality.LOSSLESS
        }.sortedByKey { it.title }.map(::songEntry)
        ListTab.MOST_PLAYED -> songs.filter { it.playCount > 0 }
            .sortedByDescending { it.playCount }.take(200).map(::songEntry)
        ListTab.ARTISTS -> groupEntries(tab, songs) { _, l -> countText(l.size) }.sortedByKey { it.title }
        ListTab.ALBUMS -> groupEntries(tab, songs) { _, l -> l.firstOrNull()?.artist ?: "" }
            .sortedByKey { it.title }
        ListTab.GENRES -> groupEntries(tab, songs) { _, l -> countText(l.size) }.sortedByKey { it.title }
    }

    if (!tab.alphabetical) return TabContent(entries, CharArray(0), emptyMap())

    val letters = CharArray(entries.size) { letterOf(entries[it].title.sortKey()) }
    val start = LinkedHashMap<Char, Int>()
    for (i in letters.indices) start.putIfAbsent(letters[i], i)
    return TabContent(entries, letters, start)
}

/** Canciones que pertenecen a un artista / álbum / género (para reproducirlas al tocar el grupo). */
fun songsInGroup(tab: ListTab, groupKey: String, songs: List<UiSong>): List<UiSong> =
    songs.filter { groupName(tab, it) == groupKey }

private fun groupName(tab: ListTab, s: UiSong): String {
    val raw = when (tab) {
        ListTab.ARTISTS -> s.artist
        ListTab.ALBUMS -> s.album
        ListTab.GENRES -> s.genre
        else -> null
    }
    return raw?.takeIf { it.isNotBlank() } ?: "Unknown"
}

private fun songEntry(s: UiSong) = GridEntry(
    key = "s${s.id}",
    title = s.title,
    subtitle = s.artist,
    cover = s.cover,
    mime = s.mime,
    songId = s.id,
    groupKey = null,
)

private fun groupEntries(
    tab: ListTab,
    songs: List<UiSong>,
    subtitle: (String, List<UiSong>) -> String,
): List<GridEntry> =
    songs.groupBy { groupName(tab, it) }
        .map { (name, list) ->
            GridEntry(
                key = "g${tab.name}:$name",
                title = name,
                subtitle = subtitle(name, list),
                cover = list.firstOrNull { it.cover != null }?.cover,
                mime = null,
                songId = null,
                groupKey = name,
            )
        }

private fun countText(n: Int) = if (n == 1) "1 song" else "$n songs"

private inline fun <T> List<T>.sortedByKey(crossinline text: (T) -> String): List<T> =
    map { it to text(it).sortKey() }.sortedBy { it.second }.map { it.first }
