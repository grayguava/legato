package com.grayguava.legato.library.reco

import com.grayguava.legato.settings.ContentFilter
import com.grayguava.legato.base.DebugLog as Log
import com.grayguava.legato.library.toSong
import com.grayguava.legato.source.innertube.Innertube
import com.grayguava.sourcegato.api.Track
import com.grayguava.sourcegato.youtube.YoutubeBrowse
import com.grayguava.legato.library.LibraryStore
import com.grayguava.legato.base.model.Song
import com.grayguava.legato.settings.Recommender
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext

/**
 * Songs to follow a song, from the chosen [Recommender]. JioSaavn's picks
 * are names, so each is found on YouTube Music; whatever can't be found is
 * left out. When the engine knows nothing about the song, JioSaavn can fall
 * back to YouTube Music.
 *
 * Whatever the user hid ("Not interested", "Don't play [artist]") is left
 * out here, so every caller — autoplay, smart shuffle, Home's "Because you
 * played" — gets the same filtered picks. So are songs played in the last
 * few hours, as long as enough are left.
 */
public object Recommendations {
    private const val TAG = "Recommendations"
    /** How many picks are looked up on YouTube Music per batch; each is one search. */
    private const val MATCHES = 15
    private const val PARALLEL = 4
    /** Fewer found songs than this and YouTube Music's radio is used instead. */
    private const val ENOUGH = 3
    /** Songs played this recently aren't suggested again. */
    private const val RECENT_MS = 3 * 60 * 60_000L
    /** How many places a pick by an artist the listener keeps moves up. */
    private const val LEAN = 4

    public data class Result(val songs: List<Song>, val engine: Recommender)

    public suspend fun after(seed: Song, engine: Recommender): Result {
        val result = resolve(engine, preferred = {
            val hidden = LibraryStore.hidden.value
            val picks = picks(seed, engine)
            val tracks = picks.tracks.filterNot { hidden.hidesArtist(it.artists.joinToString(", ")) }
            matched(seed, lean(tracks), picks.exact)
        }, fallback = { youtube(seed.videoId) })
        return result.copy(songs = notRecent(result.songs))
    }

    internal suspend fun resolve(
        engine: Recommender,
        preferred: suspend () -> List<Song>,
        fallback: suspend () -> List<Song>,
    ): Result {
        if (engine != Recommender.YOUTUBE) {
            val songs = try {
                preferred()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "${engine.label} recommendations failed", e)
                emptyList()
            }
            if (songs.size >= ENOUGH) return Result(songs, engine)
        }
        return Result(fallback(), Recommender.YOUTUBE)
    }

    /** [songs] without those played in the last few hours, unless that leaves too few. */
    internal fun notRecent(
        songs: List<Song>,
        played: List<com.grayguava.legato.library.history.PlayRecord> = com.grayguava.legato.library.history.History.records.value,
        now: Long = System.currentTimeMillis(),
    ): List<Song> {
        // Newest listen first.
        val recent = played
            .asSequence().takeWhile { now - it.playedAt < RECENT_MS }.mapTo(HashSet()) { it.videoId }
        if (recent.isEmpty()) return songs
        return songs.filterNot { it.videoId in recent }.takeIf { it.size >= ENOUGH } ?: songs
    }

    /**
     * Picks by artists the listener keeps (in their playlists or likes)
     * moved up to [LEAN] places, otherwise in the engine's order.
     */
    private fun lean(picks: List<SourceTrack>): List<SourceTrack> {
        val kept = HashSet<String>()
        LibraryStore.liked.value.forEach { kept += artistKey(it.artist) }
        LibraryStore.playlists.value.forEach { p -> p.songs.forEach { kept += artistKey(it.artist) } }
        return leanTowards(picks, kept)
    }

    internal fun leanTowards(picks: List<SourceTrack>, kept: Set<String>): List<SourceTrack> {
        if (kept.isEmpty()) return picks
        return picks.withIndex()
            .sortedBy { (i, t) -> if (t.artists.any { artistKey(it) in kept }) i - LEAN - 0.5 else i.toDouble() }
            .map { it.value }
    }

    private fun artistKey(artist: String) = mainArtist(artist).lowercase().filter { it.isLetterOrDigit() }

    public suspend fun youtube(videoId: String): List<Song> = withContext(Dispatchers.IO) {
        LibraryStore.hidden.value.songs(
            ContentFilter.songs(
                YoutubeBrowse(Innertube.client)
                    .watchQueue(Track(sourceId = "youtube", nativeId = videoId, title = "", artist = ""))
                    .map { it.toSong() },
            ),
        )
    }

    /** An engine's picks; [exact] when each comes with its length, to match on YouTube Music. */
    private class Picks(val tracks: List<SourceTrack>, val exact: Boolean)

    private suspend fun picks(seed: Song, engine: Recommender): Picks {
        val artist = mainArtist(seed.artist)
        return when (engine) {
            Recommender.JIOSAAVN -> Picks(JioSaavnRadio.radio(seed.title, artist), exact = false)
            Recommender.YOUTUBE -> Picks(emptyList(), exact = false)
        }
    }

    /** "3:25" or "1:02:03" in milliseconds; 0 when unknown. */
    internal fun durationMs(text: String?): Long =
        text?.split(':')?.map { it.trim().toLongOrNull() ?: return 0L }?.fold(0L) { acc, n -> acc * 60 + n }?.times(1000) ?: 0L

    private suspend fun matched(seed: Song, picks: List<SourceTrack>, exact: Boolean): List<Song> = coroutineScope {
        val gate = Semaphore(PARALLEL)
        // Exact matching turns some down, so a few more are looked up.
        picks.take(if (exact) MATCHES + 5 else MATCHES).map { t ->
            async { gate.withPermit {
                try { TrackMatch.match(t, exactLength = exact) }
                catch (e: CancellationException) { throw e }
                catch (e: Exception) { null }
            } }
        }.awaitAll()
            .filterNotNull()
            .filter { it.videoId != seed.videoId }
            .distinctBy { it.videoId }
            .let { LibraryStore.hidden.value.songs(ContentFilter.songs(it)) }
    }

    /** "Arijit Singh, Shreya Ghoshal" and "A & B" as their first name, which lookups match best. */
    public fun mainArtist(artist: String): String =
        artist.substringBefore(",").substringBefore(" & ").substringBefore(" feat").substringBefore(" x ").trim()
}
