package com.grayguava.legato.library

import android.content.Context
import com.grayguava.legato.library.Collection
import com.grayguava.legato.library.account.AccountStore
import com.grayguava.legato.source.innertube.InnertubeParser
import com.grayguava.legato.base.model.LIKED_MUSIC_ID
import com.grayguava.legato.base.model.ShelfItem
import com.grayguava.legato.base.model.isLikedMusic
import java.io.File
import java.security.MessageDigest
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/** Private, account-scoped snapshots; music files are still managed by Downloads. */
public object LibraryCache {
    private val json = Json { ignoreUnknownKeys = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private var root: File? = null
    private val _playlists = MutableStateFlow<List<ShelfItem>>(emptyList())
    public val playlists: StateFlow<List<ShelfItem>> = _playlists.asStateFlow()
    private val _collectionUpdates = MutableStateFlow(0L)
    /** Bumped whenever a collection snapshot is saved, so listeners can re-read it. */
    public val collectionUpdates: StateFlow<Long> = _collectionUpdates.asStateFlow()
    private val _likedArt = MutableStateFlow<String?>(null)
    /**
     * The artwork Liked Music shows, kept on the device rather than the account,
     * so signing out never swaps its cover and an empty list keeps it too.
     */
    public val likedArt: StateFlow<String?> = _likedArt.asStateFlow()
    private val _owned = MutableStateFlow<Map<String, Boolean>>(emptyMap())

    /**
     * Whether the account made each of its library's playlists, by browse
     * id, for those whose page has been read. The library list itself can't
     * say; see [com.grayguava.legato.source.innertube.InnertubeParser.parsePlaylistOwned].
     */
    public val owned: StateFlow<Map<String, Boolean>> = _owned.asStateFlow()
    public fun owner(): String = AccountStore.account.value?.email?.takeIf { it.isNotBlank() }
        ?.let(::hash) ?: if (AccountStore.signedIn.value) "unidentified" else "guest"

    public fun init(context: Context) {
        root = File(context.filesDir, "library-cache").apply { mkdirs() }
        root?.let { dir ->
            _likedArt.value = runCatching { File(dir, LIKED_ART).readText().takeIf { it.isNotBlank() } }.getOrNull()
        }
        scope.launch {
            AccountStore.account.collectLatest {
                _playlists.value = emptyList()
                _owned.value = emptyMap()
                val key = owner()
                // Before this device kept its own copy, the cover lived in the
                // account's cache: carry it over once so the page never falls back.
                if (_likedArt.value == null) {
                    collection(LIKED_MUSIC_ID, key)?.thumbnailUrl?.let(::rememberLikedArt)
                }
                val saved = runCatching {
                    json.decodeFromString(ListSerializer(ShelfItem.serializer()), file(key, "index").readText())
                }.getOrDefault(emptyList())
                val owned = runCatching {
                    json.decodeFromString(OWNED, file(key, "owned").readText())
                }.getOrDefault(emptyMap())
                if (owner() == key) {
                    _playlists.value = saved
                    _owned.value = owned
                }
            }
        }
    }

    public fun collection(id: String, owner: String = owner()): Collection? = runCatching {
        if (owner == "unidentified") return null
        json.decodeFromString(Collection.serializer(), file(owner, id).readText())
    }.getOrNull()

    public fun fresh(id: String, owner: String): Boolean = runCatching {
        val f = file(owner, id)
        f.isFile && System.currentTimeMillis() - f.lastModified() < 6 * 60 * 60 * 1000L
    }.getOrDefault(false)

    @Synchronized
    public fun save(collection: Collection, owner: String) {
        if (this.owner() != owner || owner == "unidentified") return
        if (collection.browseId == LIKED_MUSIC_ID) collection.thumbnailUrl?.let(::rememberLikedArt)
        write(file(owner, collection.browseId), json.encodeToString(Collection.serializer(), collection))
        _collectionUpdates.value += 1
        LibraryArtwork.keep(listOf(collection.thumbnailUrl) + collection.songs.map { it.thumbnailUrl })
        val isOwn = collection.owned
        if (isOwn != null && InnertubeParser.isEditablePlaylist(collection.browseId) && _owned.value[collection.browseId] != isOwn) {
            val owned = _owned.value + (collection.browseId to isOwn)
            _owned.value = owned
            write(file(owner, "owned"), json.encodeToString(OWNED, owned))
        }
    }

    private val OWNED = MapSerializer(String.serializer(), Boolean.serializer())

    @Synchronized
    public fun savePlaylists(items: List<ShelfItem>, owner: String) {
        if (this.owner() != owner) return
        if (owner != "unidentified") write(file(owner, "index"), json.encodeToString(ListSerializer(ShelfItem.serializer()), items))
        _playlists.value = items
        // The Library row carries Liked Music's cover too, so the device keeps
        // it even when the page itself is never opened.
        offerLikedArt(items.firstOrNull { isLikedMusic(it.browseId) }?.thumbnailUrl)
        LibraryArtwork.keep(items.map { it.thumbnailUrl })
    }

    /** Keeps [url] as Liked Music's cover, for the card and the page to read back. */
    public fun offerLikedArt(url: String?) {
        if (!url.isNullOrBlank()) rememberLikedArt(url)
    }

    private fun rememberLikedArt(url: String) {
        if (_likedArt.value == url) return
        _likedArt.value = url
        root?.let { write(File(it, LIKED_ART), url) }
    }

    private const val LIKED_ART = "liked-art"

    private fun file(owner: String, id: String) = File(root ?: error("Library cache not initialized"), "$owner-${hash(id)}.json")
    private fun write(file: File, value: String) {
        runCatching {
            val tmp = File(file.path + ".tmp")
            tmp.writeText(value)
            check(tmp.renameTo(file))
        }
    }
    private fun hash(text: String) = MessageDigest.getInstance("SHA-256").digest(text.toByteArray()).joinToString("") { "%02x".format(it) }
}
