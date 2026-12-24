package com.grayguava.legato.ui.player

import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.layout.onSizeChanged
import android.content.ClipData
import android.content.res.Configuration
import android.content.ClipboardManager
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.scaleOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsHoveredAsState
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.systemBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.FormatListBulleted
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.Smartphone
import androidx.compose.material.icons.rounded.BugReport
import androidx.compose.material.icons.rounded.Equalizer
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.Lyrics
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.Translate
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameMillis
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.zIndex
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.kyant.backdrop.backdrops.layerBackdrop
import com.kyant.backdrop.backdrops.rememberLayerBackdrop
import com.grayguava.legato.library.LogExport
import com.grayguava.legato.source.covers.AlbumCovers
import com.grayguava.legato.library.LibraryStore
import com.grayguava.legato.base.model.ROW_ART_PX
import com.grayguava.legato.base.model.Song
import com.grayguava.legato.base.model.artworkAt
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.settings.InterfaceSettings
import com.grayguava.legato.settings.SoundSettings
import com.grayguava.legato.audio.playback.AudioFormatInfo
import com.grayguava.legato.audio.playback.PlaybackRequests
import com.grayguava.legato.ui.components.AddToPlaylistDialog
import com.grayguava.legato.ui.components.Artwork
import com.grayguava.legato.ui.components.MenuAnchor
import com.grayguava.legato.ui.components.menuAnchor
import com.grayguava.legato.ui.components.LocalBackdrop
import com.grayguava.legato.ui.components.LocalHazeState
import com.grayguava.legato.ui.components.LocalSongMenu
import com.grayguava.legato.ui.components.MarqueeText
import com.grayguava.legato.ui.components.SongInfoDialog
import com.grayguava.legato.ui.components.glass
import com.grayguava.legato.ui.icons.SfIcons
import com.grayguava.legato.ui.theme.PlayerTheme
import com.grayguava.legato.ui.theme.rememberArtworkSeed
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.animation.expandVertically
import androidx.compose.animation.shrinkVertically

/**
 * The playback position, refreshed every frame while playing and the caller
 * is on screen (MediaController extrapolates between updates, so this is
 * smooth), and a few times a second while paused, to catch seeks.
 */
@Composable
public fun rememberPlaybackPosition(vm: PlayerViewModel): () -> Long {
    val position = remember { mutableLongStateOf(vm.positionMs()) }
    LaunchedEffect(vm) {
        while (true) {
            if (vm.isPlaying.value) withFrameMillis { } else delay(250)
            // Through a quality switch, where the song is heard rather than the main player's stalled reading.
            position.longValue = com.grayguava.legato.audio.playback.PlaybackRequests.soundingPosition?.invoke() ?: vm.positionMs()
        }
    }
    return { position.longValue }
}

/** Everything the full player shows, so it can be drawn without a live player. */
public data class PlayerUiState(
    val song: Song,
    val isPlaying: Boolean,
    val isBuffering: Boolean,
    val hasNext: Boolean,
    val shuffle: Boolean,
    val repeatMode: Int,
    val durationMs: Long,
    val lyrics: LyricsState,
    val queue: List<Song>,
    val currentIndex: Int,
    val upNext: List<Int>,
    val sound: SoundSettings,
    val ui: InterfaceSettings = InterfaceSettings(),
    /** "Playing from" label: an album, a playlist, Search… */
    val source: String? = null,
    val audioFormat: AudioFormatInfo? = null,
    /** Off, shuffle or smart shuffle, for the shuffle button. [shuffle] is the player's own shuffle order. */
    val shuffleMode: com.grayguava.legato.audio.playback.ShuffleMode = if (shuffle) com.grayguava.legato.audio.playback.ShuffleMode.ON else com.grayguava.legato.audio.playback.ShuffleMode.OFF,
    /** The queue came from a playlist or album, so the shuffle button offers smart shuffle. */
    val smartShuffleAvailable: Boolean = false,
    val loadingMessage: String? = null,
    /** The song's looping motion cover, when a catalogue has one for it. */
    val animatedCover: com.grayguava.sourcegato.api.artwork.AnimatedCover? = null,
    /** The playing clip's latest captured frame, for live re-tinting; null when no clip is playing. */
    val animatedFrame: androidx.compose.ui.graphics.ImageBitmap? = null,
)

public class PlayerActions(
    public val togglePlay: () -> Unit,
    public val next: () -> Unit,
    public val previous: () -> Unit,
    public val toggleShuffle: () -> Unit,
    public val cycleRepeat: () -> Unit,
    public val seekTo: (Long) -> Unit,
    public val playIndex: (Int) -> Unit,
    public val removeIndex: (Int) -> Unit,
    public val collapse: () -> Unit,
    public val moveIndex: (Int, Int) -> Unit = { _, _ -> },
    public val openEqualizer: () -> Unit = {},
)

@Composable
public fun PlayerScreen(
    vm: PlayerViewModel,
    onCollapse: () -> Unit,
    /** True while the player sits fully open, not being dragged down. */
    onCovering: (Boolean) -> Unit = {},
    onEqualizer: () -> Unit = {},
    /** Docked beside the page on a large screen; see [PlayerLayout]. */
    docked: Boolean = false,
) {
    val song by vm.currentSong.collectAsState()
    val animatedCover by vm.animatedCover.collectAsState()
    val animatedFrame by vm.animatedFrame.collectAsState()
    val animatedSettings by AppSettings.animatedCovers.collectAsState()
    val current = song ?: return
    val sound by AppSettings.sound.collectAsState()
    val isPlaying by vm.isPlaying.collectAsState()
    val isBuffering by vm.isBuffering.collectAsState()
    val loadingMessage by vm.loadingMessage.collectAsState()
    val hasNext by vm.hasNext.collectAsState()
    val shuffle by vm.shuffleEnabled.collectAsState()
    val shuffleMode by vm.shuffleMode.collectAsState()
    val smartShuffleAvailable by vm.smartShuffleAvailable.collectAsState()
    val repeat by vm.repeatMode.collectAsState()
    val duration by vm.durationMs.collectAsState()
    val lyrics by vm.lyrics.collectAsState()
    val queue by vm.queue.collectAsState()
    val currentIndex by vm.currentIndex.collectAsState()
    val upNext by vm.upNext.collectAsState()
    val ui by AppSettings.ui.collectAsState()
    val shown = current
    val source by vm.source.collectAsState()
    val audioFormat by vm.audioFormat.collectAsState()
    val actions = remember(vm, onCollapse) {
        PlayerActions(
            togglePlay = vm::togglePlayPause,
            next = vm::skipNext,
            previous = vm::skipPrevious,
            toggleShuffle = { vm.cycleShuffle() },
            cycleRepeat = vm::cycleRepeatMode,
            seekTo = vm::seekTo,
            playIndex = vm::playQueueItem,
            removeIndex = vm::removeQueueItem,
            collapse = onCollapse,
            moveIndex = vm::moveQueueItem,
            openEqualizer = onEqualizer,
        )
    }
    PlayerLayout(
        PlayerUiState(
            shown, isPlaying, isBuffering, hasNext, shuffle, repeat, duration,
            lyrics, queue, currentIndex, upNext, sound, ui, source, audioFormat,
            shuffleMode, smartShuffleAvailable, loadingMessage,
            animatedCover = animatedCover?.takeIf { it.first == shown.videoId }?.second,
            animatedFrame = animatedFrame,
        ),
        position = rememberPlaybackPosition(vm),
        buffered = vm::bufferedPositionMs,
        actions = actions,
        seeks = rememberSeekCount(vm),
        onCovering = onCovering,
        docked = docked,
        onFrameCaptured = vm::onAnimatedFrame,
    )
}

/** A count that rises on each manual seek, for the lyrics clock to take a jump cleanly. */
@Composable
public fun rememberSeekCount(vm: PlayerViewModel): () -> Long {
    val count = remember { mutableLongStateOf(0L) }
    LaunchedEffect(vm) { vm.seeks.collect { count.longValue++ } }
    return { count.longValue }
}

private enum class Pane { COVER, LYRICS, QUEUE }

@Composable
public fun PlayerLayout(
    state: PlayerUiState,
    position: () -> Long,
    buffered: () -> Long,
    actions: PlayerActions,
    /** Rises on each manual seek, for the lyrics clock to take jumps cleanly. */
    seeks: () -> Long = { 0L },
    initialLyrics: Boolean = false,
    onCovering: (Boolean) -> Unit = {},
    /**
     * Docked in a pane beside the page, on a large screen: the upright
     * layout whatever the screen's orientation, nothing to drag down, and
     * [PlayerActions.collapse] folds the pane away instead of closing a sheet.
     */
    docked: Boolean = false,
    /** Hears each frame captured from the playing clip, for live re-tinting. */
    onFrameCaptured: (androidx.compose.ui.graphics.ImageBitmap) -> Unit = {},
) {
    val current = state.song
    val dims = LocalPlayerDimens.current

    var paneName by rememberSaveable { mutableStateOf(if (initialLyrics) Pane.LYRICS.name else Pane.COVER.name) }
    val pane = Pane.valueOf(paneName)
    // The cover between the lyrics or queue header and the full cover: tap the
    // small one and it grows into the big one (the lyrics make way); swipe up on
    // the big one and it goes back into the header of the view it came from.
    var returnPane by rememberSaveable { mutableStateOf<String?>(null) }
    // The list last shown, so it stays put while the page goes back to the cover.
    var lastList by rememberSaveable { mutableStateOf(Pane.LYRICS.name) }
    LaunchedEffect(pane) { if (pane != Pane.COVER) lastList = pane.name }
    var smallCover by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    // Where the title row sits under the full cover, kept from when it was last at rest,
    // so it can travel with the cover into the header and back.
    var bigTitle by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    val flight = remember { PaneFlight() }
    var showMenu by remember { mutableStateOf(false) }
    var menuMounted by remember { mutableStateOf(false) }
    LaunchedEffect(showMenu) { if (showMenu) menuMounted = true }
    var menuAnchorRect by remember { mutableStateOf<androidx.compose.ui.geometry.Rect?>(null) }
    var sleepPage by remember { mutableStateOf(false) }
    var offsetPage by remember { mutableStateOf(false) }
    var showLyricsSource by remember { mutableStateOf(false) }
    var showDetails by remember { mutableStateOf(false) }
    var showAddToPlaylist by remember { mutableStateOf(false) }
    val context = LocalContext.current
    val clipboard = remember { context.getSystemService(ClipboardManager::class.java) }
    // Lyrics run on their own clock, shifted by this song's offset, or the
    // one found by comparing lyrics sources when none is set.
    val lyricsSettings by AppSettings.lyrics.collectAsState()
    val autoOffsetMs = ((state.lyrics as? LyricsState.Found)?.lyrics as? com.grayguava.sourcegato.api.lyrics.Lyrics.Synced)?.autoOffsetMs ?: 0L
    val offsetMs = com.grayguava.sourcegato.api.lyrics.lyricsOffset(lyricsSettings.offsets[current.videoId], (state.lyrics as? LyricsState.Found)?.lyrics)
    val lyricsPosition: () -> Long = { position() + offsetMs }
    // For the lyrics clock: the intent to play (true through a buffer stall, so the
    // words coast rather than snapping back), and [seeks], which rises on each seek so
    // a jump is taken cleanly instead of being refused as a backward reading.
    val lyricsPlaying: () -> Boolean = { state.isPlaying || state.isBuffering }
    val lyricsSeeks: () -> Long = seeks
    // Long-press on the line being sung: shift this song's lyrics so that line starts now.
    val syncLine: (Long) -> Unit = { lineStart ->
        val shift = lineStart - position()
        AppSettings.setLyricsOffset(current.videoId, shift)
        com.grayguava.legato.base.Pills.info("Lyrics moved %+.1f s for this song".format(shift / 1000f), context)
    }
    // Lyrics take the screen: the controls go after LYRICS_FOCUS_MS untouched while
    // synced lyrics play on the lyrics view, and come back at the next touch.
    var touchedAt by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var controlsAway by remember { mutableStateOf(false) }
    var seenTouch by remember { mutableLongStateOf(touchedAt) }
    val focusable = state.ui.lyricsFocus && pane == Pane.LYRICS && state.isPlaying &&
        ((state.lyrics as? LyricsState.Found)?.lyrics is com.grayguava.sourcegato.api.lyrics.Lyrics.Synced)
    val sheetOpen = showMenu || sleepPage || offsetPage || showLyricsSource || showDetails || showAddToPlaylist
    LaunchedEffect(touchedAt, focusable, sheetOpen) {
        // A sheet opening or closing leaves the controls as they are, the tap that opened
        // it included: bringing them back resized the lyrics under the sheet as it slid
        // up, and the sheet stuttered. The countdown starts again once it's gone.
        if (sheetOpen) { seenTouch = touchedAt; return@LaunchedEffect }
        if (!focusable || touchedAt != seenTouch) controlsAway = false
        seenTouch = touchedAt
        if (!focusable) return@LaunchedEffect
        delay(LYRICS_FOCUS_MS)
        controlsAway = true
    }
    // Swiping up through the lyrics slides the controls down out of the way;
    // swiping back down brings them up again. Only the finger's own scrolling
    // counts, past a short distance, so the list's glide to the next line doesn't.
    var scrolledAway by remember { mutableStateOf(false) }
    LaunchedEffect(pane) { if (pane != Pane.LYRICS) scrolledAway = false }
    val swipePx = with(LocalDensity.current) { 24.dp.toPx() }
    val lyricsScroll = remember(swipePx) {
        object : androidx.compose.ui.input.nestedscroll.NestedScrollConnection {
            private var run = 0f
            override fun onPreScroll(available: androidx.compose.ui.geometry.Offset, source: androidx.compose.ui.input.nestedscroll.NestedScrollSource): androidx.compose.ui.geometry.Offset {
                if (source != androidx.compose.ui.input.nestedscroll.NestedScrollSource.UserInput) return androidx.compose.ui.geometry.Offset.Zero
                val dy = available.y
                if ((run > 0f && dy < 0f) || (run < 0f && dy > 0f)) run = 0f
                run += dy
                if (run <= -swipePx) { scrolledAway = true; run = 0f }
                else if (run >= swipePx) { scrolledAway = false; run = 0f }
                return androidx.compose.ui.geometry.Offset.Zero
            }
        }
    }
    val controlsHidden = controlsAway || (scrolledAway && pane == Pane.LYRICS)
    val liked by LibraryStore.liked.collectAsState()
    val isLiked = liked.any { it.videoId == current.videoId }
    val device = rememberOutputDeviceName()
    val outputRoute = rememberOutputRoute()
    val sleepLabel = sleepTimerLabel()

    // Drag down anywhere outside the lyrics and queue lists to close.
    // Plain state, written straight from the drag: the release spring then
    // can't be cancelled by a drag step still on its way, which used to leave
    // the player parked part-way down after a short pull.
    var dragOffset by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    var settling by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    val covering by rememberUpdatedState(onCovering)
    LaunchedEffect(Unit) {
        snapshotFlow { dragOffset == 0f }.distinctUntilChanged().collect { covering(it) }
    }
    // The cover leaves the card as it's dragged down and shrinks toward the
    // mini player with the finger; let go short and it settles back with the card.
    LaunchedEffect(docked, state.ui.reduceAnimation) {
        if (docked || state.ui.reduceAnimation) return@LaunchedEffect
        // When the whole player shrinks into the mini player, the cover goes with it instead.
        snapshotFlow { dragOffset }.collect { if (!com.grayguava.legato.ui.components.PlayerMorph.sheetMorph) com.grayguava.legato.ui.components.PlayerMorph.dragClose(it) }
    }
    val scope = rememberCoroutineScope()
    val dismissPx = with(LocalDensity.current) { 140.dp.toPx() }
    val cardCornerPx = with(LocalDensity.current) { 22.5.dp.toPx() }
    val backdrop = rememberLayerBackdrop()
    // The player has one layout, the Apple Music one.
    val apple = true
    // Docked in a short window (an unfolded phone on its side), the extras
    // under the controls make way so the cover keeps some size.
    val windowHeight = with(LocalDensity.current) { androidx.compose.ui.platform.LocalWindowInfo.current.containerSize.height.toDp() }
    val roomy = !docked || windowHeight >= DOCKED_ROOMY_HEIGHT
    // On its side the player has its own layout.
    val landscape = !docked && LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE
    // Full-screen cover only fits the layouts built around a plain square cover.
    val fullCover = !landscape && pane == Pane.COVER
    var playerCoords by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    // The cover starts below the status bar, the grab handle and the "Playing from"
    // line: the blurred backdrop keeps that room and fades into the cover's top.
    val coverTopInset = if (docked) 0.dp
    else with(LocalDensity.current) { WindowInsets.statusBars.getTop(this).toDp() } + HANDLE_ROOM + STATUS_ROOM + COVER_DROP
    val coverTopPx = with(LocalDensity.current) { coverTopInset.toPx() }
    // The bottom of the room the cover page gives the art, in the player's own space:
    // the backdrop's fade must be over by then, not run on under the title.
    var artBottomPx by remember { mutableStateOf(0f) }

    // The plain cover flies, square or edge to edge.
    val fullStyle = !landscape
    val flies = !state.ui.reduceAnimation && !docked && !landscape
    // The playing cover, fetched at both sizes as soon as it's known: with a Canvas showing
    // nothing else draws it, so the small cover in the lyrics and queue header and the cover
    // flying to it showed an empty frame until it had loaded.
    val prefetchContext = LocalContext.current
    LaunchedEffect(current.thumbnailUrl) {
        val loader = coil3.SingletonImageLoader.get(prefetchContext)
        for (px in listOf(ROW_ART_PX, com.grayguava.legato.base.model.PLAYER_ART_PX)) {
            val url = current.thumbnailUrl.artworkAt(px) ?: continue
            loader.enqueue(coil3.request.ImageRequest.Builder(prefetchContext).data(url).build())
        }
    }
    // Where no cover flies (a full-screen cover, the other designs), the cover
    // page itself follows a swipe up: 0 at rest, 1 as far as it goes. Let go
    // past the mark, the lists come in from where it was left, not after.
    var coverLift by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    val liftTravel = with(LocalDensity.current) { COVER_LIFT_TRAVEL.toPx() }
    var liftSettle by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    // Gone to the lists: once the cover page has played out, it's at rest for next time.
    LaunchedEffect(pane == Pane.COVER) {
        if (pane != Pane.COVER && coverLift > 0f) {
            delay(COVER_LIFT_RESET_MS)
            liftSettle?.cancel()
            coverLift = 0f
        } else if (pane == Pane.COVER && coverLift > 0f) {
            // Back on the cover by any way at all: it comes back whole, not shrunk where the last swipe left it.
            liftSettle?.cancel()
            coverLift = 0f
        }
    }
    // Where the header's small cover will be, before the lists have ever been shown:
    // the header row starts at the top left of the page, 8dp down, and its cover is 64dp.
    var paneCoords by remember { mutableStateOf<androidx.compose.ui.layout.LayoutCoordinates?>(null) }
    val headerInset = with(LocalDensity.current) { 8.dp.toPx() }
    val headerCover = with(LocalDensity.current) { 64.dp.toPx() }
    fun headerHome(): androidx.compose.ui.geometry.Rect? {
        // The list layer slides in, so its measured header can be temporarily offset.
        // Its resting destination is known from the shared pane before that slide starts.
        val at = paneCoords?.takeIf { it.isAttached }?.positionInRoot() ?: return flight.lastSmall
        return androidx.compose.ui.geometry.Rect(at.x, at.y + headerInset, at.x + headerCover, at.y + headerInset + headerCover)
    }
    /**
     * Where the lyrics page's details sit: its cover at the foot of the page, the row
     * 8dp above the bottom edge. The cover shrinks into this on the way to the words,
     * since the details row is no longer the page's header.
     */
    fun detailsHome(): androidx.compose.ui.geometry.Rect? {
        val c = paneCoords?.takeIf { it.isAttached } ?: return flight.lastSmall
        val at = c.positionInRoot()
        val bottom = at.y + c.size.height - headerInset
        return androidx.compose.ui.geometry.Rect(at.x, bottom - headerCover, at.x + headerCover, bottom)
    }
    /** Where the cover lands on its way into the lists: the queue's header, or the lyrics' foot. */
    fun listHome(p: Pane): androidx.compose.ui.geometry.Rect? =
        if (p == Pane.LYRICS) detailsHome() else headerHome()
    /**
     * The full cover, in the root. An edge-to-edge one is the player's backdrop art: a
     * square as wide as the screen, below the status bar and the "Playing from" line,
     * which is how the backdrop draws it, so the flight starts and ends exactly over it.
     */
    fun bigCover(): androidx.compose.ui.geometry.Rect? {
        if (!fullStyle) return (com.grayguava.legato.ui.components.PlayerMorph.playerCover
            ?: com.grayguava.legato.ui.components.PlayerMorph.lastPlayerCover)?.let(com.grayguava.legato.ui.components.PlayerMorph::scaled)
        val c = playerCoords?.takeIf { it.isAttached } ?: return null
        val at = c.positionInRoot()
        val w = c.size.width.toFloat()
        val top = at.y + coverTopPx
        return androidx.compose.ui.geometry.Rect(at.x, top, at.x + w, top + w)
    }
    fun expandCover() {
        liftSettle?.cancel()
        coverLift = 0f
        returnPane = pane.name
        val from = smallCover ?: listHome(pane)
        if (flies && from != null) flight.start(from, toSmall = false)
        paneName = Pane.COVER.name
    }
    // Before the lists have ever been shown, where the header's cover will be is worked out.
    fun knowHeader() { if (flight.lastSmall == null) flight.lastSmall = headerHome() }
    fun collapseCover(fly: Boolean = true) {
        val back = returnPane?.let { runCatching { Pane.valueOf(it) }.getOrNull() }?.takeIf { it != Pane.COVER } ?: Pane.QUEUE
        val from = bigCover()
        smallCover = null
        knowHeader()
        // A swipe already carrying the cover: it goes on from where the finger let go.
        if (flight.following) flight.finish()
        else if (fly && flies && from != null) flight.start(from, toSmall = true, destination = listHome(back))
        paneName = back.name
        returnPane = null
    }
    // The Lyrics and Queue buttons: from the full cover the cover flies into the list's
    // header, as a swipe up takes it, and back out of it to the full cover.
    fun toggle(p: Pane) {
        val next = if (pane == p) Pane.COVER else p
        when {
            pane == Pane.COVER && next != Pane.COVER -> { returnPane = next.name; collapseCover() }
            pane != Pane.COVER && next == Pane.COVER -> expandCover()
            else -> paneName = next.name
        }
    }
    // Back from the words or the queue goes to the cover, not out of the player:
    // the mini player is the next back from there.
    androidx.activity.compose.BackHandler(enabled = pane != Pane.COVER) { expandCover() }
    // Flies the cover to wherever its new place turns out to be, once that's laid out.
    LaunchedEffect(flight.runs) {
        if (flight.runs == 0) return@LaunchedEffect
        val run = flight.runs
        try {
            flight.t.snapTo(flight.startAt)
            flight.primed = true
            flight.following = false
            var frames = 0
            while (flight.target(smallCover, bigCover()) == null && frames++ < 30) androidx.compose.runtime.withFrameNanos { }
            if (flight.target(smallCover, bigCover()) == null) return@LaunchedEffect
            // Let the destination list compose and lay out before starting the clock.
            // Otherwise that expensive first frame can consume the entire flight.
            repeat(2) { androidx.compose.runtime.withFrameNanos { } }
            val left = 1f - flight.t.value
            flight.t.animateTo(1f, tween((440 * left).toInt().coerceAtLeast(160), easing = androidx.compose.animation.core.CubicBezierEasing(0.2f, 0f, 0f, 1f)))
        } finally {
            flight.endRun(run)
        }
    }
    var upPull by remember { androidx.compose.runtime.mutableFloatStateOf(0f) }
    // A swipe up opens the lyrics or queue only from the cover and its title, not from the
    // seek bar, buttons and volume under them.
    var upAllowed by remember { mutableStateOf(true) }
    val upPx = with(LocalDensity.current) { 64.dp.toPx() }
    var coverSettle by remember { mutableStateOf<kotlinx.coroutines.Job?>(null) }
    // The full cover follows a swipe up toward the header it goes back into,
    // when it's known where that header's cover sits.
    val followsSwipe = flies && pane == Pane.COVER
    // Only enough to know which way is up: at 120dp, on a dense screen the full cover sat
    // just under it from the header, so the cover never followed the finger and the page
    // was lifted and faded instead, then held there until the queue cut in.
    val minFlightTravel = with(LocalDensity.current) { 32.dp.toPx() }
    fun followUp() {
        // Not over a tap's flight already on its way.
        if (!followsSwipe || (flight.active && !flight.following)) return
        val big = bigCover()
        if (flight.following) {
            flight.pull = (-upPull / flight.travel).coerceIn(0f, 1f)
            return
        }
        // The list the swipe is heading back into: the one the cover was expanded from.
        val back = returnPane?.let { runCatching { Pane.valueOf(it) }.getOrNull() }?.takeIf { it != Pane.COVER } ?: Pane.QUEUE
        val home = listHome(back) ?: return
        // Measured centre to centre: the full cover's top can sit level with the
        // header's, so a top-to-top distance came out at nothing and the cover
        // never followed the finger.
        val travel = (big?.center?.y ?: 0f) - home.center.y
        if (upPull < 0f && big != null && big.height > home.height * 2f && travel > minFlightTravel) {
            // Only from the full cover as it is now: a position left from an earlier
            // flight (no bigger than the small one) made the cover leap to the
            // header at the first touch and freeze there.
            flight.follow(big, home, (-upPull / travel).coerceIn(0f, 1f), travel)
        }
    }

    val stillSeed = rememberArtworkSeed(current.thumbnailUrl)
    // The clip's own latest frame, averaged: the theme follows the video as it
    // plays, but only adopts a new seed once it has actually moved — retargeting
    // the theme tween on every sparkle makes the colours pump instead of drift.
    var liveSeed by androidx.compose.runtime.remember(current.videoId) { mutableStateOf<androidx.compose.ui.graphics.Color?>(null) }
    LaunchedEffect(state.animatedFrame) {
        val c = state.animatedFrame?.let { frameSeedColor(it) } ?: return@LaunchedEffect
        val cur = liveSeed
        if (cur == null || colorDistance(c, cur) > 0.08f) liveSeed = c
    }
    val artworkSeed = liveSeed ?: stillSeed
    PlayerTheme(seed = artworkSeed, neutral = apple) {
        Box(
            Modifier
                .fillMaxSize()
                .graphicsLayer {
                    // Dragging down turns the player into a card over the app,
                    // the way iOS sheets do: it shrinks from the top edge and
                    // its corners round, so the screen behind shows around it.
                    // With the sheet morph, the card is moved by the sheet itself, toward the mini player.
                    if (com.grayguava.legato.ui.components.PlayerMorph.sheetMorph) return@graphicsLayer
                    val p = (dragOffset / (dismissPx * 2)).coerceIn(0f, 1f)
                    translationY = dragOffset * 0.9f
                    val scale = 1f - 0.12f * p
                    scaleX = scale
                    scaleY = scale
                    transformOrigin = TransformOrigin(0.5f, 0f)
                    shape = RoundedCornerShape(22.5.dp * p)
                    clip = p > 0f
                }
                .draggable(
                    orientation = Orientation.Vertical,
                    enabled = !docked,
                    state = rememberDraggableState { delta ->
                        var d = delta
                        // Back down after a swipe up: the cover comes back with the finger first.
                        if (upPull < 0f && d > 0f) {
                            val back = minOf(d, -upPull)
                            upPull += back
                            d -= back
                        }
                        // Upward, with the card at rest: a swipe up on the cover, counted on its own.
                        if (d < 0f && dragOffset == 0f) { if (upAllowed) upPull += d; d = 0f }
                        dragOffset = (dragOffset + d).coerceAtLeast(0f)
                        // The card shrinks toward the mini player under the finger.
                        if (com.grayguava.legato.ui.components.PlayerMorph.sheetMorph) com.grayguava.legato.ui.components.PlayerMorph.sheetDrag = dragOffset
                        followUp()
                        // When the cover itself can't fly with the finger, the whole cover page
                        // lifts with it instead, so a swipe up always moves something.
                        if (pane == Pane.COVER && !flight.following) {
                            coverLift = (-upPull / liftTravel).coerceIn(0f, 1f)
                        }
                    },
                    // A finger landing on the card mid-spring takes hold of it where it is.
                    onDragStarted = { at ->
                        // Started below the title (on the controls): no swipe up there. Wherever the
                        // title is, measured on the cover; in other layouts it isn't, and any place does.
                        val title = bigTitle
                        val top = playerCoords?.takeIf { it.isAttached }?.positionInRoot()?.y
                        upAllowed = pane != Pane.COVER || title == null || top == null || at.y <= title.bottom - top
                        settling?.cancel()
                        coverSettle?.cancel()
                        liftSettle?.cancel()
                        upPull = when {
                            flight.following -> -flight.pull * flight.travel
                            pane == Pane.COVER && coverLift > 0f -> -coverLift * liftTravel
                            else -> 0f
                        }
                    },
                    onDragStopped = { velocity ->
                        // Up a little, then down in the same swipe: the up part came undone on the way
                        // down, so its cover is put back at once, and the card settles or closes below
                        // as any pull down does. Settling only the cover had left the card shrunk, stuck.
                        if (dragOffset > 0f && (flight.following || coverLift > 0f)) {
                            if (flight.following) flight.end()
                            liftSettle?.cancel()
                            coverLift = 0f
                            upPull = 0f
                        }
                        if (pane == Pane.COVER && dragOffset == 0f && (upPull < -upPx || velocity < -1_500f || flight.pull > 0.3f)) {
                            // Swiped up on the cover: it goes back up into the lyrics or queue header.
                            // A lifted cover page keeps rising at the finger's speed as it leaves,
                            // so nothing stops or jumps back at the moment of letting go.
                            val lifted = coverLift > 0f
                            collapseCover(fly = !lifted)
                            if (lifted) liftSettle = scope.launch {
                                androidx.compose.animation.core.animate(coverLift, 1f, -velocity / liftTravel, spring(dampingRatio = 1f, stiffness = 420f)) { v, _ ->
                                    coverLift = v.coerceIn(0f, 1f)
                                }
                            }
                            upPull = 0f
                        } else if (coverLift > 0f && dragOffset == 0f) {
                            // Short of it: the cover page settles back down.
                            liftSettle = scope.launch {
                                androidx.compose.animation.core.animate(coverLift, 0f, -velocity / liftTravel, spring(dampingRatio = 0.85f, stiffness = 500f)) { v, _ ->
                                    coverLift = v.coerceIn(0f, 1f)
                                }
                            }
                            upPull = 0f
                        } else if (flight.following && dragOffset == 0f) {
                            // Short of it: the cover settles back into its place.
                            coverSettle = scope.launch {
                                androidx.compose.animation.core.animate(flight.pull, 0f, -velocity / flight.travel, spring(dampingRatio = 0.85f, stiffness = 500f)) { v, _ ->
                                    flight.pull = v.coerceIn(0f, 1f)
                                }
                                flight.end()
                            }
                            upPull = 0f
                        } else if (dragOffset > dismissPx || velocity > 2_000f) {
                            val size = playerCoords?.takeIf { it.isAttached }?.size
                            if (com.grayguava.legato.ui.components.PlayerMorph.sheetMorph && size != null) {
                                // The card is already part of the way to the mini player, under
                                // the finger; the shrink carries on from there at the finger's speed.
                                val travel = (com.grayguava.legato.ui.components.PlayerMorph.miniBar?.top ?: size.height * 0.85f).coerceAtLeast(1f)
                                com.grayguava.legato.ui.components.PlayerMorph.sheetFling = -velocity.coerceAtLeast(0f) / travel
                                dragOffset = 0f
                            }
                            // Otherwise leave the card as it is: the exit slide carries it away from here.
                            actions.collapse()
                        } else {
                            settling = scope.launch {
                                androidx.compose.animation.core.animate(dragOffset, 0f, velocity, spring(dampingRatio = 0.82f, stiffness = 420f)) { v, _ ->
                                    dragOffset = v.coerceAtLeast(0f)
                                    if (com.grayguava.legato.ui.components.PlayerMorph.sheetMorph) com.grayguava.legato.ui.components.PlayerMorph.sheetDrag = dragOffset
                                }
                                dragOffset = 0f
                                com.grayguava.legato.ui.components.PlayerMorph.sheetDrag = 0f
                            }
                        }
                    },
                )
                .onGloballyPositioned { playerCoords = it },
        ) {
            // The backdrop is the layer the player's Liquid Glass bends.
            Box(Modifier.fillMaxSize().layerBackdrop(backdrop)) {
                PlayerBackdrop(
                    current.thumbnailUrl,
                    Modifier.fillMaxSize(),
                    animate = !state.ui.reduceAnimation,
                    // While it flies the cover is drawn by the flight, not here as well.
                    fullCover = fullStyle,
                    fullCoverVisible = fullCover && !flight.active,
                    topInset = coverTopInset,
                    coverRoom = with(LocalDensity.current) { (artBottomPx - coverTopPx).coerceAtLeast(0f).toDp() },
                    playing = state.isPlaying,
                    index = state.currentIndex,
                    songId = current.videoId,
                    seed = artworkSeed,
                    animatedCover = if (animatedSettings.enabled) state.animatedCover else null,
                    liveFrame = if (animatedSettings.enabled) state.animatedFrame else null,
                    onFrameCaptured = onFrameCaptured,
                )
            }


            // The player draws its own dark surface, so it sets its own text and
            // icon color rather than inheriting the app's (light in light theme).
            CompositionLocalProvider(
                LocalContentColor provides MaterialTheme.colorScheme.onSurface,
                LocalBackdrop provides backdrop,
                LocalHazeState provides null,
            ) {
            // On its side the cover goes left and the rest stacks on the right;
            // lyrics and the queue open in the cover's place.
            if (landscape) {
                LandscapePlayer(
                    state, position, lyricsPosition, actions,
                    liked = isLiked,
                    device = sleepLabel ?: device,
                    onLike = { LibraryStore.setLiked(current, !isLiked) },
                    onMore = { showMenu = true },
                    onLyrics = { toggle(Pane.LYRICS) },
                    onQueue = { toggle(Pane.QUEUE) },
                    showLines = state.ui.lyricsPreview && pane != Pane.LYRICS,
                    side = when (pane) {
                        Pane.COVER -> null
                        Pane.LYRICS -> { ->
                            LyricsView(
                                state.lyrics,
                                lyricsPosition,
                                onSeek = { actions.seekTo((it - offsetMs).coerceAtLeast(0)) },
                                modifier = Modifier.fillMaxSize().nestedScroll(lyricsScroll).focusIn(!state.ui.reduceAnimation),
                                synced = state.ui.syncedLyrics,
                                blur = state.ui.blurLyrics,
                                shareSong = current,
                                onSwipeNext = actions.next,
                                onSwipePrevious = actions.previous,
                                onSyncLine = syncLine,
                                playing = lyricsPlaying,
                                seeks = lyricsSeeks,
                            )
                        }
                        Pane.QUEUE -> { ->
                            QueuePane(
                                queue = state.queue,
                                currentIndex = state.currentIndex,
                                upNext = state.upNext,
                                isPlaying = state.isPlaying,
                                shuffle = state.shuffle,
                                smartShuffle = state.shuffleMode == com.grayguava.legato.audio.playback.ShuffleMode.SMART,
                                onPlayIndex = actions.playIndex,
                                onRemoveIndex = actions.removeIndex,
                                onMove = actions.moveIndex,
                                modifier = Modifier.fillMaxSize(),
                            )
                        }
                    },
                )
            } else Column(
                Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.systemBars).padding(horizontal = 24.dp)
                    // Every touch anywhere on the player, seen before the parts under it
                    // handle it and never taken from them: it counts as being looked at.
                    .pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) {
                                val e = awaitPointerEvent(androidx.compose.ui.input.pointer.PointerEventPass.Initial)
                                val now = System.currentTimeMillis()
                                // A few times a second is plenty, and keeps a drag from recomposing the player each frame.
                                // Controls that are away come back when the finger lifts, so a tap that opens a
                                // sheet (seen in the same event) leaves them where they are.
                                if (controlsAway) {
                                    if (e.changes.any { it.previousPressed && !it.pressed }) touchedAt = now
                                } else if (e.changes.any { it.pressed } && now - touchedAt > 250) touchedAt = now
                            }
                        }
                    },
            ) {
                // "Playing from".
                val statusLine: @Composable () -> Unit = {
                    if (!state.ui.hideSongStatus) SongStatus(state.source)
                }
                // Grab handle. Docked, there's nothing to pull down: a button at the end folds the pane away.
                Column(Modifier.fillMaxWidth().padding(top = if (docked) 0.dp else HANDLE_TOP), horizontalAlignment = Alignment.CenterHorizontally) {
                    if (!docked) Box(
                        Modifier.size(width = 40.dp, height = HANDLE_PILL).clip(CircleShape)
                            .background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.35f))
                            .clickable(onClick = actions.collapse),
                    )
                    // Docked, the line stays in the header beside the hide button; otherwise it sits
                    // over the top of the pages and goes as the lyrics or queue come in.
                    if (docked) Box(Modifier.fillMaxWidth().height(48.dp), contentAlignment = Alignment.Center) {
                        Box(
                            Modifier.align(Alignment.CenterEnd).size(40.dp).clip(CircleShape).clickable(onClick = actions.collapse),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, "Hide player", Modifier.size(26.dp))
                        }
                        Box(Modifier.padding(horizontal = 44.dp)) { statusLine() }
                    }
                }

                // Cover mode: the art fills the space and the title sits below it.
                // Lyrics and queue: a compact header, then the list.
                // Lyrics and queue share one layout (the header stays put and only the
                // list below it changes), so the outer change is cover against list.
                // While a swipe up carries the cover, the change to the lists is scrubbed by
                // the finger, so the lists come in as the cover shrinks rather than after
                // letting go; let go, it plays on from there, or back if it's short.
                val outerPane = if (pane == Pane.COVER) Pane.COVER else Pane.LYRICS
                // Like BitChord: the cover page and the lists are both kept built and only
                // their layers move, on one value from 0 (the cover) to 1 (the lists) that the
                // finger or a 420ms ease drives. Nothing is composed while it moves: the lists,
                // the heaviest thing here, are built out of sight a moment after the player
                // settles, and fade up behind the cover as it reaches the header.
                val listsShown = remember { androidx.compose.animation.core.Animatable(if (outerPane == Pane.COVER) 0f else 1f) }
                var listsBuilt by remember { mutableStateOf(outerPane != Pane.COVER) }
                LaunchedEffect(Unit) { delay(LISTS_PREWARM_MS); listsBuilt = true }
                LaunchedEffect(outerPane, flight.following, flight.active) {
                    val target = if (outerPane == Pane.COVER) 0f else 1f
                    if (flight.following && outerPane == Pane.COVER) {
                        listsBuilt = true
                        androidx.compose.runtime.snapshotFlow { flight.pull }.collect { listsShown.snapTo(it.coerceIn(0f, 1f)) }
                    } else if (state.ui.reduceAnimation || flight.active) {
                        listsBuilt = listsBuilt || target == 1f
                        listsShown.snapTo(target)
                    } else {
                        listsBuilt = listsBuilt || target == 1f
                        val left = kotlin.math.abs(target - listsShown.value)
                        listsShown.animateTo(target, tween((PANE_SWITCH_MS * left).toInt().coerceAtLeast(120), easing = FastOutSlowInEasing))
                    }
                }
                // A flying cover and the page beneath it share a clock, including the
                // first layout frames. The list must not finish fading in ahead of it.
                fun paneProgress(): Float = if (flight.active) {
                    if (flight.toSmall) flight.progress else 1f - flight.progress
                } else listsShown.value
                val listsGone by remember { androidx.compose.runtime.derivedStateOf { paneProgress() <= 0.001f } }
                val listsFull by remember { androidx.compose.runtime.derivedStateOf { paneProgress() >= 0.999f } }
                val paneBody: @Composable (Pane, Boolean) -> Unit = { p, hidden ->
                    Column(
                        Modifier.fillMaxSize()
                            // The cover ends a little higher, clear of the title under it.
                            .then(if (p == Pane.COVER) Modifier.padding(bottom = dims.coverInset) else Modifier)
                            .graphicsLayer {
                            // The cover page, carried up by a swipe that's still under the finger.
                            if (p == Pane.COVER) {
                                val k = coverLift
                                translationY = -k * size.height * COVER_LIFT_RISE
                                val sc = 1f - COVER_LIFT_SHRINK * k
                                scaleX = sc
                                scaleY = sc
                                transformOrigin = TransformOrigin(0.5f, 0f)
                                alpha = 1f - COVER_LIFT_FADE * k
                            }
                        },
                    ) {
                        if (p == Pane.COVER) {
                            val seekBy: (Long) -> Unit = { d -> actions.seekTo((position() + d).coerceIn(0L, state.durationMs.coerceAtLeast(0L))) }
                            // The art fills the page down to the title, so nothing pools into a gap under it.
                            Box(
                                Modifier.fillMaxWidth().weight(1f)
                                    .onGloballyPositioned { c ->
                                        val top = playerCoords?.takeIf { it.isAttached }?.positionInRoot()?.y ?: 0f
                                        artBottomPx = c.positionInRoot().y + c.size.height - top
                                    }
                                    .then(if (docked) Modifier.fitSquare() else Modifier),
                                contentAlignment = Alignment.Center,
                            ) {
                                val design: @Composable () -> Unit = {
                                when {
                                    // Keep the full-cover layout mounted while its exit animates.
                                    fullStyle ->
                                        ArtworkSwipeArea(
                                            onSwipeNext = actions.next,
                                            onSwipePrevious = actions.previous,
                                            modifier = Modifier.fillMaxSize(),
                                        )
                                    else ->
                                        ArtworkPane(
                                            current, state.isPlaying, onSwipeNext = actions.next, onSwipePrevious = actions.previous,
                                            animate = !state.ui.reduceAnimation,
                                            index = state.currentIndex,
                                            animatedCover = if (animatedSettings.enabled) state.animatedCover else null,
                                            onFrameCaptured = onFrameCaptured,
                                        )
                                }
                                }
                                design()
                                // What's playing, said at the cover's bottom edge: the fade begins there, so it reads.
                                if (state.ui.statsForNerds) NerdStatsLine(
                                    state.audioFormat, current.videoId,
                                    Modifier.align(Alignment.BottomCenter).fillMaxWidth().padding(bottom = dims.statsInset),
                                )
                            }
                            Spacer(Modifier.height(dims.gap))
                            TitleRow(
                                current, isLiked, onLike = { LibraryStore.setLiked(current, !isLiked) },
                                onMore = { bounds -> menuAnchorRect = bounds; showMenu = true },
                                Modifier
                                    .onGloballyPositioned { if (!flight.active && coverLift == 0f && dragOffset == 0f) bigTitle = it.boundsInRoot() }
                                    .graphicsLayer { alpha = if (flight.active && bigTitle != null) 0f else 1f },
                            )
                        } else {
                            // Between lyrics and queue the new list slides up from below on a soft
                            // spring while the old one lifts a little and fades, under a still header.
                            // Both stay composed once shown, and only their layers move: switching
                            // never builds a list (or scrolls the lyrics to their line) mid-slide.
                            // On the cover, mid-swipe: the list the swipe goes to. Leaving: the one that was up.
                            val list = pane.takeIf { it != Pane.COVER }
                                ?: if (flight.following) returnPane?.let { runCatching { Pane.valueOf(it) }.getOrNull() }?.takeIf { it != Pane.COVER } ?: Pane.QUEUE
                                else runCatching { Pane.valueOf(lastList) }.getOrDefault(Pane.LYRICS)
                            // Art, title, like and menu over the lists; on the lyrics
                            // view they sit under the words, nearer the thumb.
                            val details: @Composable () -> Unit = {
                                Row(Modifier.fillMaxWidth().padding(vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                                    Artwork(
                                        current.thumbnailUrl.artworkAt(ROW_ART_PX),
                                        Modifier.size(64.dp)
                                            // Not while parked out of sight: that place isn't where it shows.
                                            .onGloballyPositioned { if (!hidden) { smallCover = it.boundsInRoot(); flight.lastSmall = smallCover } }
                                            .graphicsLayer { alpha = if (flight.active) 0f else 1f }
                                            .clip(RoundedCornerShape(10.dp))
                                            .clickable(onClickLabel = "Show the cover") { expandCover() },
                                        RoundedCornerShape(10.dp),
                                    )
                                    Spacer(Modifier.width(14.dp))
                                    Row(Modifier.weight(1f).graphicsLayer { alpha = if (flight.active && bigTitle != null) 0f else 1f }, verticalAlignment = Alignment.CenterVertically) {
                                        TitleRow(current, isLiked, onLike = { LibraryStore.setLiked(current, !isLiked) }, onMore = { bounds -> menuAnchorRect = bounds; showMenu = true }, compact = true)
                                    }
                                }
                            }
                            if (list != Pane.LYRICS) details()
                            val toQueue = remember { androidx.compose.animation.core.Animatable(if (list == Pane.QUEUE) 1f else 0f) }
                            LaunchedEffect(list, state.ui.reduceAnimation) {
                                val target = if (list == Pane.QUEUE) 1f else 0f
                                if (state.ui.reduceAnimation) toQueue.snapTo(target)
                                else toQueue.animateTo(target, spring(dampingRatio = 1f, stiffness = 320f, visibilityThreshold = 0.001f))
                            }
                            var lyricsBuilt by remember { mutableStateOf(list == Pane.LYRICS) }
                            var queueBuilt by remember { mutableStateOf(list == Pane.QUEUE) }
                            if (list == Pane.LYRICS) lyricsBuilt = true else queueBuilt = true
                            // The other one is built a moment after this view opens, out of sight,
                            // so the first switch to it is as smooth as the rest.
                            LaunchedEffect(Unit) { delay(700); lyricsBuilt = true; queueBuilt = true }
                            Box(Modifier.weight(1f).fillMaxWidth()) {
                                for (shown in listOf(Pane.LYRICS, Pane.QUEUE)) {
                                    if (!(if (shown == Pane.LYRICS) lyricsBuilt else queueBuilt)) continue
                                    val queueSide = shown == Pane.QUEUE
                                    Column(
                                        Modifier.fillMaxSize()
                                            // The one in view is on top, and takes the touches.
                                            .zIndex(if (shown == list) 1f else 0f)
                                            .graphicsLayer {
                                                val q = toQueue.value
                                                val inView = if (queueSide) q else 1f - q
                                                alpha = inView
                                                // Faded per draw, not through a buffer the size of the pane,
                                                // which would cut the blurred lines off at the page margin.
                                                compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                                                // The queue sits below the lyrics: going to it, the lyrics lift a
                                                // little as the queue rises in; coming back, the reverse. Placed by
                                                // the one value both share, so a switch mid-slide turns back
                                                // smoothly from wherever they are.
                                                translationY = if (queueSide) size.height * 0.18f * (1f - q) else -size.height * 0.06f * q
                                            },
                                    ) {
                                    if (shown == Pane.LYRICS) {
                                        LyricsView(
                                            state.lyrics,
                                            // Parked behind the cover, the lyrics follow once a second rather than
                                            // drawing every frame; they stay on their line, so coming in needs no scroll.
                                            if (hidden) ({ lyricsPosition() / HIDDEN_LYRICS_STEP_MS * HIDDEN_LYRICS_STEP_MS }) else lyricsPosition,
                                            onSeek = { actions.seekTo((it - offsetMs).coerceAtLeast(0)) },
                                            modifier = Modifier.weight(1f).fillMaxWidth().nestedScroll(lyricsScroll).focusIn(!state.ui.reduceAnimation),
                                            synced = state.ui.syncedLyrics,
                                            blur = state.ui.blurLyrics,
                                            shareSong = current,
                                            onSwipeNext = actions.next,
                                            onSwipePrevious = actions.previous,
                                            onSyncLine = syncLine,
                                            playing = lyricsPlaying,
                                            seeks = lyricsSeeks,
                                            controlsVisible = !controlsHidden,
                                        )
                                    } else {
                                        Text("Queue", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold, modifier = Modifier.padding(vertical = 8.dp))
                                        QueuePane(
                                            queue = state.queue,
                                            currentIndex = state.currentIndex,
                                            upNext = state.upNext,
                                            isPlaying = state.isPlaying,
                                            shuffle = state.shuffle,
                                            smartShuffle = state.shuffleMode == com.grayguava.legato.audio.playback.ShuffleMode.SMART,
                                            onPlayIndex = actions.playIndex,
                                            onRemoveIndex = actions.removeIndex,
                                            onMove = actions.moveIndex,
                                            modifier = Modifier.weight(1f).fillMaxWidth(),
                                            appleWords = apple,
                                        )
                                    }
                                    }
                                }
                            }
                            if (list == Pane.LYRICS) details()
                        }
                    }
                }
                // Not clipped: a blurred lyric line spreads past the page's side margin.
                Box(Modifier.weight(1f).fillMaxWidth().onGloballyPositioned { paneCoords = it }) {
                    val switchDp = with(LocalDensity.current) { 26.dp.toPx() }
                    // The cover page: only while it's in sight, so its cover reports its own place.
                    if (outerPane == Pane.COVER || !listsFull) {
                        Box(
                            Modifier.fillMaxSize().zIndex(if (outerPane == Pane.COVER) 1f else 0f)
                                .padding(top = if (docked) 0.dp else STATUS_ROOM)
                                .graphicsLayer {
                                val v = paneProgress()
                                alpha = (1f - v * 1.6f).coerceIn(0f, 1f)
                                val sc = 1f - 0.06f * v
                                scaleX = sc
                                scaleY = sc
                                // Faded through a layer, the page would be cut to its own box, and the
                                // glow spilling above the cover would end in a straight line.
                                compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                            },
                        ) { paneBody(Pane.COVER, false) }
                    }
                    // The lists: built once, then parked far off to the side while the cover is up,
                    // so they never take its touches or cost a frame when they come in.
                    if (listsBuilt) {
                        val parked = outerPane == Pane.COVER && !flight.following && listsGone
                        Box(
                            Modifier.fillMaxSize()
                                .zIndex(if (outerPane == Pane.COVER) 0f else 1f)
                                .offset { if (parked) androidx.compose.ui.unit.IntOffset(100_000, 0) else androidx.compose.ui.unit.IntOffset.Zero }
                                .graphicsLayer {
                                    val v = paneProgress()
                                    alpha = ((v - 0.4f) / 0.6f).coerceIn(0f, 1f)
                                    translationY = (1f - v) * switchDp
                                    compositingStrategy = androidx.compose.ui.graphics.CompositingStrategy.ModulateAlpha
                                },
                        ) { paneBody(Pane.LYRICS, parked) }
                    }
                    // The status line over the top: on the cover page it has its own room; as the
                    // lists come in it lifts away and fades on their clock, so nothing under it
                    // moves, and comes back down the same way with the cover.
                    if (!docked && !listsFull) {
                        val lift = with(LocalDensity.current) { 14.dp.toPx() }
                        Box(
                            Modifier.fillMaxWidth().height(STATUS_ROOM).zIndex(2f).graphicsLayer {
                                val v = paneProgress()
                                alpha = (1f - v * 2.2f).coerceIn(0f, 1f)
                                translationY = -lift * v
                            },
                            contentAlignment = Alignment.Center,
                        ) { statusLine() }
                    }
                }

                val synced = (state.lyrics as? LyricsState.Found)?.lyrics as? com.grayguava.sourcegato.api.lyrics.Lyrics.Synced
                // Lyrics are timed against the song shifted by the offset; the bar is the song's own time.
                // Lyrics with nothing in the way: a few seconds untouched while they
                // play, and the controls slide down out of sight.
                AnimatedVisibility(
                    !controlsHidden,
                    enter = expandVertically(spring(dampingRatio = 0.9f, stiffness = 380f), expandFrom = Alignment.Top) + slideInVertically(spring(dampingRatio = 0.9f, stiffness = 380f)) { it / 2 } + fadeIn(tween(220)),
                    exit = shrinkVertically(tween(520, easing = FastOutSlowInEasing), shrinkTowards = Alignment.Top) + slideOutVertically(tween(520, easing = FastOutSlowInEasing)) { it / 2 } + fadeOut(tween(360)),
                ) {
                Column {
                if (pane != Pane.LYRICS && state.ui.lyricsPreview) {
                    // The preview keeps its line of room even when the song has no words,
                    // so the title above and the bar below stay where the last song left them.
                    val lineRoom = with(LocalDensity.current) { MaterialTheme.typography.titleMedium.lineHeight.toDp() * 0.9f }
                    Box(Modifier.fillMaxWidth().padding(top = dims.gap).heightIn(min = lineRoom + 6.dp).zIndex(1f)) {
                        LyricPreview(state.lyrics, lyricsPosition, onOpen = { toggle(Pane.LYRICS) }, plain = apple)
                    }
                }
                // The line at a point of the song, for the bubble shown while the bar is dragged.
                val lyricAt: ((Long) -> String?)? = if (state.ui.lyricScrubPreview && synced != null) {
                    { ms -> synced.lines.lastOrNull { it.startMs <= ms + offsetMs }?.text?.takeIf { it.isNotBlank() } }
                } else null
                // In the lyrics view the song details hang under the words, so the bar
                // comes down to keep its gap to them the same as to the transport buttons.
                SeekBar(
                    position, buffered, state.durationMs, onSeek = actions.seekTo,
                    modifier = Modifier.padding(top = dims.tight).offset(y = -dims.seekLift + (if (pane == Pane.LYRICS) 8.dp else 0.dp)),
                    lyricAt = lyricAt,
                )
                Spacer(Modifier.height(dims.afterSeek))
                PlayerControls(
                    isPlaying = state.isPlaying,
                    isBuffering = state.isBuffering,
                    hasNext = state.hasNext,
                    onTogglePlay = actions.togglePlay,
                    onNext = actions.next,
                    onPrevious = actions.previous,
                    // The one layout: the Apple Music one.
                    animate = !state.ui.reduceAnimation && state.loadingMessage?.startsWith("Offline") != true,
                )
                if (!state.ui.hideVolumeBar && roomy) {
                    Spacer(Modifier.height(dims.gap))
                    VolumeBar()
                }
                Spacer(Modifier.height(dims.gap))
                Row(Modifier.fillMaxWidth().padding(horizontal = BOTTOM_ROW_INSET), verticalAlignment = Alignment.CenterVertically) {
                    GlassToggle(SfIcons.Lyrics, "Lyrics", pane == Pane.LYRICS, { toggle(Pane.LYRICS) })
                    // One pill that morphs between where the sound goes and the queue's modes.
                    val inQueueNow = pane == Pane.QUEUE
                    MorphPill(
                        second = inQueueNow,
                        animate = !state.ui.reduceAnimation,
                        firstFill = Color.Transparent,
                        // No fill of its own: the modes keep the cover behind them and
                        // just wear a hairline, where a grey slab sat on every cover.
                        secondFill = Color.Transparent,
                        outline = Color.White.copy(alpha = 0.22f),
                        modifier = Modifier.weight(1f),
                        // Just where the sound is going: the icon, nothing to press,
                        // with the device named under it.
                        first = {
                            Box(Modifier.height(52.dp).width(76.dp), contentAlignment = Alignment.Center) {
                                Icon(outputRoute.icon, null, Modifier.size(20.8.dp))
                            }
                        },
                        secondContent = { enabled ->
                            ModesPill(state.shuffleMode, state.smartShuffleAvailable, state.repeatMode, actions.toggleShuffle, actions.cycleRepeat, filled = false, enabled = enabled)
                        },
                    )
                    GlassToggle(Icons.AutoMirrored.Rounded.FormatListBulleted, "Queue", pane == Pane.QUEUE, { toggle(Pane.QUEUE) })
                }
                if (roomy) {
                    Spacer(Modifier.height(dims.gap * 0.28f))
                    Text(
                        sleepLabel ?: device,
                        style = MaterialTheme.typography.labelLarge.copy(fontSize = MaterialTheme.typography.labelLarge.fontSize * 0.75f),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center,
                        // Close under the device icon, not under the whole row.
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                }
                }
                // Where the controls went: a faint handle, and a swipe or touch brings them back.
                AnimatedVisibility(controlsHidden, enter = fadeIn(tween(400)), exit = fadeOut(tween(150))) {
                    Box(Modifier.fillMaxWidth().padding(top = 10.dp, bottom = 14.dp), contentAlignment = Alignment.Center) {
                        Box(Modifier.size(width = 44.dp, height = 5.dp).clip(CircleShape).background(MaterialTheme.colorScheme.onSurface.copy(alpha = 0.3f)))
                    }
                }
            }
            }
            // The cover on its way between the header and the full cover, over the rest.
            if (flight.active) {
                val from = flight.from
                // Before the header is back (a swipe still under the finger), where it was last.
                val to = flight.target(smallCover, bigCover())
                val origin = playerCoords?.takeIf { it.isAttached }?.positionInRoot() ?: androidx.compose.ui.geometry.Offset.Zero
                if (from != null && to != null) {
                    // Progress is read in the layer only: the finger or the runner, frame by frame.
                    com.grayguava.legato.ui.components.MorphBox(
                        current.thumbnailUrl.artworkAt(com.grayguava.legato.base.model.PLAYER_ART_PX),
                        current.thumbnailUrl.artworkAt(ROW_ART_PX),
                        from, to,
                        p = { flight.progress },
                        startCornerDp = if (flight.toSmall) (if (fullStyle) 0f else 28f) else 10f,
                        endCornerDp = if (flight.toSmall) 10f else (if (fullStyle) 0f else 28f),
                        origin = origin,
                        fullBleed = fullStyle,
                        contentModifier = Modifier.testTag("pane-cover-flight"),
                    )
                    // Drawn outside the player's own colours, so given them here: the title and
                    // its buttons changed colour as they flew.
                    bigTitle?.let { title -> CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onSurface) {
                        TitleFlight(
                            current, isLiked, title,
                            big = if (flight.toSmall) from else to,
                            small = if (flight.toSmall) to else from,
                            q = { flight.progress.let { if (flight.toSmall) it else 1f - it }.coerceIn(0f, 1f) },
                            origin = origin,
                        )
                    } }
                }
            }
        }

        // Winding down for the night: the whole player dims with the music.
        val windDown by com.grayguava.legato.audio.playback.SleepTimer.windDown.collectAsState()
        if (windDown > 0f) {
            Box(Modifier.fillMaxSize().graphicsLayer { alpha = (windDown * 0.55f).coerceIn(0f, 0.55f) }.background(Color.Black))
        }
        if (showMenu || menuMounted) {
            androidx.activity.compose.BackHandler(enabled = showMenu) { showMenu = false }
            val menu = LocalSongMenu.current
            fun close() { showMenu = false }
            val panelPage: (@Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit)? = when {
                sleepPage -> {
                    {
                        SleepTimerPanel(
                            onBack = { sleepPage = false },
                            // The timer starts on the tap; the panel plays out with the page still drawn.
                            onPicked = { showMenu = false },
                        )
                    }
                }
                offsetPage -> {
                    {
                        LyricsOffsetPanel(
                            videoId = current.videoId,
                            autoMs = autoOffsetMs,
                            onBack = { offsetPage = false },
                        )
                    }
                }
                else -> null
            }
            val pageKey = when {
                sleepPage -> "sleep"
                offsetPage -> "offset"
                else -> null
            }
            CompositionLocalProvider(
                LocalContentColor provides MaterialTheme.colorScheme.onSurface,
                LocalBackdrop provides backdrop,
            ) {
                PlayerActionsMenu(
                    song = current,
                    visible = showMenu,
                    anchor = menuAnchorRect,
                    onDismiss = ::close,
                    onFinished = { menuMounted = false; sleepPage = false; offsetPage = false },
                    onShare = {
                        close()
                        val (at, length) = menu?.progressOf?.invoke(current) ?: (0L to 0L)
                        com.grayguava.legato.ui.share.ShareCard.share(context, current, at, length)
                    },
                    onUpgradeQuality = { close(); PlaybackRequests.upgradeQuality() },
                    onRadio = { close(); menu?.startRadio?.invoke(current) },
                    onPlayNext = { close(); menu?.playNext?.invoke(current) },
                    onAddToQueue = { close(); menu?.addToQueue?.invoke(current) },
                    onAddToPlaylist = { close(); showAddToPlaylist = true },
                    onOpenAlbum = {
                        close()
                        if (current.albumId != null) menu?.openAlbum?.invoke(current.albumId!!)
                        else menu?.viewAlbum?.invoke(current)
                    },
                    onOpenArtist = {
                        close()
                        if (current.artistId != null) menu?.openArtist?.invoke(current.artistId!!)
                        else menu?.viewArtist?.invoke(current)
                    },
                    onSongInfo = { close(); showDetails = true },
                    onSleepTimer = { sleepPage = true },
                    onLyricsOffset = { offsetPage = true },
                    onCopyLog = {
                        close()
                        scope.launch {
                            val log = LogExport.recent()
                            clipboard.setPrimaryClip(ClipData.newPlainText("Legato log", log))
                            com.grayguava.legato.base.Pills.done("Log copied", context)
                        }
                    },
                    page = panelPage,
                    onBack = { when { sleepPage -> sleepPage = false; offsetPage -> offsetPage = false; else -> close() } },
                    pageKey = pageKey,
                )
            }
        }
        if (showLyricsSource) LyricsSourceDialog(current, state.durationMs, onDismiss = { showLyricsSource = false })
        if (showDetails) SongInfoDialog(current, state.durationMs, onDismiss = { showDetails = false })
        if (showAddToPlaylist) {
            AddToPlaylistDialog(current, onDone = { showAddToPlaylist = false }, onDismiss = { showAddToPlaylist = false })
        }
    }
}

/** Title and artist with the heart and "…" glass buttons on the right. */
@Composable
private fun RowScope.TitleRow(song: Song, liked: Boolean, onLike: () -> Unit, onMore: (androidx.compose.ui.geometry.Rect) -> Unit, compact: Boolean = false) {
    // The player has one layout, the Apple Music one.
    val apple = true
    Column(Modifier.weight(1f)) {
        // Tapping the title opens its album, and the artist opens their page.
        val menu = LocalSongMenu.current
        val viewAlbum = menu?.viewAlbum
        // Its album id when the song carries one, else the album is looked up on the tap.
        val openAlbum: (() -> Unit)? = when {
            menu == null || song.videoId.startsWith("local:") -> null
            song.albumId != null -> ({ menu.openAlbum(song.albumId!!) })
            viewAlbum != null -> ({ viewAlbum.invoke(song) })
            else -> null
        }
        val titleStyle = when {
            apple -> MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
            compact -> MaterialTheme.typography.titleLarge
            else -> MaterialTheme.typography.headlineSmall
        }.let { it.copy(fontSize = it.fontSize * 0.85f) }
        Row(verticalAlignment = Alignment.CenterVertically) {
            MarqueeText(
                song.title,
                Modifier.weight(1f, fill = false).then(if (openAlbum != null) Modifier.clickable(onClickLabel = "Open album", onClick = openAlbum) else Modifier),
                style = titleStyle,
            )
            if (song.isExplicit == true) {
                Spacer(Modifier.width(6.dp))
                com.grayguava.legato.ui.components.ExplicitBadge(fontSize = titleStyle.fontSize)
            }
        }
        // Each artist's name opens their own page.
        val named = menu?.viewArtistNamed?.takeIf { !song.videoId.startsWith("local:") }
        com.grayguava.legato.ui.components.ArtistLinks(
            song.artist,
            onArtist = named?.let { open -> { name: String -> open(song, name) } },
            explicit = false,
            style = if (apple) MaterialTheme.typography.titleLarge.let { it.copy(fontSize = it.fontSize * 0.64f, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            else MaterialTheme.typography.titleMedium,
        )
    }
    Spacer(Modifier.width(10.dp))
    if (apple) StarButton(liked, onLike) else HeartButton(liked, onLike)
    Spacer(Modifier.width(10.dp))
    val moreAnchor = remember { MenuAnchor() }
    Box(
        // Apple's favourite: the bare glyph, no plate behind it. The "…" is the same size,
        // so the pair reads as one row.
        Modifier.size(49.dp)
            .menuAnchor(moreAnchor, LocalView.current)
            .clickable(interactionSource = null, indication = null, onClick = { moreAnchor.rect?.let(onMore) }),
        contentAlignment = Alignment.Center,
    ) {
        Icon(Icons.Rounded.MoreHoriz, "More", Modifier.size(21.6.dp), tint = if (apple) Color.White.copy(alpha = 0.92f) else LocalContentColor.current)
    }
}

@Composable
private fun TitleRow(song: Song, liked: Boolean, onLike: () -> Unit, onMore: (androidx.compose.ui.geometry.Rect) -> Unit, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        TitleRow(song, liked, onLike, onMore, compact = false)
    }
}

/**
 * The title row travelling with the cover between [big] and [small] (root bounds), [q]
 * being how far toward the small one. It hangs under the cover as it shrinks, then
 * comes round to its right as the cover reaches the header, shrinking to the header's size.
 */
@Composable
private fun TitleFlight(
    song: Song, liked: Boolean, bigTitle: androidx.compose.ui.geometry.Rect,
    big: androidx.compose.ui.geometry.Rect, small: androidx.compose.ui.geometry.Rect,
    q: () -> Float, origin: androidx.compose.ui.geometry.Offset,
) {
    val sideGap = with(LocalDensity.current) { 14.dp.toPx() }
    val under = bigTitle.top - big.bottom
    // How far round to the cover's side: none for the first half, eased in over the rest.
    fun side(q: Float) = ((q - 0.5f) / 0.5f).coerceIn(0f, 1f).let { it * it * (3f - 2f * it) }
    fun lerp(a: Float, b: Float, t: Float) = a + (b - a) * t
    Box(
        Modifier.layout { measurable, _ ->
            val k = q()
            val s = side(k)
            val left = lerp(big.left, small.left, k)
            val top = lerp(big.top, small.top, k)
            val right = lerp(big.right, small.right, k)
            val bottom = lerp(big.bottom, small.bottom, k)
            val width = lerp(bigTitle.width, bigTitle.right - small.right - sideGap, s).coerceAtLeast(0f)
            val placeable = measurable.measure(androidx.compose.ui.unit.Constraints.fixedWidth(width.toInt()))
            val x = lerp(lerp(bigTitle.left, small.left, k), right + sideGap, s)
            // An edge-to-edge cover runs on behind the title; shrinking, the title soon
            // clears it rather than staying tucked under its foot.
            val gap = lerp(under, maxOf(under, sideGap), (k * 3f).coerceAtMost(1f))
            val y = lerp(bottom + gap, (top + bottom) / 2f - placeable.height / 2f, s)
            layout(placeable.width, placeable.height) {
                placeable.place((x - origin.x).toInt(), (y - origin.y).toInt())
            }
        },
    ) {
        Row(Modifier.fillMaxWidth().align(Alignment.CenterStart).graphicsLayer { alpha = 1f - side(q()) }, verticalAlignment = Alignment.CenterVertically) {
            TitleRow(song, liked, onLike = {}, onMore = { _ -> }, compact = false)
        }
        Row(Modifier.fillMaxWidth().align(Alignment.CenterStart).graphicsLayer { alpha = side(q()) }, verticalAlignment = Alignment.CenterVertically) {
            TitleRow(song, liked, onLike = {}, onMore = { _ -> }, compact = true)
        }
    }
}

/** Apple Music's favourite: a star in a soft round button that fills in red. */
@Composable
private fun StarButton(liked: Boolean, onClick: () -> Unit) {
    val still = AppSettings.ui.collectAsState().value.reduceAnimation
    val pop = remember { androidx.compose.animation.core.Animatable(1f) }
    var pops by remember { mutableStateOf(0) }
    LaunchedEffect(pops) {
        if (pops == 0 || still) return@LaunchedEffect
        pop.snapTo(0.7f)
        pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.4f, stiffness = 500f))
    }
    Box(
        Modifier.size(49.dp).clip(CircleShape)
            .clickable(indication = com.grayguava.legato.ui.components.FocusRing(CircleShape), interactionSource = null) {
                if (!liked) pops++
                onClick()
            },
        contentAlignment = Alignment.Center,
    ) {
        Icon(if (liked) SfIcons.HeartFill else SfIcons.Heart,
            if (liked) "Remove from Liked" else "Favourite", Modifier.size(26.4.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value },
            tint = if (liked) Color(0xFFFA2D48) else LocalContentColor.current)
    }
}

/** How strongly the like and more buttons beside the title tint what's behind them. */
private const val PLAYER_BUTTON_TINT = 0.14f

/** The heart pops when tapped on. */
@Composable
private fun HeartButton(liked: Boolean, onClick: () -> Unit) {
    val still = AppSettings.ui.collectAsState().value.reduceAnimation
    val interactions = remember { androidx.compose.foundation.interaction.MutableInteractionSource() }
    val pressed by interactions.collectIsPressedAsState()
    val scale by androidx.compose.animation.core.animateFloatAsState(
        if (pressed && !still) 0.94f else 1f,
        tween(if (still) 0 else 140), label = "heartPress",
    )
    // A small burst of hearts and sparks each time the button likes a song.
    val burst = remember { androidx.compose.animation.core.Animatable(1f) }
    var bursts by remember { mutableStateOf(0) }
    val pop = remember { androidx.compose.animation.core.Animatable(1f) }
    LaunchedEffect(bursts) {
        if (bursts == 0) return@LaunchedEffect
        launch { pop.snapTo(0.7f); pop.animateTo(1f, androidx.compose.animation.core.spring(dampingRatio = 0.4f, stiffness = 500f)) }
        burst.snapTo(0f)
        burst.animateTo(1f, tween(720, easing = androidx.compose.animation.core.LinearEasing))
    }
    val burstColors = listOf(Color(0xFFFF4D6D), Color(0xFFFF8FA3), Color(0xFFFFC2D1), MaterialTheme.colorScheme.primary)
    Box(Modifier.size(46.dp), contentAlignment = Alignment.Center) {
        Box(
            Modifier.size(46.dp).graphicsLayer { scaleX = scale; scaleY = scale }
                // A wash of the player's own ink, so the song's colour shows through rather than a grey disc.
                .clip(CircleShape).background(LocalContentColor.current.copy(alpha = PLAYER_BUTTON_TINT))
                .clickable(interactionSource = interactions, indication = com.grayguava.legato.ui.components.FocusRing(CircleShape)) {
                    if (!liked && !still) bursts++
                    onClick()
                },
            contentAlignment = Alignment.Center,
        ) {
            Icon(if (liked) SfIcons.HeartFill else SfIcons.Heart,
                if (liked) "Remove from Liked" else "Like", Modifier.size(24.dp).graphicsLayer { scaleX = pop.value; scaleY = pop.value },
                tint = if (liked) Color(0xFFFF4D6D) else LocalContentColor.current)
        }
        // Drawn past the button's edges, over whatever is around it.
        if (burst.value < 1f) LikeBurst(burst.value, bursts, burstColors, Modifier.requiredSize(150.dp))
    }
}

/**
 * The burst at [t] (0 to 1): small hearts and sparks flying out from the
 * button's middle on slightly different paths, growing then shrinking as
 * they fade. [seed] makes each burst a little different.
 */
@Composable
internal fun LikeBurst(t: Float, seed: Int, colors: List<Color>, modifier: Modifier) {
    val heart = remember {
        androidx.compose.ui.graphics.Path().apply {
            moveTo(0f, 0.9f)
            cubicTo(-1.45f, -0.05f, -0.8f, -1.15f, 0f, -0.42f)
            cubicTo(0.8f, -1.15f, 1.45f, -0.05f, 0f, 0.9f)
            close()
        }
    }
    val pieces = remember(seed) {
        val r = kotlin.random.Random(seed * 7919 + 13)
        List(14) { i ->
            floatArrayOf(
                (i / 14f) * 2f * Math.PI.toFloat() + r.nextFloat() * 0.35f, // angle
                0.7f + r.nextFloat() * 0.6f, // how far
                0.6f + r.nextFloat() * 0.7f, // size
                if (i % 3 == 0) 0f else 1f, // spark or heart
                r.nextFloat() * 0.12f, // late start
            )
        }
    }
    androidx.compose.foundation.Canvas(modifier) {
        val c = center
        pieces.forEachIndexed { i, p ->
            val local = ((t - p[4]) / (1f - p[4])).coerceIn(0f, 1f)
            if (local <= 0f) return@forEachIndexed
            val out = 1f - (1f - local) * (1f - local) * (1f - local)
            val dist = 58.dp.toPx() * p[1] * out
            // A little drift upward, like they float.
            val x = c.x + kotlin.math.cos(p[0]) * dist
            val y = c.y + kotlin.math.sin(p[0]) * dist - 10.dp.toPx() * out
            val grow = if (local < 0.3f) local / 0.3f else 1f - (local - 0.3f) / 0.7f
            val alpha = (1f - local * local).coerceIn(0f, 1f)
            val color = colors[i % colors.size].copy(alpha = alpha)
            if (p[3] == 0f) {
                drawCircle(color, 2.5.dp.toPx() * p[2] * (0.4f + grow), androidx.compose.ui.geometry.Offset(x, y))
            } else {
                val size = 6.dp.toPx() * p[2] * (0.3f + 0.9f * grow)
                withTransform({
                    translate(x, y)
                    rotate((p[0] * 57.3f + 90f) * 0.15f, pivot = androidx.compose.ui.geometry.Offset.Zero)
                    scale(size, size, pivot = androidx.compose.ui.geometry.Offset.Zero)
                }) { drawPath(heart, color) }
            }
        }
    }
}

/**
 * Narrows what it's on to its height, centred, when that's the smaller
 * side, so a cover sized by its width still fits a short space whole.
 */
private fun Modifier.fitSquare(): Modifier = layout { measurable, constraints ->
    val side = minOf(constraints.maxWidth, constraints.maxHeight)
    val placeable = measurable.measure(constraints.copy(minWidth = minOf(constraints.minWidth, side), maxWidth = side))
    val width = constraints.maxWidth
    val height = placeable.height.coerceIn(constraints.minHeight, constraints.maxHeight)
    layout(width, height) { placeable.place((width - placeable.width) / 2, (height - placeable.height) / 2) }
}

/** Below this window height the docked player drops the lyric line, volume and output name. */
private val DOCKED_ROOMY_HEIGHT = 720.dp

/** Room kept at the top of the cover page for the "Playing from" line over it. */
private val STATUS_ROOM = 40.dp

/** How far the full cover sits below the "Playing from" line, giving the top a longer fade. */
private val COVER_DROP = 14.dp

/** The grab handle's gap above it and its own height; the cover art starts below both. */
private val HANDLE_TOP = 6.dp
private val HANDLE_PILL = 5.dp
private val HANDLE_ROOM = HANDLE_TOP + HANDLE_PILL

/** How long the lyrics view goes untouched before the controls slide away. */
private const val LYRICS_FOCUS_MS = 5_000L

/** Mini player wired to the view model; the bottom bar places and sizes it. */
@Composable
public fun MiniPlayerBar(vm: PlayerViewModel, onExpand: () -> Unit, modifier: Modifier = Modifier, inline: Boolean = false, replica: Boolean = false, minimized: Boolean = false) {
    val song by vm.currentSong.collectAsState()
    val isPlaying by vm.isPlaying.collectAsState()
    val isBuffering by vm.isBuffering.collectAsState()
    val hasNext by vm.hasNext.collectAsState()
    val duration by vm.durationMs.collectAsState()
    val position = rememberPlaybackPosition(vm)
    val s = song ?: return
    MiniPlayer(
        song = s,
        isPlaying = isPlaying,
        isBuffering = isBuffering,
        hasNext = hasNext,
        progress = { if (duration > 0) position().toFloat() / duration else 0f },
        onTogglePlay = {
            vm.togglePlayPause()
        },
        onNext = {  vm.skipNext() },
        onPrevious = {  vm.skipPrevious() },
        onClick = onExpand,
        modifier = modifier,
        inline = inline,
        replica = replica,
        minimized = minimized,
    )
}

/**
 * Brings what it's on into focus as it appears: from a soft blur and a
 * touch smaller to sharp, over half a second. Blur needs Android 12; before
 * that it only grows into place.
 */
@Composable
private fun Modifier.focusIn(animate: Boolean): Modifier {
    val v = remember { androidx.compose.animation.core.Animatable(if (animate) 0f else 1f) }
    LaunchedEffect(Unit) { if (animate) v.animateTo(1f, tween(200, easing = FastOutSlowInEasing)) }
    // Everything is read while drawing, so the page itself isn't recomposed on each frame.
    return this.graphicsLayer {
        val t = v.value
        val s = 0.96f + 0.04f * t
        scaleX = s; scaleY = s
        val radius = (1f - t) * 2.dp.toPx()
        renderEffect = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.S && radius > 0.5f)
            androidx.compose.ui.graphics.BlurEffect(radius, radius, androidx.compose.ui.graphics.TileMode.Decal) else null
        clip = false
    }
}


/**
 * The cover flying between the small one in the lyrics or queue header and the
 * full cover. [from] is where it left; it lands on the small cover when
 * [toSmall], on the full one otherwise, wherever that has been laid out.
 */
/** How far a swipe goes to carry the cover page all the way. */
private val COVER_LIFT_TRAVEL = 300.dp
/** How much the cover page rises, shrinks and fades at the end of that swipe. */
/** How long the cover page and the lists take to trade places, BitChord's 420ms. */
private const val PANE_SWITCH_MS = 420
/** How long after the player settles the lists are built out of sight, ready for the first swipe. */
private const val LISTS_PREWARM_MS = 900L
/** How often the lyrics, kept built behind the cover, catch up with the song. */
private const val HIDDEN_LYRICS_STEP_MS = 1_000L
private const val COVER_LIFT_RISE = 0.18f
private const val COVER_LIFT_SHRINK = 0.1f
private const val COVER_LIFT_FADE = 0.55f
/** Long enough for the cover page's exit to finish before its lift is put back. */
private const val COVER_LIFT_RESET_MS = 600L

/**
 * How far the lyrics and queue buttons are pulled in from the page's margins, so they
 * sit 10% closer to the device button between them than an edge-to-edge row puts them.
 */
private val BOTTOM_ROW_INSET = 15.dp

internal class PaneFlight {
    var from by mutableStateOf<androidx.compose.ui.geometry.Rect?>(null)
        private set
    var toSmall by mutableStateOf(false)
        private set
    var active by mutableStateOf(false)
        private set
    /** Bumped for each flight, so the runner starts again. */
    var runs by mutableStateOf(0)
        private set
    val t = androidx.compose.animation.core.Animatable(0f)
    /** Where the runner picks up: 0 for a tap, wherever the finger let go for a swipe. */
    var startAt by androidx.compose.runtime.mutableFloatStateOf(0f)
        private set
    /** Whether the runner has taken over this flight, [t] set to [startAt]. */
    var primed by mutableStateOf(false)

    /**
     * How far the cover has flown: the finger's pull, the runner's once it has picked up,
     * and until then where it starts. [t] still held the last flight's end, so a tap back
     * to the cover drew it full size for the frames before the runner reset it.
     */
    val progress: Float get() = when {
        following -> pull
        primed -> t.value
        else -> startAt
    }

    /** Where the header's small cover sat when last shown, for a swipe up before it's back. */
    var lastSmall: androidx.compose.ui.geometry.Rect? = null
    /** True while a finger moves the cover itself, [pull] (0..1) being how far toward the header. */
    var following by mutableStateOf(false)
    var pull by androidx.compose.runtime.mutableFloatStateOf(0f)
    /** Pixels of swipe from the full cover to the header. */
    var travel = 1f
        private set

    fun start(from: androidx.compose.ui.geometry.Rect, toSmall: Boolean, destination: androidx.compose.ui.geometry.Rect? = null) {
        this.from = from
        this.toSmall = toSmall
        this.home = destination
        startAt = 0f
        primed = false
        following = false
        active = true
        com.grayguava.legato.ui.components.PlayerMorph.flying = true
        runs++
    }

    /** Where a swipe is carrying the cover: the header's cover, measured or worked out. */
    var home: androidx.compose.ui.geometry.Rect? = null
        private set

    /** The full cover swiped up to [p] of the way, from its place at [from] toward [home]. */
    fun follow(from: androidx.compose.ui.geometry.Rect, home: androidx.compose.ui.geometry.Rect, p: Float, travel: Float) {
        if (!following) {
            this.from = from
            this.home = home
            this.toSmall = true
            this.travel = travel
            following = true
            active = true
            com.grayguava.legato.ui.components.PlayerMorph.flying = true
        }
        pull = p
    }

    /** The swipe let go far enough: the flight finishes from where the finger left it. */
    fun finish() {
        startAt = pull
        primed = false
        runs++
    }

    /**
     * Where the cover lands. Going into the header: where it's laid out now, else where
     * a swipe was taking it, else where it last sat. Waiting for a fresh layout alone
     * held the cover still for half a second and then dropped it in place: a header
     * that doesn't move reports no new position.
     */
    fun target(small: androidx.compose.ui.geometry.Rect?, big: androidx.compose.ui.geometry.Rect?): androidx.compose.ui.geometry.Rect? =
        if (toSmall) home ?: small ?: lastSmall else big

    /** Cancellation of an old runner must not hide a newer transition. */
    fun endRun(run: Int) { if (run == runs) end() }

    fun end() {
        active = false
        primed = false
        following = false
        pull = 0f
        from = null
        home = null
        com.grayguava.legato.ui.components.PlayerMorph.flying = false
    }
}

/** The dominant colour of a captured clip frame, for re-tinting the player from the video itself. */
private fun frameSeedColor(frame: androidx.compose.ui.graphics.ImageBitmap): androidx.compose.ui.graphics.Color? {
    val bitmap = frame.asAndroidBitmap()
    if (bitmap.width <= 0 || bitmap.height <= 0) return null
    val pixels = IntArray(bitmap.width * bitmap.height)
    bitmap.getPixels(pixels, 0, bitmap.width, 0, 0, bitmap.width, bitmap.height)
    return com.grayguava.legato.ui.theme.dominantColorArgb(pixels)?.let { androidx.compose.ui.graphics.Color(it) }
}

/** How far apart two colours read, 0 (same) to about 1 (opposite corners). */
private fun colorDistance(a: androidx.compose.ui.graphics.Color, b: androidx.compose.ui.graphics.Color): Float {
    val dr = a.red - b.red
    val dg = a.green - b.green
    val db = a.blue - b.blue
    return kotlin.math.sqrt((dr * dr + dg * dg + db * db) / 3f)
}
