package com.grayguava.legato.ui.library

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.BarChart
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SwipeToDismissBox
import androidx.compose.material3.SwipeToDismissBoxValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberSwipeToDismissBoxState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import com.grayguava.legato.library.history.History
import com.grayguava.legato.source.local.LocalMusic
import com.grayguava.legato.base.model.Song
import com.grayguava.legato.download.DownloadEntry
import com.grayguava.legato.download.DownloadState
import com.grayguava.legato.download.Downloads
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.material3.IconButton
import androidx.compose.ui.platform.LocalView
import com.grayguava.legato.base.model.CARD_ART_PX
import com.grayguava.legato.base.model.HEADER_ART_PX
import com.grayguava.legato.base.model.artworkAt
import com.grayguava.legato.ui.browse.CollapsingBar
import com.grayguava.legato.ui.browse.HeaderBackdrop
import com.grayguava.legato.ui.browse.ListPlayRow
import com.grayguava.legato.ui.browse.PlaylistHeading
import com.grayguava.legato.ui.browse.coverWash
import com.grayguava.legato.ui.browse.dismissPlaylistSearch
import com.grayguava.legato.ui.browse.rememberCoverTint
import com.grayguava.legato.ui.components.AnchoredMenu
import com.grayguava.legato.ui.components.GlassBackground
import com.grayguava.legato.ui.components.GlassPage
import com.grayguava.legato.ui.components.MenuAnchor
import com.grayguava.legato.ui.components.MenuItem
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.MoreHoriz
import com.grayguava.legato.ui.components.FloatingDialog
import com.grayguava.legato.ui.icons.SfIcons
import com.grayguava.legato.ui.components.SheetButton
import com.grayguava.legato.ui.components.SheetTone
import com.grayguava.legato.ui.components.menuAnchor
import com.grayguava.legato.ui.components.rememberRubberBand
import com.grayguava.legato.audio.playback.AudioCache
import com.grayguava.legato.audio.playback.CachedTrack
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.ui.browse.SongActions
import com.grayguava.legato.ui.browse.ShuffleButton
import com.grayguava.legato.ui.components.Artwork
import com.grayguava.legato.ui.components.GlassIconButton
import com.grayguava.legato.ui.components.MessageState
import com.grayguava.legato.ui.components.PageHeader
import com.grayguava.legato.ui.components.PlaylistCover
import com.grayguava.legato.ui.components.pinnedToTop
import com.grayguava.legato.ui.components.SectionHeader
import com.grayguava.legato.ui.components.SongListItem
import com.grayguava.legato.ui.components.SongRowPlaceholder
import com.grayguava.legato.ui.components.glass
import com.grayguava.legato.ui.share.ReplaySharePopup
import java.util.concurrent.TimeUnit

@Composable
internal fun PlayButtons(onPlay: () -> Unit, onShuffle: () -> Unit, modifier: Modifier = Modifier, compact: Boolean = false, onSmartShuffle: (() -> Unit)? = null) {
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (compact) {
            ShuffleButton(onShuffle, onSmartShuffle, compact = true)
            GlassIconButton(Icons.Rounded.PlayArrow, "Play", onPlay, size = 44.dp)
        } else {
            Button(onClick = onPlay, modifier = Modifier.weight(1f).height(52.dp)) {
                Icon(Icons.Rounded.PlayArrow, null); Spacer(Modifier.width(8.dp)); Text("Play")
            }
            ShuffleButton(onShuffle, onSmartShuffle, Modifier.weight(1f))
        }
    }
}

private val audioPermission =
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) Manifest.permission.READ_MEDIA_AUDIO
    else Manifest.permission.READ_EXTERNAL_STORAGE

/** Audio files on the device, as a playlist of their own, after asking for permission to read them. */
@Composable
public fun LocalMusicScreen(contentPadding: PaddingValues, actions: SongActions, onBack: () -> Unit) {
    val context = LocalContext.current
    var granted by remember {
        mutableStateOf(ContextCompat.checkSelfPermission(context, audioPermission) == PackageManager.PERMISSION_GRANTED)
    }
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted = it }
    var songs by remember { mutableStateOf<List<Song>?>(null) }
    LaunchedEffect(granted) {
        if (granted) songs = runCatching { LocalMusic.tracks(context) }.getOrDefault(emptyList())
    }
    val list = songs.orEmpty()
    val search = remember { com.grayguava.legato.ui.browse.PlaylistSearch() }
    val query = search.query
    val searching = search.open
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(searching) { if (searching) listState.animateScrollToItem(0) }
    val shown = remember(list, query) {
        val q = query.trim()
        if (q.isEmpty()) list else list.filter { it.title.contains(q, true) || it.artist.contains(q, true) }
    }
    GlassPage(Modifier.fillMaxSize().dismissPlaylistSearch(search), overlay = {
        CollapsingBar("On this phone", listState, onBack, forceCollapsed = searching,
            artworkBehind = list.any { it.thumbnailUrl != null })
    }) {
        // Like any other playlist: the cover and wash come from its songs.
        val tint = rememberCoverTint(list.firstOrNull()?.thumbnailUrl.artworkAt(CARD_ART_PX))
        val band = rememberRubberBand()
        GlassBackground(
            background = { Box(Modifier.fillMaxSize().coverWash(tint)) },
        ) {
            LazyColumn(state = listState, contentPadding = contentPadding,
                modifier = Modifier.fillMaxSize().then(if (searching) Modifier.imePadding() else Modifier), overscrollEffect = band) {
                item(key = "header") {
                    Box {
                    HeaderBackdrop(list.firstOrNull()?.thumbnailUrl.artworkAt(HEADER_ART_PX), Modifier.matchParentSize().pinnedToTop(band), into = tint)
                    Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(top = 78.dp, start = 24.dp, end = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        PlaylistHeading("On this phone", "Local files", null, list, cover = {
                            PlaylistCover("On this phone", list.map { it.thumbnailUrl }, Modifier.fillMaxSize(), MaterialTheme.shapes.large)
                        })
                        ListPlayRow(
                            enabled = granted && shown.isNotEmpty(), saved = false,
                            onPlay = { actions.playAll(shown, 0, false, "On this phone") },
                            onShuffle = { actions.playAll(shown, 0, true, "On this phone") },
                            onSmartShuffle = { actions.smartShuffle(shown, "On this phone") },
                            onSave = null,
                            searching = searching,
                            onSearch = { if (searching) search.close() else search.openFilter() },
                            modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 12.dp),
                        )
                        com.grayguava.legato.ui.browse.PlaylistSearchField(search, Modifier.fillMaxWidth().padding(vertical = 8.dp))
                    }
                    }
                }
                when {
                    !granted -> item {
                        Column(
                            Modifier.fillMaxWidth().padding(top = 32.dp, start = 24.dp, end = 24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                        ) {
                            Text(
                                "Legato needs permission to read audio files. Nothing leaves your device.",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center,
                            )
                            Button(onClick = { launcher.launch(audioPermission) }, modifier = Modifier.padding(top = 16.dp)) { Text("Allow access") }
                        }
                    }
                    songs == null -> items(8) { SongRowPlaceholder() }
                    songs.isNullOrEmpty() -> item {
                        Text(
                            "Android hasn't indexed any audio on this phone yet. Songs appear here once it has.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 32.dp, start = 24.dp, end = 24.dp),
                        )
                    }
                    else -> itemsIndexed(shown, key = { _, s -> s.videoId }) { i, song ->
                        SongListItem(
                            song = song,
                            onClick = { actions.playAll(shown, i, false, "On this phone") },
                            isCurrent = song.videoId == actions.currentVideoId,
                            isPlaying = actions.isPlaying,
                            onPlayNext = { actions.playNext(song) },
                            onAddToQueue = { actions.addToQueue(song) },
                        )
                    }
                }
            }
        }
    }
}

/**
 * The tracks the song cache is holding, as a playlist of their own: what
 * plays with no connection, kept for instant replays while the limit in
 * Settings lets them stay.
 */
@Composable
public fun CachedSongsScreen(contentPadding: PaddingValues, actions: SongActions, onBack: () -> Unit) {
    val context = LocalContext.current
    val swipeToRemove = AppSettings.library.collectAsState().value.swipeToRemoveDownloads
    var tracks by remember { mutableStateOf<List<CachedTrack>?>(null) }
    val changes by AudioCache.changes.collectAsState()
    LaunchedEffect(changes) {
        tracks = runCatching { withContext(Dispatchers.IO) { AudioCache.tracks(context) } }.getOrDefault(emptyList())
    }
    val list = remember(tracks) { tracks.orEmpty().map { it.song } }
    val search = remember { com.grayguava.legato.ui.browse.PlaylistSearch() }
    val query = search.query
    val searching = search.open
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(searching) { if (searching) listState.animateScrollToItem(0) }
    val shown = remember(list, query) {
        val q = query.trim()
        if (q.isEmpty()) list else list.filter { it.title.contains(q, true) || it.artist.contains(q, true) }
    }
    GlassPage(Modifier.fillMaxSize().dismissPlaylistSearch(search), overlay = {
        CollapsingBar("Cached songs", listState, onBack, forceCollapsed = searching,
            artworkBehind = list.any { it.thumbnailUrl != null })
    }) {
        // Like any other playlist: the cover and wash come from its songs.
        val tint = rememberCoverTint(list.firstOrNull()?.thumbnailUrl.artworkAt(CARD_ART_PX))
        val band = rememberRubberBand()
        GlassBackground(
            background = { Box(Modifier.fillMaxSize().coverWash(tint)) },
        ) {
            LazyColumn(state = listState, contentPadding = contentPadding,
                modifier = Modifier.fillMaxSize().then(if (searching) Modifier.imePadding() else Modifier), overscrollEffect = band) {
                item(key = "header") {
                    Box {
                    HeaderBackdrop(list.firstOrNull()?.thumbnailUrl.artworkAt(HEADER_ART_PX), Modifier.matchParentSize().pinnedToTop(band), into = tint)
                    Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(top = 78.dp, start = 24.dp, end = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        PlaylistHeading("Cached songs", "On this phone", null, list, cover = {
                            PlaylistCover("Cached songs", list.map { it.thumbnailUrl }, Modifier.fillMaxSize(), MaterialTheme.shapes.large)
                        })
                        ListPlayRow(
                            enabled = shown.isNotEmpty(), saved = false,
                            onPlay = { actions.playAll(shown, 0, false, "Cached songs") },
                            onShuffle = { actions.playAll(shown, 0, true, "Cached songs") },
                            onSmartShuffle = { actions.smartShuffle(shown, "Cached songs") },
                            onSave = null,
                            searching = searching,
                            onSearch = { if (searching) search.close() else search.openFilter() },
                            modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 12.dp),
                        )
                        com.grayguava.legato.ui.browse.PlaylistSearchField(search, Modifier.fillMaxWidth().padding(vertical = 8.dp))
                    }
                    }
                }
                if (list.isEmpty()) {
                    item {
                        Text(
                            "Songs are kept here as they play, up to the cache limit in Settings.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 32.dp, start = 24.dp, end = 24.dp),
                        )
                    }
                }
                itemsIndexed(shown, key = { _, s -> s.videoId }) { i, song ->
                    if (swipeToRemove) {
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                if (value == SwipeToDismissBoxValue.StartToEnd) {
                                    AudioCache.remove(context, song.videoId)
                                    true
                                } else {
                                    false
                                }
                            },
                        )
                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromStartToEnd = true,
                            enableDismissFromEndToStart = false,
                            backgroundContent = {
                                Box(
                                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.error),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    Icon(
                                        SfIcons.Trash,
                                        "Remove from cache",
                                        tint = MaterialTheme.colorScheme.onError,
                                        modifier = Modifier.padding(start = 20.dp).size(24.dp),
                                    )
                                }
                            },
                            modifier = Modifier.animateItem(),
                        ) {
                            // The row paints its own ground, sampling the same
                            // wash the page background paints, so swiping never
                            // shows the red backdrop through a resting row.
                            Box(Modifier.fillMaxWidth().coverWash(tint, listState)) {
                                SongListItem(
                                    song = song,
                                    onClick = { actions.playAll(shown, i, false, "Cached songs") },
                                    isCurrent = song.videoId == actions.currentVideoId,
                                    isPlaying = actions.isPlaying,
                                    onPlayNext = { actions.playNext(song) },
                                    onAddToQueue = { actions.addToQueue(song) },
                                )
                            }
                        }
                    } else {
                        SongListItem(
                            song = song,
                            onClick = { actions.playAll(shown, i, false, "Cached songs") },
                            isCurrent = song.videoId == actions.currentVideoId,
                            isPlaying = actions.isPlaying,
                            onPlayNext = { actions.playNext(song) },
                            onAddToQueue = { actions.addToQueue(song) },
                        )
                    }
                }
            }
        }
    }
}

/**
 * The songs kept on this phone by download, as a playlist of their own:
 * the same heading, controls and rows as any other list, newest kept first.
 */
@Composable
public fun DownloadedSongsScreen(contentPadding: PaddingValues, actions: SongActions, onBack: () -> Unit) {
    val context = LocalContext.current
    val swipeToRemove = AppSettings.library.collectAsState().value.swipeToRemoveDownloads
    val entries by Downloads.entries.collectAsState()
    val doneIds = entries.values.filter { it.state == DownloadState.DONE }.map { it.videoId }
    val danger = MaterialTheme.colorScheme.error
    val songs = remember(entries) {
        entries.values.filter { it.state == DownloadState.DONE }
            .sortedWith(compareByDescending<DownloadEntry> { it.downloadedAt }.thenBy { it.title.lowercase() })
            .map { Song(it.videoId, it.title, it.artist, it.thumbnailUrl, it.durationText) }
    }
    val search = remember { com.grayguava.legato.ui.browse.PlaylistSearch() }
    val query = search.query
    val searching = search.open
    var order by remember { mutableStateOf(com.grayguava.legato.ui.browse.ListOrder.DEFAULT) }
    var sortOpen by remember { mutableStateOf(false) }
    var moreOpen by remember { mutableStateOf(false) }
    var emptying by remember { mutableStateOf(false) }
    val view = LocalView.current
    val sortAnchor = remember { MenuAnchor() }
    val moreAnchor = remember { MenuAnchor() }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    LaunchedEffect(searching) { if (searching) listState.animateScrollToItem(0) }
    val matching = remember(songs, query, order) {
        val found = songs.indices.filter { songs[it].title.contains(query.trim(), true) || songs[it].artist.contains(query.trim(), true) }
        when (order) {
            com.grayguava.legato.ui.browse.ListOrder.DEFAULT -> found
            com.grayguava.legato.ui.browse.ListOrder.A_TO_Z -> found.sortedBy { songs[it].title.lowercase() }
            com.grayguava.legato.ui.browse.ListOrder.Z_TO_A -> found.sortedByDescending { songs[it].title.lowercase() }
        }
    }
    val shown = matching.map(songs::get)
    AnchoredMenu(sortOpen, sortAnchor, onClosed = { sortOpen = false }) { close ->
        com.grayguava.legato.ui.browse.ListOrder.entries.map { value ->
            MenuItem.Choice(
                icon = Icons.AutoMirrored.Filled.Sort,
                label = value.label,
                selected = value == order,
                onPick = { close(); order = value },
            )
        }
    }
    // The list's own menu: play the whole kept list next or queued, or empty it.
    AnchoredMenu(moreOpen, moreAnchor, onClosed = { moreOpen = false }) { close ->
        listOf(
            MenuItem.Row(Icons.AutoMirrored.Rounded.PlaylistPlay, "Play next") {
                close()
                songs.asReversed().forEach { actions.playNext(it) }
            },
            MenuItem.Row(Icons.AutoMirrored.Rounded.QueueMusic, "Add to queue") {
                close()
                songs.forEach { actions.addToQueue(it) }
            },
            MenuItem.Separator,
            MenuItem.Row(SfIcons.Trash, "Empty downloads", null, true, danger) {
                close()
                emptying = true
            },
        )
    }
    if (emptying) {
        FloatingDialog(
            onDismissRequest = { emptying = false },
            title = { Text("Empty downloads?") },
            text = {
                Column {
                    Text("The ${doneIds.size} downloaded songs go back to free space. The songs themselves stay in your playlists.")
                }
            },
            confirmButton = {
                SheetButton("Empty downloads", tone = SheetTone.Danger, onClick = {
                    emptying = false
                    Downloads.removeAll(context, doneIds)
                })
            },
            dismissButton = { SheetButton("Cancel", onClick = { emptying = false }, closes = true) },
        )
    }
    GlassPage(Modifier.fillMaxSize().dismissPlaylistSearch(search), overlay = {
        CollapsingBar("Downloaded songs", listState, onBack, forceCollapsed = searching,
            artworkBehind = songs.any { it.thumbnailUrl != null }) {
            Row(Modifier.height(48.dp).glass(CircleShape).padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.menuAnchor(sortAnchor, view)) {
                    IconButton(onClick = { sortOpen = true }) { Icon(Icons.AutoMirrored.Filled.Sort, "Sort") }
                }
                Box(Modifier.menuAnchor(moreAnchor, view)) {
                    IconButton(onClick = { moreOpen = true }) { Icon(Icons.Rounded.MoreHoriz, "More") }
                }
            }
        }
    }) {
        // Like any other playlist: the cover and wash come from its songs.
        val tint = rememberCoverTint(songs.firstOrNull()?.thumbnailUrl.artworkAt(CARD_ART_PX))
        val band = rememberRubberBand()
        GlassBackground(
            background = { Box(Modifier.fillMaxSize().coverWash(tint)) },
        ) {
            LazyColumn(state = listState, contentPadding = contentPadding,
                modifier = Modifier.fillMaxSize().then(if (searching) Modifier.imePadding() else Modifier), overscrollEffect = band) {
                item(key = "header") {
                    Box {
                        HeaderBackdrop(songs.firstOrNull()?.thumbnailUrl.artworkAt(HEADER_ART_PX), Modifier.matchParentSize().pinnedToTop(band), into = tint)
                        Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(top = 78.dp, start = 24.dp, end = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                            PlaylistHeading("Downloaded songs", "On this phone", null, songs, cover = {
                                PlaylistCover("Downloaded songs", songs.map { it.thumbnailUrl }, Modifier.fillMaxSize(), MaterialTheme.shapes.large)
                            })
                            ListPlayRow(
                                enabled = shown.isNotEmpty(), saved = false,
                                onPlay = { actions.playAll(shown, 0, false, "Downloaded songs") },
                                onShuffle = { actions.playAll(shown, 0, true, "Downloaded songs") },
                                onSmartShuffle = { actions.smartShuffle(shown, "Downloaded songs") },
                                onSave = null,
                                searching = searching,
                                onSearch = { if (searching) search.close() else search.openFilter() },
                                modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 12.dp),
                            )
                            com.grayguava.legato.ui.browse.PlaylistSearchField(search, Modifier.fillMaxWidth().padding(vertical = 8.dp))
                        }
                    }
                }
                if (songs.isEmpty()) {
                    item {
                        Text(
                            "Keep a song from its menu, or download a whole playlist from its page.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                            modifier = Modifier.fillMaxWidth().padding(top = 32.dp, start = 24.dp, end = 24.dp),
                        )
                    }
                }
                itemsIndexed(shown, key = { _, s -> s.videoId }) { i, song ->
                    if (swipeToRemove) {
                        val dismissState = rememberSwipeToDismissBoxState(
                            confirmValueChange = { value ->
                                if (value == SwipeToDismissBoxValue.StartToEnd) {
                                    Downloads.remove(context, song.videoId)
                                    true
                                } else {
                                    false
                                }
                            },
                        )
                        SwipeToDismissBox(
                            state = dismissState,
                            enableDismissFromStartToEnd = true,
                            enableDismissFromEndToStart = false,
                            backgroundContent = {
                                Box(
                                    Modifier.fillMaxSize().background(MaterialTheme.colorScheme.error),
                                    contentAlignment = Alignment.CenterStart,
                                ) {
                                    Icon(
                                        SfIcons.Trash,
                                        "Remove download",
                                        tint = MaterialTheme.colorScheme.onError,
                                        modifier = Modifier.padding(start = 20.dp).size(24.dp),
                                    )
                                }
                            },
                            modifier = Modifier.animateItem(),
                        ) {
                            // The row paints its own ground, sampling the same
                            // wash the page background paints, so swiping never
                            // shows the red backdrop through a resting row.
                            Box(Modifier.fillMaxWidth().coverWash(tint, listState)) {
                                SongListItem(
                                    song = song,
                                    onClick = { actions.playAll(shown, i, false, "Downloaded songs") },
                                    isCurrent = song.videoId == actions.currentVideoId,
                                    isPlaying = actions.isPlaying,
                                    onPlayNext = { actions.playNext(song) },
                                    onAddToQueue = { actions.addToQueue(song) },
                                )
                            }
                        }
                    } else {
                        SongListItem(
                            song = song,
                            onClick = { actions.playAll(shown, i, false, "Downloaded songs") },
                            isCurrent = song.videoId == actions.currentVideoId,
                            isPlaying = actions.isPlaying,
                            onPlayNext = { actions.playNext(song) },
                            onAddToQueue = { actions.addToQueue(song) },
                        )
                    }
                }
            }
        }
    }
}


/** Ranked listening summaries; all figures come from recorded listens on this device. */
@Composable
public fun ReplayScreen(contentPadding: PaddingValues, actions: SongActions, onBack: () -> Unit, onOpenWrapped: () -> Unit = {}) {
    val records by History.records.collectAsState()
    val account by com.grayguava.legato.library.account.AccountStore.account.collectAsState()
    var range by rememberSaveable { mutableStateOf(ReplayRange.YEAR) }
    val summary = remember(records, range) { History.replay(records, range.since()) }
    val topSongs = remember(summary) { summary.topSongs.mapNotNull { it.song } }
    var sharing by rememberSaveable { mutableStateOf(false) }
    var story by rememberSaveable { mutableStateOf(false) }
    if (sharing) ReplaySharePopup(summary, range.heading(), onDismiss = { sharing = false })
    if (story) ReplayStory(summary, range, onDismiss = { story = false })
    val name = account?.name ?: "You"
    val since = remember(records) { memberSince(records.lastOrNull()?.playedAt) }
    // The page takes the colour of the card in front.
    var card by remember { androidx.compose.runtime.mutableIntStateOf(0) }
    val tint by androidx.compose.animation.animateColorAsState(replayTint(card), androidx.compose.animation.core.tween(500), label = "replayTint")
    val background = MaterialTheme.colorScheme.background
    com.grayguava.legato.ui.components.GlassBackground(
        background = {
            Box(Modifier.fillMaxSize().background(
                androidx.compose.ui.graphics.Brush.verticalGradient(0f to tint.copy(alpha = 0.75f), 0.55f to background)))
        },
    ) {
    LazyColumn(contentPadding = contentPadding, modifier = Modifier.fillMaxSize()) {
        item {
            PageHeader("Replay", onBack = onBack, actions = if (summary.totalPlays == 0) null else {
                { GlassIconButton(Icons.Rounded.Share, "Share my Replay", { sharing = true }) }
            })
            Text(range.heading(), Modifier.padding(horizontal = 24.dp),
                style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        item {
            // Weekly, Monthly, Yearly, Lifetime, the chosen one on a light pill.
            Row(Modifier.fillMaxWidth().padding(16.dp).glass(CircleShape, solid = MaterialTheme.colorScheme.surfaceContainerHigh).padding(4.dp)) {
                ReplayRange.entries.forEach { r ->
                    val chosen = r == range
                    Box(
                        Modifier.weight(1f).height(38.dp).clip(CircleShape)
                            .background(if (chosen) androidx.compose.ui.graphics.Color.White else androidx.compose.ui.graphics.Color.Transparent)
                            .clickable { range = r; card = 0 },
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(r.label, style = MaterialTheme.typography.labelLarge, maxLines = 1,
                            color = if (chosen) androidx.compose.ui.graphics.Color.Black else MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
        }
        item(key = "cards:${range.name}") {
            ReplayCards(summary, range, name, since, onClick = { story = true }, onCard = { card = it })
        }
        item {
            Row(
                Modifier.fillMaxWidth().padding(16.dp).clip(RoundedCornerShape(12.6.dp))
                    .glass(RoundedCornerShape(12.6.dp), solid = MaterialTheme.colorScheme.surfaceContainerHigh)
                    .clickable { story = true }.padding(horizontal = 18.dp, vertical = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(Icons.Rounded.PlayArrow, null)
                Text("Play your Replay", Modifier.weight(1f).padding(start = 12.dp), style = MaterialTheme.typography.titleMedium)
                Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, null, tint = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        if (summary.totalPlays == 0) item {
            MessageState(Icons.Rounded.BarChart, "Nothing to replay yet", Modifier.padding(16.dp), message = "Listen for a while and your top songs and artists show up here.")
        }
        if (summary.topSongs.isNotEmpty()) item { SectionHeader("Top songs") }
        itemsIndexed(summary.topSongs, key = { i, entry -> "s:$i:${entry.key}" }) { i, entry ->
            val song = entry.song ?: return@itemsIndexed
            // "Artist �,· 9 min" under the title, the plays at the end.
            SongListItem(song.copy(durationText = "${TimeUnit.MILLISECONDS.toMinutes(entry.listenedMs)} min"),
                onClick = { actions.playAll(topSongs, i, false, "Replay") },
                isCurrent = song.videoId == actions.currentVideoId, isPlaying = actions.isPlaying,
                leading = { Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${i + 1}", Modifier.width(28.dp), color = if (i == 0) androidx.compose.ui.graphics.Color(0xFFE5484D) else MaterialTheme.colorScheme.onSurfaceVariant,
                        fontWeight = FontWeight.Bold, textAlign = TextAlign.Center, style = MaterialTheme.typography.titleMedium)
                    Artwork(song.thumbnailUrl, Modifier.size(52.dp))
                } }, onPlayNext = { actions.playNext(song) }, onAddToQueue = { actions.addToQueue(song) },
                trailing = { Text("${entry.plays}", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) })
        }
        if (summary.topArtists.isNotEmpty()) item { SectionHeader("Top artists") }
        itemsIndexed(summary.topArtists, key = { i, entry -> "a:$i:${entry.key}" }) { i, entry -> ReplayRankRow(i, entry, true) }
        if (summary.topAlbums.isNotEmpty()) item { SectionHeader("Top albums") }
        itemsIndexed(summary.topAlbums, key = { i, entry -> "l:$i:${entry.key}" }) { i, entry -> ReplayRankRow(i, entry, false) }
        item {
            com.grayguava.legato.ui.wrapped.WrappedBanner("Your listening story", "Explore your listening habits as an animated story", onOpenWrapped,
                Modifier.padding(horizontal = 16.dp, vertical = 16.dp))
        }
    }
    }
}

@Composable
private fun ReplayRankRow(index: Int, entry: com.grayguava.legato.library.history.TopEntry, round: Boolean) {
    Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("${index + 1}", Modifier.width(32.dp), color = if (index == 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
            fontWeight = FontWeight.Bold, textAlign = TextAlign.Center)
        Artwork(entry.thumbnailUrl, Modifier.size(56.dp), if (round) CircleShape else RoundedCornerShape(8.4.dp))
        Column(Modifier.weight(1f).padding(horizontal = 14.dp)) {
            Text(entry.title, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("${TimeUnit.MILLISECONDS.toMinutes(entry.listenedMs)} min", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Text("${entry.plays}", style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
private fun StatTile(value: String, label: String, modifier: Modifier = Modifier) {
    Column(
        modifier.clip(RoundedCornerShape(15.4.dp)).background(MaterialTheme.colorScheme.surfaceContainer).padding(vertical = 18.dp, horizontal = 14.dp),
    ) {
        Text(value, style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.primary)
        Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}
