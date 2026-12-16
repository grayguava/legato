package com.grayguava.legato.source.covers

import android.content.Context
import com.grayguava.sourcegato.artwork.ArtistPhotos as SourcegatoArtistPhotos

/**
 * The photo an artist's page showed, by the artist's browse id, kept for a
 * day — sourcegato's pin store, held here so callers keep one entry point.
 * The prefs file and format are the in-app store's, so pins survive.
 */
public object ArtistPhotos {
    private var delegate: SourcegatoArtistPhotos? = null

    public fun init(context: Context) {
        delegate = SourcegatoArtistPhotos(
            context.getSharedPreferences("artist_photos", Context.MODE_PRIVATE),
        )
    }

    /** The photo shown for [browseId] within the last day, or null. */
    public fun pinned(browseId: String): String? = delegate?.pinned(browseId)

    /** Keeps [url] for [browseId] unless a photo from the last day is already kept. */
    public fun pin(browseId: String, url: String) {
        delegate?.pin(browseId, url)
    }

    /** Swaps in [url], downloaded and ready, for the next visit, keeping the time of the first. */
    public fun upgrade(browseId: String, url: String) {
        delegate?.upgrade(browseId, url)
    }
}
