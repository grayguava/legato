package com.grayguava.legato.source.covers

import android.content.ContentResolver
import android.content.Context
import androidx.core.net.toUri
import com.grayguava.legato.base.DebugLog
import com.grayguava.legato.base.model.Song
import com.grayguava.legato.base.model.durationMillis
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.settings.AnimatedCoverSource
import com.grayguava.legato.settings.CoverSource
import com.grayguava.legato.settings.animatedSourcegatoId
import com.grayguava.legato.settings.sourcegatoId
import com.grayguava.legato.source.BuildConfig
import com.grayguava.legato.source.sourcegatoHttp
import com.grayguava.sourcegato.api.SourceLogger
import com.grayguava.sourcegato.api.artwork.ArtistArt
import com.grayguava.sourcegato.api.artwork.AnimatedCover
import com.grayguava.sourcegato.api.artwork.AnimatedCoverConfig
import com.grayguava.sourcegato.api.artwork.ArtworkConfig
import com.grayguava.sourcegato.api.artwork.SourceToggle
import com.grayguava.sourcegato.artwork.AnimatedCovers
import com.grayguava.sourcegato.artwork.providers.AppleCover
import com.grayguava.sourcegato.artwork.providers.AppleWebToken
import com.grayguava.sourcegato.artwork.CoverService
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.builtins.MapSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

/**
 * Sharp album covers for the playing song, from the catalogues the listener
 * has switched on and in their order (Apple's masters up to 3000px, Deezer's
 * and the Cover Art Archive's up to 1200px, YouTube Music's own).
 *
 * The matching, ordering and per-source disk cache are sourcegato's
 * [CoverService]; this object is Legato's side of it — the settings order
 * mapped onto sourcegato ids as a live config, the on-disk cache file with
 * its keys carried over from the in-app implementation, and the local-file
 * guard a catalogue service cannot know about.
 */
public object AlbumCovers {
    /** The community canvas index animated covers can come from (code-declared, not a setting). */
    private const val COMMUNITY_CANVAS_MANIFEST = "https://vivimusicanvas.mkmdevilmi.workers.dev/canvas.json"

    private const val LOCAL_ART = "content://media/external/audio/albumart"
    private const val SEP = "\u0001"

    private val json = Json { ignoreUnknownKeys = true }
    private var file: File? = null
    private var animatedFile: File? = null

    /** One strict iTunes match shared by the still and animated Apple asks, so it runs once per song. */
    private val sharedAppleCover by lazy { AppleCover(sourcegatoHttp) }
    private val sharedAppleToken by lazy { AppleWebToken(sourcegatoHttp) }
    /** Only for opening local files' album art; a resolver rather than a Context. */
    private var resolver: ContentResolver? = null

    private val logger = object : SourceLogger {
        override fun d(tag: String, message: String) = DebugLog.d(tag, message)
        override fun w(tag: String, message: String, throwable: Throwable?) {
            if (throwable != null) DebugLog.w(tag, message, throwable)
            else DebugLog.w(tag, message)
        }
        override fun e(tag: String, message: String, throwable: Throwable?) {
            if (throwable != null) DebugLog.e(tag, message, throwable)
            else DebugLog.e(tag, message)
        }
    }

    @Volatile private var service: CoverService? = null
    @Volatile private var animatedService: AnimatedCovers? = null
    private val serviceLock = Any()

    public fun init(context: Context) {
        resolver = context.applicationContext.contentResolver
        // Earlier files held a single answer per song from a fixed order of catalogues, with
        // covers from compilations the song is also on; every answer is looked up again.
        File(context.filesDir, "album-covers.json").delete()
        File(context.filesDir, "album-covers-v2.json").delete()
        File(context.filesDir, "album-covers-v3.json").delete()
        val f = File(context.filesDir, "cover-cache-v1.json")
        file = f
        animatedFile = File(context.filesDir, "animated-cover-cache-v1.json")
        rewriteCacheKeys(f)
    }

    /**
     * Saved answers were keyed by [CoverSource] enum name; sourcegato keys by
     * stable id. Rename the suffixes in place so existing answers survive.
     */
    private fun rewriteCacheKeys(f: File) {
        if (!f.exists()) return
        runCatching {
            val old = json.decodeFromString(MapSerializer(String.serializer(), String.serializer()), f.readText())
            val renamed = old.entries.associate { (key, value) ->
                val cut = key.lastIndexOf(SEP)
                if (cut < 0) key to value
                else key.substring(0, cut + 1) + runCatching {
                    CoverSource.valueOf(key.substring(cut + 1)).sourcegatoId
                }.getOrDefault(key.substring(cut + 1)) to value
            }
            if (renamed != old) {
                f.writeText(json.encodeToString(MapSerializer(String.serializer(), String.serializer()), renamed))
            }
        }
    }

    /**
     * The one cover service. Its config is a live lambda over the saved
     * order, so reordering cover sources in settings applies on the next
     * lookup with the cache retained. YouTube Music keeps the bundled
     * placeholder in the order: it always answers "already there", exactly
     * as the in-app marker did.
     */
    private fun service(): CoverService {
        service?.let { return it }
        return synchronized(serviceLock) {
            service ?: CoverService(
                config = {
                    ArtworkConfig(
                        sources = AppSettings.covers.value.ordered.map {
                            SourceToggle(it.source.sourcegatoId, it.enabled)
                        },
                    )
                },
                http = sourcegatoHttp,
                cacheFile = file,
                logger = logger,
                appleCover = sharedAppleCover,
                userAgent = "Legato/${BuildConfig.VERSION_NAME} ( https://github.com/grayguava/legato )",
            ).also { service = it }
        }
    }

    /**
     * Whether [song] is a track a catalogue could have a cover for: anything
     * but a radio station. A local file's album-art address is checked in
     * [coverFor] (MediaStore gives one even when the file has no art).
     */
    public fun wants(song: Song): Boolean = true

    /**
     * A previously resolved cover, ready before the player displays anything:
     * the first answer in the current order that has one.
     */
    public fun cached(song: Song): String? {
        if (!wants(song)) return null
        return service().cached(song.title, song.artist, song.albumName)?.url
    }

    /** What Apple shows at the top of an artist page, through the same service. */
    internal suspend fun artistArt(artistName: String, evidenceTitles: List<String> = emptyList()): ArtistArt? =
        service().artistArt(artistName, evidenceTitles)

    /** What is already known of an artist's header art without asking. */
    internal fun cachedArtistArt(artistName: String): ArtistArt? = service().cachedArtistArt(artistName)

    /** A local file's album art, if the phone actually has an image for it. */
    private suspend fun hasLocalArt(uri: String): Boolean = withContext(Dispatchers.IO) {
        val resolver = resolver ?: return@withContext true
        runCatching { resolver.openInputStream(uri.toUri())?.use { it.read() >= 0 } ?: false }.getOrDefault(false)
    }

    /**
     * The best cover for [song], or null when the song's own art is the
     * answer. [durationMs] is the player's exact length; sources that match
     * on the length aren't asked until it is known.
     */
    public suspend fun coverFor(song: Song, durationMs: Long = 0): String? {
        if (!wants(song) || song.artist.isBlank() || song.title.isBlank()) return null
        val thumbnail = song.thumbnailUrl
        if (thumbnail?.startsWith(LOCAL_ART) == true && hasLocalArt(thumbnail)) return null
        return service().coverFor(
            title = song.title,
            artist = song.artist,
            album = song.albumName,
            durationMs = durationMs,
        )?.url
    }

    /**
     * The looping motion cover for [song] from the switched-on animated
     * sources in their order, or null when none has one (or the master
     * switch is off). The order is a live lambda over the saved settings,
     * as with [service]. The community canvas index is declared in code
     * ([COMMUNITY_CANVAS_MANIFEST]) and answers after the bundled sources,
     * with no settings toggle of its own.
     */
    public suspend fun animated(song: Song, durationMs: Long = song.durationMillis()): AnimatedCover? {
        if (!AppSettings.animatedCovers.value.enabled) return null
        if (!wants(song)) return null
        val animated = animatedService ?: synchronized(serviceLock) {
            animatedService ?: AnimatedCovers(
                config = {
                    AnimatedCoverConfig(
                        sources = AppSettings.animatedCovers.value.ordered.map {
                            SourceToggle(it.source.animatedSourcegatoId, it.enabled)
                        },
                    )
                },
                http = sourcegatoHttp,
                cacheFile = animatedFile,
                logger = logger,
                communityManifestUrls = listOf(COMMUNITY_CANVAS_MANIFEST),
                appleToken = sharedAppleToken,
            ).also { animatedService = it }
        }
        return withContext(Dispatchers.IO) {
            animated.animatedFor(song.title, song.artist, song.albumName, durationMs)
        }
    }
}
