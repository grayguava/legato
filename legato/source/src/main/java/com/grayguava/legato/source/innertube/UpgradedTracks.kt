package com.grayguava.legato.source.innertube

import android.content.Context
import com.grayguava.sourcegato.youtube.UpgradedTracks as SourceUpgradedTracks

/**
 * Tracks swapped to a better stream mid-play, over sourcegato's store with
 * the same prefs file and format the in-app store used, so the set survives
 * the move. One shared instance, also handed to the stream resolver.
 */
public object UpgradedTracks {
    @Volatile internal var shared: SourceUpgradedTracks? = null

    public fun init(context: Context) {
        if (shared == null) {
            shared = SourceUpgradedTracks(
                context.applicationContext.getSharedPreferences("upgraded_tracks", Context.MODE_PRIVATE),
            )
        }
    }

    internal fun sharedOrNew(): SourceUpgradedTracks =
        shared ?: SourceUpgradedTracks().also { shared = it }

    public fun contains(videoId: String): Boolean = shared?.contains(videoId) ?: false

    public fun add(videoId: String) {
        sharedOrNew().add(videoId)
    }

    public fun remove(videoId: String) {
        shared?.remove(videoId)
    }
}
