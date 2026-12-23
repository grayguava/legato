package com.grayguava.legato.library

import android.content.Context
import com.grayguava.legato.base.DebugLog as Log
import com.grayguava.legato.library.account.AccountStore
import com.grayguava.legato.source.innertube.Youtube
import com.grayguava.legato.source.isYouTubeId
import com.grayguava.legato.base.model.LIKED_MUSIC_ID
import com.grayguava.sourcegato.api.browse.LikeStatus
import com.grayguava.sourcegato.api.browse.PlaylistPrivacy
import com.grayguava.legato.base.model.Song
import com.grayguava.legato.settings.AppSettings
import java.io.File
import java.util.UUID
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/** A track as stored on the device: enough to show it and play it again. */
@Serializable
public data class SongRef(
    val videoId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String? = null,
    val durationText: String? = null,
    val albumName: String? = null,
    /** YouTube Music's "E" mark; null for songs saved before it was kept. */
    val explicit: Boolean? = null,
    /**
     * In a playlist linked to YouTube Music, this entry's id there, which
     * removing or moving it takes; null until YouTube Music has said, and
     * everywhere else. Never copied from a [Song], whose own one names a
     * slot in some other playlist.
     */
    val setVideoId: String? = null,
) {
    public fun toSong(): Song = Song(videoId, title, artist, thumbnailUrl, durationText, albumName = albumName, isExplicit = explicit)

    public companion object {
        public fun of(song: Song): SongRef = SongRef(song.videoId, song.title, song.artist, song.thumbnailUrl, song.durationText, song.albumName, song.isExplicit)
    }
}

@Serializable
public data class LocalPlaylist(
    val id: String,
    val name: String,
    val songs: List<SongRef> = emptyList(),
    val createdAt: Long = System.currentTimeMillis(),
    /**
     * The copy on YouTube Music this playlist is kept in step with (its id,
     * no `VL`); null for one that lives only on this phone, or whose copy
     * hasn't been made yet. See [PlaylistSync].
     */
    val remoteId: String? = null,
    /** Who can see the copy on YouTube Music; null when there isn't meant to be one. */
    val privacy: PlaylistPrivacy? = null,
    /** The account (its email) the copy on YouTube Music was made in; null when not known. */
    val account: String? = null,
    /**
     * File name under `playlist-covers/` of this playlist's downloaded cover
     * (kept for imports, whose source links rotate); null collages the songs.
     */
    val coverFile: String? = null,
) {
    /** Kept in step with YouTube Music, or waiting for its copy to be made there. */
    val synced: Boolean get() = remoteId != null || privacy != null
}

/**
 * A like or unlike YouTube Music hasn't confirmed yet: the song as it was
 * liked, the way it should end up, and the account (by [LibraryCache.owner])
 * it belongs to. Flushed whenever the account is signed in and reachable.
 *
 * [pushed] turns true once YouTube Music has taken the change; the entry is
 * kept until the account's Liked Music agrees, so a like stays on this phone
 * until it shows there, and an unlike stays hidden until it doesn't.
 */
@Serializable
public data class PendingLike(
    val ref: SongRef,
    val liked: Boolean,
    val account: String = "",
    val pushed: Boolean = false,
)

/** An album or playlist from YouTube Music saved to the library with its heart. */
@Serializable
public data class SavedList(
    val browseId: String,
    val title: String,
    val subtitle: String = "",
    val thumbnailUrl: String? = null,
    val savedAt: Long = System.currentTimeMillis(),
)

@Serializable
private data class LibraryDocument(
    val liked: List<SongRef> = emptyList(),
    val playlists: List<LocalPlaylist> = emptyList(),
    /** Songs marked "Dislike": kept out of autoplay. */
    val disliked: Set<String> = emptySet(),
    /** Albums and playlists saved with their heart, newest first. */
    val savedLists: List<SavedList> = emptyList(),
    /** "Not interested": kept out of suggestions, newest first. */
    val hiddenSongs: List<HiddenSong> = emptyList(),
    /** "Don't play [artist]": their songs kept out of suggestions, newest first. */
    val hiddenArtists: List<HiddenArtist> = emptyList(),
    /** Likes made with sync on that YouTube Music hasn't taken yet, newest first. */
    val pendingLikes: List<PendingLike> = emptyList(),
)

/**
 * Liked songs and playlists made in the app, kept on the device. With liked
 * songs synced (see [setSyncLikes]), a like lives on YouTube Music instead:
 * queued here until the account takes it, shown merged with the account's own
 * Liked Music. A playlist can also be linked to a copy on YouTube Music that
 * every change here is passed on to (see [PlaylistSync]).
 */
public object LibraryStore {
    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val doc = MutableStateFlow(LibraryDocument())

    private val _liked = MutableStateFlow<List<SongRef>>(emptyList())
    /** Newest like first. */
    public val liked: StateFlow<List<SongRef>> = _liked.asStateFlow()

    private val _pendingLikes = MutableStateFlow<List<PendingLike>>(emptyList())
    /** Likes and unlikes YouTube Music hasn't taken yet, newest first. */
    public val pendingLikes: StateFlow<List<PendingLike>> = _pendingLikes.asStateFlow()

    private val _localLiked = MutableStateFlow<List<SongRef>>(emptyList())
    /** The copies kept on this phone, before any sync merge is applied on top. */
    public val localLiked: StateFlow<List<SongRef>> = _localLiked.asStateFlow()

    private val _localLikedSongs = MutableStateFlow<List<Song>>(emptyList())
    /** The songs Liked Music's Local tab shows: this phone's copies plus likes not pushed yet. */
    public val localLikedSongs: StateFlow<List<Song>> = _localLikedSongs.asStateFlow()

    private val _playlists = MutableStateFlow<List<LocalPlaylist>>(emptyList())
    public val playlists: StateFlow<List<LocalPlaylist>> = _playlists.asStateFlow()

    private val _savedLists = MutableStateFlow<List<SavedList>>(emptyList())
    /** Albums and playlists saved with their heart, newest first. */
    public val savedLists: StateFlow<List<SavedList>> = _savedLists.asStateFlow()

    private val _disliked = MutableStateFlow<Set<String>>(emptySet())
    /** The videoIds marked "Dislike". */
    public val disliked: StateFlow<Set<String>> = _disliked.asStateFlow()

    private val _hidden = MutableStateFlow(HiddenList.EMPTY)
    /** Songs and artists kept out of autoplay, radio, smart shuffle and Home's picks. */
    public val hidden: StateFlow<HiddenList> = _hidden.asStateFlow()

    /** Keeps [song] out of suggestions; undone with [unhideSong]. */
    public fun hideSong(song: Song): HiddenSong {
        val entry = HiddenSong(song.videoId, song.title, song.artist, song.thumbnailUrl, System.currentTimeMillis())
        update { d -> d.copy(hiddenSongs = listOf(entry) + d.hiddenSongs.filterNot { it.videoId == song.videoId }) }
        return entry
    }

    public fun unhideSong(videoId: String): Unit = update { d -> d.copy(hiddenSongs = d.hiddenSongs.filterNot { it.videoId == videoId }) }

    /**
     * Keeps every song by [song]'s first credited artist out of suggestions;
     * null when the song names no artist. Undone with [unhideArtist].
     */
    public fun hideArtist(song: Song): HiddenArtist? {
        val name = HiddenList.mainArtist(song.artist).takeIf { it.isNotBlank() } ?: return null
        val entry = HiddenArtist(name, song.artistId, System.currentTimeMillis())
        update { d -> d.copy(hiddenArtists = listOf(entry) + d.hiddenArtists.filterNot { it.key == entry.key }) }
        return entry
    }

    public fun unhideArtist(key: String): Unit = update { d -> d.copy(hiddenArtists = d.hiddenArtists.filterNot { it.key == key }) }

    public fun isSaved(browseId: String): Boolean = _savedLists.value.any { it.browseId == browseId }

    /** Saves [list] to the library, or with [saved] false takes it out. */
    public fun setSaved(list: SavedList, saved: Boolean): Unit = update { d ->
        val rest = d.savedLists.filterNot { it.browseId == list.browseId }
        d.copy(savedLists = if (saved) listOf(list.copy(savedAt = System.currentTimeMillis())) + rest else rest)
    }

    private var saved: com.grayguava.legato.base.SavedFile? = null

    private var coverDir: File? = null

    @OptIn(FlowPreview::class)
    public fun init(context: Context) {
        val f = com.grayguava.legato.base.SavedFile(File(context.filesDir, "library.json"), "LibraryStore").also { saved = it }
        coverDir = File(context.filesDir, "playlist-covers").apply { mkdirs() }
        // A library that won't read is kept aside, never saved over with an empty one.
        publish(f.read(LibraryDocument()) { json.decodeFromString(LibraryDocument.serializer(), it) })
        scope.launch {
            doc.drop(1).onEach { f.dirty = true }.debounce(800).collect { d ->
                runCatching { f.write(json.encodeToString(LibraryDocument.serializer(), d)) }
                    .onFailure { Log.w("LibraryStore", "Couldn't save the library", it) }
            }
        }
        startSyncCollectors()
    }

    private var syncCollectorsStarted = false

    /**
     * Keeps the liked list in step with the sync setting, the account and the
     * cached Liked Music collection: the setting migrating local copies, a
     * sign-in adopting any guest pending likes and flushing them, and a fresh
     * collection snapshot refreshing what sync-on shows.
     */
    private fun startSyncCollectors() {
        if (syncCollectorsStarted) return
        syncCollectorsStarted = true
        scope.launch {
            AppSettings.library.map { it.syncLikes }.distinctUntilChanged().collect { applySyncLikes(it) }
        }
        scope.launch {
            LibraryCache.collectionUpdates.drop(1).collect {
                confirmPendingLikes()
                publish(doc.value)
                flushPendingLikes()
            }
        }
        scope.launch {
            AccountStore.account.collect {
                if (AccountStore.signedIn.value) {
                    val owner = LibraryCache.owner()
                    if (doc.value.pendingLikes.any { it.account.isEmpty() || it.account == "guest" }) {
                        update { d ->
                            d.copy(pendingLikes = d.pendingLikes.map {
                                if (it.account.isEmpty() || it.account == "guest") it.copy(account = owner) else it
                            })
                        }
                    } else {
                        publish(doc.value)
                    }
                    if (AppSettings.library.value.syncLikes) reconcileSyncLikes()
                } else {
                    publish(doc.value)
                }
            }
        }
    }

    private var appliedSyncLikes: Boolean? = null

    /**
     * Turns liked-song sync on or off. On moves the phone's copies into the
     * pending queue for YouTube Music; off keeps whatever YouTube Music
     * hasn't taken yet on this phone. Neither list is filled from the other:
     * the Local tab is this phone's likes, the YouTube Music tab the account's.
     */
    public fun setSyncLikes(on: Boolean) {
        AppSettings.updateLibrary { it.copy(syncLikes = on) }
        applySyncLikes(on)
    }

    private fun applySyncLikes(on: Boolean) {
        if (appliedSyncLikes == on) return
        appliedSyncLikes = on
        if (on) reconcileSyncLikes() else materialiseLocalLikes()
    }

    private fun reconcileSyncLikes() {
        if (!AppSettings.library.value.syncLikes) return
        val owner = LibraryCache.owner()
        val movable = doc.value.liked.filter { !it.videoId.startsWith("local:") }
        if (movable.isNotEmpty()) {
            update { d ->
                val have = d.pendingLikes.mapTo(HashSet()) { it.ref.videoId }
                val added = d.liked.filter { !it.videoId.startsWith("local:") && it.videoId !in have }
                    .map { PendingLike(it, true, owner) }
                d.copy(
                    liked = d.liked.filter { it.videoId.startsWith("local:") },
                    pendingLikes = added + d.pendingLikes,
                )
            }
        }
        // The read that populates the account's list comes after the pushes,
        // so an early answer can't overwrite what they just added.
        flushPendingLikes(refresh = true)
    }

    private fun materialiseLocalLikes() {
        update { d ->
            // The phone keeps what YouTube Music hasn't taken yet; the
            // account's own likes stay the account's, for its own tab.
            // Unlikes stay queued as tombstones: the account still has these
            // songs liked, and the lists here must not show them.
            d.copy(
                liked = mergeLiked(d.pendingLikes, d.liked, d.disliked),
                pendingLikes = d.pendingLikes.filter { !it.liked },
            )
        }
    }

    private var flushingLikes = false

    /**
     * Pushes every queued like or unlike for the signed-in account to YouTube
     * Music. With [refresh], also reads the account's Liked Music back when
     * nothing needed pushing, so a fresh sign-in has its list.
     */
    public fun flushPendingLikes(refresh: Boolean = false) {
        if (!AppSettings.library.value.syncLikes || !AccountStore.signedIn.value) return
        val owner = LibraryCache.owner()
        synchronized(this) {
            if (flushingLikes) return
            flushingLikes = true
        }
        scope.launch {
            try {
                var pushedAny = false
                val entries = doc.value.pendingLikes.filter {
                    !it.pushed && (it.account.isEmpty() || it.account == "guest" || it.account == owner)
                }
                for (entry in entries) {
                    val ok = runCatching {
                        Youtube.innertube.rate(entry.ref.videoId, if (entry.liked) LikeStatus.LIKE else LikeStatus.INDIFFERENT)
                    }.isSuccess
                    if (ok) {
                        pushedAny = true
                        // Kept until the account's list agrees, so the change
                        // shows where it belongs the whole time (see
                        // [confirmPendingLikes]).
                        update { d ->
                            d.copy(pendingLikes = d.pendingLikes.map {
                                if (it.ref.videoId == entry.ref.videoId && it.liked == entry.liked) it.copy(pushed = true) else it
                            })
                        }
                    }
                }
                if (pushedAny) {
                    // Read the account's list back until it agrees with what
                    // was just pushed; a read that landed too early simply
                    // leaves the change waiting for the next one.
                    var waiting = true
                    for (attempt in 0 until 3) {
                        runCatching { MusicRepository.collection(LIKED_MUSIC_ID) }
                        confirmPendingLikes()
                        waiting = doc.value.pendingLikes.any {
                            it.pushed && (it.account.isEmpty() || it.account == "guest" || it.account == owner)
                        }
                        if (!waiting) break
                        if (attempt < 2) kotlinx.coroutines.delay(1_500)
                    }
                } else if (refresh) {
                    runCatching { MusicRepository.collection(LIKED_MUSIC_ID) }
                }
            } finally {
                synchronized(this) { flushingLikes = false }
            }
        }
    }

    /**
     * Drops queued changes the account's Liked Music now agrees with: a like
     * once the list has the song, an unlike once it doesn't. A list read
     * before a change landed simply doesn't confirm it, so a late answer can
     * never bring an unliked song back or lose a like.
     */
    internal fun confirmPendingLikes() {
        if (!AppSettings.library.value.syncLikes) return
        val owner = LibraryCache.owner()
        val collection = LibraryCache.collection(LIKED_MUSIC_ID) ?: return
        val there = collection.songs.mapTo(HashSet()) { it.videoId }
        val confirmed = doc.value.pendingLikes.filter {
            it.pushed && (it.account.isEmpty() || it.account == "guest" || it.account == owner) &&
                it.liked == (it.ref.videoId in there)
        }
        if (confirmed.isEmpty()) return
        update { d -> d.copy(pendingLikes = d.pendingLikes - confirmed.toSet()) }
    }

    /** Saves at once a change still waiting for its save: the app is leaving the screen or closing. */
    public fun flush() { saved?.flushIfDirty { json.encodeToString(LibraryDocument.serializer(), doc.value) } }

    private fun publish(d: LibraryDocument) {
        doc.value = d
        val likedNow = effectiveLiked(d)
        _liked.value = likedNow
        _playlists.value = d.playlists
        _savedLists.value = d.savedLists
        _hidden.value = HiddenList(d.hiddenSongs, d.hiddenArtists)
        _disliked.value = d.disliked
        _pendingLikes.value = d.pendingLikes
        _localLiked.value = d.liked
        _localLikedSongs.value = localLikedSongs(d)
        LibraryArtwork.keep(likedNow.map { it.thumbnailUrl } + d.playlists.flatMap { p -> p.songs.map { it.thumbnailUrl } })
    }

    /**
     * The liked list as shown: this phone's own copies normally; with sync on,
     * the not-yet-pushed likes first, then local-file likes (which can never
     * go to YouTube Music), then YouTube Music's Liked Music — one entry per
     * song, pending unlikes and dislikes winning over the rest.
     */
    private fun effectiveLiked(d: LibraryDocument): List<SongRef> {
        if (!AppSettings.library.value.syncLikes) return d.liked
        val owner = LibraryCache.owner()
        val pending = d.pendingLikes.filter { it.account.isEmpty() || it.account == "guest" || it.account == owner }
        val base = d.liked.filter { it.videoId.startsWith("local:") } +
            LibraryCache.collection(LIKED_MUSIC_ID)?.songs.orEmpty().map { SongRef.of(it) }
        return mergeLiked(pending, base, d.disliked)
    }

    /**
     * Pending likes first, then [base], less anything unliked or disliked, one
     * entry per song. Used by both the list the app shows and the Local tab.
     */
    private fun mergeLiked(pending: List<PendingLike>, base: List<SongRef>, disliked: Set<String>): List<SongRef> {
        val unliked = pending.filter { !it.liked }.mapTo(HashSet()) { it.ref.videoId }
        val merged = mutableListOf<SongRef>()
        val seen = HashSet<String>()
        fun add(ref: SongRef) {
            if (ref.videoId !in unliked && ref.videoId !in disliked && seen.add(ref.videoId)) merged += ref
        }
        pending.filter { it.liked }.forEach { add(it.ref) }
        base.forEach { add(it) }
        return merged
    }

    private fun localLikedSongs(d: LibraryDocument): List<Song> {
        val owner = LibraryCache.owner()
        val pending = d.pendingLikes.filter { it.account.isEmpty() || it.account == "guest" || it.account == owner }
        return mergeLiked(pending, d.liked, d.disliked).map { it.toSong() }
    }

    // Locked: the playlist sync writes back from its own thread.
    @Synchronized
    private fun update(t: (LibraryDocument) -> LibraryDocument) = publish(t(doc.value))

    public fun isLiked(videoId: String): Boolean = _liked.value.any { it.videoId == videoId }

    public fun isDisliked(videoId: String): Boolean = videoId in doc.value.disliked

    /**
     * Marks [song] as one not to hear again: it's taken out of Liked, kept out
     * of autoplay from now on, and rated down on YouTube Music when signed in.
     */
    public fun dislike(song: Song) {
        val syncing = AppSettings.library.value.syncLikes && !song.videoId.startsWith("local:")
        update { d -> d.copy(liked = d.liked.filterNot { it.videoId == song.videoId }, disliked = d.disliked + song.videoId) }
        if (AccountStore.signedIn.value && !song.videoId.startsWith("local:")) {
            scope.launch {
                val ok = runCatching { Youtube.innertube.rate(song.videoId, LikeStatus.DISLIKE) }
                    .onFailure { Log.w("LibraryStore", "Couldn't rate ${song.videoId} down on YouTube Music", it) }
                    .isSuccess
                if (ok) {
                    update { d -> d.copy(pendingLikes = d.pendingLikes.filterNot { it.ref.videoId == song.videoId }) }
                    runCatching { MusicRepository.collection(LIKED_MUSIC_ID) }
                } else if (syncing) {
                    enqueuePending(song, false)
                }
            }
        } else if (syncing) {
            enqueuePending(song, false)
        }
    }

    private fun enqueuePending(song: Song, liked: Boolean) {
        val entry = PendingLike(SongRef.of(song), liked, LibraryCache.owner())
        update { d ->
            d.copy(pendingLikes = listOf(entry) + d.pendingLikes.filterNot { it.ref.videoId == song.videoId })
        }
    }

    /**
     * Likes or unlikes [song]. With sync on, a YouTube Music song is queued
     * for YouTube Music and kept out of the local copies; otherwise (and for
     * local files either way) the copy on this phone is the like. Either way
     * the desired state is queued, so an unlike is remembered against the
     * account's list even while sync is off.
     */
    public fun setLiked(song: Song, liked: Boolean) {
        val syncing = AppSettings.library.value.syncLikes && !song.videoId.startsWith("local:")
        if (!song.videoId.startsWith("local:")) enqueuePending(song, liked)
        if (syncing) {
            update { d ->
                d.copy(
                    liked = d.liked.filterNot { it.videoId == song.videoId },
                    disliked = if (liked) d.disliked - song.videoId else d.disliked,
                )
            }
            flushPendingLikes()
            return
        }
        update { d ->
            val rest = d.liked.filterNot { it.videoId == song.videoId }
            d.copy(liked = if (liked) listOf(SongRef.of(song)) + rest else rest, disliked = if (liked) d.disliked - song.videoId else d.disliked)
        }
    }

    // Every change to a playlist below is made here at once and, for one kept
    // in step with YouTube Music, queued to be made there too (see
    // [PlaylistSync]). Each is one locked step, change and queueing both, so
    // the sync never sees a change it wasn't also handed, or the reverse.

    /**
     * A new playlist; with [privacy], also made on YouTube Music with that
     * privacy and kept in step with it from then on.
     */
    @Synchronized
    public fun createPlaylist(name: String, first: Song? = null, privacy: PlaylistPrivacy? = null): String {
        val id = UUID.randomUUID().toString()
        val p = LocalPlaylist(id, name.trim().ifEmpty { "New playlist" }, listOfNotNull(first?.let(SongRef::of)), privacy = privacy)
        update { it.copy(playlists = listOf(p) + it.playlists) }
        if (privacy != null) PlaylistSync.enqueue(PlaylistEdit(PlaylistEdit.Kind.CREATE, id))
        return id
    }

    /** Makes a YouTube Music copy of a playlist that so far lived only here, songs and all, and links the two. */
    @Synchronized
    public fun saveToAccount(id: String, privacy: PlaylistPrivacy) {
        if (playlist(id)?.synced != false) return
        editPlaylist(id) { it.copy(privacy = privacy) }
        PlaylistSync.enqueue(PlaylistEdit(PlaylistEdit.Kind.CREATE, id))
    }

    /** The downloaded cover file for [id]'s playlist, when one is kept on the phone. */
    public fun playlistCoverFile(id: String): File? =
        playlist(id)?.coverFile?.let { name -> coverDir?.let { File(it, name) } }?.takeIf { it.isFile }

    /**
     * Saves [bytes] as [id]'s downloaded cover and points the playlist at it.
     * Blocking file work; call off the main thread. The file lives until the
     * playlist is deleted.
     */
    @Synchronized
    public fun savePlaylistCover(id: String, bytes: ByteArray): Boolean {
        val dir = coverDir ?: return false
        val name = "$id.jpg"
        return runCatching {
            File(dir, name).writeBytes(bytes)
            editPlaylist(id) { it.copy(coverFile = name) }
            true
        }.getOrDefault(false)
    }

    /** Adds [songs] in order, skipping any already there; one write for the lot. */
    @Synchronized
    public fun addAllToPlaylist(id: String, songs: List<Song>) {
        var added = emptyList<SongRef>()
        editPlaylist(id) { p ->
            val have = p.songs.mapTo(HashSet()) { it.videoId }
            added = songs.filter { have.add(it.videoId) }.map(SongRef::of)
            p.copy(songs = p.songs + added)
        }
        mirror(id) { remote -> PlaylistEdit(PlaylistEdit.Kind.ADD, id, remote, videoIds = added.map { it.videoId }.filter(::isYouTubeId)) }
    }

    public fun addToPlaylist(id: String, song: Song): Unit = addAllToPlaylist(id, listOf(song))

    @Synchronized
    public fun removeFromPlaylist(id: String, index: Int) {
        val gone = playlist(id)?.songs?.getOrNull(index) ?: return
        editPlaylist(id) { p -> p.copy(songs = p.songs.filterIndexed { i, _ -> i != index }) }
        if (!isYouTubeId(gone.videoId)) return
        mirror(id) { remote -> PlaylistEdit(PlaylistEdit.Kind.REMOVE, id, remote, videoIds = listOf(gone.videoId), setVideoId = gone.setVideoId) }
    }

    /** A song just taken out of a playlist, which [undoRemove] can put back where it was. */
    public class Removed internal constructor(public val playlistId: String, public val index: Int, public val song: SongRef, internal val token: Long)

    /** How long a removal waits before it reaches YouTube Music, so Undo can call it off there. */
    public const val UNDO_MS: Long = 8_000L
    private var removals = 0L
    private val waiting = HashMap<Long, kotlinx.coroutines.Job>()

    /**
     * Takes the song at [index] out of playlist [id] here at once, and on
     * YouTube Music only once [UNDO_MS] has passed without [undoRemove].
     */
    @Synchronized
    public fun removeUndoably(id: String, index: Int): Removed? {
        val gone = playlist(id)?.songs?.getOrNull(index) ?: return null
        editPlaylist(id) { p -> p.copy(songs = p.songs.filterIndexed { i, _ -> i != index }) }
        val removed = Removed(id, index, gone, ++removals)
        if (isYouTubeId(gone.videoId)) {
            waiting[removed.token] = scope.launch {
                kotlinx.coroutines.delay(UNDO_MS)
                synchronized(this@LibraryStore) {
                    if (waiting.remove(removed.token) == null) return@launch
                    mirror(id) { remote -> PlaylistEdit(PlaylistEdit.Kind.REMOVE, id, remote, videoIds = listOf(gone.videoId), setVideoId = gone.setVideoId) }
                }
            }
        }
        return removed
    }

    /** Puts [removed] back at its place. Called late, the removal already reached YouTube Music, so it's added there again. */
    @Synchronized
    public fun undoRemove(removed: Removed) {
        val p = playlist(removed.playlistId) ?: return
        val at = removed.index.coerceIn(0, p.songs.size)
        val songs = p.songs.toMutableList().apply { add(at, removed.song) }
        editPlaylist(removed.playlistId) { it.copy(songs = songs) }
        val held = waiting.remove(removed.token)
        held?.cancel()
        if (held != null || !isYouTubeId(removed.song.videoId)) return
        val id = removed.playlistId
        mirror(id) { remote -> PlaylistEdit(PlaylistEdit.Kind.ADD, id, remote, videoIds = listOf(removed.song.videoId)) }
        val before = songs.drop(at + 1).firstOrNull { isYouTubeId(it.videoId) }?.videoId ?: return
        mirror(id) { remote -> PlaylistEdit(PlaylistEdit.Kind.MOVE, id, remote, videoIds = listOf(removed.song.videoId), before = before) }
    }

    @Synchronized
    public fun movePlaylistItem(id: String, from: Int, to: Int) {
        val p = playlist(id) ?: return
        if (from !in p.songs.indices || to !in p.songs.indices || from == to) return
        val songs = p.songs.toMutableList().apply { add(to, removeAt(from)) }
        editPlaylist(id) { it.copy(songs = songs) }
        val moved = songs[to].videoId
        if (!isYouTubeId(moved)) return
        // A file on this phone isn't on YouTube Music, so it can't be the one to sit before.
        val before = songs.drop(to + 1).firstOrNull { isYouTubeId(it.videoId) }?.videoId
        mirror(id) { remote -> PlaylistEdit(PlaylistEdit.Kind.MOVE, id, remote, videoIds = listOf(moved), before = before) }
    }

    @Synchronized
    public fun renamePlaylist(id: String, name: String) {
        val old = playlist(id)?.name ?: return
        val new = name.trim().ifEmpty { old }
        if (new == old) return
        editPlaylist(id) { it.copy(name = new) }
        mirror(id) { remote -> PlaylistEdit(PlaylistEdit.Kind.RENAME, id, remote, name = new) }
    }

    /** Who can see a linked playlist's copy on YouTube Music. */
    @Synchronized
    public fun setPlaylistPrivacy(id: String, privacy: PlaylistPrivacy) {
        val p = playlist(id)?.takeIf { it.synced } ?: return
        if (p.privacy == privacy) return
        editPlaylist(id) { it.copy(privacy = privacy) }
        mirror(id) { remote -> PlaylistEdit(PlaylistEdit.Kind.PRIVACY, id, remote, privacy = privacy) }
    }

    /**
     * Deletes the playlist here; with [alsoOnAccount], its copy on YouTube
     * Music too. A copy not made yet is never made.
     */
    @Synchronized
    public fun deletePlaylist(id: String, alsoOnAccount: Boolean = false) {
        val p = playlist(id)
        update { d -> d.copy(playlists = d.playlists.filterNot { it.id == id }) }
        p?.coverFile?.let { name -> coverDir?.let { File(it, name) }?.delete() }
        if (p != null && p.synced && (alsoOnAccount || p.remoteId == null)) {
            PlaylistSync.enqueue(PlaylistEdit(PlaylistEdit.Kind.DELETE, id, p.remoteId))
        }
    }

    public fun playlist(id: String): LocalPlaylist? = _playlists.value.firstOrNull { it.id == id }

    private fun editPlaylist(id: String, t: (LocalPlaylist) -> LocalPlaylist) = update { d ->
        d.copy(playlists = d.playlists.map { if (it.id == id) t(it) else it })
    }

    /** Queues the edit [make] builds, when playlist [id] is kept in step with YouTube Music. */
    private fun mirror(id: String, make: (remoteId: String?) -> PlaylistEdit) {
        val p = playlist(id)?.takeIf { it.synced } ?: return
        PlaylistSync.enqueue(make(p.remoteId))
    }

    // ---- Written back by [PlaylistSync] --------------------------------------

    /** Records that playlist [id]'s copy on YouTube Music is [remoteId], made in [account]. */
    @Synchronized
    internal fun link(id: String, remoteId: String, account: String?) = editPlaylist(id) { it.copy(remoteId = remoteId, account = account) }

    /**
     * Signed in as [account]: playlists linked in another account go back to
     * living only on this phone (see [PlaylistMerge.forOtherAccount]), and
     * links made before accounts were recorded are taken to be this one's.
     * Returns the ids of the playlists that lost their link.
     */
    @Synchronized
    internal fun keepLinksFor(account: String): Set<String> {
        val dropped = HashSet<String>()
        update { d ->
            d.copy(playlists = d.playlists.map { p ->
                when {
                    !p.synced -> p
                    PlaylistMerge.forOtherAccount(p, account) -> {
                        dropped += p.id
                        p.copy(remoteId = null, privacy = null, account = null, songs = p.songs.map { it.copy(setVideoId = null) })
                    }
                    p.account == null -> p.copy(account = account)
                    else -> p
                }
            })
        }
        return dropped
    }

    /** Takes back a copy that couldn't be made, so "Save to YouTube Music" is offered again. */
    @Synchronized
    internal fun unlink(id: String) = editPlaylist(id) { if (it.remoteId == null) it.copy(privacy = null) else it }

    /** Keeps the set-video-ids YouTube Music gave the entries of playlist [id], by video id. */
    @Synchronized
    internal fun rememberEntries(id: String, setVideoIds: Map<String, String>) {
        if (setVideoIds.isEmpty()) return
        val p = playlist(id) ?: return
        if (p.songs.none { s -> setVideoIds[s.videoId]?.let { it != s.setVideoId } == true }) return
        editPlaylist(id) { pl -> pl.copy(songs = pl.songs.map { s -> setVideoIds[s.videoId]?.let { s.copy(setVideoId = it) } ?: s }) }
    }

    /**
     * Folds what YouTube Music has into linked playlist [id] (see
     * [PlaylistMerge.pull]); not while changes made here are still on their
     * way, since YouTube Music is behind until they land.
     */
    @Synchronized
    internal fun applyRemote(id: String, remote: com.grayguava.legato.library.RemotePlaylist) {
        if (PlaylistSync.isWaiting(id)) return
        val p = playlist(id)?.takeIf { it.remoteId != null } ?: return
        val merged = PlaylistMerge.pull(p, remote)
        if (merged != p) editPlaylist(id) { merged }
    }

    public fun exportJson(): JsonElement = json.encodeToJsonElement(LibraryDocument.serializer(), doc.value)

    public fun importJson(element: JsonElement): Unit = publish(json.decodeFromJsonElement(LibraryDocument.serializer(), element))
}
