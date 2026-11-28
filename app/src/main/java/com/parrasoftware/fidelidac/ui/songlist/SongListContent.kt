package com.parrasoftware.fidelidac.ui.songlist

/** Se ejecuta en Dispatchers.Default; la UI solo recibe listas ya ordenadas y agrupadas. */
internal fun buildTabContent(tab: ListTab, songs: List<UiSong>): TabContent {
    val entries: List<GridEntry> = when (tab) {
        ListTab.ALL -> songs.sortedByKey { it.title }.map(::songEntry)
        ListTab.FAVORITES -> songs.filter { it.isFavorite }.sortedByKey { it.title }.map(::songEntry)
        ListTab.RECENT -> songs.sortedByDescending { it.dateAddedSec }.take(200).map(::songEntry)
        ListTab.MOST_PLAYED -> songs.filter { it.playCount > 0 }
            .sortedByDescending { it.playCount }.take(200).map(::songEntry)
        ListTab.ARTISTS -> groupEntries(tab, songs, { it.artist }) { _, l -> countText(l.size) }
            .sortedByKey { it.title }
        ListTab.ALBUMS -> groupEntries(tab, songs, { it.album }) { _, l ->
            l.firstOrNull()?.artist ?: ""
        }.sortedByKey { it.title }
        ListTab.GENRES -> groupEntries(tab, songs, { it.genre }) { _, l -> countText(l.size) }
            .sortedByKey { it.title }
        ListTab.YEAR -> groupEntries(tab, songs, { it.year?.takeIf { y -> y > 0 }?.toString() }) { _, l ->
            countText(l.size)
        }.sortedByDescending { it.title.toIntOrNull() ?: -1 }
    }

    if (!tab.alphabetical) return TabContent(entries, CharArray(0), emptyMap())

    val letters = CharArray(entries.size) { letterOf(entries[it].title.sortKey()) }
    val start = LinkedHashMap<Char, Int>()
    for (i in letters.indices) start.putIfAbsent(letters[i], i)
    return TabContent(entries, letters, start)
}

private fun songEntry(s: UiSong) = GridEntry(
    key = "s${s.id}",
    title = s.title,
    subtitle = "${s.artist} - ${s.album}",
    cover = s.cover,
    isHiRes = s.isHiRes,
    songId = s.id,
    groupKey = null,
)

private fun groupEntries(
    tab: ListTab,
    songs: List<UiSong>,
    selector: (UiSong) -> String?,
    subtitle: (String, List<UiSong>) -> String,
): List<GridEntry> =
    songs.groupBy { selector(it)?.takeIf(String::isNotBlank) ?: "Unknown" }
        .map { (name, list) ->
            GridEntry(
                key = "g${tab.name}:$name",
                title = name,
                subtitle = subtitle(name, list),
                cover = list.firstOrNull { it.cover != null }?.cover,
                isHiRes = false,
                songId = null,
                groupKey = name,
            )
        }

private fun countText(n: Int) = if (n == 1) "1 song" else "$n songs"

private inline fun <T> List<T>.sortedByKey(crossinline text: (T) -> String): List<T> =
    map { it to text(it).sortKey() }.sortedBy { it.second }.map { it.first }
