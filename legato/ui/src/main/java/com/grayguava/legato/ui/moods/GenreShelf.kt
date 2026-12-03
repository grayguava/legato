package com.grayguava.legato.ui.moods

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.grayguava.legato.base.model.CARD_ART_PX
import com.grayguava.legato.base.model.MoodGenre
import com.grayguava.legato.base.model.artworkAt
import com.grayguava.legato.library.MusicRepository
import com.grayguava.legato.ui.components.Artwork
import com.grayguava.legato.ui.components.SectionHeader
import com.grayguava.legato.ui.components.pressable
import com.grayguava.legato.ui.theme.rememberArtworkSeed
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit

/** Cards keep the album card's frame: 156dp wide with its 6dp breathing room. */
private val GENRE_CARD = 156.dp
private val GENRE_PAD = 6.dp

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
 * A genre: its cover fills the card and the name sits in a gradient mixed from
 * the cover's own colour, so the white label always has a floor. The first
 * playlist on the genre's page supplies the cover.
 */
@Composable
private fun GenreCard(genre: MoodGenre, onClick: () -> Unit) {
    var cover by remember(genre) { mutableStateOf(GenreCovers.cached(genre)) }
    LaunchedEffect(genre) { if (cover == null) cover = GenreCovers.load(genre) }
    val url = cover?.artworkAt(CARD_ART_PX)
    val seed = rememberArtworkSeed(cover)
    val base = seed ?: MaterialTheme.colorScheme.surfaceContainerHigh
    // A pale cover needs more shade than a dark one before white text is safe.
    val shade = if (base.luminance() > 0.5f) 0.7f else 0.45f
    // Reading the cover takes a moment; the gradient settles into its colour.
    val mid by animateColorAsState(base.copy(alpha = 0.35f), tween(400), label = "genreMid")
    val foot by animateColorAsState(lerp(base, Color.Black, shade).copy(alpha = 0.94f), tween(400), label = "genreFoot")
    Box(Modifier.width(GENRE_CARD).padding(GENRE_PAD)) {
        Box(
            Modifier.fillMaxWidth().aspectRatio(1f)
                .pressable(onClick, pressedScale = 0.97f)
                .clip(MaterialTheme.shapes.medium)
                .background(MaterialTheme.colorScheme.surfaceContainerHigh),
        ) {
            AnimatedVisibility(cover != null, enter = fadeIn(tween(500)), modifier = Modifier.matchParentSize()) {
                Artwork(url, Modifier.fillMaxSize(), RectangleShape)
            }
            Box(
                Modifier.matchParentSize().background(
                    Brush.verticalGradient(0f to Color.Transparent, 0.55f to mid, 1f to foot),
                ),
            )
            Text(
                genre.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = Color.White,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.align(Alignment.BottomStart).padding(12.dp),
            )
        }
    }
}

/**
 * Covers for genre cards, fetched lazily (the first playlist on each genre's
 * page), a few at a time, and kept for the session.
 */
private object GenreCovers {
    private val cache = java.util.concurrent.ConcurrentHashMap<String, String>()
    private val gate = Semaphore(3)

    fun cached(genre: MoodGenre): String? = genre.thumbnailUrl ?: cache[genre.browseId + genre.params]

    suspend fun load(genre: MoodGenre): String? {
        cached(genre)?.let { return it }
        return gate.withPermit {
            runCatching {
                MusicRepository.shelves(genre.browseId, genre.params)
                    .firstNotNullOfOrNull { shelf -> shelf.items.firstNotNullOfOrNull { it.thumbnailUrl } }
            }.getOrNull()?.also { cache[genre.browseId + genre.params] = it }
        }
    }
}
