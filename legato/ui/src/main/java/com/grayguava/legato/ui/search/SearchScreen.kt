package com.grayguava.legato.ui.search

import com.grayguava.legato.library.toSong
import com.grayguava.legato.ui.label
import com.grayguava.legato.ui.components.menuClickable
import com.grayguava.legato.ui.icons.SfIcons
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.role
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.height
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SearchOff
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import com.grayguava.legato.ui.components.MenuPanelHost
import com.grayguava.legato.ui.components.PillSegmented
import com.grayguava.legato.ui.components.collectionMenu
import com.grayguava.legato.ui.components.MenuPanelView
import com.grayguava.legato.ui.components.menuAnchor
import androidx.compose.foundation.combinedClickable
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.viewmodel.compose.viewModel
import com.grayguava.sourcegato.api.browse.BrowseItem
import com.grayguava.sourcegato.api.browse.BrowseType
import com.grayguava.legato.base.model.CARD_ART_PX
import com.grayguava.legato.base.model.ROW_ART_PX
import com.grayguava.sourcegato.api.browse.SearchFilter
import com.grayguava.sourcegato.api.browse.SearchResult
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.type
import androidx.compose.ui.focus.onFocusChanged
import com.grayguava.legato.base.model.Song
import com.grayguava.legato.base.model.UiState
import com.grayguava.legato.base.model.artworkAt
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.ui.components.Artwork
import com.grayguava.legato.ui.components.ErrorState
import com.grayguava.legato.ui.components.MessageState
import com.grayguava.legato.ui.components.SongListItem
import com.grayguava.legato.ui.components.SongRowPlaceholder

/** Asks the search page to put the cursor in its bar: the search button tapped while it's open. */
public object SearchFocus {
    internal val requests = kotlinx.coroutines.flow.MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    public fun request() { requests.tryEmit(Unit) }
}

@Composable
public fun SearchScreen(
    contentPadding: PaddingValues,
    currentVideoId: String?,
    isPlaying: Boolean,
    onPlay: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onBrowse: (BrowseItem) -> Unit,
    /** Opens a playlist or saved album the library search found. */
    onOpenList: (LibraryList) -> Unit = {},
    vm: SearchViewModel = viewModel(),
) {
    val query by vm.query.collectAsState()
    val submitted by vm.submitted.collectAsState()
    val filter by vm.filter.collectAsState()
    val suggestions by vm.suggestions.collectAsState()
    val live by vm.live.collectAsState()
    val results by vm.results.collectAsState()
    val recent by AppSettings.recentSearches.collectAsState()
    val source by vm.source.collectAsState()
    val library by vm.library.collectAsState()
    val libraryLists by vm.libraryLists.collectAsState()
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val focus = LocalFocusManager.current
    var focused by remember { mutableStateOf(false) }
    // The search button tapped again while here: the cursor goes into the bar, keyboard up.
    val field = remember { androidx.compose.ui.focus.FocusRequester() }
    val keyboard = androidx.compose.ui.platform.LocalSoftwareKeyboardController.current
    androidx.compose.runtime.LaunchedEffect(Unit) {
        SearchFocus.requests.collect {
            runCatching { field.requestFocus() }
            keyboard?.show()
        }
    }
    // The sources under the bar, focused from it with the remote: the bar is still in use.
    var sourcesFocused by remember { mutableStateOf(false) }

    fun submit(q: String) {
        focus.clearFocus()
        if (source == SearchSource.YOUTUBE) vm.submit(q) else { vm.onQueryChange(q); vm.remember(q) }
    }

    Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.statusBars)) {
        TextField(
            value = query,
            onValueChange = vm::onQueryChange,
            modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp)
                .height(56.dp)
                .focusRequester(field)
                .onFocusChanged { focused = it.isFocused },
            singleLine = true,
            shape = RoundedCornerShape(10.dp),
            placeholder = { Text(source.placeholder) },
            leadingIcon = { Icon(SfIcons.Search, null) },
            trailingIcon = {
                if (query.isNotEmpty()) {
                    IconButton(onClick = { vm.onQueryChange("") }) { Icon(SfIcons.Close, "Clear") }
                }
            },
            colors = TextFieldDefaults.colors(
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
                focusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
                unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainer,
            ),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions = KeyboardActions(onSearch = { submit(query) }),
        )
        // Where to look, while the bar is in use.
        // They stay while focused themselves: moving down to them takes the focus off the bar.
        androidx.compose.animation.AnimatedVisibility(
            focused || sourcesFocused,
            enter = androidx.compose.animation.fadeIn(tween(180)) + androidx.compose.animation.expandVertically(spring(dampingRatio = 1f, stiffness = 600f)),
            exit = androidx.compose.animation.fadeOut(tween(140)) + androidx.compose.animation.shrinkVertically(spring(dampingRatio = 1f, stiffness = 600f)),
        ) {
            PillSegmented(
                SearchSource.entries, source, { it.label }, vm::setSource,
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp)
                    .onFocusChanged { sourcesFocused = it.hasFocus },
            )
        }

        when {
            source == SearchSource.LIBRARY -> LibraryResults(query, library, libraryLists, contentPadding, currentVideoId, isPlaying, { focus.clearFocus(); onPlay(it) }, onPlayNext, onAddToQueue, { focus.clearFocus(); onOpenList(it) })
            submitted == null || submitted != query.trim() -> Typing(
                query = query,
                suggestions = suggestions,
                recent = recent,
                contentPadding = contentPadding,
                onPick = ::submit,
                onFill = vm::onQueryChange,
                live = live,
                currentVideoId = currentVideoId,
                isPlaying = isPlaying,
                onPlay = { focus.clearFocus(); onPlay(it) },
                onPlayNext = onPlayNext,
                onAddToQueue = onAddToQueue,
                onBrowse = { focus.clearFocus(); onBrowse(it) },
            )
            else -> Column {
                PillSegmented(
                    SearchFilter.entries, filter, { it.label }, vm::setFilter,
                    Modifier.padding(horizontal = 16.dp),
                )
                Results(results, contentPadding, currentVideoId, isPlaying, onPlay, onPlayNext, onAddToQueue, onBrowse, vm::retry)
            }
        }
    }
}

/** Both states occupy the same slot; focus changes only the glyph, never the field's layout. */
@Composable
private fun Typing(
    query: String,
    suggestions: List<String>,
    recent: List<String>,
    contentPadding: PaddingValues,
    onPick: (String) -> Unit,
    onFill: (String) -> Unit,
    live: List<SearchResult> = emptyList(),
    currentVideoId: String? = null,
    isPlaying: Boolean = false,
    onPlay: (Song) -> Unit = {},
    onPlayNext: (Song) -> Unit = {},
    onAddToQueue: (Song) -> Unit = {},
    onBrowse: (BrowseItem) -> Unit = {},
) {
    LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize()) {
        if (query.isBlank()) {
            if (recent.isEmpty()) {
                item {
                    Text(
                        "Search from millions of songs on YouTube",
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
                        modifier = Modifier.fillMaxWidth().padding(top = 48.dp, start = 24.dp, end = 24.dp),
                    )
                }
            } else {
                item {
                    Row(Modifier.fillMaxWidth().padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                        Text("Recent searches", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
                        TextButton(onClick = AppSettings::clearRecentSearches) { Text("Clear all") }
                    }
                }
                items(recent) { q ->
                    QueryRow(q, Icons.Filled.History, onClick = { onPick(q) }) {
                        IconButton(onClick = { AppSettings.removeRecentSearch(q) }) { Icon(Icons.Filled.Close, "Remove") }
                    }
                }
            }
        } else {
            // A few ways to finish the words, then what they already find.
            val shownSuggestions = if (live.isEmpty()) suggestions else suggestions.take(LIVE_SUGGESTIONS)
            items(shownSuggestions, key = { "s:$it" }) { s ->
                QueryRow(s, Icons.Filled.Search, onClick = { onPick(s) }) {
                    IconButton(onClick = { onFill(s) }) {
                        Icon(Icons.AutoMirrored.Filled.ArrowForward, "Use this", modifier = Modifier.size(20.dp))
                    }
                }
            }
            if (live.isNotEmpty()) {
                item(key = "live-divider") {
                    androidx.compose.material3.HorizontalDivider(
                        Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        thickness = 0.75.dp,
                        color = MaterialTheme.colorScheme.outlineVariant,
                    )
                }
                items(live, key = { r ->
                    when (r) {
                        is SearchResult.TopTrack -> "lt:${r.track.nativeId}"
                        is SearchResult.TrackRow -> "lv:${r.track.nativeId}"
                        is SearchResult.Browse -> "lb:${r.item.browseId}"
                    }
                }) { r ->
                    Box(Modifier.animateItem()) {
                        when (r) {
                            // As plain rows here: the big card is for the full results.
                            is SearchResult.TopTrack -> SongListItem(
                                song = r.track.toSong(),
                                onClick = { onPlay(r.track.toSong()) },
                                isCurrent = r.track.nativeId == currentVideoId,
                                isPlaying = isPlaying,
                                onPlayNext = { onPlayNext(r.track.toSong()) },
                                onAddToQueue = { onAddToQueue(r.track.toSong()) },
                            )
                            is SearchResult.TrackRow -> SongListItem(
                                song = r.track.toSong(),
                                onClick = { onPlay(r.track.toSong()) },
                                isCurrent = r.track.nativeId == currentVideoId,
                                isPlaying = isPlaying,
                                onPlayNext = { onPlayNext(r.track.toSong()) },
                                onAddToQueue = { onAddToQueue(r.track.toSong()) },
                            )
                            is SearchResult.Browse -> BrowseRow(r.item, onClick = { onBrowse(r.item) })
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun QueryRow(text: String, icon: androidx.compose.ui.graphics.vector.ImageVector, onClick: () -> Unit, trailing: @Composable () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(start = 20.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(text, Modifier.weight(1f).padding(horizontal = 16.dp), maxLines = 1, overflow = TextOverflow.Ellipsis)
        trailing()
    }
}

@Composable
private fun Results(
    state: UiState<List<SearchResult>>,
    contentPadding: PaddingValues,
    currentVideoId: String?,
    isPlaying: Boolean,
    onPlay: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onBrowse: (BrowseItem) -> Unit,
    onRetry: () -> Unit,
) {
    when (state) {
        is UiState.Loading -> Column(Modifier.padding(top = 8.dp)) { repeat(8) { SongRowPlaceholder() } }
        is UiState.Error -> Box(Modifier.fillMaxSize().padding(contentPadding), Alignment.Center) {
            ErrorState(state.message, onRetry)
        }
        is UiState.Success -> if (state.data.isEmpty()) {
            MessageState(Icons.Filled.SearchOff, "No results", Modifier.padding(top = 48.dp), message = "Try different words or another filter.")
        } else {
            // The mixed page comes back as one list; show it in sections the way
            // YouTube Music does: songs, then artists, albums, playlists.
            val sections = remember(state.data) { state.data.groupBy(::sectionOf).toList() }
            LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize().padding(top = 8.dp)) {
                sections.forEach { (title, rows) ->
                    if (sections.size > 1) {
                        item(key = "h:$title") {
                            Text(
                                title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.animateItem().padding(start = 20.dp, top = 16.dp, bottom = 4.dp),
                            )
                        }
                    }
                    items(rows, key = { r ->
                        when (r) {
                            is SearchResult.TopTrack -> "t:${r.track.nativeId}"
                            is SearchResult.TrackRow -> "v:${r.track.nativeId}"
                            is SearchResult.Browse -> "b:${r.item.browseId}"
                        }
                    }) { r ->
                        Box(Modifier.animateItem()) {
                            when (r) {
                                is SearchResult.TopTrack -> TopResult(r.track.toSong(), onPlay = { onPlay(r.track.toSong()) }, isCurrent = r.track.nativeId == currentVideoId)
                                is SearchResult.TrackRow -> SongListItem(
                                    song = r.track.toSong(),
                                    onClick = { onPlay(r.track.toSong()) },
                                    isCurrent = r.track.nativeId == currentVideoId,
                                    isPlaying = isPlaying,
                                    onPlayNext = { onPlayNext(r.track.toSong()) },
                                    onAddToQueue = { onAddToQueue(r.track.toSong()) },
                                )
                                is SearchResult.Browse -> BrowseRow(r.item, onClick = { onBrowse(r.item) })
                            }
                        }
                    }
                }
            }
        }
    }
}

private fun sectionOf(r: SearchResult): String = when (r) {
    is SearchResult.TopTrack -> "Top result"
    is SearchResult.TrackRow -> if (r.track.toSong().isVideo) "Videos" else "Songs"
    is SearchResult.Browse -> when (r.item.type) {
        BrowseType.ARTIST -> "Artists"
        BrowseType.ALBUM -> "Albums"
        BrowseType.PLAYLIST -> "Playlists"
        else -> "More"
    }
}

@Composable
private fun TopResult(song: Song, onPlay: () -> Unit, isCurrent: Boolean = false) {
    Surface(
        onClick = onPlay,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.secondaryContainer,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
    ) {
        Row(Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Artwork(song.thumbnailUrl.artworkAt(CARD_ART_PX), Modifier.size(84.dp), MaterialTheme.shapes.medium)
            Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
                Text("Top result", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(
                        song.title,
                        Modifier.weight(1f, fill = false),
                        style = MaterialTheme.typography.titleLarge,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis,
                        // The song that's playing reads in the accent, as it does in the rows.
                        color = if (isCurrent) MaterialTheme.colorScheme.primary else androidx.compose.ui.graphics.Color.Unspecified,
                    )
                    if (song.isExplicit == true) {
                        androidx.compose.foundation.layout.Spacer(Modifier.width(6.dp))
                        com.grayguava.legato.ui.components.ExplicitBadge(
                            color = MaterialTheme.colorScheme.onSecondaryContainer,
                            fontSize = MaterialTheme.typography.titleLarge.fontSize,
                        )
                    }
                }
                com.grayguava.legato.ui.components.SubtitleLine(song.artist, explicit = false, color = MaterialTheme.colorScheme.onSecondaryContainer)
            }
            FilledIconButton(onClick = onPlay, modifier = Modifier.size(48.dp)) { Icon(Icons.Filled.PlayArrow, "Play") }
        }
    }
}

@OptIn(androidx.compose.foundation.ExperimentalFoundationApi::class)
@Composable
private fun BrowseRow(item: BrowseItem, onClick: () -> Unit) {
    // Albums and playlists open their long-press menu, lifted out where the row is.
    val list = if (item.type == BrowseType.ALBUM || item.type == BrowseType.PLAYLIST)
        com.grayguava.legato.ui.components.MenuList(item.browseId, item.title, item.subtitle, item.thumbnailUrl, item.type) else null
    val anchor = remember { com.grayguava.legato.ui.components.MenuAnchor() }
    val view = androidx.compose.ui.platform.LocalView.current
    var menuOpen by remember { androidx.compose.runtime.mutableStateOf(false) }
    var menuVisible by remember { androidx.compose.runtime.mutableStateOf(false) }
    val at = anchor.rect
    val lift = com.grayguava.legato.ui.components.rememberMenuLift(menuOpen, RoundedCornerShape(14.dp))
    val round = item.type == BrowseType.ARTIST
    if (menuOpen && list != null && at != null) {
        // Collection menu in the shared player-style panel.
        MenuPanelHost(anchor = at, onDismiss = { menuOpen = false }, lift = lift) { where ->
            MenuPanelView(
                visible = menuVisible,
                anchor = where,
                onDismiss = { menuVisible = false },
                onFinished = { menuOpen = false },
                items = collectionMenu(list) { menuVisible = false },
            )
        }
    }
    Row(
        Modifier.fillMaxWidth()
            .then(if (list != null) Modifier.menuAnchor(anchor, view, lift) else Modifier)
            .clip(RoundedCornerShape(14.dp))
            .then(Modifier.menuClickable(onClick = onClick, onLongClick = list?.let { { menuVisible = true; menuOpen = true } }))
            .padding(horizontal = 16.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Artwork(
            item.thumbnailUrl.artworkAt(ROW_ART_PX),
            Modifier.size(52.dp),
            shape = if (round) CircleShape else MaterialTheme.shapes.small,
        )
        Spacer(Modifier.width(14.dp))
        Column(Modifier.weight(1f)) {
            Text(item.title, maxLines = 1, overflow = TextOverflow.Ellipsis, style = MaterialTheme.typography.bodyLarge)
            com.grayguava.legato.ui.components.SubtitleLine(item.subtitle, explicit = item.explicit)
        }
        Box(
            Modifier.clip(CircleShape).background(MaterialTheme.colorScheme.surfaceContainerHigh).padding(horizontal = 10.dp, vertical = 4.dp),
        ) {
            Text(
                when (item.type) {
                    BrowseType.ALBUM -> "Album"
                    BrowseType.ARTIST -> "Artist"
                    BrowseType.PLAYLIST -> "Playlist"
                    BrowseType.OTHER -> "Open"
                },
                style = MaterialTheme.typography.labelMedium,
            )
        }
    }
}


/** How many suggestions stay above the live results. */
private const val LIVE_SUGGESTIONS = 3

@Composable
private fun SourceHint(text: String) {
    Text(
        text,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = androidx.compose.ui.text.style.TextAlign.Center,
        modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 36.dp),
    )
}

/**
 * What in your library matches: playlists and saved albums by name first,
 * then songs that are liked, in your playlists, downloaded, or in the Local
 * Music folder.
 */
@Composable
private fun LibraryResults(
    query: String,
    found: List<Song>?,
    lists: List<LibraryList>,
    contentPadding: PaddingValues,
    currentVideoId: String?,
    isPlaying: Boolean,
    onPlay: (Song) -> Unit,
    onPlayNext: (Song) -> Unit,
    onAddToQueue: (Song) -> Unit,
    onOpenList: (LibraryList) -> Unit,
) {
    LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize()) {
        if (query.isNotBlank() && found != null && lists.isNotEmpty()) {
            item(key = "lib:lists") { LibraryHeading("Playlists") }
            items(lists, key = { "lib:${it.key}" }) { list -> LibraryListRow(list) { onOpenList(list) } }
            if (found.isNotEmpty()) item(key = "lib:songs") { LibraryHeading("Songs") }
        }
        when {
            query.isBlank() || found == null -> item { SourceHint("Search your playlists and liked songs and the songs in your Local Music folder.") }
            found.isEmpty() && lists.isEmpty() -> item { SourceHint("Nothing in your library matches \"${query.trim()}\".") }
            else -> items(found, key = { "lib:${it.videoId}" }) { song ->
                SongListItem(
                    song = song,
                    onClick = { onPlay(song) },
                    isCurrent = song.videoId == currentVideoId,
                    isPlaying = isPlaying,
                    onPlayNext = { onPlayNext(song) },
                    onAddToQueue = { onAddToQueue(song) },
                )
            }
        }
    }
}

@Composable
private fun LibraryHeading(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold, modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp))
}

@Composable
private fun LibraryListRow(list: LibraryList, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (list.coverUrl != null || list.songCovers.isEmpty()) {
            com.grayguava.legato.ui.components.Artwork(list.coverUrl, Modifier.size(56.dp), RoundedCornerShape(12.dp))
        } else {
            com.grayguava.legato.ui.components.PlaylistCover(list.title, list.songCovers, Modifier.size(56.dp))
        }
        Column(Modifier.weight(1f).padding(start = 14.dp)) {
            Text(list.title, style = MaterialTheme.typography.bodyLarge, fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(list.subtitle, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}
