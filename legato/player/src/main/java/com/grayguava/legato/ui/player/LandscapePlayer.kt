package com.grayguava.legato.ui.player

import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.Repeat
import androidx.compose.foundation.focusGroup
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.withFrameNanos
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import com.grayguava.legato.settings.AppSettings
import androidx.compose.runtime.collectAsState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.tween
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.grayguava.sourcegato.api.lyrics.Lyrics
import com.grayguava.legato.base.model.artworkAt
import com.grayguava.legato.ui.components.Artwork
import com.grayguava.legato.ui.icons.SfIcons
import com.grayguava.legato.ui.formatTime

/**
 * The player on its side: the cover fills the left, and the right holds
 * where the sound is going, the song, a slim time bar, the line being sung
 * with the next under it, the controls and the volume.
 * Tap the line being sung for all the lyrics, or use the queue button;
 * either takes the cover's place on the left, and the same tap goes back.
 */
@Composable
internal fun LandscapePlayer(
    state: PlayerUiState,
    position: () -> Long,
    lyricsPosition: () -> Long,
    actions: PlayerActions,
    liked: Boolean,
    device: String,
    onLike: () -> Unit,
    onMore: () -> Unit,
    onLyrics: () -> Unit,
    onQueue: () -> Unit,
    /** Lyrics or the queue, shown in the cover's place; null shows the cover. */
    side: (@Composable () -> Unit)? = null,
    /** Off while the full lyrics are on the left, so the lines aren't shown twice. */
    showLines: Boolean = true,
) {
    val song = state.song
    val scheme = MaterialTheme.colorScheme
    val animate = !state.ui.reduceAnimation
    var previousRolls by remember { mutableIntStateOf(0) }
    var nextRolls by remember { mutableIntStateOf(0) }
    val outputRoute = rememberOutputRoute()
    Row(
        Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.systemBars.union(WindowInsets.displayCutout))
            .padding(horizontal = 28.dp, vertical = 18.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        // Cover and list trade places with a fade and a short slide instead of an instant swap.
        AnimatedContent(
            targetState = side != null,
            transitionSpec = {
                if (!animate) androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
                else (fadeIn(tween(220)) + slideInHorizontally(tween(320)) { it / 4 }) togetherWith
                    (fadeOut(tween(160)) + slideOutHorizontally(tween(260)) { -it / 4 })
            },
            modifier = Modifier.weight(1.1f).fillMaxHeight(),
            label = "landscapeSide",
        ) { hasSide ->
            if (hasSide) {
                Box(Modifier.fillMaxSize()) { side?.invoke() }
            } else {
                Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    ArtworkSwipeArea(
                        onSwipeNext = actions.next,
                        onSwipePrevious = actions.previous,
                        modifier = Modifier.fillMaxHeight().aspectRatio(1f, matchHeightConstraintsFirst = true),
                    ) {
                        Artwork(
                            song.thumbnailUrl.artworkAt(1080),
                            Modifier.fillMaxSize().shadow(18.dp, RoundedCornerShape(16.dp)),
                            RoundedCornerShape(16.dp),
                        )
                    }
                }
            }
        }
        Spacer(Modifier.width(32.dp))
        BoxWithConstraints(Modifier.weight(1f).fillMaxHeight().focusGroup()) {
            // Short screens drop the coming lines first, then the volume.
            val roomy = maxHeight >= 300.dp
            val previewFits = maxHeight >= 440.dp
            Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.SpaceBetween) {
                Row(verticalAlignment = Alignment.Top) {
                    // Lyrics or the queue in the cover's place: the cover stays in sight, small, before the title.
                    if (side != null) {
                        Artwork(
                            song.thumbnailUrl.artworkAt(com.grayguava.legato.base.model.ROW_ART_PX),
                            Modifier.padding(top = 4.dp, end = 14.dp).size(64.dp),
                            RoundedCornerShape(10.dp),
                        )
                    }
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(device, style = MaterialTheme.typography.labelLarge, color = scheme.primary, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Spacer(Modifier.width(4.dp))
                            Icon(outputRoute.icon, null, Modifier.size(14.dp), tint = scheme.primary)
                        }
                        Text(song.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        Text(
                            listOfNotNull(song.artist.takeIf { it.isNotBlank() }, song.albumName?.takeIf { it.isNotBlank() }).joinToString(" — "),
                            style = MaterialTheme.typography.titleMedium,
                            color = scheme.primary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                    RoundIcon(Icons.Rounded.MoreHoriz, "More", onMore)
                    RoundIcon(Icons.Rounded.KeyboardArrowDown, "Close player", actions.collapse)
                }
                TimeBar(position, state.durationMs, actions.seekTo)
                // The line being sung and the next, together above the controls, in the lyrics' own type.
                val lines = if (showLines) rememberLyricLines(state.lyrics, lyricsPosition) else null
                if (lines != null && previewFits) LyricsPeek(lines, next = roomy, animate = animate, onClick = onLyrics)
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                    RoundIcon(if (liked) SfIcons.HeartFill else SfIcons.Heart, if (liked) "Unlike" else "Like", {  onLike() }, tint = if (liked) scheme.primary else scheme.onSurface)
                    Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
                        Tap("Previous", {  previousRolls++; actions.previous() }) { Icon(SfIcons.BackwardFill, null, Modifier.size(34.dp), tint = scheme.onSurface) }
                        Tap(if (state.isPlaying) "Pause" else "Play", {  actions.togglePlay() }, modifier = Modifier) { Icon(if (state.isPlaying) SfIcons.PauseFill else SfIcons.PlayFill, null, Modifier.size(46.dp), tint = scheme.onSurface) }
                        Tap("Next", {  nextRolls++; actions.next() }, enabled = state.hasNext) {
                            Icon(SfIcons.ForwardFill, null, Modifier.size(34.dp), tint = scheme.onSurface.copy(alpha = if (state.hasNext) 1f else 0.35f))
                        }
                    }
                    // Balances Like on the other side, keeping the transport centred.
                    Spacer(Modifier.size(44.dp))
                }
                if (roomy) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Box(Modifier.weight(1f)) { VolumeBar() }
                        RoundIcon(Icons.AutoMirrored.Rounded.QueueMusic, "Queue", onQueue)
                    }
                } else {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { RoundIcon(Icons.AutoMirrored.Rounded.QueueMusic, "Queue", onQueue) }
                }
            }
        }
    }
}

/** Where the song is in its synced lyrics: the line being sung and the one after it. */
private data class PeekLines(val index: Int, val now: String, val next: String)

/** The line being sung and the one after it; null without synced lyrics. */
@Composable
private fun rememberLyricLines(lyrics: LyricsState, position: () -> Long): PeekLines? {
    val pos by rememberUpdatedState(position)
    val synced = (lyrics as? LyricsState.Found)?.lyrics as? Lyrics.Synced
    val lines by remember(synced) {
        derivedStateOf {
            val list = synced?.lines?.filter { it.text.isNotBlank() }.orEmpty()
            if (list.isEmpty()) return@derivedStateOf null
            val at = list.indexOfLast { it.startMs <= pos() }.coerceAtLeast(0)
            PeekLines(at, list[at].text, list.getOrNull(at + 1)?.text.orEmpty())
        }
    }
    return lines
}

/**
 * The lyrics in brief beside the cover: the line being sung, large and
 * bright, and the next one dimmer under it. As a line starts, the pair
 * slides up a step, so the next line rises into the lit place. Tapping
 * opens all the lyrics.
 */
@Composable
private fun LyricsPeek(lines: PeekLines, next: Boolean, animate: Boolean, onClick: () -> Unit) {
    val ink = MaterialTheme.colorScheme.onSurface
    val userScale = AppSettings.lyrics.collectAsState().value.textScale.coerceIn(0.5f, 1.5f)
    val now = com.grayguava.legato.ui.theme.LyricsTextStyle.copy(fontFamily = MaterialTheme.typography.bodyLarge.fontFamily, fontSize = 26.4.sp * userScale, lineHeight = 32.4.sp * userScale)
    val after = now.copy(fontSize = 20.4.sp * userScale, lineHeight = 26.4.sp * userScale)
    androidx.compose.animation.AnimatedContent(
        targetState = lines,
        contentKey = { it.index },
        transitionSpec = {
            (if (!animate) androidx.compose.animation.EnterTransition.None togetherWith androidx.compose.animation.ExitTransition.None
            else {
                val forward = targetState.index > initialState.index
                (androidx.compose.animation.slideInVertically(androidx.compose.animation.core.spring(dampingRatio = 1f, stiffness = 380f)) { if (forward) it / 3 else -it / 3 } +
                    androidx.compose.animation.fadeIn(androidx.compose.animation.core.tween(260, delayMillis = 60))) togetherWith
                    (androidx.compose.animation.slideOutVertically(androidx.compose.animation.core.tween(240)) { if (forward) -it / 3 else it / 3 } +
                        androidx.compose.animation.fadeOut(androidx.compose.animation.core.tween(180)))
            }) using androidx.compose.animation.SizeTransform(clip = false) { _, _ -> androidx.compose.animation.core.snap() }
        },
        label = "peek",
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp),
    ) { shown ->
        Column(Modifier.fillMaxWidth()) {
            Text(shown.now, style = now, color = ink, maxLines = 2, overflow = TextOverflow.Ellipsis)
            if (next && shown.next.isNotEmpty()) {
                Text(
                    shown.next,
                    style = after,
                    color = ink.copy(alpha = 0.45f),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.padding(top = 6.dp),
                )
            }
        }
    }
}

/** Elapsed time, a slim bar to drag or tap, and the time left. */
@Composable
private fun TimeBar(position: () -> Long, durationMs: Long, onSeek: (Long) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    var drag by remember { mutableStateOf<Float?>(null) }
    val p = position()
    val fraction = drag ?: if (durationMs > 0) (p.toFloat() / durationMs).coerceIn(0f, 1f) else 0f
    val shownMs = (fraction * durationMs).toLong()
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(formatTime(shownMs), style = MaterialTheme.typography.labelLarge, color = scheme.primary)
        Box(
            Modifier
                .weight(1f)
                .height(28.dp)
                .padding(horizontal = 12.dp)
                .pointerInput(durationMs) {
                    detectTapGestures { o -> if (durationMs > 0) onSeek(((o.x / size.width).coerceIn(0f, 1f) * durationMs).toLong()) }
                }
                .pointerInput(durationMs) {
                    detectHorizontalDragGestures(
                        onDragStart = { o -> drag = (o.x / size.width).coerceIn(0f, 1f) },
                        onDragEnd = { drag?.let { if (durationMs > 0) onSeek((it * durationMs).toLong()) }; drag = null },
                        onDragCancel = { drag = null },
                    ) { change, _ -> drag = (change.position.x / size.width).coerceIn(0f, 1f) }
                }
                .drawBehind {
                    val h = (if (drag != null) 8 else 6).dp.toPx()
                    val top = (size.height - h) / 2f
                    drawRoundRect(scheme.onSurface.copy(alpha = 0.22f), Offset(0f, top), Size(size.width, h), CornerRadius(h / 2f))
                    drawRoundRect(scheme.onSurface.copy(alpha = 0.85f), Offset(0f, top), Size(size.width * fraction, h), CornerRadius(h / 2f))
                },
        )
        Text("-" + formatTime((durationMs - shownMs).coerceAtLeast(0)), style = MaterialTheme.typography.labelLarge, color = scheme.primary)
    }
}

@Composable
private fun RoundIcon(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, onClick: () -> Unit, tint: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface) {
    Box(Modifier.size(44.dp).clip(CircleShape).clickable(interactionSource = remember { MutableInteractionSource() }, indication = com.grayguava.legato.ui.components.FocusRing(CircleShape), onClick = onClick), contentAlignment = Alignment.Center) {
        Icon(icon, label, Modifier.size(24.dp), tint = tint)
    }
}

@Composable
private fun Tap(label: String, onClick: () -> Unit, enabled: Boolean = true, modifier: Modifier = Modifier, content: @Composable () -> Unit) {
    Box(
        modifier
            .size(64.dp)
            .clip(CircleShape)
            .clickable(interactionSource = remember { MutableInteractionSource() }, indication = com.grayguava.legato.ui.components.FocusRing(CircleShape), enabled = enabled, onClick = onClick)
            .semantics { contentDescription = label },
        contentAlignment = Alignment.Center,
    ) { content() }
}

