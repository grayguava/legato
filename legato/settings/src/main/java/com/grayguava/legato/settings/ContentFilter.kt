package com.grayguava.legato.settings

import com.grayguava.legato.base.model.Song
import com.grayguava.sourcegato.api.browse.ArtistPage
import com.grayguava.sourcegato.api.browse.HomeShelf
import com.grayguava.sourcegato.api.browse.SearchResult
import com.grayguava.legato.settings.AppSettings

/**
 * "Hide explicit content": songs, albums and cards YouTube Music badges "E"
 * are left out of Home, search, album and artist pages, and out of what
 * autoplay and radio queue. Only what's marked is caught, so a track the
 * catalogue doesn't label still shows.
 */
public object ContentFilter {
    public val hideExplicit: Boolean get() = AppSettings.library.value.hideExplicit

    public fun songs(list: List<Song>, hide: Boolean = hideExplicit): List<Song> =
        if (hide) list.filterNot { it.isExplicit == true } else list

    public fun shelves(list: List<HomeShelf>, hide: Boolean = hideExplicit): List<HomeShelf> =
        if (!hide) list else list.map { s -> s.copy(items = s.items.filterNot { it.explicit }) }.filter { it.items.isNotEmpty() }

    public fun results(list: List<SearchResult>, hide: Boolean = hideExplicit): List<SearchResult> =
        if (!hide) list else list.filterNot {
            when (it) {
                is SearchResult.TrackRow -> it.track.isExplicit == true
                is SearchResult.TopTrack -> it.track.isExplicit == true
                is SearchResult.Browse -> it.item.explicit
            }
        }

    public fun artist(page: ArtistPage, hide: Boolean = hideExplicit): ArtistPage =
        if (!hide) page else page.copy(
            songs = page.songs.filterNot { it.isExplicit == true },
            sections = shelves(page.sections, true),
        )
}
