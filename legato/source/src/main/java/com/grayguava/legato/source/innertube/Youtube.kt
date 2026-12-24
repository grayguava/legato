package com.grayguava.legato.source.innertube

import android.content.Context
import com.grayguava.legato.base.DebugLog
import com.grayguava.legato.base.NerdStats
import com.grayguava.legato.base.Http as LegatoHttp
import com.grayguava.legato.base.LoudnessStore as LegatoLoudnessStore
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.source.legatoSourceLogger
import com.grayguava.legato.source.sourcegatoHttp
import com.grayguava.sourcegato.youtube.InnerTubeXResolver
import com.grayguava.sourcegato.youtube.Innertube as SourceInnertube
import com.grayguava.sourcegato.youtube.LoudnessStore
import com.grayguava.sourcegato.youtube.StreamResolver as SourceStreamResolver
import com.grayguava.sourcegato.youtube.UpgradedTracks as SourceUpgradedTracks
import com.grayguava.sourcegato.youtube.YoutubeBrowse
import com.grayguava.sourcegato.links.MusicLinks as SourceMusicLinks
import com.grayguava.sourcegato.youtube.YoutubeStreams
import com.grayguava.sourcegato.youtube.potoken.PoTokenGenerator
import java.io.File

/** Legato's loudness figures behind sourcegato's store interface. */
private val loudnessBacking = object : LoudnessStore {
    override fun get(videoId: String): Double? = LegatoLoudnessStore.get(videoId)
    override fun put(videoId: String, db: Double) = LegatoLoudnessStore.put(videoId, db)
}

/**
 * The one YouTube platform wiring for the app: sourcegato's Innertube
 * instance, browse surface and stream resolver over the shared Http, with
 * Legato's InnerTubeX/PoToken assembly (same prefs, player dir and quality
 * ceiling the in-app resolver had) done in [init]. Before [init] the
 * resolver is built bare (no InnerTubeX); [init] rebuilds it with the
 * engine and swaps in the persisted upgraded-tracks set.
 */
public object Youtube {

    public val innertube: SourceInnertube = SourceInnertube(sourcegatoHttp, legatoSourceLogger)

    public val browse: YoutubeBrowse = YoutubeBrowse(innertube)

    /** Shared song links from other services, resolved to title/artist. */
    public val musicLinks: SourceMusicLinks =
        SourceMusicLinks(sourcegatoHttp, "Legato (+https://github.com/grayguava/legato)")

    @Volatile private var upgradedRef: SourceUpgradedTracks = SourceUpgradedTracks()

    /** Tracks swapped to a better stream mid-play, persisted across launches. */
    public val upgraded: SourceUpgradedTracks get() = upgradedRef

    @Volatile private var resolverRef: SourceStreamResolver = build(null, upgradedRef)

    /** The stream resolver: player walk, then InnerTubeX, then NewPipe. */
    public val resolver: SourceStreamResolver get() = resolverRef

    /** The `api/audio` + `api/video` surface over the current resolver. */
    public val streams: YoutubeStreams get() = YoutubeStreams(resolverRef)

    private val lock = Any()
    @Volatile private var builtWithContext = false

    public fun init(context: Context) {
        synchronized(lock) {
            if (builtWithContext) return
            val app = context.applicationContext
            upgradedRef = SourceUpgradedTracks(
                app.getSharedPreferences("upgraded_tracks", Context.MODE_PRIVATE),
            )
            resolverRef = build(app, upgradedRef)
            builtWithContext = true
        }
    }

    private fun build(context: Context?, upgraded: SourceUpgradedTracks): SourceStreamResolver {
        val innerTubeX = context?.let { ctx ->
            InnerTubeXResolver(
                http = sourcegatoHttp,
                innertube = innertube,
                logger = legatoSourceLogger,
                prefs = ctx.getSharedPreferences("innertubex_player_config", Context.MODE_PRIVATE),
                poTokens = PoTokenGenerator(ctx, legatoSourceLogger, LegatoHttp.client),
                playerDir = File(ctx.filesDir, "innertubex_players").apply { mkdirs() },
            ).apply { init() }
        }
        return SourceStreamResolver(
            http = sourcegatoHttp,
            innertube = innertube,
            innerTubeX = innerTubeX,
            logger = legatoSourceLogger,
            audioQualityCeiling = { AppSettings.effectiveAudioQuality.maxKbps },
            onStreamPicked = { id, kbps ->
                DebugLog.d("StreamResolver", "picked $id at $kbps kbps")
                NerdStats.onStreamPicked(id, kbps)
            },
            onEngine = { engine ->
                DebugLog.d("StreamResolver", "engine $engine")
                NerdStats.onEngine(engine)
            },
            upgraded = upgraded,
            loudnessStore = loudnessBacking,
        )
    }
}
