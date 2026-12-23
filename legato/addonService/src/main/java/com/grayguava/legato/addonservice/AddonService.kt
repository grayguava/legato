package com.grayguava.legato.addonservice

import com.grayguava.legato.base.Http as LegatoHttp
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.source.sourcegatoHttp
import com.grayguava.sourcegato.addons.AddonCatalog
import com.grayguava.sourcegato.addons.AddonClient
import com.grayguava.sourcegato.addons.AddonProbeResult
import com.grayguava.sourcegato.addons.normalizeAddonBase
import com.grayguava.sourcegato.api.addons.AddonCandidate
import com.grayguava.sourcegato.api.addons.AddonManifest
import com.grayguava.sourcegato.api.addons.AddonQualityTier
import com.grayguava.sourcegato.api.addons.AddonSourceConfig
import com.grayguava.sourcegato.api.addons.AddonStream
import com.grayguava.sourcegato.api.addons.DeclaredFormat
import java.text.Normalizer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.Request
import kotlin.math.abs
import kotlin.math.max

/** A stream an addon verified: the bytes were checked, not just the claim. */
public data class VerifiedStream(
    /** Direct file URL, or null when [manifestUrl] carries the stream. */
    public val url: String?,
    /** HLS/DASH manifest URL, or null for a direct file. */
    public val manifestUrl: String?,
    public val format: DeclaredFormat,
    public val config: AddonSourceConfig,
) {
    public val playableUrl: String? get() = url ?: manifestUrl
}

/**
 * Legato's side of user-added audio addons: the catalogue built from the
 * persisted addon list, candidate matching against the playing track, and
 * verification of a stream's actual bytes before it is trusted. Playback,
 * downloads and the settings page go through here and never speak the wire
 * protocol themselves (that is sourcegato's `:addons`). A future first-party
 * official addon and its hardware-proof lockdown also land in this module.
 */
public object AddonService {

    @Volatile private var catalogRef: AddonCatalog? = null
    private var catalogConfigs: List<AddonSourceConfig> = emptyList()

    /** Stream URLs playback refused this session (expired or dead); never picked again until the catalogue rebuilds. */
    private val failedUrls: MutableSet<String> = java.util.Collections.synchronizedSet(mutableSetOf())

    /** Forgets a stream playback refused, so the next play of the song does not pick it again. */
    public fun noteFailed(url: String) {
        failedUrls += url
    }

    /** The catalogue for the currently saved, enabled addons; rebuilt when that list changes. */
    @Synchronized
    private fun catalog(): AddonCatalog? {
        val configs = AppSettings.addons.value.sources
            .filter { it.enabled }
            .map { AddonSourceConfig(normalizeAddonBase(it.baseUrl), enabled = true, pickedQuality = it.pickedQuality) }
        if (configs.isEmpty()) {
            catalogRef?.clear()
            catalogRef = null
            catalogConfigs = emptyList()
            return null
        }
        val current = catalogRef
        if (current != null && catalogConfigs == configs) return current
        current?.clear()
        failedUrls.clear()
        return AddonCatalog(sourcegatoHttp, configs).also {
            catalogRef = it
            catalogConfigs = configs
        }
    }

    /** The canonical form of a pasted addon URL (manifest suffix and trailing slashes off). */
    public fun normalizeUrl(baseUrl: String): String = normalizeAddonBase(baseUrl)

    /** Tests one addon URL without throwing: healthy, rejected, or unavailable. Reasons are shortened for display. */
    public suspend fun probe(baseUrl: String, pickedQuality: String? = null): AddonProbeResult =
        when (val result = AddonClient(normalizeAddonBase(baseUrl), sourcegatoHttp, pickedQuality).probe()) {
            is AddonProbeResult.Healthy -> result
            is AddonProbeResult.Rejected -> AddonProbeResult.Rejected(shortenReason(result.reason))
            is AddonProbeResult.Unavailable -> AddonProbeResult.Unavailable(shortenReason(result.reason))
        }

    /** A probe reason without its long URL: "HTTP 401 for https://…/token/…" reads "Error: HTTP 401". */
    internal fun shortenReason(reason: String): String {
        val noUrl = Regex("""HTTP (\d{3}) for \S+""").replace(reason) { "Error: HTTP ${it.groupValues[1]}" }
        return Regex("""https?://([^/\s]+)\S*""").replace(noUrl) { it.groupValues[1] }
    }

    /** Whether [config]'s addon may serve downloads; unknown manifests keep the protocol default (allowed). */
    public suspend fun allowsDownloads(config: AddonSourceConfig): Boolean {
        val cat = catalog() ?: return true
        return (cat.probe(config) as? AddonProbeResult.Healthy)?.manifest?.allowDownloads ?: true
    }

    /**
     * The quality tier to ask addons for, from the network's kbps ceiling in
     * use. Only the explicit Lossless rung (no ceiling) asks lossless;
     * Best (256) asks high, mirroring BitChord's per-rung source permits.
     */
    public fun tierFor(maxKbps: Int): AddonQualityTier = when {
        maxKbps >= 100_000 -> AddonQualityTier.LOSSLESS
        maxKbps >= 128 -> AddonQualityTier.HIGH
        else -> AddonQualityTier.LOW
    }

    /**
     * The first addon stream that is the same recording as the track being
     * played and whose bytes pass verification, or null. Candidates are
     * taken in catalogue order; a miss on one addon never hides another's.
     */
    public suspend fun findUpgrade(
        title: String,
        artist: String,
        durationMs: Long?,
        tier: AddonQualityTier,
    ): VerifiedStream? {
        val cat = catalog() ?: return null
        val query = "$title $artist".trim()
        if (query.isBlank()) return null
        val outcomes = try {
            cat.searchAll(query, tier, title, artist)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            return null
        }
        for (outcome in outcomes) {
            for (candidate in outcome.candidates) {
                if (!matches(candidate, title, artist, durationMs)) continue
                val stream = try {
                    cat.stream(outcome.config, candidate.id, tier)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    continue
                }
                val streamUrl = stream.url ?: stream.manifestUrl
                if (streamUrl != null && streamUrl in failedUrls) continue
                if (stream.playable && verify(stream, candidate, tier)) {
                    return VerifiedStream(stream.url, stream.manifestUrl, stream.format, outcome.config)
                }
            }
        }
        return null
    }

    private suspend fun verify(stream: AddonStream, candidate: AddonCandidate, tier: AddonQualityTier): Boolean {
        val url = stream.url ?: stream.manifestUrl ?: return false
        val isManifest = stream.manifestUrl != null
        val head = fetchHead(url, if (isManifest) MANIFEST_BYTES else HEAD_BYTES) ?: return false
        if (isManifest) {
            val text = head.toString(Charsets.UTF_8)
            return text.contains("#EXTM3U") || text.contains("<MPD")
        }
        return verified(head, stream.format, tier, candidate.durationMs)
    }

    private suspend fun fetchHead(url: String, limit: Int): ByteArray? = withContext(Dispatchers.IO) {
        runCatching {
            val request = Request.Builder().url(url)
                .header("Range", "bytes=0-${limit - 1}")
                .build()
            LegatoHttp.client.newCall(request).execute().use { response ->
                if (response.code !in 200..299) return@use null
                val body = response.body ?: return@use null
                body.byteStream().use { input ->
                    val chunk = ByteArray(limit)
                    var read = 0
                    while (read < limit) {
                        val n = input.read(chunk, read, limit - read)
                        if (n < 0) break
                        read += n
                    }
                    chunk.copyOf(read)
                }
            }
        }.getOrNull()
    }

    /** Whether [candidate] is plausibly the same recording as the track being played. */
    internal fun matches(candidate: AddonCandidate, title: String, artist: String, durationMs: Long?): Boolean {
        if (coreTitle(candidate.title) != coreTitle(title)) return false
        val wanted = coreArtists(artist)
        val offered = coreArtists(candidate.artist)
        if (wanted.isNotEmpty() && offered.isNotEmpty() && wanted.intersect(offered).isEmpty()) return false
        val claimed = candidate.durationMs
        if (durationMs != null && claimed != null && claimed > 0) {
            if (abs(claimed - durationMs) > max(3_000L, durationMs / 50)) return false
        }
        return true
    }

    /** Lowercase, unaccented, punctuation-free, single-spaced; a leading "the" goes. */
    internal fun normalize(text: String): String {
        val unaccented = Normalizer.normalize(text.lowercase(), Normalizer.Form.NFD)
            .replace(Regex("\\p{Mn}+"), "")
        return unaccented.replace(Regex("[^a-z0-9]+"), " ").trim().replace(Regex(" +"), " ").removePrefix("the ")
    }

    /** The title without trailing bracketed qualifiers or a featuring tail. */
    internal fun coreTitle(title: String): String {
        var s = title.lowercase()
        s = Regex("\\s*[\\(\\[][^\\]\\)]*[\\)\\]]\\s*$").replace(s, "")
        s = s.split(Regex("\\s+(feat|featuring|ft)\\.?\\s*|\\s+with\\s+")).firstOrNull().orEmpty()
        return normalize(s)
    }

    /** The individual artist names in a line, normalised, featuring tails folded in as their own names. */
    internal fun coreArtists(artist: String): Set<String> =
        artist.split(Regex("\\s*(,|&| x | and |feat\\.?|featuring|ft\\.?|with)\\s*", RegexOption.IGNORE_CASE))
            .map { normalize(it) }
            .filter { it.isNotEmpty() }
            .toSet()
}

/**
 * Whether the first bytes of a stream support its declared format — and, for
 * the lossless tier, actually are lossless. FLAC gets the full STREAMINFO
 * check (sample rate, bit depth, and duration against the catalogue claim);
 * other containers are matched by magic against the declared codec family.
 */
internal fun verified(head: ByteArray, format: DeclaredFormat, tier: AddonQualityTier, candidateDurationMs: Long?): Boolean {
    val kind = sniffKind(head) ?: return false
    val codec = format.codec?.lowercase()
    val containerOk = when (kind) {
        "flac" -> codec == null || codec == "flac"
        "wav" -> codec == null || codec == "wav"
        "ogg" -> codec == null || codec in OGG_CODECS
        "mp3" -> codec == null || codec == "mp3"
        "mp4" -> codec == null || codec in MP4_CODECS
        else -> false
    }
    if (!containerOk) return false
    if (kind == "flac") {
        val info = flacStreamInfo(head) ?: return false
        if (format.bitDepth != null && info.bitDepth > 0 && format.bitDepth != info.bitDepth) return false
        if (candidateDurationMs != null && info.durationMs > 0) {
            if (abs(info.durationMs - candidateDurationMs) > max(5_000L, candidateDurationMs / 50)) return false
        }
        return tier != AddonQualityTier.LOSSLESS || info.bitDepth >= 16
    }
    if (tier == AddonQualityTier.LOSSLESS) {
        return kind == "wav" || (kind == "mp4" && codec == "alac")
    }
    return true
}

private data class FlacInfo(val sampleRateHz: Int, val bitDepth: Int, val durationMs: Long)

/** Parses the STREAMINFO block of a FLAC header, or null when the head is too short or not FLAC. */
private fun flacStreamInfo(head: ByteArray): FlacInfo? {
    if (head.size < 42) return null
    if (String(head, 0, 4, Charsets.US_ASCII) != "fLaC") return null
    fun u(i: Int) = head[i].toInt() and 0xFF
    val sampleRate = (u(18) shl 12) or (u(19) shl 4) or (u(20) shr 4)
    val bitDepth = (((u(20) and 0x01) shl 4) or (u(21) shr 4)) + 1
    val totalSamples = ((u(21) and 0x0F).toLong() shl 32) or
        (u(22).toLong() shl 24) or (u(23).toLong() shl 16) or (u(24).toLong() shl 8) or u(25).toLong()
    val durationMs = if (sampleRate > 0 && totalSamples > 0) totalSamples * 1000 / sampleRate else 0L
    return FlacInfo(sampleRate, bitDepth, durationMs)
}

/** The audio container a byte head opens with, or null when it is none of them. */
internal fun sniffKind(head: ByteArray): String? {
    if (head.size < 4) return null
    fun ascii(from: Int, until: Int): String = String(head, from, until - from, Charsets.US_ASCII)
    return when {
        ascii(0, 4) == "fLaC" -> "flac"
        head.size >= 12 && ascii(0, 4) == "RIFF" && ascii(8, 12) == "WAVE" -> "wav"
        ascii(0, 4) == "OggS" -> "ogg"
        ascii(0, 3) == "ID3" || ((head[0].toInt() and 0xFF) == 0xFF && (head[1].toInt() and 0xE0) == 0xE0) -> "mp3"
        head.size >= 8 && ascii(4, 8) == "ftyp" -> "mp4"
        else -> null
    }
}

private val OGG_CODECS = setOf("opus", "ogg", "vorbis", "flac")
private val MP4_CODECS = setOf("aac", "mp4", "m4a", "alac")
private const val HEAD_BYTES = 64 * 1024
private const val MANIFEST_BYTES = 256 * 1024
