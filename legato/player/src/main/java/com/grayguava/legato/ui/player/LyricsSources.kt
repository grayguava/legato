package com.grayguava.legato.ui.player

import com.grayguava.legato.base.Http as LegatoHttp
import com.grayguava.legato.settings.LyricsSource
import com.grayguava.legato.settings.sourcegatoId
import com.grayguava.legato.source.innertube.Youtube
import com.grayguava.sourcegato.api.SourceLogger
import com.grayguava.sourcegato.api.lyrics.LyricsConfig
import com.grayguava.sourcegato.api.lyrics.SourceToggle
import com.grayguava.sourcegato.lyrics.LyricsService
import com.grayguava.sourcegato.net.Http
import com.grayguava.sourcegato.youtube.YoutubeCaptions
import com.grayguava.sourcegato.youtube.YoutubeMusicLyricsProvider

internal val legatoHttp = Http(LegatoHttp.client, maxAttempts = 3)

private val legatoLogger = object : SourceLogger {
    override fun d(tag: String, message: String) = com.grayguava.legato.base.DebugLog.d(tag, message)
    override fun w(tag: String, message: String, throwable: Throwable?) {
        if (throwable != null) com.grayguava.legato.base.DebugLog.w(tag, message, throwable)
        else com.grayguava.legato.base.DebugLog.w(tag, message)
    }
    override fun e(tag: String, message: String, throwable: Throwable?) {
        if (throwable != null) com.grayguava.legato.base.DebugLog.e(tag, message, throwable)
        else com.grayguava.legato.base.DebugLog.e(tag, message)
    }
}

/** Builds the service from the saved source order, or null while nothing is enabled. */
internal fun lyricsServiceFor(settings: com.grayguava.legato.settings.LyricsSettings): LyricsService? {
    val ordered = settings.ordered
    if (ordered.none { it.enabled }) return null
    val toggles = ordered.mapNotNull { entry ->
        entry.source.sourcegatoId?.let { SourceToggle(it, entry.enabled) }
            ?: if (entry.source == LyricsSource.YOUTUBE_MUSIC) SourceToggle("youtube_music", entry.enabled) else null
    }
    return LyricsService(
        config = {
            LyricsConfig(
                sources = toggles,
                preferWordSynced = settings.preferWordSynced,
                customProviders = listOf(YoutubeMusicLyricsProvider(Youtube.innertube)),
            )
        },
        http = legatoHttp,
        logger = legatoLogger,
        captionProvider = YoutubeCaptions(Youtube.innertube, legatoHttp),
        isYouTubeId = { com.grayguava.legato.source.isYouTubeId(it) },
    )
}
