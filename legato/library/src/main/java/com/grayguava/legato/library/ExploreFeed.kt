package com.grayguava.legato.library

import com.grayguava.sourcegato.api.browse.HomeShelf

/**
 * Shelf helpers shared by Home, the charts and smart shuffle: the artists on a
 * page, and a weave of several shelves.
 */
public object ExploreFeed {
    /** An artist pill: a page to open, a name and maybe a photo. */
    public data class Artist(val browseId: String, val name: String, val thumbnailUrl: String?)

    /** The artists on a page's shelves (the charts' "Top artists"), each once, in order. */
    public fun artistsOf(shelves: List<HomeShelf>): List<Artist> =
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
