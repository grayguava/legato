package com.grayguava.legato.ui.library

import android.Manifest
import android.content.pm.PackageManager
import androidx.core.content.ContextCompat
import com.grayguava.legato.source.local.LocalMusic
import com.grayguava.legato.source.sourcegatoHttp
import com.grayguava.legato.ui.components.pinnedToTop
import com.grayguava.legato.ui.components.menuClickable
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.rounded.MoreHoriz
import androidx.compose.material.icons.automirrored.filled.Sort
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.fillMaxHeight
import com.grayguava.legato.settings.AppSettings
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudUpload
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import com.grayguava.legato.ui.browse.coverWash
import com.grayguava.legato.ui.browse.dismissPlaylistSearch
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.foundation.Canvas
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.grayguava.legato.library.MusicRepository
import com.grayguava.legato.ui.components.uiLabel
import com.grayguava.legato.library.account.AccountStore
import com.grayguava.legato.library.history.History
import com.grayguava.legato.library.LibraryStore
import com.grayguava.legato.library.PlaylistLinks
import com.grayguava.legato.library.PlaylistSync
import com.grayguava.legato.library.ImportSource
import com.grayguava.legato.library.PlaylistImport
import com.grayguava.legato.base.model.CARD_ART_PX
import com.grayguava.legato.base.model.LIKED_MUSIC_ID
import com.grayguava.sourcegato.api.browse.PlaylistPrivacy
import com.grayguava.sourcegato.api.browse.ShelfItem
import com.grayguava.legato.base.model.artworkAt
import com.grayguava.legato.base.model.HEADER_ART_PX
import com.grayguava.legato.audio.playback.AudioCache
import com.grayguava.legato.ui.ScreenCache
import com.grayguava.legato.ui.browse.SongActions
import com.grayguava.legato.ui.browse.CollapsingBar
import com.grayguava.legato.ui.browse.HeaderBackdrop
import com.grayguava.legato.ui.browse.ListPlayRow
import com.grayguava.legato.ui.browse.PlaylistHeading
import com.grayguava.legato.ui.browse.coverWash
import com.grayguava.legato.ui.browse.rememberCoverTint
import com.grayguava.legato.ui.components.AccountCopyOptions
import com.grayguava.legato.ui.components.AnchoredMenu
import com.grayguava.legato.ui.components.AppSwitch
import com.grayguava.legato.ui.components.Artwork
import com.grayguava.legato.ui.components.FloatingDialog
import com.grayguava.legato.ui.components.GlassIconButton
import com.grayguava.legato.ui.components.GlassPage
import com.grayguava.legato.ui.components.glass
import com.grayguava.legato.ui.components.LikedCover
import com.grayguava.legato.ui.components.rememberRubberBand
import com.grayguava.legato.ui.components.MenuAnchor
import com.grayguava.legato.ui.components.MenuItem
import com.grayguava.legato.ui.components.MessageState
import com.grayguava.legato.ui.components.PageHeader
import com.grayguava.legato.ui.components.PillSegmented
import com.grayguava.legato.ui.components.PrivacyDialog
import com.grayguava.legato.ui.components.PrivacyMeaning
import com.grayguava.legato.ui.components.PrivateShareDialog
import com.grayguava.legato.ui.components.SheetButton
import com.grayguava.legato.ui.components.SheetTone
import com.grayguava.legato.ui.components.SongListItem
import com.grayguava.legato.ui.components.meaning
import com.grayguava.legato.ui.components.menuAnchor
import com.grayguava.legato.ui.icons.SfIcons
import com.grayguava.legato.ui.components.pressable
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/** Where Library's tiles lead. */
public class LibraryNav(
    public val downloads: () -> Unit = {},
    public val local: () -> Unit,
    public val cached: () -> Unit = {},
    public val replay: () -> Unit,
    public val settings: () -> Unit,
    public val liked: () -> Unit,
    public val playlist: (String) -> Unit,
    public val browse: (String) -> Unit,
    public val wrapped: () -> Unit = {},
    /** An album or playlist downloaded as a whole, by its id. */
    public val downloaded: (String) -> Unit = {},
)

private data class LibraryPlaylistRow(
    val key: String, val title: String, val subtitle: String, val url: String?,
    val local: com.grayguava.legato.library.LocalPlaylist? = null,
    /** What it's pinned by: a local playlist's id, or its YouTube Music browse id. */
    val pin: String,
    /** Where it lives: "YouTube Music" or "On this phone". */
    val source: String,
    /** How often its songs were played; only known for the ones kept here. */
    val plays: Int = 0,
    val onClick: () -> Unit,
)

/** Pinning playlists to the top of Library. */
internal object LibraryPins {
    fun pinned(key: String) = key in AppSettings.ui.value.pinnedPlaylists
    /** As many as the row on Library shows. */
    const val MAX = 5

    fun toggle(key: String) {
        val pins = AppSettings.ui.value.pinnedPlaylists
        if (key !in pins && pins.size >= MAX) {
            com.grayguava.legato.base.Pills.info("Up to $MAX playlists can be pinned. Unpin one first")
            return
        }
        AppSettings.updateUi { ui ->
            ui.copy(pinnedPlaylists = if (key in ui.pinnedPlaylists) ui.pinnedPlaylists - key else ui.pinnedPlaylists + key)
        }
    }
}

private const val YT_PLAYLISTS = "library:ytPlaylists"

/** Covers and the icon tiles all sit on this square, matching Home's small shelf corners. */
private val CARD_SHAPE = RoundedCornerShape(5.dp)

/**
 * Every playlist in Library, the pinned ones first in the order they were pinned,
 * then those made on YouTube Music and those only on this phone.
 */
@Composable
private fun rememberPlaylistRows(nav: LibraryNav): List<LibraryPlaylistRow> {
    val records by History.records.collectAsState()
    val playlists by LibraryStore.playlists.collectAsState()
    val hearted by LibraryStore.savedLists.collectAsState()
    val signedIn by AccountStore.signedIn.collectAsState()
    val pinned = AppSettings.ui.collectAsState().value.pinnedPlaylists
    val cachedPlaylists by com.grayguava.legato.library.LibraryCache.playlists.collectAsState()
    // One linked to a playlist here is listed once, as that one.
    val ytPlaylists = if (signedIn) remember(cachedPlaylists, playlists) { PlaylistLinks.unlinked(cachedPlaylists, playlists) } else emptyList()
    val playCounts = remember(records) { records.groupingBy { it.videoId }.eachCount() }
    val rows = mutableListOf<LibraryPlaylistRow>()
    for (p in playlists) {
        val source = if (p.synced) "YouTube Music" else "On this phone"
        rows += LibraryPlaylistRow(p.id, p.name,
            if (p.songs.size == 1) "1 song" else "${p.songs.size} songs",
            null, p, pin = p.id, source = source,
            plays = p.songs.sumOf { playCounts[it.videoId] ?: 0 }, onClick = { nav.playlist(p.id) })
    }
    for (h in hearted) {
        rows += LibraryPlaylistRow("saved:${h.browseId}", h.title, h.subtitle, h.thumbnailUrl, pin = h.browseId, source = "YouTube Music", onClick = { nav.browse(h.browseId) })
    }
    for (p in ytPlaylists.filter { p -> hearted.none { it.browseId == p.browseId } }) {
        val browseId = p.browseId ?: continue
        rows += LibraryPlaylistRow("yt:$browseId", p.title, p.subtitle, p.thumbnailUrl, pin = browseId, source = "YouTube Music", onClick = { nav.browse(browseId) })
    }
    val order = listOf("YouTube Music", "On this phone")
    val pinnedRows = pinned.mapNotNull { key -> rows.firstOrNull { it.pin == key } }
    return pinnedRows + rows.filter { it !in pinnedRows }.sortedBy { order.indexOf(it.source) }
}

/** The rows the grids list: Liked Music has its own card, never a row. */
private fun List<LibraryPlaylistRow>.withoutLiked(): List<LibraryPlaylistRow> = filter { it.pin != LIKED_MUSIC_ID }

@Composable
public fun LibraryScreen(contentPadding: PaddingValues, actions: SongActions, nav: LibraryNav) {
    val liked by LibraryStore.liked.collectAsState()
    val downloadEntries by com.grayguava.legato.download.Downloads.entries.collectAsState()
    val downloadedCount = downloadEntries.values.count { it.state == com.grayguava.legato.download.DownloadState.DONE }
    val signedIn by AccountStore.signedIn.collectAsState()
    val account by AccountStore.account.collectAsState()
    val libraryUi by AppSettings.ui.collectAsState()
    val library by AppSettings.library.collectAsState()
    LaunchedEffect(signedIn, account?.email) {
        if (signedIn) runCatching { MusicRepository.libraryPlaylists() }
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    var refreshing by remember { mutableStateOf(false) }
    var cachedSongsCount by remember { mutableStateOf(0) }
    LaunchedEffect(library.showCachedSongs) {
        cachedSongsCount = if (library.showCachedSongs) withContext(Dispatchers.IO) { AudioCache.tracks(context).size } else 0
    }
    var localCount by remember { mutableStateOf(0) }
    LaunchedEffect(Unit) {
        val permission = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) Manifest.permission.READ_MEDIA_AUDIO else Manifest.permission.READ_EXTERNAL_STORAGE
        if (ContextCompat.checkSelfPermission(context, permission) == PackageManager.PERMISSION_GRANTED) {
            localCount = runCatching { withContext(Dispatchers.IO) { LocalMusic.tracks(context).size } }.getOrDefault(0)
        }
    }
    // The mark at the top shows only for a pull: started from the button further down the
    // page, it sat over the tiles while the button showed its own spinner.
    var pulled by remember { mutableStateOf(false) }
    // Playlists made on YouTube Music since, and changes to linked ones both ways.
    val refresh: () -> Unit = {
        if (!refreshing) {
            refreshing = true
            scope.launch {
                try {
                    val sync = PlaylistSync.refresh()
                    runCatching { MusicRepository.libraryPlaylists() }.onFailure {
                        com.grayguava.legato.base.Pills.error("Couldn't refresh your YouTube Music playlists", context)
                    }
                    sync.join()
                } finally {
                    refreshing = false
                    pulled = false
                }
            }
        }
    }
    var naming by remember { mutableStateOf(false) }
    if (naming) NewPlaylistDialog(
        signedIn,
        onDismiss = { naming = false },
        onCreate = { name, privacy -> naming = false; nav.playlist(LibraryStore.createPlaylist(name, privacy = privacy)) },
        onImported = { localId -> naming = false; nav.playlist(localId) },
    )
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    val rows = rememberPlaylistRows(nav)
    // Every playlist sits on this page: pinned first, then the rest by
    // most-played order, past the account's own Liked Music (its pink card).
    val others = remember(rows) { rows.withoutLiked() }
    val top = remember(others, libraryUi.pinnedPlaylists) {
        val pinned = others.filter { it.pin in libraryUi.pinnedPlaylists }
        pinned + others.filter { it !in pinned }.sortedByDescending { it.plays }
    }
    // The top playlists, as cards under the collections.

    val page: @Composable () -> Unit = { LazyColumn(state = listState, contentPadding = contentPadding, modifier = Modifier.fillMaxSize()) {
        item {
            // The account sits alone in the top row; "Library" follows below
            // it, the way BitChord draws its title, with a hairline after.
            Column(Modifier.windowInsetsPadding(WindowInsets.statusBars).padding(top = 12.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(horizontal = 16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Box(Modifier.weight(1f))
                    Row(
                        Modifier
                            .height(com.grayguava.legato.ui.components.AccountButtonSize)
                            .glass(androidx.compose.foundation.shape.CircleShape)
                            .padding(horizontal = com.grayguava.legato.ui.components.AccountButtonInset),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        com.grayguava.legato.ui.components.AccountButton(nav.settings, plain = true)
                    }
                }
                Spacer(Modifier.height(16.dp))
                Text(
                    "Library",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 20.dp),
                )
                Spacer(Modifier.height(16.dp))
                InsetHairline()
            }
        }
        item {
            // The page's own destinations, as plain icon rows: no covers,
            // no album art, just the glyph and the name.
            Column(Modifier.padding(horizontal = 20.dp, vertical = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                DestinationRow(SfIcons.ThinRepeat, "Replay", "Your top songs", nav.replay)
                DestinationRow(SfIcons.ThinFolder, "On this phone", if (localCount == 0) "Local files" else "Local files · $localCount songs", nav.local)
                if (library.showCachedSongs) {
                    DestinationRow(SfIcons.Storage, "Cached songs", if (cachedSongsCount == 0) "On this phone" else "On this phone · $cachedSongsCount songs", nav.cached)
                }
                DestinationRow(SfIcons.Download, "Downloaded songs", if (downloadedCount == 0) "On this phone" else "On this phone · $downloadedCount songs", nav.downloads)
            }
            InsetHairline()
        }
        item(key = "playlist-header") {
            Row(
                Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, top = 20.dp, bottom = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val baseStyle = MaterialTheme.typography.displaySmall
                Text(
                    "Playlists", Modifier.weight(1f),
                    style = baseStyle.copy(
                        fontSize = (baseStyle.fontSize.value * 0.8f).sp,
                        lineHeight = (baseStyle.lineHeight.value * 0.8f).sp,
                    ),
                    fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
                if (signedIn) {
                    Box(Modifier.size(40.dp).pressable({ if (!refreshing) { pulled = false; refresh() } }, 0.9f), Alignment.Center) {
                        if (refreshing) androidx.compose.material3.CircularProgressIndicator(Modifier.size(20.dp), strokeWidth = 2.dp)
                        else Icon(SfIcons.ThinRestart, "Refresh YouTube Music playlists", Modifier.size(24.dp))
                    }
                }
                PillSegmented(
                    listOf(false, true), library.playlistsAsList,
                    { if (it) "List" else "Grid" },
                    { v -> AppSettings.updateLibrary { it.copy(playlistsAsList = v) } },
                    Modifier.width(151.2.dp).padding(start = 8.dp),
                )
            }
        }
        // New and Liked lead the grid; then the top playlists, three to a row.
        item(key = "playlists-grid") {
            if (library.playlistsAsList) {
                Column(Modifier.padding(horizontal = 16.dp)) {
                    PlaylistRowShell(
                        "New playlist",
                        if (signedIn) "Saved to YouTube Music" else "On this phone",
                        { naming = true },
                        null,
                    ) {
                        Box(
                            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(SfIcons.ThinPlus, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    PlaylistRowShell(
                        "Liked Music",
                        if (liked.isEmpty()) "Auto playlist" else "Auto playlist · ${liked.size} songs",
                        nav.liked,
                        null,
                    ) {
                        LikedCover(Modifier.fillMaxSize())
                    }
                    top.forEach { row -> PlaylistListRow(row) }
                }
            } else {
            Column(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                // New and Liked lead the grid at card size, like every other
                // card; then every playlist, three to a row.
                val cards: List<@Composable () -> Unit> = buildList {
                    add { NewPlaylistCard(signedIn) { naming = true } }
                    add { LikedCard(liked.size, nav.liked) }
                    top.forEach { row -> add { PlaylistCard(row) } }
                }
                cards.chunked(3).forEach { pair ->
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        pair.forEach { card ->
                            Box(Modifier.weight(1f), contentAlignment = Alignment.TopCenter) {
                                Box(Modifier.fillMaxWidth(0.9f)) { card() }
                            }
                        }
                        if (pair.size < 3) Spacer(Modifier.weight((3 - pair.size).toFloat()))
                    }
                }
            }
            }
        }
    } }

    // Pull to refresh only when there's an account to refresh from.
    if (signedIn) {
        androidx.compose.material3.pulltorefresh.PullToRefreshBox(isRefreshing = refreshing && pulled, onRefresh = { pulled = true; refresh() }, modifier = Modifier.fillMaxSize()) { page() }
    } else {
        page()
    }
}

/** A card in Playlists: a square picture, then the name and the line that explains it. */
@Composable
private fun LibraryCard(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    onLongClick: (() -> Unit)? = null,
    art: @Composable () -> Unit,
) {
    Column(modifier.fillMaxWidth().then(Modifier.menuClickable(onClick = onClick, onLongClick = onLongClick))) {
        Box(Modifier.fillMaxWidth().aspectRatio(1f).clip(CARD_SHAPE), Alignment.Center) { art() }
        Text(
            title, Modifier.padding(top = 8.dp), style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
        Text(
            subtitle, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun NewPlaylistCard(signedIn: Boolean, onClick: () -> Unit) {
    LibraryCard("New playlist", if (signedIn) "Saved to YouTube Music" else "On this phone", onClick) {
        Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.surfaceContainerHigh))
        Icon(SfIcons.ThinPlus, null, Modifier.size(40.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** Liked Music as a card, wearing the same cover as its page. */
@Composable
private fun LikedCard(count: Int, onClick: () -> Unit) {
    LibraryCard("Liked Music", if (count == 0) "Auto playlist" else "Auto playlist · $count songs", onClick) {
        LikedCover()
    }
}

/** One playlist as a card; held down, it can be pinned to the top. */
@Composable
private fun PlaylistCard(row: LibraryPlaylistRow, modifier: Modifier = Modifier) {
    PinnableRow(row.pin, modifier.fillMaxWidth()) { onLongClick ->
        LibraryCard(
            row.title,
            if (row.local != null) "${row.source} · ${row.subtitle}" else row.subtitle,
            row.onClick,
            modifier,
            onLongClick = onLongClick,
        ) {
            if (row.local != null && row.url == null) {
                com.grayguava.legato.ui.components.PlaylistCover(
                    row.title, row.local.songs.map { it.thumbnailUrl },
                    Modifier.fillMaxSize(), CARD_SHAPE, nameOnCover = false,
                    coverFile = LibraryStore.playlistCoverFile(row.local.id),
                )
            } else {
                Artwork(row.url.artworkAt(CARD_ART_PX), Modifier.fillMaxSize(), CARD_SHAPE)
            }
        }
    }
}

/** One playlist as a row, for when playlists are listed instead of carded. */
@Composable
private fun PlaylistListRow(row: LibraryPlaylistRow) {
    PinnableRow(row.pin, Modifier.fillMaxWidth()) { onLongClick ->
        PlaylistRowShell(
            row.title,
            if (row.local != null) "${row.source} · ${row.subtitle}" else row.subtitle,
            row.onClick,
            onLongClick,
        ) {
            if (row.local != null && row.url == null) {
                com.grayguava.legato.ui.components.PlaylistCover(
                    row.title, row.local.songs.map { it.thumbnailUrl },
                    Modifier.fillMaxSize(), CARD_SHAPE, nameOnCover = false,
                    coverFile = LibraryStore.playlistCoverFile(row.local.id),
                )
            } else {
                Artwork(row.url.artworkAt(CARD_ART_PX), Modifier.fillMaxSize(), CARD_SHAPE)
            }
        }
    }
}

/** A thumbnail, a name and its line, then a chevron: the list form of [LibraryCard]. */
@Composable
private fun PlaylistRowShell(
    title: String,
    subtitle: String,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)?,
    thumb: @Composable () -> Unit,
) {
    Row(
        Modifier.fillMaxWidth()
            .then(Modifier.menuClickable(onClick = onClick, onLongClick = onLongClick))
            .padding(horizontal = 4.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        Box(Modifier.size(52.dp).clip(RoundedCornerShape(5.dp))) { thumb() }
        Column(Modifier.weight(1f)) {
            Text(
                title, style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
            Text(
                subtitle, style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(SfIcons.ChevronForward, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** A hairline stopped short of both edges, under a heading or a run of rows. */
@Composable
private fun InsetHairline() {
    HorizontalDivider(
        modifier = Modifier.padding(horizontal = 20.dp),
        thickness = 0.5.dp,
        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.7f),
    )
}

/** One of the page's own destinations: SF glyph, name, line, chevron. No cover. */
@Composable
private fun DestinationRow(icon: ImageVector, title: String, subtitle: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 54.dp).clickable(onClick = onClick).padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, Modifier.size(24.dp), tint = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.width(16.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text(
                subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Icon(SfIcons.ChevronForward, null, Modifier.size(20.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f))
    }
}

/** [content] with a long press that offers to pin playlist [pin] to the top of Library, or unpin it. */
@Composable
private fun PinnableRow(pin: String, modifier: Modifier = Modifier, content: @Composable (onLongClick: () -> Unit) -> Unit) {
    var menu by remember { mutableStateOf(false) }
    val pinned = AppSettings.ui.collectAsState().value.pinnedPlaylists.contains(pin)
    Box(modifier) {
        content { menu = true }
        androidx.compose.material3.DropdownMenu(menu, { menu = false }, shape = RoundedCornerShape(20.dp)) {
            androidx.compose.material3.DropdownMenuItem(
                text = { Text(if (pinned) "Unpin" else "Pin to the top") },
                leadingIcon = { Icon(Icons.Rounded.PushPin, null) },
                onClick = { menu = false; LibraryPins.toggle(pin) },
            )
        }
    }
}

@Composable
internal fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by remember { mutableStateOf(initial) }
    FloatingDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { com.grayguava.legato.ui.components.AppTextField(name, { name = it }, placeholder = "Name", autoFocus = true) },
        confirmButton = { SheetButton("Save", onClick = { onConfirm(name) }) },
        dismissButton = { SheetButton("Cancel", onClick = onDismiss, closes = true) },
    )
}

/**
 * Makes the local copy of an imported playlist: a deduped title, the songs
 * in order, and the source cover downloaded and kept with it (best effort —
 * a failed cover download still imports, collaging the songs instead).
 * Returns the new playlist's id. Call off the main thread.
 */
private suspend fun createImportedPlaylist(
    sourceTitleRaw: String,
    songs: List<com.grayguava.legato.base.model.Song>,
    coverUrl: String?,
    unmatchedCount: Int,
    totalTracks: Int?,
    readTracks: Int,
    context: android.content.Context,
): String {
    val sourceTitle = sourceTitleRaw.trim().ifEmpty { "Imported playlist" }
    val existing = LibraryStore.playlists.value.map { it.name }
    var title = sourceTitle
    var n = 2
    while (existing.any { it.equals(title, ignoreCase = true) }) {
        title = "$sourceTitle ($n)"
        n++
    }
    val localId = LibraryStore.createPlaylist(title)
    LibraryStore.addAllToPlaylist(localId, songs)
    if (coverUrl != null) {
        withContext(Dispatchers.IO) {
            runCatching {
                val bytes = sourcegatoHttp.bytes(coverUrl, limit = 2_097_152L)
                LibraryStore.savePlaylistCover(localId, bytes)
            }
        }
    }
    val notes = buildList {
        if (unmatchedCount > 0) add("$unmatchedCount unmatched")
        if (totalTracks != null && totalTracks > readTracks) add("first $readTracks of $totalTracks songs")
    }
    com.grayguava.legato.base.Pills.done(
        "Imported \"$title\" · ${songs.size} songs" + if (notes.isEmpty()) "" else " · ${notes.joinToString(", ")}",
        context,
    )
    return localId
}

/** A playlist id taken from a YouTube Music link, or null when the text holds none. */
internal fun playlistIdFromLink(raw: String): String? {
    val text = raw.trim()
    val query = text.substringAfter("?", "")
    val list = query.split('&').firstOrNull { it.startsWith("list=") }?.removePrefix("list=")
        ?.trim()?.takeIf { it.isNotBlank() }
    val id = list ?: text.takeIf { it.isNotBlank() && !it.contains("://") && !it.contains('/') && !it.contains(' ') }
    return id?.let { if (it.startsWith("VL")) it else "VL$it" }
}

/** Where an imported playlist is read from: YouTube copies song-for-song; the others match by metadata. */
private enum class ImportKind(val label: String) {
    YOUTUBE("YouTube Music"),
    SPOTIFY("Spotify"),
    APPLE("Apple Music"),
}

/**
 * Create a playlist, or import one from YouTube Music, Spotify or Apple
 * Music by link. Creating asks for a name (and, signed in, whether it also
 * goes on the account); importing fetches the whole source playlist and
 * makes an independent local copy under its title, in its order, then
 * opens that copy. Spotify/Apple track metadata is matched to YouTube
 * Music songs, and the source cover is downloaded and kept with the copy.
 */
@Composable
internal fun NewPlaylistDialog(
    signedIn: Boolean,
    onDismiss: () -> Unit,
    onCreate: (String, PlaylistPrivacy?) -> Unit,
    onImported: (localPlaylistId: String) -> Unit,
) {
    var importing by remember { mutableStateOf(false) }
    var name by remember { mutableStateOf("") }
    var link by remember { mutableStateOf("") }
    var online by remember { mutableStateOf(true) }
    var privacy by remember { mutableStateOf(PlaylistPrivacy.PRIVATE) }
    var importingNow by remember { mutableStateOf(false) }
    var progress by remember { mutableStateOf<String?>(null) }
    var source by remember { mutableStateOf(ImportKind.YOUTUBE) }
    val importId = remember(link, source) {
        when (source) {
            ImportKind.YOUTUBE -> playlistIdFromLink(link)
            ImportKind.SPOTIFY -> PlaylistImport.linkId(ImportSource.SPOTIFY, link)
            ImportKind.APPLE -> PlaylistImport.linkId(ImportSource.APPLE, link)
        }
    }
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    FloatingDialog(
        onDismissRequest = onDismiss,
        title = { Text("New playlist") },
        text = {
            Column {
                com.grayguava.legato.ui.components.PillSegmented(
                    listOf(false, true), importing,
                    { if (it) "Import" else "Create" },
                    { if (!importingNow) importing = it },
                    Modifier.padding(bottom = 16.dp),
                )
                if (importing) {
                    com.grayguava.legato.ui.components.PillSegmented(
                        ImportKind.entries, source,
                        { it.label },
                        { if (!importingNow) source = it },
                        Modifier.padding(bottom = 16.dp),
                    )
                    com.grayguava.legato.ui.components.AppTextField(
                        link, { if (!importingNow) link = it },
                        placeholder = when (source) {
                            ImportKind.YOUTUBE -> "YouTube Music playlist link"
                            ImportKind.SPOTIFY -> "Spotify playlist link"
                            ImportKind.APPLE -> "Apple Music playlist link"
                        },
                        autoFocus = true,
                    )
                    Text(
                        when {
                            importingNow -> progress ?: "Fetching the playlist…"
                            source == ImportKind.YOUTUBE -> "Paste a playlist link from YouTube Music. A copy is made on this phone, songs in order; the original stays where it is."
                            source == ImportKind.SPOTIFY -> "Paste a public Spotify playlist link. Its songs are matched on YouTube Music and a copy is made on this phone, in order."
                            else -> "Paste a public Apple Music playlist link. Its songs are matched on YouTube Music and a copy is made on this phone, in order; a long playlist may only include its first songs."
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(top = 12.dp),
                    )
                    if (importingNow) {
                        androidx.compose.material3.LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                        )
                    }
                } else {
                    com.grayguava.legato.ui.components.AppTextField(name, { name = it }, placeholder = "Name", autoFocus = true)
                    if (signedIn) AccountCopyOptions(online, { online = it }, privacy, { privacy = it }, Modifier.padding(top = 12.dp))
                }
            }
        },
        confirmButton = {
            if (importing) {
                SheetButton(
                    "Import",
                    enabled = importId != null && !importingNow,
                    loading = importingNow,
                    onClick = {
                        importingNow = true
                        progress = null
                        scope.launch {
                            try {
                                if (source == ImportKind.YOUTUBE) {
                                    val id = importId ?: return@launch
                                    val collection = withContext(Dispatchers.IO) {
                                        MusicRepository.collection(id) { page -> progress = "Fetching… ${page.songs.size} songs so far" }
                                    }
                                    if (collection.songs.isEmpty()) {
                                        importingNow = false
                                        com.grayguava.legato.base.Pills.error("No songs found at that link", context)
                                    } else {
                                        onImported(createImportedPlaylist(collection.title, collection.songs, null, 0, null, collection.songs.size, context))
                                    }
                                } else {
                                    val kind = if (source == ImportKind.SPOTIFY) ImportSource.SPOTIFY else ImportSource.APPLE
                                    val imported = withContext(Dispatchers.IO) { PlaylistImport.fetch(kind, link) }
                                    if (imported == null || imported.tracks.isEmpty()) {
                                        importingNow = false
                                        com.grayguava.legato.base.Pills.error("No songs found at that link", context)
                                    } else {
                                        progress = "Matching songs on YouTube Music…"
                                        val (songs, unmatched) = withContext(Dispatchers.IO) {
                                            PlaylistImport.resolve(imported.tracks) { done, total -> progress = "Matching… $done of $total" }
                                        }
                                        if (songs.isEmpty()) {
                                            importingNow = false
                                            com.grayguava.legato.base.Pills.error("No songs could be matched on YouTube Music", context)
                                        } else {
                                            onImported(
                                                createImportedPlaylist(
                                                    imported.title, songs, imported.coverUrl,
                                                    unmatched.size, imported.totalTracks, imported.tracks.size, context,
                                                ),
                                            )
                                        }
                                    }
                                }
                            } catch (e: kotlinx.coroutines.CancellationException) {
                                throw e
                            } catch (e: Exception) {
                                importingNow = false
                                com.grayguava.legato.base.Pills.error("Couldn't import that playlist", context)
                            }
                        }
                    },
                )
            } else {
                SheetButton("Save", onClick = { onCreate(name, privacy.takeIf { signedIn && online }) })
            }
        },
        dismissButton = { SheetButton("Cancel", onClick = onDismiss, closes = true) },
    )
}

/** Puts a playlist that so far lives only on this phone on YouTube Music too, with who can see it there. */
@Composable
private fun SaveToAccountDialog(name: String, onDismiss: () -> Unit, onSave: (PlaylistPrivacy) -> Unit) {
    var privacy by remember { mutableStateOf(PlaylistPrivacy.PRIVATE) }
    FloatingDialog(
        onDismissRequest = onDismiss,
        title = { Text("Save to YouTube Music") },
        text = {
            Column {
                Text("Makes a copy of $name on YouTube Music, songs and all. Changes you make here go there too.")
                com.grayguava.legato.ui.components.PillSegmented(PlaylistPrivacy.entries, privacy, { it.uiLabel }, { privacy = it }, Modifier.padding(top = 16.dp))
                PrivacyMeaning(privacy)
            }
        },
        confirmButton = { SheetButton("Save", onClick = { onSave(privacy) }) },
        dismissButton = { SheetButton("Cancel", onClick = onDismiss, closes = true) },
    )
}

/**
 * A playlist made in the app: play, rename, delete, remove songs. Signed in,
 * it can also be saved to YouTube Music, after which it's kept in step there
 * and has a privacy and a link to share.
 */
@Composable
public fun LocalPlaylistScreen(id: String, contentPadding: PaddingValues, actions: SongActions, onBack: () -> Unit) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val playlists by LibraryStore.playlists.collectAsState()
    val signedIn by AccountStore.signedIn.collectAsState()
    val pending by PlaylistSync.pending.collectAsState()
    val playlist = playlists.firstOrNull { it.id == id }
    var renaming by remember { mutableStateOf(false) }
    var deleting by remember { mutableStateOf(false) }
    var savingOnline by remember { mutableStateOf(false) }
    var choosingPrivacy by remember { mutableStateOf(false) }
    var privateShare by remember { mutableStateOf(false) }
    // Changes made on YouTube Music since, once this page's own have gone.
    val remoteId = playlist?.remoteId
    LaunchedEffect(id, signedIn, remoteId) {
        if (signedIn && remoteId != null) PlaylistSync.refresh(id)
    }
    if (playlist == null) {
        LaunchedEffect(Unit) { onBack() }
        return
    }
    // Tagged with the playlist, so smart shuffle can offer to keep a song it mixed in.
    val songs = remember(playlist) { playlist.songs.map { it.toSong().copy(playbackSourceId = playlist.id) } }
    val search = remember(id) { com.grayguava.legato.ui.browse.PlaylistSearch() }
    val query = search.query
    val searching = search.open
    var order by remember(id) { mutableStateOf(com.grayguava.legato.ui.browse.ListOrder.DEFAULT) }
    var sortOpen by remember { mutableStateOf(false) }
    var moreOpen by remember { mutableStateOf(false) }
    val view = LocalView.current
    val sortAnchor = remember { MenuAnchor() }
    val moreAnchor = remember { MenuAnchor() }
    val listState = androidx.compose.foundation.lazy.rememberLazyListState()
    // The field lives in the header, so a search opened from the menu brings it back into view.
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
    val online = signedIn && playlist.synced
    if (renaming) NameDialog("Rename playlist", playlist.name, onDismiss = { renaming = false }) { LibraryStore.renamePlaylist(id, it); renaming = false }
    if (deleting) {
        // Signed out, the copy on YouTube Music can't be reached, so it's left as it is.
        val linked = signedIn && remoteId != null
        var everywhere by remember { mutableStateOf(false) }
        FloatingDialog(
            onDismissRequest = { deleting = false },
            title = { Text("Delete \"${playlist.name}\"?") },
            text = {
                Column {
                    Text("The songs stay where they are; only this list goes.")
                    if (linked) {
                        Row(
                            Modifier.fillMaxWidth().padding(top = 12.dp).clip(MaterialTheme.shapes.medium).clickable { everywhere = !everywhere }.padding(vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            Text("Also delete it on YouTube Music", color = MaterialTheme.colorScheme.onSurface, modifier = Modifier.weight(1f))
                            com.grayguava.legato.ui.components.AppSwitch(everywhere, { everywhere = it })
                        }
                    }
                }
            },
            confirmButton = { SheetButton("Delete", tone = SheetTone.Danger, onClick = { deleting = false; LibraryStore.deletePlaylist(id, alsoOnAccount = linked && everywhere) }) },
            dismissButton = { SheetButton("Cancel", onClick = { deleting = false }, closes = true) },
        )
    }
    if (savingOnline) SaveToAccountDialog(playlist.name, onDismiss = { savingOnline = false }) { privacy ->
        savingOnline = false
        LibraryStore.saveToAccount(id, privacy)
    }
    if (choosingPrivacy) PrivacyDialog(playlist.privacy, { LibraryStore.setPlaylistPrivacy(id, it) }, onDismiss = { choosingPrivacy = false })
    if (privateShare && remoteId != null) PrivateShareDialog(
        onMakePublic = {
            privateShare = false
            LibraryStore.setPlaylistPrivacy(id, PlaylistPrivacy.PUBLIC)
            com.grayguava.legato.ui.share.ListShare.sharePlaylist(context, playlist.name, remoteId, com.grayguava.legato.ui.share.ListShare.coversFor(null, songs), com.grayguava.legato.ui.share.ListShare.countLine(songs.size))
        },
        onShareAnyway = {
            privateShare = false
            com.grayguava.legato.ui.share.ListShare.sharePlaylist(context, playlist.name, remoteId, com.grayguava.legato.ui.share.ListShare.coversFor(null, songs), com.grayguava.legato.ui.share.ListShare.countLine(songs.size))
        },
        onDismiss = { privateShare = false },
    )
    // Only a playlist on YouTube Music can be shared, by its link. A local-only
    // one has no share entry anywhere on its page.
    val canShare = signedIn && remoteId != null
    val share: () -> Unit = {
        when {
            playlist.privacy?.linkWorks == true -> com.grayguava.legato.ui.share.ListShare.sharePlaylist(context, playlist.name, remoteId!!, com.grayguava.legato.ui.share.ListShare.coversFor(null, songs), com.grayguava.legato.ui.share.ListShare.countLine(songs.size))
            else -> privateShare = true
        }
    }
    val tools: @Composable (Modifier) -> Unit = { modifier ->
        ListTools(
            songs,
            modifier = modifier,
            privacy = playlist.privacy,
            onPrivacy = if (online) ({ choosingPrivacy = true }) else null,
        )
    }
    val pinned = AppSettings.ui.collectAsState().value.pinnedPlaylists.contains(playlist.id)
    // Looking through the list: the three orders, the one in use ticked.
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
    // The list's own menu, as a YouTube Music playlist's has it.
    AnchoredMenu(moreOpen, moreAnchor, onClosed = { moreOpen = false }) { close ->
        buildList {
            add(MenuItem.Row(Icons.Rounded.Refresh, "Refresh") { close(); if (signedIn && remoteId != null) PlaylistSync.refresh(id) })
            add(MenuItem.Row(Icons.AutoMirrored.Rounded.PlaylistPlay, "Play next") { close(); songs.asReversed().forEach { actions.playNext(it) } })
            add(MenuItem.Row(Icons.AutoMirrored.Rounded.QueueMusic, "Add to queue") { close(); songs.forEach { actions.addToQueue(it) } })
            add(MenuItem.Separator)
            add(MenuItem.Row(Icons.Rounded.Edit, "Rename") { close(); renaming = true })
            add(MenuItem.Row(Icons.Rounded.PushPin, if (pinned) "Unpin from Library" else "Pin to the top of Library") { close(); LibraryPins.toggle(playlist.id) })
            add(MenuItem.Row(Icons.Rounded.DeleteOutline, "Delete") { close(); deleting = true })
        }
    }
    // Where the playlist stands with YouTube Music, under its cover.
    val status: (@Composable () -> Unit)? = when {
        !signedIn -> null
        !playlist.synced -> ({
            TextButton(onClick = { savingOnline = true }) {
                Icon(Icons.Rounded.CloudUpload, null, Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Save to YouTube Music")
            }
        })
        else -> ({
            val waiting = pending.count { it.playlist == id }
            Text(
                when {
                    pending.any { it.playlist == id && it.kind == com.grayguava.legato.library.PlaylistEdit.Kind.CREATE } -> "Saving to YouTube Music�?�"
                    waiting > 0 -> "On YouTube Music · ${if (waiting == 1) "1 change" else "$waiting changes"} to send"
                    else -> "On YouTube Music"
                },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        })
    }
    com.grayguava.legato.ui.components.GlassPage(Modifier.fillMaxSize().dismissPlaylistSearch(search), overlay = {
        com.grayguava.legato.ui.browse.CollapsingBar(onBack) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                if (canShare) {
                    GlassIconButton(SfIcons.Share, "Share", share, size = 48.dp)
                }
                Box(Modifier.menuAnchor(sortAnchor, view)) {
                    GlassIconButton(Icons.AutoMirrored.Filled.Sort, "Sort", { sortOpen = true }, size = 48.dp)
                }
                Box(Modifier.menuAnchor(moreAnchor, view)) {
                    GlassIconButton(Icons.Rounded.MoreHoriz, "More", { moreOpen = true }, size = 48.dp)
                }
            }
        }
    }) {
    val tint = com.grayguava.legato.ui.browse.rememberCoverTint(
        songs.firstOrNull()?.thumbnailUrl.artworkAt(CARD_ART_PX),
        coverFile = LibraryStore.playlistCoverFile(playlist.id),
    )
    val band = com.grayguava.legato.ui.components.rememberRubberBand()
    com.grayguava.legato.ui.components.GlassBackground(
        background = { Box(Modifier.fillMaxSize().coverWash(tint)) },
    ) {
    LazyColumn(state = listState, contentPadding = contentPadding,
        modifier = Modifier.fillMaxSize().then(if (searching) Modifier.imePadding() else Modifier), overscrollEffect = band, horizontalAlignment = Alignment.CenterHorizontally) {
        item(key = "header") {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    com.grayguava.legato.ui.browse.PlaylistHeading(playlist.name,
                        if (playlist.synced) "YouTube Music" else "On this phone",
                        null, songs, band = band, tint = tint, cover = {
                            com.grayguava.legato.ui.components.PlaylistCover(playlist.name, songs.map { it.thumbnailUrl }, Modifier.fillMaxSize(), androidx.compose.ui.graphics.RectangleShape, nameOnCover = false, coverFile = LibraryStore.playlistCoverFile(playlist.id))
                        })
                    val downloadEntries by com.grayguava.legato.download.Downloads.entries.collectAsState()
                    val downloadSongs = songs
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
                    com.grayguava.legato.ui.browse.ListPlayRow(shown.isNotEmpty(), false,
                        onPlay = { actions.playAll(shown, 0, false, playlist.name) },
                        onShuffle = { actions.playAll(shown, 0, true, playlist.name) },
                        onSmartShuffle = { actions.smartShuffle(shown, playlist.name) },
                        onSave = null,
                        onShare = if (canShare) share else null,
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
                        modifier = Modifier.fillMaxWidth(0.9f).padding(top = 76.dp, bottom = 36.dp))
                    // The same row of tools as a YouTube Music playlist's page.
                    tools(Modifier.fillMaxWidth().padding(bottom = 12.dp))
                    if (status != null) status()
                    // Searching opens under the controls, on the page itself.
                    com.grayguava.legato.ui.browse.PlaylistSearchField(search, Modifier.fillMaxWidth().padding(start = 24.dp, end = 24.dp, top = 8.dp, bottom = 44.dp))
            }
        }
        if (songs.isEmpty()) {
            item {
                Text(
                    "Add songs here, or use Add to playlist in any song's menu.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth().padding(top = 32.dp, start = 24.dp, end = 24.dp),
                )
            }
            return@LazyColumn
        }
        // Keyed by the song (and which copy of it), not its place, so a row taken out pops
        // alone and the rows below slide up rather than every row after it being redrawn.
        if (shown.isEmpty()) item {
            Text(
                "No matching songs",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth().padding(top = 32.dp, start = 24.dp, end = 24.dp),
            )
        }
        val keys = songKeys(songs)
        itemsIndexed(shown, key = { i, _ -> keys[matching[i]] }) { i, song ->
            SongListItem(
                song = song,
                onClick = { actions.playAll(shown, i, false, playlist.name) },
                modifier = Modifier.fillMaxWidth(0.95f).animateItem(),
                isCurrent = song.videoId == actions.currentVideoId,
                isPlaying = actions.isPlaying,
                onPlayNext = { actions.playNext(song) },
                onAddToQueue = { actions.addToQueue(song) },
                onRemoveFromPlaylist = { removeWithUndo(id, matching[i]) },
            )
        }
    }
    }
}
}

/** A key for each of [songs] that stays with the song when others are taken out or put back. */
internal fun songKeys(songs: List<com.grayguava.legato.base.model.Song>): List<String> {
    val seen = HashMap<String, Int>()
    return songs.map { s ->
        val copy = seen.merge(s.videoId, 1, Int::plus)!!
        "${s.videoId}#$copy"
    }
}

/** Takes the song at [index] out of playlist [id], with a few seconds to Undo it. */
private fun removeWithUndo(id: String, index: Int) {
    val removed = LibraryStore.removeUndoably(id, index) ?: return
    com.grayguava.legato.base.Pills.withAction("Removed \"${removed.song.title}\"", "Undo") { LibraryStore.undoRemove(removed) }
}
