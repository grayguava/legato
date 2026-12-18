package com.grayguava.legato.base.model

/** A playable YouTube Music track. */
@kotlinx.serialization.Serializable
public data class Song(
    val videoId: String,
    val title: String,
    val artist: String,
    val thumbnailUrl: String?,
    val durationText: String? = null,
    /** Browse ids lifted from the row, used by the long-press actions. */
    val artistId: String? = null,
    val albumId: String? = null,
    /** Names the album page header, which [albumId] alone can't. */
    val albumName: String? = null,
    /** A music-video upload rather than the catalogue track. */
    val isVideo: Boolean = false,
    /**
     * True for a video upload and for its manually selected catalogue match.
     * The latter remains video-origin so playback policies such as AutoMix do
     * not mistake a converted video for a normal music track.
     */
    val isVideoOrigin: Boolean = isVideo,
    /**
     * This track's identity *within one playlist*, which is not its [videoId]:
     * the same song added twice is two entries with two set-video-ids, and
     * removing one of them is only expressible in those terms. Present only on
     * rows parsed from a playlist page, which is the only place a removal can
     * be asked for from.
     */
    val setVideoId: String? = null,
    /**
     * Queued by AutoPlay or by a station's own mix rather than asked for — the
     * player groups these under the AutoPlay heading and keeps them at the
     * bottom of the queue, below anything the user picked.
     */
    val fromAutoplay: Boolean = false,
    /**
     * The seed title of an explicitly started radio queue. Every item in that
     * queue carries the same value, so the player can keep naming the station
     * across skips and queue edits without holding UI-only session state.
     */
    val radioName: String? = null,
    /**
     * Explicit content or file URI for local device tracks or downloaded audio.
     */
    val localUri: String? = null,
    /** A premium rendition marker recorded by BitChord for its Downloads list. */
    val downloadFormat: String? = null,
    /**
     * Real filesystem path backing [localUri], when MediaStore exposes one.
     * Lets playback swap a content:// row for a raw file:// path on formats
     * that need it — see [com.grayguava.legato.audio.playback.toMediaItem].
     */
    val localPath: String? = null,
    /** MediaStore timestamps used only to sort device and downloaded libraries. */
    val localDateAddedSeconds: Long? = null,
    val localDateModifiedSeconds: Long? = null,
    /**
     * What a non-YouTube source says it can serve this recording at, as one of
     * `LOSSLESS`, `HIGH` or `LOW` — null for every row that didn't come from
     * one.
     *
     * Carried on the row rather than discovered at stream time because it is
     * the only thing that distinguishes two catalogues holding the same track,
     * and the choice between them has to be made *before* either is asked for
     * a URL. Without it the picker was blind: a Deezer row and a 16-bit FLAC
     * row looked identical, the FLAC lost a tie-break on artist spelling, and
     * the track played as a 128kbps MP3.
     */
    val sourceQuality: String? = null,
    /** Explicit-content state from the catalogue; null when that source does not say. */
    val isExplicit: Boolean? = null,
    /**
     * The page, collection, or feed section that put this track in the queue.
     *
     * This is deliberately separate from [albumName]: a song can belong to an
     * album while it was actually played from Search, History, a playlist, or
     * a recommendation shelf. Kept on every queue item so Now Playing can name
     * that origin after skips and after the playback service restores a queue.
     */
    val playbackSource: String? = null,
    /** Where tapping [playbackSource] should return in the app. */
    val playbackSourceType: PlaybackSourceType? = null,
    /** Browse id for an album, playlist, or other source page. */
    val playbackSourceId: String? = null,
    /**
     * Mixed into a shuffled list by smart shuffle rather than part of the
     * list: marked in the queue, offered "Keep in playlist", and taken out
     * again, if not yet played, when smart shuffle is turned off.
     */
    val smartShuffle: Boolean = false,
    /** Which part of the queue this entry is in; see [com.grayguava.legato.audio.playback.QueueTimeline]. */
    val queueTier: QueueTier = QueueTier.CONTEXT,
)

/**
 * The three parts of a queue. [CONTEXT] is the album, playlist or song that
 * was started; [USER] the songs added by hand with Play next or Add to
 * queue; [AUTOPLAY] the radio added after them so the music doesn't stop.
 */
public enum class QueueTier { CONTEXT, USER, AUTOPLAY }

/**
 * Artwork at a given pixel size.
 *
 * YouTube serves every size from one URL via a `w<n>-h<n>` hint, so the size
 * an image is fetched at is the caller's to choose, and worth choosing in both
 * directions. Up: the size YouTube advertises is far short of what a
 * full-screen player draws, and the source images run to about 1400px, so
 * asking for more is free and sharper. Down: a row thumbnail left at the
 * advertised size costs an order of magnitude more bytes than the square it
 * fills — 84kB against 7.8kB, measured on the same cover.
 *
 * Video thumbnails carry no hint and are returned unchanged.
 */
public fun Song.artworkAt(px: Int): String? = thumbnailUrl.artworkAt(px)

/**
 * [Song.durationText] in milliseconds, or 0 when the row didn't state one.
 *
 * A row's duration is a display string — YouTube sends `"3:45"`, not a
 * number — and anything that has to *reason* about the length rather than draw
 * it needs it back as a quantity. Lyrics matching is the case that forced this
 * out into the open: LRCLIB keys its exact lookup on the track's length, and
 * falls back to whichever fuzzy hit is closest to it, so a duration of zero
 * doesn't miss — it silently matches the shortest edit of the song in the
 * database and hands back timings for a different recording.
 *
 * Zero is the answer for anything that isn't a duration, including null, so a
 * caller has one thing to check rather than a nullable *and* a range.
 */
public fun Song.durationMillis(): Long = durationText.durationMillis()

/** As [Song.durationMillis], for a `M:SS` or `H:MM:SS` string on its own. */
public fun String?.durationMillis(): Long {
    val parts = this?.trim()?.takeIf { it.isNotEmpty() }?.split(":") ?: return 0L
    val numbers = parts.map { it.trim().toLongOrNull() ?: return 0L }
    val seconds = when (numbers.size) {
        2 -> numbers[0] * 60 + numbers[1]
        3 -> numbers[0] * 3_600 + numbers[1] * 60 + numbers[2]
        else -> return 0L
    }
    return (seconds * 1_000).coerceAtLeast(0L)
}

/**
 * As [Song.artworkAt], for artwork that isn't a track's. Each image host
 * writes the size its own way: YouTube Music in a `w…-h…` suffix, Apple in
 * the last path part (masters up to 3000px), Deezer as `…x…-` (up to 1200px),
 * and the Cover Art Archive as a fixed 250, 500 or 1200.
 */
public fun String?.artworkAt(px: Int): String? = this?.let { url ->
    when {
        ".mzstatic.com/" in url -> url.replace(APPLE_SIZE, "/${px.coerceAtMost(3000)}x${px.coerceAtMost(3000)}bb.jpg")
        ".dzcdn.net/" in url -> url.replace(DEEZER_SIZE, "/${px.coerceAtMost(1200)}x${px.coerceAtMost(1200)}-")
        "coverartarchive.org/" in url && !url.endsWith("-500") -> url.replace(CAA_SIZE, "/front-${if (px <= 250) 250 else if (px <= 500) 500 else 1200}")
        else -> url.replace(SIZE_HINT, "w$px-h$px")
    }
}

private val SIZE_HINT = Regex("""w\d+-h\d+""")
private val APPLE_SIZE = Regex("""/\d+x\d+[a-z]*\.(?:jpg|jpeg|png|webp)$""")
private val DEEZER_SIZE = Regex("""/\d+x\d+-""")
private val CAA_SIZE = Regex("""/front-\d+$""")

/**
 * Artwork for a list row — 52dp at most, so about 140px on a 3x screen.
 * Rounded up, and one value for every row in the app rather than one per
 * row height, so they share a cache entry instead of each fetching its own.
 */
public const val ROW_ART_PX: Int = 160

/** Artwork for a shelf card: 166dp wide, so a little under 450px at 3x. */
public const val CARD_ART_PX: Int = 480

/** Artwork for a page header, drawn near enough full width. */
public const val HEADER_ART_PX: Int = 720

/**
 * Artwork handed to the media session — the lock screen, the notification,
 * Android Auto. Generous because those surfaces draw it large and take one
 * copy: unlike a list row, nothing goes back for a better one later.
 */
public const val NOTIFICATION_ART_PX: Int = 544

/**
 * Artwork for the full player — the sleeve and the full-bleed banner both, and
 * the largest rung on the ladder.
 *
 * Named here rather than left as a private constant in the player because the
 * home-screen widget picks its own size off this ladder, and a size only one
 * surface asks for is a cache entry only that surface fills. A large widget and
 * an open player were fetching the same cover twice at two sizes, and either
 * fetch could fail on its own — so the two could disagree about whether the
 * track had artwork at all.
 *
 * 1400 is the ceiling YouTube's own masters reach: asking for more costs
 * nothing and returns the largest copy there is, so the sleeve is drawn from
 * the source at its own resolution rather than an upscale.
 */
public const val PLAYER_ART_PX: Int = 1400

/** A queue-level origin shown above Now Playing, in the style of Spotify. */
public enum class PlaybackSourceType {
    HOME,
    SEARCH,
    HISTORY,
    REPLAY,
    EXPLORE,
    BROWSE,
    SHARED_LINK,
    QUEUE,
}

public sealed interface UiState<out T> {
    public data object Loading : UiState<Nothing>
    public data class Success<T>(val data: T) : UiState<T>
    public data class Error(val message: String) : UiState<Nothing>
}
