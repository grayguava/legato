package com.grayguava.legato.ui.browse

import com.grayguava.legato.source.covers.ArtistPhotos
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Album
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarBorder
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.draw.blur
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import com.materialkolor.PaletteStyle
import com.materialkolor.rememberDynamicColorScheme
import com.grayguava.legato.library.MusicRepository
import com.grayguava.legato.library.toSong
import com.grayguava.legato.library.LibraryStore
import com.grayguava.legato.library.SavedList
import com.grayguava.sourcegato.api.browse.ArtistPage
import com.grayguava.legato.base.model.CARD_ART_PX
import com.grayguava.sourcegato.api.browse.HomeShelf
import com.grayguava.sourcegato.api.browse.ShelfItem
import com.grayguava.legato.base.model.UiState
import com.grayguava.legato.base.model.artworkAt
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.ui.components.Artwork
import com.grayguava.legato.ui.components.captureFrame
import com.grayguava.legato.ui.components.applyVideoCrop
import kotlinx.coroutines.isActive
import com.grayguava.legato.ui.components.ErrorState
import com.grayguava.legato.ui.components.GlassBackground
import com.grayguava.legato.ui.components.GlassIconButton
import com.grayguava.legato.ui.icons.SfIcons
import com.grayguava.legato.ui.components.GlassPage
import com.grayguava.legato.ui.components.HorizontalShelfLine
import com.grayguava.legato.ui.components.ItemCard
import com.grayguava.legato.ui.components.MessageState
import com.grayguava.legato.ui.components.PageHeader
import com.grayguava.legato.ui.components.Placeholder
import com.grayguava.legato.ui.components.SectionHeader
import com.grayguava.legato.ui.components.SongListItem
import com.grayguava.legato.ui.components.SongRowPlaceholder
import com.grayguava.legato.ui.rememberLoader
import com.grayguava.legato.ui.share.ListShare
import com.grayguava.legato.ui.theme.animated
import com.grayguava.legato.ui.theme.rememberArtworkSeed
import com.grayguava.legato.ui.type
import com.grayguava.legato.ui.cardMenu

/**
 * An artist's page: their photo across the top, fading into a page tinted
 * from it, then their newest release, top songs, the rows YouTube Music
 * keeps for them and what it says about them. Rows the page doesn't carry
 * are simply not drawn.
 */
@Composable
public fun ArtistScreen(
    browseId: String,
    contentPadding: PaddingValues,
    actions: SongActions,
    onBack: () -> Unit,
    onItemClick: (ShelfItem) -> Unit,
    onShowAll: (HomeShelf) -> Unit,
) {
    val loader = rememberLoader("artist:$browseId") { MusicRepository.artist(browseId) }
    val state by loader.state.collectAsState()
    when (val s = state) {
        is UiState.Error -> {
            val listState = rememberLazyListState()
            GlassPage(Modifier.fillMaxSize(), overlay = { CollapsingBar(onBack) }) {
                Box(Modifier.fillMaxSize(), Alignment.Center) { ErrorState(s.message, { loader.reload() }) }
            }
        }
        else -> {
            val page = (s as? UiState.Success)?.data
            ArtistPageView(
            browseId = browseId,
            page = page,
            contentPadding = contentPadding,
            actions = actions,
            onBack = onBack,
            onItemClick = onItemClick,
            onShowAll = onShowAll,
        )
        }
    }
}

/** The page itself, for a loaded [page] or, while it loads, null. */
@Composable
internal fun ArtistPageView(
    browseId: String,
    page: ArtistPage?,
    contentPadding: PaddingValues,
    actions: SongActions,
    onBack: () -> Unit,
    onItemClick: (ShelfItem) -> Unit,
    onShowAll: (HomeShelf) -> Unit,
) {
    val listState = rememberLazyListState()
    // One portrait per artist for a day (see ArtistPhotos), so going back or coming again shows
    // the picture already in the image cache. Better artwork is downloaded for a later visit
    // rather than replacing a visible face and leaving its palette tied to the previous one.
    val photo = remember(browseId, page?.name) {
        ArtistPhotos.pinned(browseId)
            ?: page?.name?.let { com.grayguava.legato.source.covers.AppleArtistArtRepository.cached(it)?.heroUrl }
            ?: page?.thumbnailUrl.artworkAt(ARTIST_PHOTO_PX)
    }
    var appleArt by remember(browseId, page?.name) {
        mutableStateOf(page?.name?.let { com.grayguava.legato.source.covers.AppleArtistArtRepository.cached(it) })
    }
    var liveSeed by remember(browseId) { mutableStateOf<androidx.compose.ui.graphics.Color?>(null) }
    val animatedSettings by AppSettings.animatedCovers.collectAsState()
    androidx.compose.runtime.LaunchedEffect(animatedSettings.liveTint) {
        if (!animatedSettings.liveTint) liveSeed = null
    }
    val onArtistFrame: (androidx.compose.ui.graphics.ImageBitmap) -> Unit = { frame ->
        if (animatedSettings.liveTint) {
            val c = com.grayguava.legato.ui.theme.frameDominantColor(frame)
            val cur = liveSeed
            if (c != null && (cur == null || com.grayguava.legato.ui.theme.colorDistance(c, cur) > 0.08f)) liveSeed = c
        }
    }
    androidx.compose.runtime.LaunchedEffect(page?.name) {
        val n = page?.name ?: return@LaunchedEffect
        appleArt = com.grayguava.legato.source.covers.AppleArtistArtRepository.artFor(n, page?.songs.orEmpty().map { it.title }) ?: appleArt
    }
    val context = LocalContext.current
    androidx.compose.runtime.LaunchedEffect(photo, page?.name) {
        val name = page?.name ?: return@LaunchedEffect
        photo?.let { ArtistPhotos.pin(browseId, it) }
        val hero = com.grayguava.legato.source.covers.AppleArtistArtRepository.artFor(name)?.heroUrl
        if (hero == null || hero == photo || ArtistPhotos.pinned(browseId) == hero) return@LaunchedEffect
        val ready = coil3.SingletonImageLoader.get(context).execute(
            coil3.request.ImageRequest.Builder(context).data(hero).size(ARTWORK_PREFETCH_PX)
                .memoryCachePolicy(coil3.request.CachePolicy.DISABLED).build(),
        )
        if (ready is coil3.request.SuccessResult) ArtistPhotos.upgrade(browseId, hero)
    }
    ArtistTint(photo, liveSeed?.toArgb() ?: appleArt?.background) {
        // The playlist page's shape: GlassPage outermost, its own still wash
        // nested inside the recording and painted as the layer's background.
        // The buttons then bend that wash, which does not move - the photo
        // scrolls above it in the content, never through the glass.
        GlassPage(
            Modifier.fillMaxSize(),
            overlay = {
                CollapsingBar(onBack) {
                    GlassIconButton(
                        SfIcons.Share,
                        "Share",
                        onClick = { ListShare.shareList(context, page?.name ?: "Artist", browseId) },
                        size = 48.dp,
                    )
                }
            },
        ) {
            val pageColour = MaterialTheme.colorScheme.background
            GlassBackground(
                background = {
                    Box(Modifier.fillMaxSize().background(pageColour))
                },
            ) {
                val band = com.grayguava.legato.ui.components.rememberRubberBand()
                LazyColumn(state = listState, contentPadding = contentPadding, modifier = Modifier.fillMaxSize(), overscrollEffect = band) {
                    item(key = "hero", contentType = "hero") { ArtistHero(page, photo, listState, actions, band, appleArt, onArtistFrame) }
                    if (page == null) {
                        item(key = "top-placeholder") { SectionHeader("Top songs", compact = true) }
                        items(4, key = { "song-placeholder:$it" }) { SongRowPlaceholder() }
                        return@LazyColumn
                    }
                    if (page.songs.isNotEmpty()) {
                        item(key = "top", contentType = "top") {
                            TopSongs(
                                page,
                                actions,
                                onShowAll = page.moreSongsBrowseId?.let { id -> { onItemClick(ShelfItem(sourceId = "youtube", title = "Top songs", subtitle = page.name.orEmpty(), thumbnailUrl = null, videoId = null, browseId = id)) } },
                            )
                        }
                    }
                    page.sections.forEachIndexed { i, shelf ->
                        item(key = "shelf:$i:${shelf.title}", contentType = "shelf") {
                            ArtistShelf(shelf, onItemClick, onShowAll = if (shelf.moreBrowseId != null) ({ onShowAll(shelf) }) else null)
                        }
                    }
                    val about = page.description?.takeIf { it.isNotBlank() }
                    if (about != null) {
                        item(key = "about", contentType = "about") { AboutArtist(about) }
                    }
                    item(key = "end") { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}

/**
 * The page in the colours of the artist's photo: the player's derived tone
 * of its main colour behind everything (see [derivedTint]; the pale
 * [artistPageColor] under a light theme), the accent from the same colour,
 * and the theme's own until the photo has been read. Eases between the two
 * rather than snapping.
 */
@Composable
private fun ArtistTint(photoUrl: String?, backgroundArgb: Int? = null, content: @Composable () -> Unit) {
    val ui by AppSettings.ui.collectAsState()
    val base = MaterialTheme.colorScheme
    val urlSeed = rememberArtworkSeed(photoUrl)
    val seed = backgroundArgb?.let { Color(it) } ?: urlSeed
    val dark = base.background.luminance() < 0.5f
    // Always built, so the composition keeps its shape when the seed arrives.
    val accents = rememberDynamicColorScheme(seedColor = seed ?: base.primary, isDark = dark, isAmoled = false, style = PaletteStyle.TonalSpot)
    // The player's derived tone, built always so the composition keeps its shape.
    val derived = derivedTint(seed ?: base.primary)
    val scheme = if (seed == null) base else {
        val page = if (dark) derived else Color(artistPageColor(seed.toArgb(), dark))
        fun lift(f: Float) = lerp(page, base.onSurface, f)
        base.copy(
            primary = accents.primary,
            onPrimary = accents.onPrimary,
            secondaryContainer = accents.secondaryContainer,
            onSecondaryContainer = accents.onSecondaryContainer,
            background = page,
            surface = page,
            surfaceVariant = lift(0.14f),
            surfaceContainerLowest = lift(0.02f),
            surfaceContainerLow = lift(0.04f),
            surfaceContainer = lift(0.07f),
            surfaceContainerHigh = lift(0.10f),
            surfaceContainerHighest = lift(0.14f),
        )
    }
    val animated = scheme.animated()
    MaterialTheme(colorScheme = animated) {
        // Text that names no colour takes the page's, light on the deep shade and dark on the pale one.
        CompositionLocalProvider(LocalContentColor provides animated.onBackground, content = content)
    }
}

/**
 * The photo, full width, fading into the page, then the artist's name set
 * centred under it with their audience counts, and the pair of buttons a
 * playlist leads with. The photo drifts down at a fraction of the scroll,
 * so it slides away slower than the page, unless animation is reduced.
 */
@Composable
private fun ArtistHero(page: ArtistPage?, photo: String?, listState: LazyListState, actions: SongActions, band: com.grayguava.legato.ui.components.RubberBandOverscroll? = null, apple: com.grayguava.sourcegato.api.artwork.ArtistArt? = null, onFrame: (androidx.compose.ui.graphics.ImageBitmap) -> Unit = {}) {
    val ui by AppSettings.ui.collectAsState()
    val still = ui.reduceAnimation
    val background = MaterialTheme.colorScheme.background
    // Apple Music's header for the artist, when it has one: a sharper photo, and
    // for some a looping video. YouTube's photo shows until (and unless) it comes.
    val name = page?.name
    val shown = photo
    // The clip only where moving pictures are welcome and data is free. It plays
    // over whichever photo is shown: Apple art arriving after the pinned YouTube
    // photo still brings its video with it on this visit, not the next. The wide
    // 16:9 header clip frames this header properly; the square one is the fallback.
    val video = (apple?.wideVideoUrl ?: apple?.videoUrl)?.takeIf { !still }
    Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        BoxWithConstraints(Modifier.fillMaxWidth()) {
            // 47% of the screen tall like a playlist cover; on a wide window it would be a wall, so it stops growing.
            val photoHeight = min((androidx.compose.ui.platform.LocalConfiguration.current.screenHeightDp * 0.47f).dp, MAX_PHOTO_HEIGHT)
            // The photo does not answer a pull-down at the top: counter-translated
            // by the pull, it stays exactly where it is while the page moves.
            Box(
                Modifier
                    .graphicsLayer { translationY = -(band?.pull ?: 0f) }
                    .fillMaxWidth()
                    .height(photoHeight)
                    .clipToBounds(),
            ) {
                // A photo kept from an earlier visit shows before the rest of the page is back.
                if (page == null && shown == null) {
                    Placeholder(Modifier.fillMaxSize(), RectangleShape)
                } else {
                    Artwork(
                        shown,
                        Modifier.fillMaxSize(),
                        shape = RectangleShape,
                        placeholder = Icons.Filled.Person,
                    )
                    if (video != null) ArtistVideo(video, Modifier.fillMaxSize(), onFrame)
                }
            }
            // One overlay gradient, like a playlist cover: shade for the status
            // bar at the very top (in whichever way the theme draws it), clear
            // through the middle, then the page colour progressing in to solid
            // at the foot, where it meets the wash behind seamlessly.
            Box(
                Modifier.graphicsLayer { translationY = -(band?.pull ?: 0f) }.fillMaxWidth().height(photoHeight)
                    .background(headingOverlayBrush(background)),
            )
            // The name and counts sit past the photo's foot like a playlist's
            // details, centred, icons on one plain line.
            Column(
                Modifier
                    .fillMaxWidth()
                    .offset(y = 24.dp)
                    .padding(top = photoHeight, start = 24.dp, end = 24.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (page == null) {
                    Placeholder(Modifier.width(220.dp).height(44.dp))
                    Placeholder(Modifier.padding(top = 8.dp).width(140.dp).height(16.dp))
                } else {
                    Text(
                        page.name.orEmpty(),
                        style = MaterialTheme.typography.displaySmall.copy(fontSize = 40.sp, lineHeight = 44.sp),
                        textAlign = TextAlign.Center,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.fillMaxWidth(),
                    )
                    val counts = listOfNotNull(
                        page.subscriberCountText?.let { SfIcons.WaveformLow to it },
                        page.monthlyListenerCount?.let { SfIcons.BeatsHeadphones to it },
                    )
                    if (counts.isNotEmpty()) {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 10.dp),
                            horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            counts.forEachIndexed { i, (icon, text) ->
                                if (i > 0) Text("|", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
                                Icon(icon, null, Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                Text(text, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        }
        ListPlayRow(
            enabled = !page?.songs.isNullOrEmpty(),
            saved = false,
            onPlay = { page?.let { actions.playAll(it.songs.map { t -> t.toSong() }, 0, false, it.name) } },
            onShuffle = { page?.let { actions.playAll(it.songs.map { t -> t.toSong() }, 0, true, it.name) } },
            onSmartShuffle = { page?.let { actions.smartShuffle(it.songs.map { t -> t.toSong() }, it.name) } },
            onSave = null,
            modifier = Modifier.fillMaxWidth(0.9f).padding(top = 60.dp, bottom = 36.dp),
        )
    }
}

/**
 * Top songs in columns of four that move sideways a column at a time, with
 * the next column showing at the edge so it's clear there's more.
 */
@Composable
private fun TopSongs(page: ArtistPage, actions: SongActions, onShowAll: (() -> Unit)?) {
    val songs = page.songs.map { it.toSong() }
    val columns = remember(songs) { songs.indices.chunked(SONGS_PER_COLUMN) }
    val rowState = rememberLazyListState()
    Column {
        SectionHeader("Top songs", action = onShowAll?.let { { ShowAll(it) } }, compact = true)
        LazyRow(
            state = rowState,
            flingBehavior = rememberSnapFlingBehavior(rowState, snapPosition = SnapPosition.Start),
            modifier = Modifier.fillMaxWidth(),
        ) {
            items(columns.size, key = { it }) { c ->
                Column(Modifier.fillParentMaxWidth(if (columns.size > 1) COLUMN_WIDTH else 1f)) {
                    columns[c].forEach { i ->
                        val song = songs[i]
                        SongListItem(
                            song = song,
                            onClick = { actions.playAll(songs, i, false, page.name) },
                            isCurrent = song.videoId == actions.currentVideoId,
                            isPlaying = actions.isPlaying,
                            onPlayNext = { actions.playNext(song) },
                            onAddToQueue = { actions.addToQueue(song) },
                        )
                    }
                }
            }
        }
        // Same separator every shelf below gets, so the gap before Albums
        // matches the gap between shelves instead of sitting tight under
        // the last top song.
        HorizontalShelfLine()
    }
}

/** One of the page's rows: Albums, Singles & EPs, Featured on, playlists, related artists.
 * Dressed like Home's shelves (compact heading, tight gaps, small corners,
 * the shelf line under it) so the two pages read as one design. */
@Composable
private fun ArtistShelf(shelf: HomeShelf, onItemClick: (ShelfItem) -> Unit, onShowAll: (() -> Unit)?) {
    val rowState = rememberLazyListState()
    Column {
        SectionHeader(shelf.title, action = onShowAll?.let { { ShowAll(it) } }, compact = true)
        LazyRow(
            state = rowState,
            flingBehavior = rememberSnapFlingBehavior(rowState, snapPosition = SnapPosition.Start),
            contentPadding = PaddingValues(horizontal = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            items(shelf.items) { item ->
                ItemCard(
                    item.title, item.subtitle, item.thumbnailUrl, item.type(),
                    onClick = { onItemClick(item) },
                    width = SHELF_CARD_WIDTH,
                    explicit = item.explicit,
                    menu = item.cardMenu(),
                    shape = MaterialTheme.shapes.small,
                )
            }
        }
        HorizontalShelfLine()
    }
}

@Composable
private fun ShowAll(onClick: () -> Unit) {
    TextButton(onClick) { Text("Show all", style = MaterialTheme.typography.labelLarge) }
}

/** The bio, three lines until More is tapped. */
@Composable
private fun AboutArtist(description: String?) {
    val ui by AppSettings.ui.collectAsState()
    Column(Modifier.fillMaxWidth()) {
        SectionHeader("About the artist", compact = true)
        var expanded by rememberSaveable { mutableStateOf(false) }
        var clipped by remember { mutableStateOf(false) }
        Text(
            description.orEmpty(),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = if (expanded) Int.MAX_VALUE else ABOUT_LINES,
            overflow = TextOverflow.Ellipsis,
            onTextLayout = { if (!expanded) clipped = it.hasVisualOverflow },
            modifier = Modifier
                .padding(horizontal = 16.dp)
                .then(if (ui.reduceAnimation) Modifier else Modifier.animateContentSize()),
        )
        if (clipped || expanded) {
            TextButton({ expanded = !expanded }, Modifier.padding(horizontal = 4.dp)) {
                Text(if (expanded) "Less" else "More", style = MaterialTheme.typography.labelLarge)
            }
        }
    }
}

/** Everything behind one of the artist page's "Show all" links, as a grid of cards. */
@Composable
public fun ArtistItemsScreen(
    title: String,
    browseId: String,
    params: String?,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onItemClick: (ShelfItem) -> Unit,
) {
    val loader = rememberLoader("artist-items:$browseId:$params") { MusicRepository.artistItems(browseId, params) }
    val state by loader.state.collectAsState()
    Column(Modifier.fillMaxSize()) {
        PageHeader(title, onBack = onBack)
        when (val s = state) {
            is UiState.Error -> Box(Modifier.fillMaxSize().padding(contentPadding), Alignment.Center) {
                ErrorState(s.message, onRetry = { loader.reload() })
            }
            else -> {
                val cards = (s as? UiState.Success)?.data
                LazyVerticalGrid(
                    columns = GridCells.Adaptive(150.dp),
                    contentPadding = PaddingValues(start = 10.dp, end = 10.dp, bottom = contentPadding.calculateBottomPadding()),
                    modifier = Modifier.fillMaxSize(),
                ) {
                    when {
                        cards == null -> items(6, key = { "placeholder:$it" }) {
                            Column(Modifier.padding(6.dp)) {
                                Placeholder(Modifier.fillMaxWidth().height(150.dp), MaterialTheme.shapes.medium)
                                Placeholder(Modifier.padding(top = 8.dp).width(110.dp).height(14.dp))
                            }
                        }
                        cards.isEmpty() -> item(span = { GridItemSpan(maxLineSpan) }, key = "empty") {
                            MessageState(Icons.Rounded.LibraryMusic, "Nothing to show here")
                        }
                        else -> items(cards) { item ->
                            ItemCard(
                                item.title, item.subtitle, item.thumbnailUrl, item.type(),
                                onClick = { onItemClick(item) },
                                modifier = Modifier.fillMaxWidth(),
                                width = Dp.Unspecified,
                                explicit = item.explicit,
                                menu = item.cardMenu(),
                                shape = MaterialTheme.shapes.small,
                            )
                        }
                    }
                }
            }
        }
    }
}

/** The artist photo is drawn edge to edge, so it's asked for at about a phone's full width. */
private const val ARTIST_PHOTO_PX = 1080

/** Decoded this small while it downloads for later: the file on disk is what matters, not the picture. */
private const val ARTWORK_PREFETCH_PX = 64

/**
 * Apple's looping artist video, silent, over the photo: it fades in once its
 * first frame is drawn, so a slow start shows the photo rather than black,
 * and it pauses while the app isn't in front.
 */
@Composable
private fun ArtistVideo(url: String, modifier: Modifier = Modifier, onFrame: (androidx.compose.ui.graphics.ImageBitmap) -> Unit = {}) {
    val context = androidx.compose.ui.platform.LocalContext.current
    val lifecycle = androidx.lifecycle.compose.LocalLifecycleOwner.current.lifecycle
    var drawn by remember(url) { mutableStateOf(false) }
    val fade by androidx.compose.animation.core.animateFloatAsState(if (drawn) 1f else 0f, androidx.compose.animation.core.tween(600), label = "artistVideo")
    var videoSizeState by remember(url) { mutableStateOf<androidx.compose.ui.unit.IntSize?>(null) }
    val player = remember(url) {
        androidx.media3.exoplayer.ExoPlayer.Builder(context).build().apply {
            volume = 0f
            repeatMode = androidx.media3.common.Player.REPEAT_MODE_ONE
            setMediaItem(androidx.media3.common.MediaItem.fromUri(url))
            addListener(object : androidx.media3.common.Player.Listener {
                override fun onRenderedFirstFrame() { drawn = true }

                override fun onVideoSizeChanged(videoSize: androidx.media3.common.VideoSize) {
                    if (videoSize.width > 0 && videoSize.height > 0) {
                        videoSizeState = androidx.compose.ui.unit.IntSize(videoSize.width, videoSize.height)
                    }
                }
            })
            prepare()
            playWhenReady = true
        }
    }
    androidx.compose.runtime.DisposableEffect(player, lifecycle) {
        val watch = androidx.lifecycle.LifecycleEventObserver { _, event ->
            when (event) {
                androidx.lifecycle.Lifecycle.Event.ON_START -> player.play()
                androidx.lifecycle.Lifecycle.Event.ON_STOP -> player.pause()
                else -> Unit
            }
        }
        lifecycle.addObserver(watch)
        onDispose {
            lifecycle.removeObserver(watch)
            player.release()
        }
    }
    var textureView by remember(url) { mutableStateOf<android.view.TextureView?>(null) }
    val animatedSettings by AppSettings.animatedCovers.collectAsState()
    androidx.compose.runtime.LaunchedEffect(url, animatedSettings.enabled, animatedSettings.liveTint) {
        if (!animatedSettings.enabled || !animatedSettings.liveTint) return@LaunchedEffect
        while (kotlinx.coroutines.currentCoroutineContext().isActive) {
            textureView?.captureFrame()?.let(onFrame)
            kotlinx.coroutines.delay(10L)
        }
    }
    androidx.compose.ui.viewinterop.AndroidView(
        factory = { c ->
            android.view.TextureView(c).apply {
                textureView = this
                surfaceTextureListener = object : android.view.TextureView.SurfaceTextureListener {
                    override fun onSurfaceTextureAvailable(surface: android.graphics.SurfaceTexture, w: Int, h: Int) {
                        player.setVideoTextureView(this@apply)
                        applyVideoCrop(w, h, videoSizeState)
                    }

                    override fun onSurfaceTextureSizeChanged(surface: android.graphics.SurfaceTexture, w: Int, h: Int) {
                        applyVideoCrop(w, h, videoSizeState)
                    }

                    override fun onSurfaceTextureDestroyed(surface: android.graphics.SurfaceTexture): Boolean {
                        player.clearVideoTextureView(this@apply)
                        return true
                    }

                    override fun onSurfaceTextureUpdated(surface: android.graphics.SurfaceTexture) = Unit
                }
                addOnLayoutChangeListener { _, _, _, _, _, _, _, _, _ -> applyVideoCrop(width, height, videoSizeState) }
            }
        },
        update = { view ->
            if (view.width > 0 && videoSizeState != null) view.applyVideoCrop(view.width, view.height, videoSizeState)
        },
        modifier = modifier.graphicsLayer { alpha = fade },
    )
}

private val MAX_PHOTO_HEIGHT = 480.dp
private val LATEST_CARD_HEIGHT = 124.dp
private val SHELF_CARD_WIDTH = 156.dp
private const val SONGS_PER_COLUMN = 4
/** A column of top songs leaves this much of the row to it, the rest to the next one peeking in. */
private const val COLUMN_WIDTH = 0.9f
private const val ABOUT_LINES = 3
