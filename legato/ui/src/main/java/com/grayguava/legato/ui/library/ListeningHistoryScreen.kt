package com.grayguava.legato.ui.library

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.History
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.unit.dp
import com.grayguava.legato.library.history.History
import com.grayguava.legato.ui.browse.CollapsingBar
import com.grayguava.legato.ui.browse.ListPlayRow
import com.grayguava.legato.ui.browse.PlaylistHeading
import com.grayguava.legato.ui.browse.PlaylistSearch
import com.grayguava.legato.ui.browse.PlaylistSearchField
import com.grayguava.legato.ui.browse.SongActions
import com.grayguava.legato.ui.browse.coverWash
import com.grayguava.legato.ui.browse.dismissPlaylistSearch
import com.grayguava.legato.ui.components.GlassBackground
import com.grayguava.legato.ui.components.GlassPage
import com.grayguava.legato.ui.components.MessageState
import com.grayguava.legato.ui.components.SongListItem
import com.grayguava.legato.ui.components.rememberRubberBand

/**
 * Recents, as a playlist of its own: every stored listen, newest first,
 * under the day it was played; no 30-song preview limit.
 */
@Composable
public fun ListeningHistoryScreen(contentPadding: PaddingValues, actions: SongActions, onBack: () -> Unit) {
    val records by History.records.collectAsState()
    val ordered = remember(records) { records.sortedByDescending { it.playedAt } }
    val songs = remember(ordered) { ordered.map { it.toSong() } }
    val search = remember { PlaylistSearch() }
    val query = search.query
    val searching = search.open
    val listState = rememberLazyListState()
    LaunchedEffect(searching) { if (searching) listState.animateScrollToItem(0) }
    val shownIdx = remember(songs, query) {
        val q = query.trim()
        if (q.isEmpty()) songs.indices.toList()
        else songs.indices.filter { songs[it].title.contains(q, true) || songs[it].artist.contains(q, true) }
    }
    val shown = remember(songs, shownIdx) { shownIdx.map(songs::get) }
    GlassPage(Modifier.fillMaxSize().dismissPlaylistSearch(search), overlay = {
        CollapsingBar("Recents", listState, onBack, forceCollapsed = searching, artworkBehind = false)
    }) {
        // The cover is drawn, so the wash tints from its own amber.
        val background = MaterialTheme.colorScheme.background
        val tint by androidx.compose.animation.animateColorAsState(
            lerp(background, Color(0xFFD97706), 0.2f),
            androidx.compose.animation.core.tween(800), label = "recentsAccent",
        )
        val band = rememberRubberBand()
        GlassBackground(
            background = { Box(Modifier.fillMaxSize().coverWash(tint)) },
        ) {
            LazyColumn(state = listState, contentPadding = contentPadding,
                modifier = Modifier.fillMaxSize().then(if (searching) Modifier.imePadding() else Modifier), overscrollEffect = band) {
                item(key = "header") {
                    Column(Modifier.fillMaxWidth().windowInsetsPadding(WindowInsets.statusBars).padding(top = 78.dp, start = 24.dp, end = 24.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                        PlaylistHeading("Recents", "Recently played", null, songs, cover = {
                            RecentsCover()
                        })
                        ListPlayRow(
                            enabled = shown.isNotEmpty(), saved = false,
                            onPlay = { actions.playAll(shown, 0, false, "Recents") },
                            onShuffle = { actions.playAll(shown, 0, true, "Recents") },
                            onSmartShuffle = { actions.smartShuffle(shown, "Recents") },
                            onSave = null,
                            searching = searching,
                            onSearch = { if (searching) search.close() else search.openFilter() },
                            modifier = Modifier.fillMaxWidth().padding(top = 20.dp, bottom = 12.dp),
                        )
                        PlaylistSearchField(search, Modifier.fillMaxWidth().padding(vertical = 8.dp))
                    }
                }
                if (songs.isEmpty()) {
                    item {
                        MessageState(
                            Icons.Rounded.History,
                            "Nothing played yet",
                            Modifier.padding(top = 32.dp),
                            message = "Songs you listen to will gather here, newest first.",
                        )
                    }
                }
                itemsIndexed(shownIdx, key = { _, i -> "$i:${ordered[i].playedAt}:${ordered[i].videoId}" }) { pos, i ->
                    val record = ordered[i]
                    val date = java.text.DateFormat.getDateInstance(java.text.DateFormat.MEDIUM)
                    val day = date.format(java.util.Date(record.playedAt))
                    val prevDay = if (pos > 0) date.format(java.util.Date(ordered[shownIdx[pos - 1]].playedAt)) else null
                    if (day != prevDay) {
                        Text(day, Modifier.padding(horizontal = 20.dp, vertical = 12.dp), style = MaterialTheme.typography.titleSmall)
                    }
                    val song = songs[i]
                    SongListItem(song, onClick = { actions.playAll(shown, pos, false, "Recents") },
                        isCurrent = song.videoId == actions.currentVideoId, isPlaying = actions.isPlaying,
                        onPlayNext = { actions.playNext(song) }, onAddToQueue = { actions.addToQueue(song) })
                }
            }
        }
    }
}
