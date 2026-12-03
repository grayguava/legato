package com.grayguava.legato.library

import com.grayguava.legato.base.model.HomeShelf
import com.grayguava.legato.base.model.MoodGenre
import com.grayguava.legato.base.model.MoodGenreSection
import com.grayguava.legato.base.model.ShelfItem
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope

/**
 * Explore as rows: genres to browse, then chart playlists — each shelf its own
 * horizontally scrolling row of cards. Moods, artists and new releases live on
 * Home now, so their rows are no longer built here.
 */
public object ExploreFeed {
    public sealed interface Section {
        public val title: String

        /** A row of genre buttons; [genre] only decides where the row sits. */
        public data class Buttons(
            override val title: String,
            val moods: List<MoodGenre>,
            val genre: Boolean,
        ) : Section

        /** A row of albums or playlists, taken from one shelf the server sent. */
        public data class Titles(override val title: String, val items: List<ShelfItem>) : Section
    }

    /** An artist pill: a page to open, a name and maybe a photo. */
    public data class Artist(val browseId: String, val name: String, val thumbnailUrl: String?)

    public data class Board(val rows: List<Section>)

    public suspend fun load(): Board = coroutineScope {
        val moods = async { runCatching { MusicRepository.moodsAndGenres() }.getOrDefault(emptyList()) }
        val charts = async { runCatching { MusicRepository.shelves("FEmusic_charts", null) }.getOrDefault(emptyList()) }

        Board(rows(moods.await(), charts.await()))
    }

    /**
     * The page's rows in the order it shows them: genres, charts. Server
     * sections keep their own titles and their own order; empty shelves drop
     * out rather than leaving a bare header. The moods section is skipped:
     * Home carries it now.
     */
    public fun rows(
        moods: List<MoodGenreSection>,
        charts: List<HomeShelf>,
    ): List<Section> {
        fun buttons(genre: Boolean): List<Section> = moods
            .filter { it.title.contains("genre", ignoreCase = true) == genre }
            .map { Section.Buttons(it.title, it.items, genre) }
            .filter { it.moods.isNotEmpty() }

        // A chart shelf also carries channels ("Top artists"); a card of those
        // is not a chart, so they stay out.
        fun titles(shelves: List<HomeShelf>, chart: Boolean = false): List<Section> = shelves.mapNotNull { shelf ->
            val items = shelf.items.filter {
                val id = it.browseId
                id != null && !(chart && id.startsWith("UC"))
            }
            if (items.isEmpty()) null else Section.Titles(shelf.title, items)
        }

        return buttons(genre = true) + titles(charts, chart = true)
    }

    /** The artists on a page's shelves (the charts' "Top artists"), each once, in order. */
    public fun artistsOf(shelves: List<com.grayguava.legato.base.model.HomeShelf>): List<Artist> =
        shelves.flatMap { it.items }.filter { it.browseId?.startsWith("UC") == true }
            .map { Artist(it.browseId!!, it.title, it.thumbnailUrl) }
            .distinctBy { it.browseId }

    /**
     * Takes from each list in turn, so a set of shelves mixes them instead of
     * showing every item of the first before the first of the next.
     */
    public fun <T> weave(lists: List<List<T>>): List<T> {
        val out = ArrayList<T>(lists.sumOf { it.size })
        val iterators = lists.map { it.iterator() }
        while (iterators.any { it.hasNext() }) iterators.forEach { if (it.hasNext()) out += it.next() }
        return out
    }
}
