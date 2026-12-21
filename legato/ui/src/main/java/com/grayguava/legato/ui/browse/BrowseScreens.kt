package com.grayguava.legato.ui.browse

import com.grayguava.legato.ui.components.GlassPage
import com.grayguava.legato.ui.components.LocalHazeState
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.draw.drawBehind
import dev.chrisbanes.haze.HazeProgressive
import dev.chrisbanes.haze.hazeEffect

import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import android.os.Build
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.DownloadDone
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.MoreHoriz
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material.icons.automirrored.filled.PlaylistPlay
import androidx.compose.material.icons.automirrored.filled.QueueMusic
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.clickable
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.layout.onGloballyPositioned
import com.grayguava.legato.base.model.durationMillis
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.grayguava.legato.library.LibraryStore
import com.grayguava.legato.library.MusicRepository
import com.grayguava.legato.library.PlaylistSync
import com.grayguava.legato.library.account.AccountStore
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.ui.components.AppSwitch
import com.grayguava.legato.ui.components.PillSegmented
import com.grayguava.legato.ui.icons.SfIcons
import com.grayguava.sourcegato.api.browse.BrowseType
import com.grayguava.legato.base.model.HEADER_ART_PX
import com.grayguava.legato.base.model.CARD_ART_PX
import com.grayguava.legato.base.model.LIKED_MUSIC_ID
import com.grayguava.legato.base.model.Song
import com.grayguava.legato.base.model.isLikedMusic
import com.grayguava.legato.base.model.UiState
import com.grayguava.legato.base.model.artworkAt
import com.grayguava.legato.ui.components.Artwork
import com.grayguava.legato.ui.components.GlassBackButton
import com.grayguava.legato.ui.components.LikedCover
import com.grayguava.legato.ui.components.AnchoredMenu
import com.grayguava.legato.ui.components.MenuAnchor
import com.grayguava.legato.ui.components.MenuItem
import com.grayguava.legato.ui.components.menuAnchor
import com.grayguava.legato.ui.components.glass
import com.grayguava.legato.ui.components.ErrorState
import com.grayguava.legato.ui.components.Placeholder
import com.grayguava.legato.ui.components.SongListItem
import com.grayguava.legato.ui.components.SongRowPlaceholder
import com.grayguava.legato.ui.rememberLoader

/** Callbacks every track list needs. */
@androidx.compose.runtime.Immutable
public class SongActions(
    public val currentVideoId: String?,
    public val isPlaying: Boolean,
    /** songs, start index, shuffle, "Playing from" label. */
    public val playAll: (List<Song>, Int, Boolean, String?) -> Unit,
    public val playNext: (Song) -> Unit,
    public val addToQueue: (Song) -> Unit,
    /** Shuffle with similar songs mixed in: a long press on Shuffle. */
    public val smartShuffle: (List<Song>, String?) -> Unit = { songs, source -> playAll(songs, 0, true, source) },
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun CollapsingBar(
    title: String,
    listState: LazyListState,
    onBack: () -> Unit,
    forceCollapsed: Boolean = false,
    artworkBehind: Boolean = true,
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
) {
    val scrolled by remember(listState) { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    val collapsed = forceCollapsed || scrolled
    // Once the header scrolls away the bar frosts in: the list under it is
    // blurred and washed with the page colour, and the frost thins out over
    // a short tail below the bar instead of stopping at a hard line.
    val frost by androidx.compose.animation.core.animateFloatAsState(if (collapsed) 1f else 0f, androidx.compose.animation.core.tween(260), label = "frost")
    val haze = LocalHazeState.current
    val page = MaterialTheme.colorScheme.background
    val density = androidx.compose.ui.platform.LocalDensity.current.density
    var tall by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    Box {
        if (frost > 0f) {
            Box(
                Modifier
                    .matchParentSize()
                    .layout { measurable, constraints ->
                        // Drawn taller than the bar by the tail; the bar's own size is unchanged.
                        val h = constraints.maxHeight + FROST_TAIL.roundToPx()
                        val p = measurable.measure(constraints.copy(minHeight = h, maxHeight = h))
                        layout(constraints.maxWidth, constraints.maxHeight) { p.place(0, 0) }
                    }
                    .onSizeChanged { tall = it.height }
                    .then(
                        if (haze == null) {
                            Modifier.graphicsLayer { alpha = frost }.drawBehind {
                                drawRect(Brush.verticalGradient(0f to page.copy(alpha = 0.96f), 0.7f to page.copy(alpha = 0.9f), 1f to page.copy(alpha = 0f)))
                            }
                        } else {
                            Modifier.hazeEffect(haze, com.grayguava.legato.ui.components.glassHazeStyle(page)) {
                                alpha = frost
                                progressive = HazeProgressive.verticalGradient(
                                    easing = androidx.compose.animation.core.EaseIn,
                                    startY = tall - FROST_TAIL.value * density * 1.6f,
                                    startIntensity = 1f,
                                    endY = tall.toFloat(),
                                    endIntensity = 0f,
                                )
                            }
                        },
                    ),
            )
        }
        TopAppBar(
            title = {
                androidx.compose.animation.AnimatedVisibility(
                    collapsed,
                    enter = androidx.compose.animation.fadeIn() + androidx.compose.animation.slideInVertically { it / 2 },
                    exit = androidx.compose.animation.fadeOut(),
                ) { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) }
            },
            navigationIcon = { GlassBackButton(onBack, Modifier.padding(start = 8.dp)) },
            actions = {
                actions()
                Spacer(Modifier.width(8.dp))
            },
            // White over the cover, where grey sank into its colours; the page's
            // own text colour once the bar has frosted over the list.
            colors = TopAppBarDefaults.topAppBarColors(
                containerColor = Color.Transparent,
                actionIconContentColor = androidx.compose.animation.animateColorAsState(
                    if (collapsed || !artworkBehind) MaterialTheme.colorScheme.onSurface else Color.White, androidx.compose.animation.core.tween(260), label = "barIcons",
                ).value,
            ),
        )
    }
}

/** How far below the collapsed bar its frost reaches as it fades out. */
private val FROST_TAIL = 22.dp

@Composable
private fun PlayShuffleButtons(enabled: Boolean, onPlay: () -> Unit, onShuffle: () -> Unit, modifier: Modifier = Modifier, onSmartShuffle: (() -> Unit)? = null) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Button(onClick = onPlay, enabled = enabled, modifier = Modifier.weight(1f).height(52.dp)) {
            Icon(Icons.Filled.PlayArrow, null)
            Spacer(Modifier.width(8.dp))
            Text("Play")
        }
        ShuffleButton(onShuffle, onSmartShuffle, Modifier.weight(1f), enabled = enabled)
    }
}

/**
 * A list's Shuffle button; a long press starts smart shuffle, with similar
 * songs mixed in. The player's shuffle button cycles through a third state
 * instead, but this one starts a queue rather than holding a state, so a
 * second tap would have nothing to move on to. [compact] is the small round
 * glass button.
 */
@Composable
internal fun ShuffleButton(onShuffle: () -> Unit, onSmartShuffle: (() -> Unit)?, modifier: Modifier = Modifier, enabled: Boolean = true, compact: Boolean = false) {
    val smartAllowed = com.grayguava.legato.settings.AppSettings.playback.collectAsState().value.smartShuffle
    val context = androidx.compose.ui.platform.LocalContext.current
    val onLong: (() -> Unit)? = onSmartShuffle?.takeIf { smartAllowed && enabled }?.let { smart ->
        {
            com.grayguava.legato.base.Pills.info("Smart shuffle: similar songs mixed in", context)
            smart()
        }
    }
    val shape = if (compact) androidx.compose.foundation.shape.CircleShape else androidx.compose.material3.ButtonDefaults.filledTonalShape
    val press = Modifier.clip(shape).combinedClickable(
        enabled = enabled,
        role = androidx.compose.ui.semantics.Role.Button,
        onLongClickLabel = if (onLong != null) "Smart shuffle" else null,
        onLongClick = onLong,
        onClick = onShuffle,
    )
    if (compact) {
        Box(modifier.size(44.dp).glass(androidx.compose.foundation.shape.CircleShape).then(press), contentAlignment = Alignment.Center) {
            Icon(SfIcons.Shuffle, "Shuffle", Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurface)
        }
    } else {
        // Drawn like a FilledTonalButton, which has no long press of its own.
        val colors = MaterialTheme.colorScheme
        androidx.compose.material3.Surface(
            shape = shape,
            color = if (enabled) colors.secondaryContainer else colors.onSurface.copy(alpha = 0.12f),
            contentColor = if (enabled) colors.onSecondaryContainer else colors.onSurface.copy(alpha = 0.38f),
            modifier = modifier.height(52.dp).then(press),
        ) {
            Row(horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically) {
                Icon(SfIcons.Shuffle, null)
                Spacer(Modifier.width(8.dp))
                Text("Shuffle", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/**
 * The cover blurred and stretched behind a page's header, fading into the
 * page below it. Before Android 12, which can't blur, a tiny copy of the
 * cover stretched to fill makes the same soft wash.
 */
@Composable
internal fun HeaderBackdrop(
    url: String?,
    modifier: Modifier = Modifier,
    /** What it fades into at its foot: the page under it, plain or tinted (see [rememberCoverTint]). */
    into: Color = MaterialTheme.colorScheme.background,
) {
    if (url.isNullOrBlank()) return
    Backdrop(modifier, into) { art ->
        Artwork(
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) url else url.artworkAt(24),
            art,
            shape = androidx.compose.ui.graphics.RectangleShape,
        )
    }
}

/** Liked Music's header: the same kept cover, blurred, so the page has a header like any other. */
@Composable
internal fun LikedBackdrop(
    file: java.io.File,
    modifier: Modifier = Modifier,
    into: Color = MaterialTheme.colorScheme.background,
) {
    Backdrop(modifier, into) { art ->
        coil3.compose.AsyncImage(file, null, art, contentScale = ContentScale.Crop)
    }
}

@Composable
private fun Backdrop(modifier: Modifier, into: Color, art: @Composable (Modifier) -> Unit) {
    val background = into
    val zoom = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        Modifier.graphicsLayer { scaleX = 1.5f; scaleY = 1.5f; alpha = 0.85f }.blur(70.dp)
    } else {
        Modifier.graphicsLayer { scaleX = 1.4f; scaleY = 1.4f; alpha = 0.7f }
    }
    Box(modifier.clipToBounds().fadeOutAtFoot()) {
        art(Modifier.matchParentSize().then(zoom))
        Box(
            Modifier.matchParentSize().background(
                Brush.verticalGradient(0f to background.copy(alpha = 0.15f), 0.55f to background.copy(alpha = 0.45f), 1f to background),
            ),
        )
    }
}

/**
 * Fades what it's on out to nothing over its last stretch, so a header melts
 * into the page's wash behind it. Ending on a solid colour drew a hard line
 * across the page wherever the header stopped, because the wash behind it is
 * pinned to the screen and is a different shade at every height.
 */
internal fun Modifier.fadeOutAtFoot(): Modifier = this
    .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(
            Brush.verticalGradient(0.55f to Color.Black, 1f to Color.Transparent),
            blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
        )
    }

/**
 * The page's colour taken from a cover: its own colour laid lightly over the
 * background. A dark cover's colour is lifted to a mid tone first, and a
 * black-and-white one (which has no colour to read) gets a soft grey, so
 * neither leaves the page plain black.
 */
@Composable
internal fun rememberCoverTint(url: String?): Color {
    val background = MaterialTheme.colorScheme.background
    val seed = com.grayguava.legato.ui.theme.rememberArtworkSeed(url)
    val loaded = !url.isNullOrBlank()
    val tint by androidx.compose.animation.animateColorAsState(
        if (loaded) androidx.compose.ui.graphics.lerp(background, coverTone(seed, background.luminance() < 0.5f), 0.32f) else background,
        label = "coverTint",
    )
    return tint
}

/** Liked Music's wash, taken from its fixed cover, so the page needs no artwork of its own. */
@Composable
private fun likedTint(): Color {
    val background = MaterialTheme.colorScheme.background
    return androidx.compose.ui.graphics.lerp(
        background,
        coverTone(Color(0xFF8B7CF2), background.luminance() < 0.5f),
        0.32f,
    )
}

/** [seed] at a tone that reads on the page: a mid tone on a dark page, a light one on a light page; grey without a seed. */
internal fun coverTone(seed: Color?, dark: Boolean): Color {
    val hct = com.materialkolor.hct.Hct.fromInt((seed ?: Color(0xFF808080)).toArgb())
    val tone = if (dark) hct.tone.coerceIn(42.0, 62.0) else hct.tone.coerceIn(70.0, 88.0)
    return Color(com.materialkolor.hct.Hct.from(hct.hue, if (seed == null) 0.0 else hct.chroma, tone).toInt())
}

/**
 * The cover's colour behind the whole page, not just its header: even down the
 * top half of the screen, where the header fades into it, then easing toward
 * the plain background at the foot.
 */
@Composable
internal fun Modifier.coverWash(tint: Color): Modifier {
    val background = MaterialTheme.colorScheme.background
    // Down to the foot it keeps most of the colour, rather than ending in the plain background.
    return this.background(Brush.verticalGradient(0f to tint, 0.5f to tint, 1f to androidx.compose.ui.graphics.lerp(tint, background, 0.3f)))
}

/** The orders a list's songs can be shown in. */
internal enum class ListOrder(val label: String) {
    DEFAULT("Default order"),
    A_TO_Z("Alphabetical (A to Z)"),
    Z_TO_A("Alphabetical (Z to A)"),
}

/** "146 Tracks · 9h 48m": how many songs, and how long they run where that's known. */
internal fun listMeta(songs: List<com.grayguava.legato.base.model.Song>): String {
    val count = "${songs.size} ${if (songs.size == 1) "Track" else "Tracks"}"
    val total = songs.sumOf { it.durationMillis() } / 1000
    val length = when {
        total <= 0 -> null
        total >= 3600 -> "${total / 3600}h ${(total % 3600) / 60}m"
        total >= 60 -> "${total / 60} min"
        else -> "${total}s"
    }
    return listOfNotNull(count, length).joinToString(" · ")
}

/**
 * Shared playlist/album heading, Mochy-style: the cover runs from the very
 * top of the screen at 47% of its height, and the title and meta sit
 * centred at its foot over the fade into the page tint. [cover] replaces
 * the artwork inside the same area (collages, Liked cover).
 *
 * This heading owns the top of its page: callers place it as the first
 * content with no top padding of its own, so the cover starts at y=0 under
 * the status bar, exactly like the artist hero.
 */
@Composable
internal fun PlaylistHeading(title: String, subtitle: String, thumbnail: String?, songs: List<com.grayguava.legato.base.model.Song>,
    isAlbum: Boolean = false, cover: (@Composable () -> Unit)? = null,
    band: com.grayguava.legato.ui.components.RubberBandOverscroll? = null) {
    val headerHeight = (androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.47f).dp
    Box(
        Modifier
            .fillMaxWidth()
            .height(headerHeight),
    ) {
        // The artwork itself fades out over its lower stretch (the artist
        // hero's PHOTO_FADE), letting the page wash behind show through,
        // instead of a tint rectangle ending in a visible edge. The mask
        // wraps only the artwork, so the title over the fade stays solid.
        // The cover does not answer a pull-down at the top at all: it is
        // counter-translated by the pull, so it stays exactly where it is
        // (no zoom or grow) while the title and list move over the wash.
        Box(
            Modifier
                .graphicsLayer { translationY = -(band?.pull ?: 0f) }
                .fillMaxWidth()
                .height(headerHeight)
                .clipToBounds()
                .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                .drawWithContent {
                    drawContent()
                    drawRect(
                        Brush.verticalGradient(
                            0.0f to Color.Black,
                            0.45f to Color.Black,
                            0.65f to Color.Black.copy(alpha = 0.72f),
                            0.8f to Color.Black.copy(alpha = 0.42f),
                            0.9f to Color.Black.copy(alpha = 0.18f),
                            0.97f to Color.Black.copy(alpha = 0.05f),
                            1.0f to Color.Transparent,
                        ),
                        blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                    )
                },
        ) {
            if (cover == null) {
                Artwork(
                    thumbnail.artworkAt(HEADER_ART_PX),
                    Modifier.fillMaxSize(),
                    shape = androidx.compose.ui.graphics.RectangleShape,
                    placeholder = Icons.Filled.Album,
                )
            } else {
                Box(Modifier.fillMaxSize()) { cover() }
            }
            // A blurred copy takes over as the sharp cover fades (the artist
            // hero's trick), so the dissolve progresses softly through the
            // lower stretch instead of banding into visible lines.
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S) {
                Box(
                    Modifier
                        .fillMaxSize()
                        .blur(26.dp, androidx.compose.ui.draw.BlurredEdgeTreatment.Rectangle)
                        .graphicsLayer { compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.Offscreen }
                        .drawWithContent {
                            drawContent()
                            drawRect(
                                Brush.verticalGradient(0.45f to Color.Transparent, 0.85f to Color.Black),
                                blendMode = androidx.compose.ui.graphics.BlendMode.DstIn,
                            )
                        },
                ) {
                    if (cover == null) {
                        Artwork(
                            thumbnail.artworkAt(HEADER_ART_PX),
                            Modifier.fillMaxSize(),
                            shape = androidx.compose.ui.graphics.RectangleShape,
                            placeholder = Icons.Filled.Album,
                        )
                    } else {
                        Box(Modifier.fillMaxSize()) { cover() }
                    }
                }
            }
        }
        // Shade at the very top for the status bar, gone by a fifth down:
        // Mochy's header gradient, so the cover's top edge never shows
        // against the page behind it.
        Box(
            Modifier.matchParentSize()
                .graphicsLayer { translationY = -(band?.pull ?: 0f) }
                .background(
                    Brush.verticalGradient(
                        0.0f to Color.Black.copy(alpha = 0.25f),
                        0.2f to Color.Transparent,
                    ),
                ),
        )
        Column(
            Modifier
                .align(Alignment.BottomCenter)
                .offset(y = 28.dp)
                .fillMaxWidth()
                .padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = androidx.compose.ui.text.font.FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
            // Kind once, then who it's by and when: "Album · Artist · 2024".
            // The upstream subtitle may already lead with the kind, so it is
            // dropped before re-adding it; the counts line below has none.
            val kind = if (isAlbum) "Album" else "Playlist"
            val parts = subtitle.split(Regex("\\s*[·•]\\s*")).map { it.trim() }.filter { it.isNotEmpty() }
            val rest = if (parts.firstOrNull().equals(kind, ignoreCase = true)) parts.drop(1) else parts
            if (rest.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                com.grayguava.legato.ui.components.SubtitleLine(
                    (listOf(kind) + rest).joinToString(" · "),
                    explicit = isAlbum && songs.any { it.isExplicit == true },
                    style = MaterialTheme.typography.bodyMedium,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
            }
            Text(
                listMeta(songs),
                style = MaterialTheme.typography.labelLarge,
                fontWeight = androidx.compose.ui.text.font.FontWeight.SemiBold,
                color = Color.White.copy(alpha = 0.8f),
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 2.dp),
            )
        }
    }
}

/** Shuffle in a round glass button, Play as a wide outlined pill, and round buttons to share, save and search. */
@Composable
internal fun ListPlayRow(
    enabled: Boolean,
    saved: Boolean,
    onPlay: () -> Unit,
    onShuffle: () -> Unit,
    onSmartShuffle: () -> Unit,
    onSave: (() -> Unit)?,
    modifier: Modifier = Modifier,
    actionLabel: String? = null,
    /** Whether the list is being searched; null leaves the search button off. */
    searching: Boolean? = null,
    onSearch: (() -> Unit)? = null,
    /** For the app's own playlists: shares the list, left of Shuffle. */
    onShare: (() -> Unit)? = null,
    /** For a playlist or album: keeps the whole list on this phone, left of Shuffle. */
    onDownloadAll: (() -> Unit)? = null,
    /** How much of the list is downloaded, 0 to 1: the ring around the button. */
    downloadFraction: Float = 0f,
    /** Any of the list's songs are fetching: the download button pauses them instead. */
    downloadsActive: Boolean = false,
    /** Any of the list's songs are held paused: the download button resumes them instead. */
    downloadsPaused: Boolean = false,
) {
    val colors = MaterialTheme.colorScheme
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
        if (onShare != null) Box(
            Modifier.size(56.dp).glass(androidx.compose.foundation.shape.CircleShape).clip(androidx.compose.foundation.shape.CircleShape).clickable(onClick = onShare),
            contentAlignment = Alignment.Center,
        ) {
            Icon(SfIcons.Share, "Share", tint = colors.onSurface)
        }
        if (onDownloadAll != null) Box(
            Modifier.size(56.dp).glass(androidx.compose.foundation.shape.CircleShape).clip(androidx.compose.foundation.shape.CircleShape).clickable(onClick = onDownloadAll),
            contentAlignment = Alignment.Center,
        ) {
            if (downloadFraction > 0f) {
                Canvas(Modifier.fillMaxSize().padding(3.dp)) {
                    val stroke = 3.dp.toPx()
                    val arcSize = Size(size.width - stroke, size.height - stroke)
                    val topLeft = Offset(stroke / 2, stroke / 2)
                    drawArc(
                        color = colors.onSurface.copy(alpha = 0.28f),
                        startAngle = 0f, sweepAngle = 360f, useCenter = false,
                        topLeft = topLeft, size = arcSize, style = Stroke(stroke),
                    )
                    drawArc(
                        color = colors.onSurface,
                        startAngle = -90f, sweepAngle = 360f * downloadFraction.coerceIn(0f, 1f), useCenter = false,
                        topLeft = topLeft, size = arcSize, style = Stroke(stroke),
                    )
                }
            }
            Icon(
                when {
                    downloadsActive -> SfIcons.PauseFill
                    downloadsPaused && downloadFraction < 1f -> SfIcons.PlayFill
                    else -> SfIcons.Download
                },
                when {
                    downloadFraction >= 1f -> "Remove downloaded songs"
                    downloadsActive -> "Pause downloads"
                    downloadsPaused -> "Resume downloads"
                    else -> "Download all"
                },
                tint = colors.onSurface,
                modifier = Modifier.size(22.dp),
            )
        }
        ShuffleButton(onShuffle, onSmartShuffle, Modifier.size(56.dp), enabled = enabled, compact = true)
        Box(
            Modifier.weight(1f).height(56.dp)
                .glass(androidx.compose.foundation.shape.CircleShape)
                .clip(androidx.compose.foundation.shape.CircleShape)
                .clickable(enabled = enabled, onClick = onPlay),
            contentAlignment = Alignment.Center,
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(SfIcons.PlayFill, null, tint = colors.onSurface)
                Spacer(Modifier.width(8.dp))
                Text("Play", style = MaterialTheme.typography.titleMedium, color = colors.onSurface)
            }
        }
        // Searching doesn't depend on the list having songs yet.
        if (onSave != null) Box(
            Modifier.size(56.dp).glass(androidx.compose.foundation.shape.CircleShape).clip(androidx.compose.foundation.shape.CircleShape).clickable(enabled = enabled, onClick = onSave),
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (saved) Icons.Filled.Check else SfIcons.Plus, actionLabel ?: if (saved) "Remove from library" else "Save to library", tint = colors.onSurface)
        }
        if (onSearch != null) Box(
            Modifier.size(56.dp).glass(androidx.compose.foundation.shape.CircleShape).clip(androidx.compose.foundation.shape.CircleShape).clickable(onClick = onSearch),
            contentAlignment = Alignment.Center,
        ) {
            Icon(
                if (searching == true) Icons.Filled.Close else SfIcons.Search,
                if (searching == true) "Stop searching" else "Search this list",
                tint = colors.onSurface,
            )
        }
    }
}

/** "Search this list", in a glass field under the buttons. Closing is the search button's own X. */
@Composable
internal fun ListSearchField(
    query: String,
    onQuery: (String) -> Unit,
    modifier: Modifier = Modifier,
    autoFocus: Boolean = false,
    placeholder: String = "Search this list",
) {
    val colors = MaterialTheme.colorScheme
    val focus = remember { androidx.compose.ui.focus.FocusRequester() }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    var placed by remember { mutableStateOf(false) }
    // The field opens inside a scrolling header, often below the fold, and an
    // effect runs before that frame is laid out. Asking for focus then leaves
    // the keyboard waiting on the field's own scroll into view; once it has a
    // place on screen, focus pulls it up and the keyboard follows at once.
    LaunchedEffect(autoFocus, placed) {
        if (autoFocus && placed) {
            runCatching { focus.requestFocus() }
            keyboard?.show()
        }
    }
    Row(
        modifier.fillMaxWidth().height(56.dp).clip(androidx.compose.foundation.shape.RoundedCornerShape(20.dp))
            .glass(androidx.compose.foundation.shape.RoundedCornerShape(20.dp), solid = colors.surfaceContainerHigh).padding(horizontal = 16.dp)
            .onGloballyPositioned { if (!placed) placed = true },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(SfIcons.Search, null, tint = colors.onSurfaceVariant)
        Spacer(Modifier.width(12.dp))
        Box(Modifier.weight(1f)) {
            if (query.isEmpty()) Text(placeholder, style = MaterialTheme.typography.bodyLarge, color = colors.onSurfaceVariant)
            androidx.compose.foundation.text.BasicTextField(
                query, onQuery,
                singleLine = true,
                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
                cursorBrush = androidx.compose.ui.graphics.SolidColor(colors.primary),
                modifier = Modifier.fillMaxWidth().focusRequester(focus),
            )
        }
    }
}

/** Where Liked Music's songs are shown from: this phone, or the account. */
private enum class LikedTab { LOCAL, YOUTUBE }

@Composable
public fun CollectionScreen(
    browseId: String,
    contentPadding: PaddingValues,
    pageActions: SongActions,
    onBack: () -> Unit,
) {
    val owner = com.grayguava.legato.library.LibraryCache.owner()
    val loader = androidx.lifecycle.viewmodel.compose.viewModel<CollectionLoader>(key = "collection:$owner:$browseId") {
        CollectionLoader(browseId, owner)
    }
    val loadingState by loader.state.collectAsState()
    val firstPage by loader.preview.collectAsState()
    val isLikedPage = isLikedMusic(browseId)
    // Liked Music's account list lives in the library cache: a like or unlike
    // just pushed there shows at once, with no refresh of the page.
    val likedCacheUpdates by com.grayguava.legato.library.LibraryCache.collectionUpdates.collectAsState()
    LaunchedEffect(isLikedPage, likedCacheUpdates) {
        if (isLikedPage) loader.refreshFromCache()
    }
    val signedIn by AccountStore.signedIn.collectAsState()
    val syncSettings by AppSettings.library.collectAsState()
    val disliked by LibraryStore.disliked.collectAsState()
    val pendingLikes by LibraryStore.pendingLikes.collectAsState()
    val pendingUnliked = remember(pendingLikes) { pendingLikes.filter { !it.liked }.map { it.ref.videoId }.toSet() }
    // This phone's likes, as the Local tab shows them, merged by the store.
    val localSongs by LibraryStore.localLikedSongs.collectAsState()
    // Liked Music's kept cover, for the header behind its page.
    val likedFile by com.grayguava.legato.library.LikedCoverArt.file.collectAsState()
    var likedTab by androidx.compose.runtime.saveable.rememberSaveable(browseId) {
        mutableStateOf(if (syncSettings.syncLikes) LikedTab.YOUTUBE else LikedTab.LOCAL)
    }
    // Signed out there is no account list to fetch: the page is this phone's
    // likes, on the very same screen, with no segments or toggle.
    val localCollection = remember(isLikedPage, signedIn, localSongs) {
        if (isLikedPage && !signedIn) {
            com.grayguava.legato.library.Collection(LIKED_MUSIC_ID, "Liked Music", "Auto playlist", null, localSongs)
        } else {
            null
        }
    }
    val state = localCollection?.let { UiState.Success(it) } ?: firstPage?.let { UiState.Success(it) } ?: loadingState
    val listState = rememberLazyListState()
    val isAlbum = MusicRepository.typeOf(browseId) == BrowseType.ALBUM
    val title = (state as? UiState.Success)?.data?.title.orEmpty()
    // Looking through the list, its order, and the page's own menu, as BitChord has them.
    val search = remember(browseId) { PlaylistSearch() }
    val searching = search.open
    val query = search.query
    var order by androidx.compose.runtime.saveable.rememberSaveable { mutableStateOf(ListOrder.DEFAULT) }
    var sortOpen by remember { mutableStateOf(false) }
    var moreOpen by remember { mutableStateOf(false) }
    val view = androidx.compose.ui.platform.LocalView.current
    val context = androidx.compose.ui.platform.LocalContext.current
    val sortAnchor = remember { MenuAnchor() }
    val moreAnchor = remember { MenuAnchor() }
    val savedLists by com.grayguava.legato.library.LibraryStore.savedLists.collectAsState()
    val loaded = (state as? UiState.Success)?.data
    val art = loaded?.thumbnailUrl
    val own = loaded?.let { rememberOwnPlaylist(it) }
    // A copy here is edited through its Library page; only a playlist that lives on the account alone is edited here.
    val localPlaylists by com.grayguava.legato.library.LibraryStore.playlists.collectAsState()
    val editable = own != null && loaded != null &&
        localPlaylists.none { it.remoteId?.removePrefix("VL") == loaded.browseId.removePrefix("VL") }
    var deleting by remember { mutableStateOf(false) }
    // Liked Music splits by where the likes live: this phone's copies (and
    // likes not yet pushed) under Local, the account's own under YouTube
    // Music. Either way a disliked or unliked song leaves at once. This is
    // the list before searching and ordering: what Download all keeps, in
    // whichever tab is being looked at.
    val baseSongs = remember(loaded, isLikedPage, signedIn, likedTab, localSongs, disliked, pendingUnliked) {
        when {
            !isLikedPage -> loaded?.songs.orEmpty()
            !signedIn || likedTab == LikedTab.LOCAL -> localSongs
            else -> loaded?.songs.orEmpty().filter { it.videoId !in disliked && it.videoId !in pendingUnliked }
        }
    }
    val shown = remember(baseSongs, query, order) {
        val q = query.trim()
        val found = if (q.isEmpty()) baseSongs else baseSongs.filter { it.title.contains(q, ignoreCase = true) || it.artist.contains(q, ignoreCase = true) }
        when (order) {
            ListOrder.DEFAULT -> found
            ListOrder.A_TO_Z -> found.sortedBy { it.title.lowercase() }
            ListOrder.Z_TO_A -> found.sortedByDescending { it.title.lowercase() }
        }
    }
    // Looking through the list: the three orders, the one in use ticked.
    AnchoredMenu(sortOpen, sortAnchor, onClosed = { sortOpen = false }) { close ->
        ListOrder.entries.map { o ->
            MenuItem.Choice(
                icon = Icons.AutoMirrored.Filled.Sort,
                label = o.label,
                selected = o == order,
                onPick = { close(); order = o },
            )
        }
    }
    // The page's own menu: what can be done with the whole list.
    AnchoredMenu(moreOpen, moreAnchor, onClosed = { moreOpen = false }) { close ->
        val c = loaded ?: return@AnchoredMenu emptyList()
        buildList {
            add(MenuItem.Row(Icons.Filled.Refresh, "Refresh") { close(); loader.reload() })
            add(MenuItem.Row(Icons.AutoMirrored.Filled.PlaylistPlay, "Play next") { close(); c.songs.asReversed().forEach { pageActions.playNext(it) } })
            add(MenuItem.Row(Icons.AutoMirrored.Filled.QueueMusic, "Add to queue") { close(); c.songs.forEach { pageActions.addToQueue(it) } })
            if (!isLikedMusic(c.browseId)) {
                add(MenuItem.Separator)
                add(MenuItem.Row(Icons.Filled.Share, "Share") {
                    close()
                    com.grayguava.legato.ui.share.ListShare.shareList(
                        context, c.title, c.browseId,
                        com.grayguava.legato.ui.share.ListShare.coversFor(c.thumbnailUrl, c.songs, album = c.browseId.startsWith("MPRE")),
                        c.subtitle,
                    )
                })
            }
            if (editable) {
                add(MenuItem.Separator)
                add(MenuItem.Row(Icons.Rounded.DeleteOutline, "Delete playlist") { close(); deleting = true })
            }
        }
    }
    // Deleting one of the account's own playlists, after asking.
    if (deleting && loaded != null) {
        val name = loaded.title
        com.grayguava.legato.ui.components.FloatingDialog(
            onDismissRequest = { deleting = false },
            title = { Text("Delete \"$name\"?") },
            text = { Text("The playlist goes from YouTube Music. The songs stay where they are.") },
            confirmButton = {
                com.grayguava.legato.ui.components.SheetButton(
                    "Delete",
                    tone = com.grayguava.legato.ui.components.SheetTone.Danger,
                    onClick = {
                        PlaylistSync.deleteAccountPlaylist(loaded.browseId) { ok ->
                            deleting = false
                            if (ok) {
                                com.grayguava.legato.base.Pills.done("Deleted \"$name\"", context)
                                onBack()
                            } else {
                                com.grayguava.legato.base.Pills.error("Couldn't delete it", context)
                            }
                        }
                    },
                )
            },
            dismissButton = { com.grayguava.legato.ui.components.SheetButton("Cancel", onClick = { deleting = false }, closes = true) },
        )
    }

    GlassPage(Modifier.fillMaxSize().dismissPlaylistSearch(search), overlay = {
        CollapsingBar(title, listState, onBack, forceCollapsed = searching, artworkBehind = isLikedPage || loaded?.thumbnailUrl != null) {
            // Order and more in one glass pill.
            Row(
                Modifier.height(48.dp).glass(androidx.compose.foundation.shape.CircleShape).padding(horizontal = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Box(Modifier.menuAnchor(sortAnchor, view)) {
                    androidx.compose.material3.IconButton(onClick = { sortOpen = true }) { Icon(Icons.AutoMirrored.Filled.Sort, "Sort") }
                }
                Box(Modifier.menuAnchor(moreAnchor, view)) {
                    androidx.compose.material3.IconButton(onClick = { moreOpen = true }, enabled = loaded != null) { Icon(Icons.Filled.MoreHoriz, "More") }
                }
            }
        }
    }) {
        when (val s = state) {
            is UiState.Error -> Box(Modifier.fillMaxSize(), Alignment.Center) { ErrorState(s.message, { loader.reload() }) }
            else -> {
                val c = (s as? UiState.Success)?.data
                val art = if (isLikedPage) null else c?.thumbnailUrl
                val tint = if (isLikedPage) likedTint() else rememberCoverTint(art.artworkAt(CARD_ART_PX))
                val band = com.grayguava.legato.ui.components.rememberRubberBand()
                com.grayguava.legato.ui.components.GlassBackground(
                    background = { Box(Modifier.fillMaxSize().coverWash(tint)) },
                ) {
                LazyColumn(state = listState, contentPadding = contentPadding, modifier = Modifier.fillMaxSize().then(if (searching) Modifier.imePadding() else Modifier), overscrollEffect = band, horizontalAlignment = Alignment.CenterHorizontally) {
                    item(key = "header") {
                        // No status-bar inset here: the heading cover runs from y=0.
                        Column(
                            Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                                if (c == null) {
                                    Placeholder(Modifier.size(260.dp), MaterialTheme.shapes.small)
                                    Placeholder(Modifier.padding(top = 20.dp).width(200.dp).height(24.dp))
                                    Placeholder(Modifier.padding(top = 8.dp).width(140.dp).height(16.dp))
                                } else {
                                    PlaylistHeading(
                                        c.title, c.subtitle, art, c.songs, isAlbum, band = band,
                                        cover = if (isLikedPage) {
                                            { LikedCover() }
                                        } else {
                                            null
                                        },
                                    )
                                }
                                val saved = c != null && savedLists.any { it.browseId == c.browseId }
                                // Already in the account's library (made there, or saved there): nothing for a plus to add.
                                val accountLists by com.grayguava.legato.library.LibraryCache.playlists.collectAsState()
                                val inAccount = own != null || (c != null && accountLists.any { it.browseId?.removePrefix("VL") == c.browseId.removePrefix("VL") })
                                val downloadEntries by com.grayguava.legato.download.Downloads.entries.collectAsState()
                                val downloadSongs = baseSongs
                                    .filter { com.grayguava.legato.source.isYouTubeId(it.videoId) }
                                    .distinctBy { it.videoId }
                                val downloadKept = downloadSongs.count {
                                    downloadEntries[it.videoId]?.state == com.grayguava.legato.download.DownloadState.DONE
                                }
                                val allDownloaded = downloadSongs.isNotEmpty() && downloadKept == downloadSongs.size
                                val downloadFraction = if (downloadSongs.isEmpty()) 0f else downloadKept / downloadSongs.size.toFloat()
                                val downloadingIds = downloadSongs.mapNotNull {
                                    downloadEntries[it.videoId]?.takeIf { e ->
                                        e.state == com.grayguava.legato.download.DownloadState.QUEUED ||
                                            e.state == com.grayguava.legato.download.DownloadState.DOWNLOADING
                                    }?.videoId
                                }
                                val pausedIds = downloadSongs.mapNotNull {
                                    downloadEntries[it.videoId]?.takeIf { it.state == com.grayguava.legato.download.DownloadState.PAUSED }?.videoId
                                }
                                val downloadContext = androidx.compose.ui.platform.LocalContext.current
                                ListPlayRow(
                                    enabled = !c?.songs.isNullOrEmpty(),
                                    saved = saved,
                                    // While the list is searched or sorted, the buttons play what's shown, as it's shown.
                                    onPlay = { c?.let { pageActions.playAll(shown.ifEmpty { it.songs }, 0, false, it.title) } },
                                    onShuffle = { c?.let { pageActions.playAll(shown.ifEmpty { it.songs }, 0, true, it.title) } },
                                    onSmartShuffle = { c?.let { pageActions.smartShuffle(shown.ifEmpty { it.songs }, it.title) } },
                                    onSave = if (isLikedPage || (inAccount && !saved)) null else ({
                                        c?.let {
                                            com.grayguava.legato.library.LibraryStore.setSaved(
                                                com.grayguava.legato.library.SavedList(it.browseId, it.title, it.subtitle, it.thumbnailUrl), !saved,
                                            )
                                        }
                                    }),
                                    onShare = own?.let { o -> { o.share() } },
                                    downloadFraction = downloadFraction,
                                    downloadsActive = downloadingIds.isNotEmpty(),
                                    downloadsPaused = pausedIds.isNotEmpty(),
                                    onDownloadAll = if (downloadSongs.isEmpty()) null else ({
                                        when {
                                            allDownloaded -> com.grayguava.legato.download.Downloads.removeAll(downloadContext, downloadSongs.map { it.videoId })
                                            downloadingIds.isNotEmpty() -> com.grayguava.legato.download.Downloads.pauseAll(downloadContext, downloadingIds)
                                            pausedIds.isNotEmpty() -> com.grayguava.legato.download.Downloads.resumeAll(downloadContext, pausedIds)
                                            else -> com.grayguava.legato.download.Downloads.enqueueAll(downloadContext, downloadSongs)
                                        }
                                    }),
                                    searching = searching,
                                    onSearch = { if (searching) search.close() else search.openFilter() },
                                    modifier = Modifier.fillMaxWidth(0.9f).padding(top = 64.dp, bottom = 36.dp),
                                )
                                if (c != null && isLikedPage && signedIn) {
                                    PillSegmented(
                                        LikedTab.entries, likedTab,
                                        { if (it == LikedTab.LOCAL) "Local" else "YouTube Music" },
                                        { likedTab = it },
                                        Modifier.fillMaxWidth().padding(bottom = 12.dp),
                                    )
                                    Row(Modifier.padding(bottom = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                                        Text("Sync to YouTube Music", style = MaterialTheme.typography.bodyLarge)
                                        Spacer(Modifier.width(12.dp))
                                        AppSwitch(syncSettings.syncLikes, { on -> LibraryStore.setSyncLikes(on) })
                                    }
                                }
                                if (c != null) {
                                    // Your own playlist keeps its privacy control; sharing is beside Shuffle now.
                                    if (own != null) com.grayguava.legato.ui.library.ListTools(
                                        c.songs, Modifier.fillMaxWidth().padding(bottom = 16.dp),
                                        // No heart here: the plus beside Play already saves it.
                                        privacy = own.privacy,
                                        onPrivacy = { own.choose() },
                                    )
                                }
                                // Searching opens under the controls, on the page itself.
                                PlaylistSearchField(search, Modifier.fillMaxWidth().padding(horizontal = 24.dp, vertical = 8.dp))

                        }
                    }
                    if (firstPage != null && loadingState is UiState.Error) item(key = "retry-pages") {
                        androidx.compose.material3.TextButton(onClick = { loader.reload() }) { Text("Some tracks couldn't load. Retry") }
                    }
                    if (c == null) {
                        items(8) { SongRowPlaceholder() }
                    } else {
                        itemsIndexed(shown, key = { i, song -> "$i:${song.videoId}" }) { i, song ->
                            SongListItem(
                                song = song,
                                onClick = { pageActions.playAll(shown, i, false, c.title) },
                                modifier = Modifier.fillMaxWidth(0.95f),
                                isCurrent = song.videoId == pageActions.currentVideoId,
                                isPlaying = pageActions.isPlaying,
                                leading = if (isAlbum) {
                                    {
                                        Box(Modifier.size(width = 28.dp, height = 52.dp), Alignment.Center) {
                                            Text(
                                                "${c.songs.indexOf(song).takeIf { it >= 0 }?.plus(1) ?: (i + 1)}",
                                                style = MaterialTheme.typography.titleMedium,
                                                color = if (song.videoId == pageActions.currentVideoId) MaterialTheme.colorScheme.primary
                                                else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                } else {
                                    null
                                },
                                onPlayNext = { pageActions.playNext(song) },
                                onAddToQueue = { pageActions.addToQueue(song) },
                                onRemoveFromPlaylist = if (editable) ({
                                    PlaylistSync.removeFromAccountPlaylist(c.browseId, song) { ok ->
                                        if (ok) loader.reload()
                                        else com.grayguava.legato.base.Pills.error("Couldn't remove it", context)
                                    }
                                }) else null,
                            )
                        }
                    }

                }
                }
            }
        }
    }
}

