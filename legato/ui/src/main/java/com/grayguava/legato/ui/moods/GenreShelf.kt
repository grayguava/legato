package com.grayguava.legato.ui.moods

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.grayguava.sourcegato.api.browse.MoodGenre
import com.grayguava.legato.library.MusicRepository
import com.grayguava.legato.ui.components.ItemCard
import com.grayguava.legato.ui.components.SectionHeader
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** Cards keep the album card's frame: 156dp wide with its 6dp breathing room. */
private val GENRE_CARD = 156.dp

/** Home's Genres row: square cover cards, one per genre the server sent. */
@Composable
internal fun GenreRow(genres: List<MoodGenre>, onGenreClick: (MoodGenre) -> Unit) {
    Column {
        SectionHeader("Genres", compact = true)
        LazyRow(
            contentPadding = PaddingValues(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(genres, key = { it.browseId + it.params }) { genre ->
                GenreCard(genre) { onGenreClick(genre) }
            }
        }
    }
}

/**
 * A genre: its cover in a card, the name below it. The first playlist on the
 * genre's page supplies the cover, fetched lazily and kept for the session.
 */
@Composable
private fun GenreCard(genre: MoodGenre, onClick: () -> Unit) {
    var cover by remember(genre) {
        mutableStateOf(genre.thumbnailUrl ?: GenreCovers.cached(genre.browseId, genre.params))
    }
    LaunchedEffect(genre) { if (cover == null) cover = GenreCovers.load(genre.browseId, genre.params) }
    ItemCard(
        title = genre.title,
        subtitle = "",
        thumbnailUrl = cover,
        type = null,
        onClick = onClick,
        width = GENRE_CARD,
        shape = MaterialTheme.shapes.small,
    )
}

/**
 * Covers for genre cards and their pages, fetched lazily (the first playlist
 * on each genre's page), a few at a time, and kept for the session.
 */
internal object GenreCovers {
    private val cache = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val gate = Semaphore(3)

    fun cached(browseId: String, params: String?): String? = cache[browseId + params.orEmpty()]

    suspend fun load(browseId: String, params: String?): String? {
        cached(browseId, params)?.let { return it }
        return gate.withPermit {
            runCatching {
                MusicRepository.shelves(browseId, params)
                    .firstNotNullOfOrNull { shelf -> shelf.items.firstNotNullOfOrNull { it.thumbnailUrl } }
            }.getOrNull()?.also { cache[browseId + params.orEmpty()] = it }
        }
    }
}
