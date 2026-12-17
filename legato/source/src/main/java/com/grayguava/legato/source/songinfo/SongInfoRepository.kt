package com.grayguava.legato.source.songinfo

import com.grayguava.legato.base.DebugLog
import com.grayguava.legato.base.model.Song
import com.grayguava.legato.base.model.durationMillis
import com.grayguava.legato.source.innertube.Innertube
import com.grayguava.legato.source.isYouTubeId
import com.grayguava.legato.source.sourcegatoHttp
import com.grayguava.sourcegato.api.SourceLogger
import com.grayguava.sourcegato.api.metadata.SongInfo
import com.grayguava.sourcegato.api.metadata.SongInfoConfig
import com.grayguava.sourcegato.songinfo.SongInfoService
import com.grayguava.sourcegato.youtube.YoutubeSongInfo
import java.util.Locale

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

/**
 * Song info from sourcegato: Apple Music, MusicBrainz and (wired in here)
 * YouTube Music, merged by the service. Held to one instance per process,
 * like the lyrics service, so its caches and request gates are shared.
 */
private val service = SongInfoService(
    config = { SongInfoConfig() },
    http = sourcegatoHttp,
    logger = logger,
    youtubeProvider = YoutubeSongInfo(Innertube.client, sourcegatoHttp),
    isYouTubeId = { isYouTubeId(it) },
)

/** One song's information, fetched by [service] from every source that has it. */
public object SongInfoRepository {

    public suspend fun load(
        song: Song,
        durationMs: Long,
        country: String = Locale.getDefault().country,
    ): SongInfo = service.load(
        videoId = song.videoId,
        title = song.title,
        artist = song.artist,
        albumName = song.albumName,
        durationMs = durationMs.takeIf { it > 0 } ?: song.durationMillis(),
        country = country,
    )
}
