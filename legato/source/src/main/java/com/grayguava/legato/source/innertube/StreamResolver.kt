package com.grayguava.legato.source.innertube

import android.content.Context
import com.grayguava.legato.base.DebugLog
import com.grayguava.legato.base.Http as LegatoHttp
import com.grayguava.legato.base.LoudnessStore as LegatoLoudnessStore
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.source.legatoSourceLogger
import com.grayguava.legato.source.sourcegatoHttp
import com.grayguava.sourcegato.api.SourceError
import com.grayguava.sourcegato.api.SourceException
import com.grayguava.sourcegato.youtube.InnerTubeXResolver
import com.grayguava.sourcegato.youtube.StreamResolver as SourceStreamResolver
import com.grayguava.sourcegato.youtube.LoudnessStore
import com.grayguava.sourcegato.youtube.potoken.PoTokenGenerator
import java.io.File
import java.io.IOException

/** Legato's loudness figures behind sourcegato's store interface. */
private val loudnessBacking = object : LoudnessStore {
    override fun get(videoId: String): Double? = LegatoLoudnessStore.get(videoId)
    override fun put(videoId: String, db: Double) = LegatoLoudnessStore.put(videoId, db)
}

/**
 * Legato's entry point to stream resolution: sourcegato's resolver over the
 * shared Http and Innertube client, with Legato's InnerTubeX/PoToken wiring
 * (same prefs, player dir and quality ceiling as the in-app resolver had).
 * Built bare until [init] hands it a Context; [init] then rebuilds it with
 * the InnerTubeX engine. The permanently-unplayable verdict keeps Legato's
 * own exception type so existing catches keep working.
 */
public object StreamResolver {

    public typealias Stream = SourceStreamResolver.Stream

    public class PermanentlyUnplayableException(reason: String) : IOException(reason)

    private val lock = Any()

    @Volatile private var upstream: SourceStreamResolver = build(null)
    @Volatile private var builtWithContext = false

    public fun init(context: Context) {
        synchronized(lock) {
            if (builtWithContext) return
            upstream = build(context.applicationContext)
            builtWithContext = true
        }
    }

    private fun build(context: Context?): SourceStreamResolver {
        val innerTubeX = context?.let { ctx ->
            InnerTubeXResolver(
                http = sourcegatoHttp,
                innertube = Innertube.client,
                logger = legatoSourceLogger,
                prefs = ctx.getSharedPreferences("innertubex_player_config", Context.MODE_PRIVATE),
                poTokens = PoTokenGenerator(ctx, legatoSourceLogger, LegatoHttp.client),
                playerDir = File(ctx.filesDir, "innertubex_players").apply { mkdirs() },
            ).apply { init() }
        }
        return SourceStreamResolver(
            http = sourcegatoHttp,
            innertube = Innertube.client,
            innerTubeX = innerTubeX,
            logger = legatoSourceLogger,
            audioQualityCeiling = { AppSettings.effectiveAudioQuality.maxKbps },
            onStreamPicked = { id, kbps -> DebugLog.d("StreamResolver", "picked $id at $kbps kbps") },
            onEngine = { engine -> DebugLog.d("StreamResolver", "engine $engine") },
            upgraded = UpgradedTracks.sharedOrNew(),
            loudnessStore = loudnessBacking,
        )
    }

    private suspend fun <T> mapped(block: suspend () -> T): T = try {
        block()
    } catch (e: SourceException) {
        // The resolver maps its own verdicts to SourceException now; an
        // unavailable track keeps Legato's exception type for old catches.
        val err = e.error
        if (err is SourceError.Unavailable) {
            throw PermanentlyUnplayableException(err.reason)
        }
        throw e
    }

    public suspend fun resolve(videoId: String): String = mapped { upstream.resolve(videoId) }

    public suspend fun resolveForDownload(
        videoId: String,
        maxKbps: Int,
        requireM4a: Boolean = false,
    ): Stream = mapped { upstream.resolveForDownload(videoId, maxKbps, requireM4a) }

    public suspend fun findUpgrade(videoId: String, force: Boolean = false): Boolean =
        mapped { upstream.findUpgrade(videoId, force) }

    public suspend fun resolveUpgrade(videoId: String): String =
        mapped { upstream.resolveUpgrade(videoId) }

    public fun engineFor(videoId: String, upgraded: Boolean = false): String? =
        upstream.engineFor(videoId, upgraded)

    public fun bitrateFor(videoId: String, upgraded: Boolean = false): Int? =
        upstream.bitrateFor(videoId, upgraded)

    public fun worthExternalUpgrade(videoId: String, kbps: Int): Boolean =
        upstream.worthExternalUpgrade(videoId, kbps)

    public fun dropUpgrade(videoId: String): Unit = upstream.dropUpgrade(videoId)

    public fun servedLabel(videoId: String): String? = upstream.servedLabel(videoId)

    public fun servedStream(videoId: String): Stream? = upstream.servedStream(videoId)

    public fun onSessionChanged(): Unit = upstream.onSessionChanged()

    public fun mediaHeadersFor(url: String): Map<String, String> = upstream.mediaHeadersFor(url)

    public fun loudnessDbFor(videoId: String): Double? = upstream.loudnessDbFor(videoId)

    public suspend fun signatureTimestamp(videoId: String): Int? =
        upstream.signatureTimestamp(videoId)

    public fun onPlaybackRefused(url: String, responseCode: Int): Unit =
        upstream.onPlaybackRefused(url, responseCode)

    public suspend fun contentLength(videoId: String): Long? = upstream.contentLength(videoId)
}
