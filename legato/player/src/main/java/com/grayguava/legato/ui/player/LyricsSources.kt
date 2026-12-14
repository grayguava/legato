package com.grayguava.legato.ui.player

import com.grayguava.legato.base.Http as LegatoHttp
import com.grayguava.legato.settings.LyricsSource
import com.grayguava.legato.settings.sourcegatoId
import com.grayguava.legato.source.innertube.Innertube
import com.grayguava.legato.source.innertube.PlayerClient
import com.grayguava.sourcegato.api.SourceLogger
import com.grayguava.sourcegato.api.lyrics.CaptionProvider
import com.grayguava.sourcegato.api.lyrics.Lyrics
import com.grayguava.sourcegato.api.lyrics.LyricsConfig
import com.grayguava.sourcegato.api.lyrics.LyricLine
import com.grayguava.sourcegato.api.lyrics.LyricsProvider
import com.grayguava.sourcegato.api.lyrics.LyricsQuery
import com.grayguava.sourcegato.api.lyrics.SourceToggle
import com.grayguava.sourcegato.lyrics.LrcParser
import com.grayguava.sourcegato.lyrics.LyricsService
import com.grayguava.sourcegato.net.Http
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import okhttp3.Request

internal val legatoHttp = Http(LegatoHttp.client)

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

/** YouTube Music's own plain-text lyrics, supplied to sourcegato as a custom provider. */
private val youTubeMusicProvider = object : LyricsProvider {
    override val id: String = "youtube_music"

    override suspend fun lyrics(query: LyricsQuery): Lyrics? = youTubeMusic(query.videoId)
}

private suspend fun youTubeMusic(videoId: String): Lyrics? {
    val browseId = findString(Innertube.next(videoId)) { key, value -> key == "browseId" && value.startsWith("MPLYt") }
        ?: return null
    val page = Innertube.browse(browseId)
    val shelf = findObject(page, "musicDescriptionShelfRenderer") ?: return null
    val text = (shelf["description"] as? JsonObject)?.runsText()?.takeIf { it.isNotBlank() } ?: return null
    return Lyrics.Plain(text.trim(), "YouTube Music")
}

/** The two sources that need Legato's own Innertube layer, wired into the service. */
internal val legatoCaptionProvider = object : CaptionProvider {
    override suspend fun captions(videoId: String, durationMs: Long): Lyrics? = YouTubeCaptions.lookup(videoId, durationMs)
}

/** Builds the service from the saved source order, or null while nothing is enabled. */
internal fun lyricsServiceFor(settings: com.grayguava.legato.settings.LyricsSettings): LyricsService? {
    val ordered = settings.ordered
    if (ordered.none { it.enabled }) return null
    val toggles = ordered.mapNotNull { entry ->
        entry.source.sourcegatoId?.let { SourceToggle(it, entry.enabled) }
            ?: if (entry.source == LyricsSource.YOUTUBE_MUSIC) SourceToggle(youTubeMusicProvider.id, entry.enabled) else null
    }
    return LyricsService(
        config = LyricsConfig(
            sources = toggles,
            preferWordSynced = settings.preferWordSynced,
            customProviders = listOf(youTubeMusicProvider),
        ),
        http = legatoHttp,
        logger = legatoLogger,
        captionProvider = legatoCaptionProvider,
        isYouTubeId = { com.grayguava.legato.source.isYouTubeId(it) },
    )
}

/** A hand-made caption track read as lyrics: the provider behind the captions source. */
internal object YouTubeCaptions {
    private val NOTES = setOf('♪', '♫', '♬', '♩')

    suspend fun lookup(videoId: String, durationMs: Long = 0): Lyrics? {
        val player = Innertube.player(videoId, PlayerClient.ANDROID_VR)
        val tracks = ((((player["captions"] as? JsonObject)?.get("playerCaptionsTracklistRenderer") as? JsonObject)
            ?.get("captionTracks")) as? JsonArray).orEmpty().mapNotNull { it as? JsonObject }
        val track = pick(tracks) ?: return null
        val url = (track["baseUrl"] as? JsonPrimitive)?.contentOrNull ?: return null
        val body = legatoHttp.client.newCall(
            Request.Builder().url(url).header("User-Agent", PlayerClient.ANDROID_VR.userAgent).build(),
        ).execute().use {
            if (!it.isSuccessful) return null
            it.body?.string().orEmpty()
        }
        val lines = parse(body)
        return if (looksLikeLyrics(lines, durationMs)) Lyrics.Synced(lines, "YouTube captions", recordingMs = durationMs.coerceAtLeast(0)) else null
    }

    internal fun looksLikeLyrics(lines: List<LyricLine>, durationMs: Long): Boolean {
        if (lines.size < 6) return false
        if (lines.sumOf { it.text.length } / lines.size > 80) return false
        if (durationMs > 0 && lines.last().startMs - lines.first().startMs < durationMs * 0.3) return false
        return true
    }

    private val CREDIT = Regex("""\b(?:subtitle[sd]?|captions?|captioned|transcri\w*|translat\w*|lyrics)\s*(?:by|:)|amara\.org|https?://|www\.|©""", RegexOption.IGNORE_CASE)

    internal fun pick(tracks: List<JsonObject>): JsonObject? {
        fun kind(t: JsonObject) = (t["kind"] as? JsonPrimitive)?.contentOrNull
        fun lang(t: JsonObject) = (t["languageCode"] as? JsonPrimitive)?.contentOrNull.orEmpty()
        val manual = tracks.filter { kind(it) != "asr" }
        if (manual.isEmpty()) return null
        val spoken = tracks.firstOrNull { kind(it) == "asr" }?.let(::lang)
        if (spoken != null) {
            return manual.firstOrNull { lang(it) == spoken }
                ?: manual.firstOrNull { lang(it).substringBefore('-') == spoken.substringBefore('-') }
        }
        return manual.singleOrNull()
    }

    internal fun parse(body: String): List<LyricLine> {
        val raw = mutableListOf<Triple<Long, Long, String>>()
        if (body.trimStart().startsWith("{")) {
            Regex(""""tStartMs"\s*:\s*(\d+)\s*,\s*"dDurationMs"\s*:\s*(\d+)[^}]*?"segs"\s*:\s*\[(.*?)]""", RegexOption.DOT_MATCHES_ALL).findAll(body).forEach { m ->
                val text = Regex(""""utf8"\s*:\s*"((?:[^"\\]|\\.)*)"""").findAll(m.groupValues[3]).joinToString("") { unescapeJson(it.groupValues[1]) }
                raw += Triple(m.groupValues[1].toLong(), m.groupValues[2].toLong(), text)
            }
        } else {
            Regex("""<p\s+t="(\d+)"\s+d="(\d+)"[^>]*>(.*?)</p>""", RegexOption.DOT_MATCHES_ALL).findAll(body).forEach { m ->
                raw += Triple(m.groupValues[1].toLong(), m.groupValues[2].toLong(), unescapeXml(m.groupValues[3].replace(Regex("<[^>]+>"), "")))
            }
        }
        val cleaned = raw.mapNotNull { (start, dur, text) ->
            var t = text.replace('\n', ' ').trim()
            t = t.trim { it.isWhitespace() || it in NOTES }
            if (t.startsWith("[") && t.endsWith("]") || t.startsWith("(") && t.endsWith(")")) return@mapNotNull null
            if (CREDIT.containsMatchIn(t)) return@mapNotNull null
            t = t.replace(Regex("\\s+"), " ")
            if (t.isEmpty()) null else Triple(start, dur, t)
        }
        val shouting = cleaned.isNotEmpty() && cleaned.all { it.third == it.third.uppercase() }
        return cleaned.map { (start, dur, t) ->
            val text = if (shouting) t.lowercase().replaceFirstChar { it.uppercase() } else t
            val end = start + dur
            LyricLine(start, end, text, LrcParser.spreadWords(text, start, end), wordSynced = false)
        }
    }

    private fun unescapeXml(s: String) = s.replace("&#39;", "'").replace("&quot;", "\"").replace("&lt;", "<").replace("&gt;", ">").replace("&amp;", "&")
    private fun unescapeJson(s: String) = s.replace("\\n", "\n").replace("\\\"", "\"").replace("\\u0026", "&").replace("\\\\", "\\")
}

private fun JsonObject.runsText(): String =
    (this["runs"] as? JsonArray).orEmpty().joinToString("") { ((it as? JsonObject)?.get("text") as? JsonPrimitive)?.contentOrNull.orEmpty() }

private fun findString(node: JsonElement, match: (String, String) -> Boolean): String? = when (node) {
    is JsonObject -> node.entries.firstNotNullOfOrNull { (k, v) ->
        val str = (v as? JsonPrimitive)?.takeIf { it.isString }?.content
        if (str != null && match(k, str)) str else findString(v, match)
    }
    is JsonArray -> node.firstNotNullOfOrNull { findString(it, match) }
    else -> null
}

private fun findObject(node: JsonElement, key: String): JsonObject? = when (node) {
    is JsonObject -> (node[key] as? JsonObject) ?: node.values.firstNotNullOfOrNull { findObject(it, key) }
    is JsonArray -> node.firstNotNullOfOrNull { findObject(it, key) }
    else -> null
}
