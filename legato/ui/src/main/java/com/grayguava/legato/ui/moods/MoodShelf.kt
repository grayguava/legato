package com.grayguava.legato.ui.moods

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.grayguava.legato.base.model.MoodGenre
import com.grayguava.legato.base.model.UiState
import com.grayguava.legato.library.MusicRepository
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.ui.components.ErrorState
import com.grayguava.legato.ui.components.MessageState
import com.grayguava.legato.ui.components.PageHeader
import com.grayguava.legato.ui.components.Placeholder
import com.grayguava.legato.ui.components.SectionHeader
import com.grayguava.legato.ui.components.pressable
import com.grayguava.legato.ui.rememberLoader
import kotlin.math.min

/** Same frame as the collection cards around it: 156dp wide, 6dp breathing room. */
private val MOOD_CARD = 156.dp
private val MOOD_PAD = 6.dp

/**
 * Home's Find your mood row: the first [MOOD_ROW_SIZE] moods, each a drawn
 * tile that opens its page like Explore's mood row did. [still] holds the
 * emblems at rest — the player is over the page.
 */
@Composable
internal fun MoodRow(
    moods: List<Mood>,
    still: Boolean,
    onMoodClick: (MoodGenre) -> Unit,
    onShowAll: (() -> Unit)?,
) {
    val ui by AppSettings.ui.collectAsState()
    val hold = still || ui.reduceAnimation
    Column {
        SectionHeader(
            "Find your mood",
            action = onShowAll?.let { open -> { TextButton(open) { Text("Show all", style = MaterialTheme.typography.labelLarge) } } },
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(moods, key = { it.genre.browseId + it.genre.title }) { mood ->
                MoodTile(mood, still = hold, modifier = Modifier.width(MOOD_CARD)) { onMoodClick(mood.genre) }
            }
        }
    }
}

/** The page behind Show all: every mood in the same order, as a grid. */
@Composable
internal fun MoodGridScreen(
    contentPadding: PaddingValues,
    onMoodClick: (MoodGenre) -> Unit,
    onBack: () -> Unit,
) {
    val loader = rememberLoader("moods") { MusicRepository.moodsAndGenres() }
    val state by loader.state.collectAsState()
    Column(Modifier.fillMaxSize()) {
        PageHeader("Find your mood", onBack = onBack)
        when (val s = state) {
            is UiState.Error -> Box(Modifier.fillMaxSize().padding(contentPadding), Alignment.Center) {
                ErrorState(s.message, onRetry = { loader.reload() })
            }
            else -> {
                val moods = (s as? UiState.Success)?.data?.let(::orderedMoods)
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(150.dp),
                    contentPadding = PaddingValues(
                        start = 10.dp,
                        end = 10.dp,
                        bottom = contentPadding.calculateBottomPadding(),
                    ),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    when {
                        moods == null -> items(6, key = { "placeholder:$it" }) {
                            Column(Modifier.padding(MOOD_PAD)) {
                                Placeholder(Modifier.fillMaxWidth().aspectRatio(1f), MaterialTheme.shapes.medium)
                                Placeholder(Modifier.padding(top = 8.dp).width(110.dp).height(14.dp))
                            }
                        }
                        moods.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }, key = "empty") {
                            MessageState(Icons.Rounded.MusicNote, "No moods right now")
                        }
                        else -> items(moods, key = { it.genre.browseId + it.genre.title }) { mood ->
                            MoodTile(mood, still = true, modifier = Modifier.fillMaxWidth()) { onMoodClick(mood.genre) }
                        }
                    }
                }
            }
        }
    }
}

/** A mood's square tile and its name under it. */
@Composable
private fun MoodTile(
    mood: Mood,
    still: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    Column(
        modifier
            .padding(MOOD_PAD)
            .clip(MaterialTheme.shapes.medium)
            .pressable(onClick, pressedScale = 0.97f),
    ) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f)) {
            MoodArtwork(mood.art, still = still, modifier = Modifier.fillMaxSize())
        }
        Spacer(Modifier.height(8.dp))
        Text(
            mood.genre.title,
            style = MaterialTheme.typography.titleSmall,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

/**
 * The drawn tile. The loop phase is read inside the draw pass, so a frame
 * redraws this canvas and recomposes nothing; [still] asks for no frame at all.
 */
@Composable
private fun MoodArtwork(art: MoodArt, still: Boolean, modifier: Modifier = Modifier) {
    val style = remember(art) { art.style() }
    val cache = remember(art) { EmblemCache() }
    val loop = if (still) {
        null
    } else {
        rememberInfiniteTransition(label = "mood").animateFloat(
            0f,
            1f,
            infiniteRepeatable(tween(style.periodMs, easing = LinearEasing)),
            label = "moodPhase",
        )
    }
    Canvas(modifier) {
        drawRect(style.background)
        val side = min(size.width, size.height) * 0.70f
        val f = MoodFrame((size.width - side) / 2f, (size.height - side) / 2f, side)
        drawMoodEmblem(art, f, loop?.value ?: art.stillPhase(), style.stroke, cache.stroke(2.dp.toPx()), cache)
    }
}
