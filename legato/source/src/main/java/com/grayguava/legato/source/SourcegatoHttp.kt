package com.grayguava.legato.source

import com.grayguava.legato.base.Http as LegatoHttp
import com.grayguava.sourcegato.net.Http

/**
 * The one sourcegato HTTP client every catalogue lookup in this module shares:
 * the song-info service, the Apple cover lookup and the Cover Art Archive's
 * MusicBrainz search. The polite-rate spacing for those hosts (MusicBrainz,
 * iTunes) lives in sourcegato's Http, so a single instance means a single
 * timer per host across the whole app — separate instances would each keep
 * their own clock and could burst past the limit together.
 */
internal val sourcegatoHttp: Http = Http(LegatoHttp.client)
