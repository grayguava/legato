package com.grayguava.legato.source.covers

import com.grayguava.sourcegato.api.artwork.ArtistArt

/**
 * What Apple Music shows at the top of an artist's page, through the cover
 * service sourcegato exposes it on: a hero photograph or looping clip, its
 * aspect, and the colour behind it, ready to match a page to. Answers and
 * misses are remembered for the session; a failed request is not.
 */
public object AppleArtistArtRepository {

    /** What's already known for [artistName] without asking: null when never asked, or when Apple has nothing. */
    public fun cached(artistName: String): ArtistArt? = AlbumCovers.cachedArtistArt(artistName)

    /**
     * The header art for [artistName], or null when Apple has none or couldn't
     * be asked. Never throws. [evidenceTitles] (the artist page's own song
     * titles) guards against a same-named Apple artist when supplied.
     */
    public suspend fun artFor(artistName: String, evidenceTitles: List<String> = emptyList()): ArtistArt? =
        AlbumCovers.artistArt(artistName, evidenceTitles)
}
