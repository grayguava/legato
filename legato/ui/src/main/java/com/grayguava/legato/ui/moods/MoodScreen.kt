package com.grayguava.legato.ui.moods

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.grayguava.sourcegato.api.browse.HomeShelf
import com.grayguava.sourcegato.api.browse.ShelfItem
import com.grayguava.legato.base.model.Song
import com.grayguava.legato.base.model.UiState
import com.grayguava.legato.library.MusicRepository
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.ui.browse.CollapsingBar
import com.grayguava.legato.ui.components.ErrorState
import com.grayguava.legato.ui.components.GlassBackground
import com.grayguava.legato.ui.components.GlassPage
import com.grayguava.legato.ui.components.ShelfPlaceholder
import com.grayguava.legato.ui.home.HomeShelfView
import com.grayguava.legato.ui.rememberLoader
import com.grayguava.legato.ui.theme.rememberArtworkSeed
import kotlinx.coroutines.launch

/** Songs of a mood's playlist, fetched on Play and kept for the session. */
private object MoodSongs {
    private val cache = java.util.concurrent.ConcurrentHashMap<String, List<Song>>()

    suspend fun load(id: String): List<Song> = cache[id] ?: MusicRepository.collection(id).songs.also {
        if (it.isNotEmpty()) cache[id] = it
    }
}

private fun countOf(n: Int, one: String, many: String): String = "$n ${if (n == 1) one else many}"

/** A mood or genre's own page: shelves of playlists under a collapsing header. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
public fun MoodScreen(
    title: String,
    browseId: String,
    params: String?,
    contentPadding: PaddingValues,
    onBack: () -> Unit,
    onItemClick: (ShelfItem) -> Unit,
    onPlay: (List<Song>, Int, String) -> Unit,
) {
    val loader = rememberLoader("mood:$browseId:$params") { MusicRepository.shelves(browseId, params) }
    val state by loader.state.collectAsState()
    val ui by AppSettings.ui.collectAsState()
    val art = moodArt(title)
    val shelves = (state as? UiState.Success<List<HomeShelf>>)?.data.orEmpty()
    // A genre page has no drawn mood art; its first cover supplies the colour.
    val shelfCover = shelves.firstNotNullOfOrNull { shelf -> shelf.items.firstNotNullOfOrNull { it.thumbnailUrl } }
    val cover = if (art == null) GenreCovers.cached(browseId, params) ?: shelfCover else null
    val seed = rememberArtworkSeed(cover)
    val tint = art?.pageTint() ?: seed?.let { lerp(it, Color.White, 0.3f) }
    // Fades in once a genre's cover has been read, so the page doesn't snap.
    val wash by animateColorAsState(tint ?: Color.Transparent, tween(500), label = "pageWash")
    val listState = rememberLazyListState()
    // What Play draws from: every collection card on the page.
    val playlists = shelves.flatMap { shelf -> shelf.items.mapNotNull { it.browseId } }.distinct()
    val scope = rememberCoroutineScope()
    var finding by remember { mutableStateOf(false) }
    var lastPlayed by remember { mutableStateOf<String?>(null) }
    fun playRandom() {
        if (finding || playlists.isEmpty()) return
        finding = true
        scope.launch {
            val songs = runCatching { MoodSongs.load(playlists.random()) }.getOrNull().orEmpty()
            finding = false
            if (songs.isEmpty()) {
                com.grayguava.legato.base.Pills.error("Couldn't load a song just now")
            } else {
                val fresh = songs.indices.filter { songs[it].videoId != lastPlayed }
                val index = fresh.randomOrNull() ?: 0
                lastPlayed = songs[index].videoId
                onPlay(songs, index, title)
            }
        }
    }
    GlassPage(
        Modifier.fillMaxSize(),
        overlay = {
            // The bar titles the page only once the header has scrolled away.
            CollapsingBar(title, listState, onBack, artworkBehind = tint != null)
        },
    ) {
        GlassBackground(
            background = {
                Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                    // The mood's colour lifted, washing down the page instead of a flat black.
                    Box(
                        Modifier.fillMaxSize().background(
                            Brush.verticalGradient(
                                listOf(wash.copy(alpha = 0.72f), wash.copy(alpha = 0.36f), Color.Transparent),
                            ),
                        ),
                    )
                }
            },
        ) {
            LazyColumn(
                state = listState,
                contentPadding = contentPadding,
                verticalArrangement = Arrangement.spacedBy(40.dp),
                modifier = Modifier.fillMaxSize(),
            ) {
                item(key = "header") {
                    Row(
                        Modifier.fillMaxWidth()
                            .windowInsetsPadding(WindowInsets.statusBars)
                            .padding(top = 64.dp, start = 24.dp, end = 24.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        if (art != null) {
                            MoodBadge(
                                art,
                                still = ui.reduceAnimation,
                                modifier = Modifier.size(120.dp),
                            )
                        }
                        Column(
                            Modifier.weight(1f).padding(start = if (art != null) 20.dp else 0.dp),
                        ) {
                            Text(
                                title,
                                style = MaterialTheme.typography.headlineSmall.copy(
                                    fontSize = 27.6.sp,
                                    lineHeight = 36.8.sp,
                                ),
                                fontWeight = FontWeight.Bold,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis,
                            )
                            if (playlists.isNotEmpty()) {
                                Text(
                                    "${countOf(shelves.size, "shelf", "shelves")} · ${countOf(playlists.size, "playlist", "playlists")}",
                                    style = MaterialTheme.typography.labelLarge.copy(
                                        fontSize = 16.1.sp,
                                        lineHeight = 23.sp,
                                    ),
                                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.78f),
                                    modifier = Modifier.padding(top = 6.dp),
                                )
                            }
                        }
                        if (playlists.isNotEmpty()) {
                            OutlinedButton(
                                onClick = { playRandom() },
                                enabled = !finding,
                                border = BorderStroke(1.dp, MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)),
                                colors = ButtonDefaults.outlinedButtonColors(
                                    contentColor = MaterialTheme.colorScheme.onSurface,
                                ),
                                contentPadding = PaddingValues(0.dp),
                                modifier = Modifier.padding(start = 8.dp).size(44.dp),
                            ) {
                                if (finding) {
                                    CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                                } else {
                                    Icon(
                                        Icons.Rounded.Shuffle,
                                        "Play something from $title",
                                        Modifier.size(20.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                when (val s = state) {
                    is UiState.Loading -> items(3) { ShelfPlaceholder() }
                    is UiState.Error -> item(key = "error") {
                        ErrorState(s.message, onRetry = { loader.reload() }, modifier = Modifier.padding(24.dp))
                    }
                    is UiState.Success -> items(s.data) {
                        HomeShelfView(it, onItemClick, compact = true, cardShape = MaterialTheme.shapes.small)
                    }
                }
            }
        }
    }
}
