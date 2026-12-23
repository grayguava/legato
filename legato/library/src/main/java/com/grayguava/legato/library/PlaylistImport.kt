package com.grayguava.legato.library

import com.grayguava.legato.base.model.Song
import com.grayguava.legato.base.model.durationMillis
import com.grayguava.legato.source.sourcegatoHttp
import com.grayguava.sourcegato.api.browse.SearchFilter
import com.grayguava.sourcegato.api.browse.SearchResult
import com.grayguava.sourcegato.api.links.ImportedPlaylist
import com.grayguava.sourcegato.api.links.ImportedTrack
import com.grayguava.sourcegato.links.ApplePlaylists
import com.grayguava.sourcegato.links.Spotify
import java.text.Normalizer
import kotlin.math.abs
import kotlin.math.max
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import java.util.concurrent.atomic.AtomicInteger

/** A service [PlaylistImport] can read a whole playlist from, with no sign-in. */
public enum class ImportSource {
    SPOTIFY,
    APPLE,
}

/**
 * Reading public playlists from other services (sourcegato's `:links`) and
 * resolving their tracks to YouTube Music songs. Metadata in, songs out:
 * the import dialog owns the playlist it creates, this owns the matching.
 */
public object PlaylistImport {

    /** The playlist id [input] names from [source], or null when it names none. */
    public fun linkId(source: ImportSource, input: String): String? = when (source) {
        ImportSource.SPOTIFY -> Spotify.extractPlaylistId(input)
        ImportSource.APPLE -> ApplePlaylists.extractPlaylistId(input)?.id
    }

    /** The public playlist [input] names from [source], or null when it cannot be read. */
    public suspend fun fetch(source: ImportSource, input: String): ImportedPlaylist? = when (source) {
        ImportSource.SPOTIFY -> Spotify(sourcegatoHttp).playlist(input)
        ImportSource.APPLE -> ApplePlaylists(sourcegatoHttp).playlist(input)
    }

    /** A resolved track's answer, remembered across imports in this process (null song = searched, nothing matched). */
    private class CachedMatch(val song: Song?)

    private val matchCache = java.util.concurrent.ConcurrentHashMap<String, CachedMatch>()

    private fun cacheKey(track: ImportedTrack): String =
        normalize(track.title) + "|" + normalize(track.artist) + "|" + (track.durationS ?: -1L)

    /**
     * The YouTube Music song for each of [tracks], in order, beside the
     * tracks nothing matched. Each distinct track is searched once (four at
     * a time, ten seconds apiece) and remembered for this process, so a
     * later import of the same songs does not search them again;
     * [onProgress] hears each distinct track's completion as (done, total)
     * counting distinct tracks.
     */
    public suspend fun resolve(
        tracks: List<ImportedTrack>,
        onProgress: (done: Int, total: Int) -> Unit = { _, _ -> },
    ): Pair<List<Song>, List<ImportedTrack>> = coroutineScope {
        val distinct = tracks.distinctBy { cacheKey(it) }
        val semaphore = Semaphore(4)
        val completed = AtomicInteger(0)
        val deferred = distinct.map { track ->
            async {
                semaphore.withPermit {
                    val key = cacheKey(track)
                    val cached = matchCache[key]
                    val song = if (cached != null) {
                        cached.song
                    } else {
                        val query = listOf(track.title, track.artist).filter { it.isNotBlank() }.joinToString(" ")
                        var searched = false
                        val candidates = try {
                            val results = kotlinx.coroutines.withTimeoutOrNull(10_000L) {
                                MusicRepository.search(query, SearchFilter.SONGS)
                            }
                            searched = results != null
                            results.orEmpty()
                        } catch (e: CancellationException) {
                            throw e
                        } catch (e: Exception) {
                            emptyList()
                        }.mapNotNull {
                            when (it) {
                                is SearchResult.TrackRow -> it.track
                                is SearchResult.TopTrack -> it.track
                                is SearchResult.Browse -> null
                            }
                        }.map { it.toSong() }
                        val found = candidates.firstOrNull { !it.isVideo && matches(it, track) }
                            ?: candidates.firstOrNull { matches(it, track) }
                            ?: candidates.firstOrNull()
                        if (searched) {
                            if (matchCache.size > 4096) matchCache.clear()
                            matchCache[key] = CachedMatch(found)
                        }
                        found
                    }
                    onProgress(completed.incrementAndGet(), distinct.size)
                    key to song
                }
            }
        }
        val byKey = deferred.awaitAll().toMap()
        tracks.mapNotNull { byKey[cacheKey(it)] } to tracks.filter { byKey[cacheKey(it)] == null }
    }

    /** Whether [candidate] is plausibly the same recording as [track]. */
    internal fun matches(candidate: Song, track: ImportedTrack): Boolean {
        if (coreTitle(candidate.title) != coreTitle(track.title)) return false
        val wanted = coreArtists(track.artist)
        val offered = coreArtists(candidate.artist)
        if (wanted.isNotEmpty() && offered.isNotEmpty() && wanted.intersect(offered).isEmpty()) return false
        val claimedMs = track.durationS?.times(1000)
        val actualMs = candidate.durationMillis()
        if (claimedMs != null && claimedMs > 0 && actualMs > 0) {
            if (abs(actualMs - claimedMs) > max(3_000L, claimedMs / 50)) return false
        }
        return true
    }

    /** Lowercase, unaccented, punctuation-free, single-spaced; a leading "the" goes. */
    internal fun normalize(text: String): String {
        val unaccented = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
        return unaccented.replace(Regex("[^a-z0-9]+"), " ").trim().replace(Regex(" +"), " ").removePrefix("the ")
    }

    /** The title without trailing bracketed qualifiers or a featuring tail. */
    internal fun coreTitle(title: String): String {
        var s = title.lowercase()
        s = Regex("\\s*[\\(\\[][^\\]\\)]*[\\)\\]]\\s*$").replace(s, "")
        s = s.split(Regex("\\s+(feat|featuring|ft)\\.?\\s*|\\s+with\\s+")).firstOrNull().orEmpty()
        return normalize(s)
    }

    /** The individual artist names in a line, normalised, featuring tails folded in as their own names. */
    internal fun coreArtists(artist: String): Set<String> =
        artist.split(Regex("\\s*(,|&| x | and |feat\\.?|featuring|ft\\.?|with)\\s*", RegexOption.IGNORE_CASE))
            .map { normalize(it) }
            .filter { it.isNotEmpty() }
            .toSet()
}
