package com.grayguava.legato.source.covers

import com.grayguava.legato.base.model.Song
import com.grayguava.sourcegato.artwork.PlaybackArtwork as SourcegatoPlaybackArtwork

/**
 * One high-resolution image per playing track, even if metadata arrives again
 * later. The one exception is a sharper catalogue cover found for this very
 * track while it plays, which replaces the first image once.
 *
 * Sourcegato's playback art, adapted to songs: [preferred] is handed the song
 * being chosen, and the track id it keys on is the song's video id.
 */
public class PlaybackArtwork(
    // The cover to start with, when it is better than the song's own: one already
    // saved for this track. A local file's cover stays, as it's what was kept with
    // the file, so a catalogue cover never replaces it.
    private val preferred: (Song) -> String? = { null },
) {
    private var current: Song? = null
    private val inner = SourcegatoPlaybackArtwork(
        preferred = { trackId -> current?.takeIf { it.videoId == trackId }?.let(preferred) },
    )

    public fun choose(song: Song, better: String? = null): String? {
        current = song
        return inner.choose(song.videoId, song.thumbnailUrl, better)
    }

    public fun clear() {
        current = null
        inner.clear()
    }
}
