package com.grayguava.legato.ui.moods

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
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
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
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

/** 194dp wide by 265 tall: 10% narrower and 30% shorter than the card before it. */
private val MOOD_CARD = 194.dp
private val MOOD_PAD = 6.dp
private const val MOOD_ASPECT = 194f / 265f

/** A fifth rounder than a cover's corner, so the moods read as tiles. */
private val MOOD_SHAPE = RoundedCornerShape(6.3.dp)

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
            action = onShowAll?.let { open ->
                {
                    TextButton(
                        open,
                        contentPadding = PaddingValues(horizontal = 8.dp),
                        modifier = Modifier.height(24.dp),
                    ) { Text("Show all", style = MaterialTheme.typography.labelLarge) }
                }
            },
            compact = true,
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
    val ui by AppSettings.ui.collectAsState()
    Column(Modifier.fillMaxSize()) {
        PageHeader("Find your mood", onBack = onBack, compact = true)
        when (val s = state) {
            is UiState.Error -> Box(Modifier.fillMaxSize().padding(contentPadding), Alignment.Center) {
                ErrorState(s.message, onRetry = { loader.reload() })
            }
            else -> {
                val moods = (s as? UiState.Success)?.data?.let(::orderedMoods)
                LazyVerticalGrid(
                    // Two across on a phone, more as the window grows.
                    columns = GridCells.Adaptive(170.dp),
                    contentPadding = PaddingValues(
                        start = 10.dp,
                        end = 10.dp,
                        bottom = contentPadding.calculateBottomPadding(),
                    ),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    when {
                        moods == null -> items(6, key = { "placeholder:$it" }) {
                            Placeholder(
                                Modifier.padding(MOOD_PAD).fillMaxWidth().aspectRatio(1f),
                                MOOD_SHAPE,
                            )
                        }
                        moods.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }, key = "empty") {
                            MessageState(Icons.Rounded.MusicNote, "No moods right now")
                        }
                        else -> items(moods, key = { it.genre.browseId + it.genre.title }) { mood ->
                            MoodTile(
                                mood,
                                still = ui.reduceAnimation,
                                modifier = Modifier.fillMaxWidth(),
                                square = true,
                            ) { onMoodClick(mood.genre) }
                        }
                    }
                }
            }
        }
    }
}

/** A mood card with its name inside, at the top left; the grid's cards are square. */
@Composable
private fun MoodTile(
    mood: Mood,
    still: Boolean,
    modifier: Modifier = Modifier,
    square: Boolean = false,
    onClick: () -> Unit,
) {
    val style = remember(mood.art) { mood.art.style() }
    // The name fades from a pale tint at the top into the card's own field below.
    val brush = remember(mood.art) {
        Brush.verticalGradient(
            listOf(
                lerp(style.stroke, Color.White, 0.55f),
                lerp(style.background, style.stroke, 0.30f),
            ),
        )
    }
    Box(
        modifier
            .padding(MOOD_PAD)
            .aspectRatio(if (square) 1f else MOOD_ASPECT)
            .clip(MOOD_SHAPE)
            .background(style.background)
            .pressable(onClick, pressedScale = 0.97f),
    ) {
        MoodArtwork(mood.art, still = still, square = square, modifier = Modifier.fillMaxSize())
        Text(
            mood.genre.title,
            style = MaterialTheme.typography.titleSmall.copy(fontSize = 18.15.sp, brush = brush),
            fontWeight = FontWeight.Bold,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.align(Alignment.TopStart).padding(12.dp),
        )
    }
}

/**
 * The emblem inside the card's field. The loop phase is read inside the draw
 * pass, so a frame redraws this canvas and recomposes nothing; [still] asks for
 * no frame at all.
 */
@Composable
private fun MoodArtwork(art: MoodArt, still: Boolean, square: Boolean, modifier: Modifier = Modifier) {    val style = remember(art) { art.style() }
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
        val side = min(size.width, size.height) * (if (square) 0.62f else 0.92f)
        // The emblem sits a little below centre, the same in both shapes, clear of the name.
        val cy = size.height * 0.56f
        val f = MoodFrame((size.width - side) / 2f, (cy - side / 2f).coerceAtLeast(0f), side)
        drawMoodEmblem(art, f, loop?.value ?: art.stillPhase(), style.stroke, cache.stroke(2.5.dp.toPx()), cache)
    }
}

/** The mood's emblem on its field, without a name: a page's header piece. */
@Composable
internal fun MoodBadge(art: MoodArt, still: Boolean, modifier: Modifier = Modifier) {
    Box(modifier.shadow(24.dp, MOOD_SHAPE).clip(MOOD_SHAPE).background(art.style().background)) {
        MoodArtwork(art, still = still, square = true, modifier = Modifier.fillMaxSize())
    }
}

/** A mood page's colour: the card's field lifted, so the page is not a dim black. */
internal fun MoodArt.pageTint(): Color = lerp(style().background, Color.White, 0.3f)
