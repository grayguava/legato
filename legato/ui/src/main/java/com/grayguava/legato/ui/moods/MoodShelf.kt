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
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import kotlin.math.roundToInt

/** 194dp wide by 265 tall: 10% narrower and 30% shorter than the card before it. */
private val MOOD_CARD = 194.dp
private val MOOD_PAD = 6.dp
private const val MOOD_ASPECT = 194f / 265f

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
                // Columns as wide as the row's cards, so the grid grows with them.
                BoxWithConstraints(Modifier.fillMaxSize()) {
                    val columns = ((maxWidth - 20.dp) / MOOD_CARD).roundToInt().coerceAtLeast(1)
                    LazyVerticalGrid(
                        columns = GridCells.Fixed(columns),
                        contentPadding = PaddingValues(
                            start = 10.dp,
                            end = 10.dp,
                            bottom = contentPadding.calculateBottomPadding(),
                        ),
                        modifier = Modifier.fillMaxSize(),
                    ) {
                        when {
                            moods == null -> items(columns * 3, key = { "placeholder:$it" }) {
                                Placeholder(
                                    Modifier.padding(MOOD_PAD).fillMaxWidth().aspectRatio(MOOD_ASPECT),
                                    MaterialTheme.shapes.medium,
                                )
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
}

/** A tall mood card: the drawn field with its name inside, under the emblem. */
@Composable
private fun MoodTile(
    mood: Mood,
    still: Boolean,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    // The name is the card's own pale tone, the same one its emblem is drawn in.
    val label = remember(mood.art) { lerp(mood.art.style().stroke, Color.White, 0.35f) }
    val style = remember(mood.art) { mood.art.style() }
    val labelStyle = MaterialTheme.typography.titleSmall
    Box(
        modifier
            .padding(MOOD_PAD)
            .aspectRatio(MOOD_ASPECT)
            .clip(MaterialTheme.shapes.medium)
            .background(style.background)
            .pressable(onClick, pressedScale = 0.97f),
    ) {
        Column(
            Modifier.fillMaxSize().padding(12.dp),
            verticalArrangement = Arrangement.Center,
        ) {
            MoodArtwork(mood.art, still = still, modifier = Modifier.fillMaxWidth().aspectRatio(1f))
            Text(
                mood.genre.title,
                style = labelStyle.copy(fontSize = (labelStyle.fontSize.value * 1.2075f).sp),
                fontWeight = FontWeight.SemiBold,
                color = label,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier.padding(top = 8.dp),
            )
        }
    }
}

/**
 * The emblem inside the card's field. The loop phase is read inside the draw
 * pass, so a frame redraws this canvas and recomposes nothing; [still] asks for
 * no frame at all.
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
        val side = min(size.width, size.height) * 0.92f
        val f = MoodFrame((size.width - side) / 2f, (size.height - side) / 2f, side)
        drawMoodEmblem(art, f, loop?.value ?: art.stillPhase(), style.stroke, cache.stroke(2.5.dp.toPx()), cache)
    }
}
