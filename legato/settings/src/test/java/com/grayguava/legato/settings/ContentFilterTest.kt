package com.grayguava.legato.settings

import com.grayguava.legato.base.model.Song
import com.grayguava.sourcegato.api.Track
import com.grayguava.sourcegato.api.browse.BrowseItem
import com.grayguava.sourcegato.api.browse.BrowseType
import com.grayguava.sourcegato.api.browse.HomeShelf
import com.grayguava.sourcegato.api.browse.SearchResult
import com.grayguava.sourcegato.api.browse.ShelfItem
import org.junit.Assert.assertEquals
import org.junit.Test

class ContentFilterTest {
    private val clean = Song("clean000001", "Clean", "A", null, isExplicit = false)
    private val unknown = Song("unknown0001", "Unknown", "A", null)
    private val explicit = Song("explicit001", "Explicit", "A", null, isExplicit = true)

    @Test fun hidesOnlyMarkedSongs() {
        assertEquals(listOf(clean, unknown), ContentFilter.songs(listOf(clean, explicit, unknown), hide = true))
        assertEquals(3, ContentFilter.songs(listOf(clean, explicit, unknown), hide = false).size)
    }

    @Test fun dropsShelvesLeftEmpty() {
        val e = ShelfItem(sourceId = "youtube", title = "E", subtitle = "", thumbnailUrl = null, videoId = "explicit001", browseId = null, explicit = true)
        val c = ShelfItem(sourceId = "youtube", title = "C", subtitle = "", thumbnailUrl = null, videoId = "clean000001", browseId = null)
        val shelves = listOf(
            HomeShelf(sourceId = "youtube", title = "Mixed", items = listOf(e, c)),
            HomeShelf(sourceId = "youtube", title = "All explicit", items = listOf(e)),
        )
        val out = ContentFilter.shelves(shelves, hide = true)
        assertEquals(listOf("Mixed"), out.map { it.title })
        assertEquals(listOf(c), out.single().items)
    }

    @Test fun filtersSearchRowsOfEveryKind() {
        fun track(song: Song, explicit: Boolean?) =
            Track(sourceId = "youtube", nativeId = song.videoId, title = song.title, artist = song.artist, isExplicit = explicit)
        val rows = listOf(
            SearchResult.TopTrack("youtube", track(explicit, true)),
            SearchResult.TrackRow("youtube", track(clean, false)),
            SearchResult.Browse("youtube", BrowseItem("youtube", "MPREb_x", "Album", "", null, BrowseType.ALBUM, explicit = true)),
            SearchResult.Browse("youtube", BrowseItem("youtube", "UCx", "Artist", "", null, BrowseType.ARTIST)),
        )
        assertEquals(2, ContentFilter.results(rows, hide = true).size)
    }
}
