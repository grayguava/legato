package com.grayguava.legato.ui.browse

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.grayguava.legato.base.model.SearchFilter
import com.grayguava.legato.base.model.SearchResult
import com.grayguava.legato.base.model.Song
import com.grayguava.legato.library.MusicRepository
import com.grayguava.legato.library.history.History
import com.grayguava.legato.ui.library.AddRow
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.delay

/** The search behind a playlist's "add songs" mode: what was typed, what came back, and why it failed. */
@Stable
internal class AddSongsSearch {
    var results by mutableStateOf<List<Song>?>(null)
    var searching by mutableStateOf(false)
    var error by mutableStateOf<String?>(null)
    var attempt by mutableStateOf(0)
}

/** Runs the debounced library search for [query] while [active], and clears it otherwise. */
@Composable
internal fun rememberAddSongsSearch(active: Boolean, query: String): AddSongsSearch {
    val state = remember { AddSongsSearch() }
    LaunchedEffect(active, query, state.attempt) {
        state.error = null
        val q = if (active) query.trim() else ""
        if (q.isEmpty()) {
            state.results = null
            state.searching = false
            return@LaunchedEffect
        }
        // Wait for a pause in the typing, then ask.
        delay(350)
        state.searching = true
        try {
            state.results = MusicRepository.search(q, SearchFilter.SONGS)
                .mapNotNull { (it as? SearchResult.Track)?.song ?: (it as? SearchResult.TopTrack)?.song }
                .distinctBy { it.videoId }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            state.error = com.grayguava.legato.ui.friendlyError(e)
        } finally {
            state.searching = false
        }
    }
    return state
}

/**
 * The rows under a playlist's field in add mode: what was played lately
 * until something is typed, then the matches. [inList] songs show as added.
 */
@Composable
internal fun AddSongsResults(
    state: AddSongsSearch,
    inList: Set<String>,
    onAdd: (Song) -> Unit,
    modifier: Modifier = Modifier,
) {
    val records by History.records.collectAsState()
    val recent = remember(records) { History.recents(records, 20) }
    val list = state.results ?: recent
    Column(modifier.fillMaxWidth()) {
        Text(
            when {
                state.searching -> "Searching…"
                state.results == null -> if (recent.isEmpty()) "Search for songs to add" else "Played lately"
                list.isEmpty() -> "Nothing found"
                else -> "Songs"
            },
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
        )
        state.error?.let { message ->
            Text(message, color = MaterialTheme.colorScheme.error, modifier = Modifier.padding(horizontal = 10.dp))
            TextButton(onClick = { state.attempt++ }) { Text("Retry search") }
        }
        list.forEach { song ->
            AddRow(song, song.videoId in inList, onAdd = { onAdd(song) })
        }
        Spacer(Modifier.height(12.dp))
    }
}
