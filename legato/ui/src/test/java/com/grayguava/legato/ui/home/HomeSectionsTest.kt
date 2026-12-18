package com.grayguava.legato.ui.home

import com.grayguava.sourcegato.api.browse.HomeShelf
import com.grayguava.sourcegato.api.browse.ShelfItem
import org.junit.Assert.*
import org.junit.Test

class HomeSectionsTest {
    private fun songs(title: String) = HomeShelf("youtube", title, (1..4).map {
        ShelfItem("youtube", "$title $it", "Artist", null, "$title-$it", null)
    })
    private fun collection(title: String, id: String) = HomeShelf("youtube", title,
        listOf(ShelfItem("youtube", title, "For you", null, null, id)))

    @Test fun historyPicksLeadAndOtherSongShelvesDoNotRepeatAsCards() {
        val generic = songs("Quick picks")
        val related = songs("Because you played Millionaire")
        val more = songs("Your favourites")
        val album = collection("New albums", "MPRE123")
        val playlist = collection("Playlists for you", "VLPL123")
        val input = listOf(generic, related, more, album, playlist)
        val result = arrangeHomeShelves(input)
        assertEquals(related, result.quickPicks)
        assertEquals(listOf(playlist, album), result.cards)
    }

    @Test fun songOnlyFeedKeepsJustOneListAndEmptyShelvesAreOmitted() {
        val first = songs("Quick picks")
        val second = songs("Discover")
        val result = arrangeHomeShelves(listOf(HomeShelf("youtube", "Empty", emptyList()), first, second))
        assertEquals(first, result.quickPicks)
        assertEquals(emptyList<HomeShelf>(), result.cards)
        assertNull(arrangeHomeShelves(emptyList()).quickPicks)
    }

    @Test fun collectionsStillAppearWithoutSongRecommendations() {
        val playlist = collection("Playlists", "VLPL123")
        val result = arrangeHomeShelves(listOf(playlist))
        assertNull(result.quickPicks)
        assertEquals(listOf(playlist), result.cards)
    }

    /** The listener's own artists lead the cards, ahead of the provider's mixes. */
    @Test fun topArtistsLeadTheCards() {
        val playlist = collection("Playlists for you", "VLPL123")
        val artists = collection("Your top artists", "UC123")
        val album = collection("New albums", "MPRE123")
        val result = arrangeHomeShelves(listOf(playlist, album, artists))
        assertEquals(listOf(artists, playlist, album), result.cards)
    }

    /** YouTube Music's own Speed dial carousel, marked personal, isn't shown as a card. */
    @Test fun theAccountShelfIsLeftOut() {
        val dial = HomeShelf("youtube", "Speed dial", songs("Dial").items, personal = true)
        val picks = songs("Quick picks")
        val result = arrangeHomeShelves(listOf(dial, picks))
        assertEquals(listOf(picks), listOfNotNull(result.quickPicks) + result.cards)
    }

    /** Charts' "Languages" row repeats cards the wider "Featured playlists for you" already holds. */
    @Test fun aShelfWhoseCardsAllAppearInAWiderOneIsDropped() {
        val languages = HomeShelf("youtube", "Languages", (1..3).map { ShelfItem("youtube", "Top 50 $it", "Chart", null, null, "VL$it") })
        val featured = HomeShelf("youtube", "Featured playlists for you",
            languages.items + ShelfItem("youtube", "Top 20 India", "Chart", null, null, "VL9"))
        assertEquals(listOf(featured), arrangeHomeShelves(listOf(languages, featured)).cards)
        assertEquals(listOf(featured), arrangeHomeShelves(listOf(featured, languages)).cards)
    }
}
