package com.grayguava.legato.source

import com.grayguava.legato.base.DebugLog
import com.grayguava.legato.base.Http as LegatoHttp
import com.grayguava.sourcegato.api.SourceLogger
import com.grayguava.sourcegato.net.Http

/**
 * The one sourcegato HTTP client every catalogue lookup in this module shares:
 * the song-info service, the cover service and the YouTube platform. The
 * polite-rate spacing for those hosts (MusicBrainz, iTunes) lives in
 * sourcegato's Http, so a single instance means a single timer per host across
 * the whole app — separate instances would each keep their own clock and could
 * burst past the limit together. Transient 429/503 answers are retried inside
 * Http (through the spacing turn, honoring Retry-After).
 */
internal val sourcegatoHttp: Http = Http(LegatoHttp.client, maxAttempts = 3)

/** Sourcegato's log sink, bridged to Legato's DebugLog. */
internal val legatoSourceLogger: SourceLogger = object : SourceLogger {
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
