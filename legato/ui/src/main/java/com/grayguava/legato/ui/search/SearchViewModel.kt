package com.grayguava.legato.ui.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.grayguava.legato.library.MusicRepository
import com.grayguava.legato.library.toApiTrack
import com.grayguava.sourcegato.api.browse.SearchFilter
import com.grayguava.sourcegato.api.browse.SearchResult
import com.grayguava.legato.base.model.durationMillis
import com.grayguava.legato.base.model.UiState
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.ui.friendlyError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import com.grayguava.legato.source.innertube.Youtube
import kotlinx.coroutines.Dispatchers

public enum class SearchSource(public val label: String, public val placeholder: String) {
    YOUTUBE("YouTube", "Songs, albums, artists"),
    LIBRARY("Library", "Songs, artists and albums"),
}

public class SearchViewModel(application: android.app.Application) : androidx.lifecycle.AndroidViewModel(application) {
    private val _source = MutableStateFlow(SearchSource.YOUTUBE)
    public val source: StateFlow<SearchSource> = _source.asStateFlow()

    /** Library matches for the text so far; null while there's nothing to search for. */
    private val _library = MutableStateFlow<List<com.grayguava.legato.base.model.Song>?>(null)
    public val library: StateFlow<List<com.grayguava.legato.base.model.Song>?> = _library.asStateFlow()

    /** Playlists in the library whose name matches the text so far. */
    private val _libraryLists = MutableStateFlow<List<LibraryList>>(emptyList())
    public val libraryLists: StateFlow<List<LibraryList>> = _libraryLists.asStateFlow()


    /** The Local Music folder, read once a search first needs it. */
    private var localSongs: List<com.grayguava.legato.base.model.Song>? = null

    private val _query = MutableStateFlow("")
    public val query: StateFlow<String> = _query.asStateFlow()

    /** The query the results belong to; null before the first search. */
    private val _submitted = MutableStateFlow<String?>(null)
    public val submitted: StateFlow<String?> = _submitted.asStateFlow()

    private val _filter = MutableStateFlow(SearchFilter.ALL)
    public val filter: StateFlow<SearchFilter> = _filter.asStateFlow()

    private val _suggestions = MutableStateFlow<List<String>>(emptyList())
    public val suggestions: StateFlow<List<String>> = _suggestions.asStateFlow()

    /** What a search for the text so far finds, shown under the suggestions while typing. */
    private val _live = MutableStateFlow<List<SearchResult>>(emptyList())
    public val live: StateFlow<List<SearchResult>> = _live.asStateFlow()

    private val _results = MutableStateFlow<UiState<List<SearchResult>>>(UiState.Loading)
    public val results: StateFlow<UiState<List<SearchResult>>> = _results.asStateFlow()

    private var searchJob: Job? = null

    init {
        viewModelScope.launch { watchSuggestions() }
        viewModelScope.launch { watchLive() }
        viewModelScope.launch { watchOtherSources() }
    }

    public fun setSource(source: SearchSource) {
        _source.value = source
    }

    @OptIn(FlowPreview::class)
    private suspend fun watchOtherSources() {
        kotlinx.coroutines.flow.combine(_query.map { it.trim() }.distinctUntilChanged().debounce(OTHER_DEBOUNCE_MS), _source) { q, src -> q to src }
            .distinctUntilChanged().collectLatest { (q, src) ->
                when {
                    src == SearchSource.LIBRARY -> {
                        _libraryLists.value = if (q.isEmpty()) emptyList() else searchLists(q)
                        _library.value = if (q.isEmpty()) null else searchLibrary(q)
                    }
                }
            }
    }

    /**
     * Your playlists (made here) and the albums and
     * playlists saved with their heart, every word of [q] in the name; names
     * that start with it first.
     */
    private fun searchLists(q: String): List<LibraryList> {
        val words = q.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        fun matches(name: String) = name.lowercase().let { n -> words.all { it in n } }
        val store = com.grayguava.legato.library.LibraryStore
        val own = store.playlists.value.filter { matches(it.name) }.map { p ->
            LibraryList(
                "pl:${p.id}", p.name,
                "${p.songs.size} songs",
                null, p.songs.map { it.thumbnailUrl }, playlistId = p.id,
            )
        }
        val saved = store.savedLists.value.filter { matches(it.title) }.map { l ->
            LibraryList("saved:${l.browseId}", l.title, l.subtitle.ifBlank { "Saved" }, l.thumbnailUrl, emptyList(), browseId = l.browseId)
        }
        val start = q.lowercase().trim()
        return (own + saved).sortedBy { if (it.title.lowercase().startsWith(start)) 0 else 1 }.take(MAX_LIBRARY_LISTS)
    }

    /** Liked songs, your playlists, downloads and the Local Music folder, every word of [q] in the title, artist or album. */
    private suspend fun searchLibrary(q: String): List<com.grayguava.legato.base.model.Song> = kotlinx.coroutines.withContext(Dispatchers.Default) {
        val local = localSongs ?: runCatching {
            com.grayguava.legato.source.local.LocalMusic.tracks(getApplication())
        }.getOrDefault(emptyList()).also { localSongs = it }
        val store = com.grayguava.legato.library.LibraryStore
        val all = store.liked.value.map { it.toSong() } +
            store.playlists.value.flatMap { p -> p.songs.map { it.toSong() } } + local
        val words = q.lowercase().split(Regex("\\s+")).filter { it.isNotEmpty() }
        val title = q.lowercase()
        all.distinctBy { it.videoId }
            .filter { s -> "${s.title} ${s.artist} ${s.albumName.orEmpty()}".lowercase().let { text -> words.all { it in text } } }
            .sortedBy { s ->
                val t = s.title.lowercase()
                when {
                    t == title -> 0
                    t.startsWith(title) -> 1
                    title in t -> 2
                    else -> 3
                }
            }
            .take(MAX_LIBRARY_ROWS)
    }

    /** Remembers [q] as a search in the tab it was made in. */
    public fun remember(q: String) {
        val text = q.trim().takeIf { it.isNotEmpty() } ?: return
        when (_source.value) {
            SearchSource.LIBRARY -> Unit
            SearchSource.YOUTUBE -> AppSettings.addRecentSearch(text)
        }
    }

    /**
     * Searches as the words come, a moment after typing stops: the songs,
     * artists and lists found go under the suggestions, so what's wanted can
     * often be tapped without pressing search at all. The search is kept,
     * so pressing search then shows the full results at once.
     */
    @OptIn(FlowPreview::class)
    private suspend fun watchLive() {
        _query.map { it.trim() }.distinctUntilChanged().debounce(LIVE_DEBOUNCE_MS).collectLatest { q ->
            if (q.length < 2 || q == _submitted.value) {
                if (q.isEmpty()) _live.value = emptyList()
                return@collectLatest
            }
            // A pasted YouTube watch link is the song itself: show that one
            // track, resolved by id, rather than searching its title.
            youtubeSong(q)?.let { song ->
                _live.value = listOf(SearchResult.TrackRow("youtube", song.toApiTrack()))
                return@collectLatest
            }
            // A pasted shared link resolves to the song it names; the query
            // becomes that song's title and artist and the search runs on it.
            resolvedQueryFor(q)?.let { text ->
                _query.value = text
                return@collectLatest
            }
            val key = "${SearchFilter.ALL}:${q.lowercase()}"
            val rows = recentSearches[key] ?: runCatching { MusicRepository.search(q, SearchFilter.ALL) }.getOrNull()?.also { recentSearches[key] = it }
            if (rows != null) _live.value = rows.take(LIVE_ROWS)
        }
    }

    @OptIn(FlowPreview::class)
    private suspend fun watchSuggestions() {
        _query.map { it.trim() }.distinctUntilChanged().debounce(220).collectLatest { q ->
            if (q.isEmpty() || q == _submitted.value) {
                _suggestions.value = emptyList()
                return@collectLatest
            }
            _suggestions.value = runCatching { MusicRepository.suggestions(q) }.getOrDefault(_suggestions.value)
        }
    }

    public fun onQueryChange(value: String) {
        _query.value = value
    }

    public fun submit(value: String) {
        val q = value.trim()
        if (q.isEmpty()) return
        // A pasted YouTube link plays the song it names: resolved by video
        // id to that one track, with no search in between.
        if (youtubeVideoId(q) != null) {
            _query.value = q
            viewModelScope.launch {
                val song = youtubeSong(q)
                if (song != null) {
                    val text = resolvedLinkText(song.title, song.artist)
                    _submitted.value = text
                    AppSettings.addRecentSearch(text)
                    val rows = listOf(SearchResult.TrackRow("youtube", song.toApiTrack()))
                    _results.value = UiState.Success(rows)
                    warmTopResult(rows)
                } else {
                    _submitted.value = q
                    AppSettings.addRecentSearch(q)
                    run()
                }
            }
            return
        }
        // A pasted shared link searches for the song it names, as a shared
        // intent does; an unresolvable one falls through to a literal search.
        if (Youtube.musicLinks.linkIn(q) == q) {
            _query.value = q
            viewModelScope.launch {
                val text = resolvedQueryFor(q)
                if (text != null) {
                    _query.value = text
                    _submitted.value = text
                    AppSettings.addRecentSearch(text)
                } else {
                    _submitted.value = q
                    AppSettings.addRecentSearch(q)
                }
                run()
            }
            return
        }
        _query.value = q
        _submitted.value = q
        AppSettings.addRecentSearch(q)
        run()
    }

    /**
     * What [q] becomes when it is a pasted link: the resolved song's
     * "title artist" for shared links, or the YouTube video's own title and
     * artist for a watch link. Null when [q] is no link or won't resolve.
     * Resolution is time-boxed so a dead fallback service cannot leave the
     * search screen blank for minutes.
     */
    private suspend fun resolvedQueryFor(q: String): String? {
        Youtube.musicLinks.linkIn(q)?.takeIf { it == q }?.let { link ->
            val named = resolveLink(link)
            if (named != null) return resolvedLinkText(named.title, named.artist)
        }
        return null
    }

    /** The exact song a pasted YouTube watch link names, by video id. */
    private suspend fun youtubeSong(q: String): com.grayguava.legato.base.model.Song? {
        val id = youtubeVideoId(q) ?: return null
        return runCatching { MusicRepository.watchQueue(id).firstOrNull { it.videoId == id } }.getOrNull()
    }

    private suspend fun resolveLink(link: String): com.grayguava.sourcegato.api.links.ResolvedLink? {
        val started = System.nanoTime() / 1_000_000
        val named = withTimeoutOrNull(LINK_TIMEOUT_MS) {
            runCatching { Youtube.musicLinks.resolve(link) }.getOrNull()
        }
        com.grayguava.legato.base.DebugLog.d(
            "SearchLink",
            "resolve $link -> $named in ${System.nanoTime() / 1_000_000 - started}ms",
        )
        return named
    }

    private fun youtubeVideoId(q: String): String? {
        if (!q.startsWith("http")) return null
        if (!q.contains("youtube.com/") && !q.contains("youtu.be/")) return null
        return Regex("""(?:[?&]v=|/shorts/|youtu\.be/)([\w-]{11})""").find(q)?.groupValues?.get(1)
    }

    public fun setFilter(filter: SearchFilter) {
        if (_filter.value == filter) return
        _filter.value = filter
        run()
    }

    public fun retry(): Unit = run()

    private fun run() {
        val q = _submitted.value ?: return
        val f = _filter.value
        searchJob?.cancel()
        val key = "$f:${q.trim().lowercase()}"
        // A search made a minute ago comes back at once; it's refreshed anyway.
        _results.value = recentSearches[key]?.let { UiState.Success(it) } ?: UiState.Loading
        searchJob = viewModelScope.launch {
            val fresh = try {
                UiState.Success(MusicRepository.search(q, f))
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                if (_results.value is UiState.Success) null else UiState.Error(friendlyError(e))
            }
            fresh?.let { _results.value = it }
            (fresh as? UiState.Success)?.data?.let { rows ->
                recentSearches[key] = rows
                warmTopResult(rows)
            }
        }
    }

    /**
     * Finds the stream for the first song in the results before it's tapped,
     * since it's the one most likely to be. The stream URL is cached for 20
     * minutes, so the tap only has to fetch audio.
     */
    private fun warmTopResult(rows: List<SearchResult>) {
        val top = rows.firstNotNullOfOrNull {
            when (it) {
                is SearchResult.TopTrack -> it.track
                is SearchResult.TrackRow -> it.track
                else -> null
            }
        } ?: return
        viewModelScope.launch(Dispatchers.IO) { runCatching { Youtube.resolver.resolve(top.nativeId) } }
    }

    private companion object {
        const val LIVE_DEBOUNCE_MS = 380L
        const val LINK_TIMEOUT_MS = 20_000L
        const val LIVE_ROWS = 12
        const val OTHER_DEBOUNCE_MS = 300L
        const val MAX_LIBRARY_ROWS = 100
    }

    private val recentSearches = object : LinkedHashMap<String, List<SearchResult>>(32, 0.75f, true) {
        override fun removeEldestEntry(eldest: MutableMap.MutableEntry<String, List<SearchResult>>?) = size > 60
    }
}

/** A playlist or saved album in the library that a search found: one of yours ([playlistId]) or one saved from YouTube Music ([browseId]). */
public data class LibraryList(
    val key: String,
    val title: String,
    val subtitle: String,
    val coverUrl: String?,
    /** The songs' covers, for a playlist with no cover of its own. */
    val songCovers: List<String?>,
    val playlistId: String? = null,
    val browseId: String? = null,
)

/** A resolved link as a search query: the title and first credited artist only.
 * The full multi-artist credit string ranks poorly on YouTube Music and
 * often loses the top result entirely. */
internal fun resolvedLinkText(title: String, artist: String): String {
    val first = artist.split(", ", " & ").firstOrNull()?.trim().orEmpty()
    return if (first.isEmpty()) title.trim() else "$title $first".trim()
}

private const val MAX_LIBRARY_LISTS = 8
