package com.grayguava.legato.download

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.grayguava.legato.addonservice.AddonService
import com.grayguava.legato.base.Http
import com.grayguava.legato.base.model.durationMillis
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.source.innertube.Youtube
import com.grayguava.sourcegato.api.addons.AddonQualityTier
import java.io.File
import java.io.IOException
import java.io.RandomAccessFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import okhttp3.Request
import okhttp3.Response

/**
 * Fetches one song onto disk, in ranges.
 *
 * Two things here are load-bearing, both learned the hard way elsewhere:
 *
 *  - **Bounded ranges, not one long GET.** A continuous googlevideo
 *    response is paced to roughly playback speed; the same bytes asked for
 *    as 2 MB ranges arrive at line rate. Sequential ranges are enough —
 *    a track is a few megabytes.
 *  - **The minting client's own headers.** A stream URL carries the
 *    identity that created it, and the fetch must dress as that client
 *    ([Youtube.resolver.mediaHeadersFor]) or it is a 403.
 *
 * A refused range (403/404/410, a URL that expired mid-fetch) re-resolves
 * once at the same quality ceiling and continues; if the new stream is a
 * different length, the partial file is discarded rather than spliced.
 */
public class DownloadWorker(
    appContext: Context,
    params: WorkerParameters,
) : CoroutineWorker(appContext, params) {

    public companion object {
        public const val KEY_ID: String = "videoId"
        internal const val CHUNK_BYTES: Long = 2L * 1024 * 1024
        internal const val BUFFER_BYTES: Int = 64 * 1024
        internal val REFUSAL_CODES: Set<Int> = setOf(403, 404, 410)
    }

    override suspend fun doWork(): Result {
        val id = inputData.getString(KEY_ID) ?: return Result.failure()
        Downloads.init(applicationContext)
        val existing = Downloads.entry(id) ?: return Result.failure()
        if (existing.state == DownloadState.DONE && Downloads.fileFor(id) != null) return Result.success()
        // Held by the listener between the enqueue and this run: stay held.
        if (existing.state == DownloadState.PAUSED) return Result.success()
        // The ceiling is captured once, when the fetch starts, and stored on
        // the entry: a setting changed mid-download, or a resume tomorrow,
        // finishes this file at the bitrate it began with.
        val maxKbps = existing.maxKbps.takeIf { it > 0 } ?: AppSettings.effectiveDownloadQuality.maxKbps
        Downloads.update(id) { it.copy(state = DownloadState.DOWNLOADING, maxKbps = maxKbps, error = null) }
        return try {
            fetchGate.withPermit { fetch(id, maxKbps) }
            Result.success()
        } catch (e: CancellationException) {
            // A pause cancels this work on purpose; its state is already
            // PAUSED and stays that way. Anything else killed mid-fetch waits.
            Downloads.update(id) {
                if (it.state == DownloadState.PAUSED) it else it.copy(state = DownloadState.QUEUED, error = null)
            }
            throw e
        } catch (e: IOException) {
            if (runAttemptCount < 2) {
                Result.retry()
            } else {
                Downloads.update(id) { it.copy(state = DownloadState.FAILED, error = e.message ?: "Download failed") }
                Result.failure()
            }
        } catch (e: Exception) {
            Downloads.update(id) { it.copy(state = DownloadState.FAILED, error = e.message ?: "Download failed") }
            Result.failure()
        }
    }

    private data class FetchStream(val url: String, val extension: String)

    /**
     * Where this fetch comes from: a verified addon stream at the lossless
     * tier when the addon allows downloads, else YouTube at [maxKbps].
     * Direct files only; packaged (HLS/DASH) answers are not fetchable here.
     */
    private suspend fun resolveDownload(entry: DownloadEntry, maxKbps: Int): FetchStream {
        val tier = AddonService.tierFor(maxKbps)
        if (tier == AddonQualityTier.LOSSLESS) {
            val found = AddonService.findUpgrade(
                entry.title, entry.artist, entry.durationText.durationMillis().takeIf { it > 0 }, tier,
            )
            val url = found?.url
            if (url != null && found != null && AddonService.allowsDownloads(found.config)) {
                return FetchStream(url, extensionFor(found.format.codec ?: found.format.container))
            }
        }
        val stream = Youtube.resolver.resolveForDownload(entry.videoId, maxKbps)
        return FetchStream(stream.url, stream.downloadExtension)
    }

    private fun extensionFor(codec: String?): String = when (codec?.lowercase()) {
        "flac" -> "flac"
        "wav" -> "wav"
        "mp3" -> "mp3"
        "aac", "mp4", "m4a", "alac" -> "m4a"
        "opus", "ogg", "vorbis" -> "ogg"
        else -> "audio"
    }

    private suspend fun fetch(id: String, maxKbps: Int) {
        val folder = Downloads.directory() ?: error("Downloads not initialised")
        val entry = Downloads.entry(id) ?: error("Unknown download")
        val part = File(folder, "$id.part")
        var stream = resolveDownload(entry, maxKbps)
        var total = contentLength(stream.url) ?: throw IOException("Track unavailable: no length to fetch")
        if (part.length() > total) part.delete()
        var position = part.length()
        var reresolved = false
        // Published progress steps, so a long fetch does not rewrite the
        // index (and recompose every watching row) on every range.
        var lastPublished = -1f

        while (position < total) {
            currentCoroutineContext().ensureActive()
            val want = minOf(CHUNK_BYTES, total - position)
            var restart = false
            openRange(stream.url, position, want).use { response ->
                when {
                    response.code == 206 -> {
                        val body = response.body ?: throw IOException("Download failed: empty response")
                        val got = RandomAccessFile(part, "rw").use { file ->
                            file.seek(position)
                            var count = 0L
                            body.byteStream().use { input ->
                                val buffer = ByteArray(BUFFER_BYTES)
                                while (true) {
                                    val read = input.read(buffer)
                                    if (read < 0) break
                                    file.write(buffer, 0, read)
                                    count += read
                                }
                            }
                            count
                        }
                        if (got == 0L) throw IOException("Download stopped early")
                        position += got
                    }
                    response.code in REFUSAL_CODES && !reresolved -> {
                        reresolved = true
                        stream = resolveDownload(entry, maxKbps)
                        val newTotal = contentLength(stream.url)
                            ?: throw IOException("Track unavailable: no length to fetch")
                        if (newTotal != total) {
                            part.delete()
                            position = 0
                            total = newTotal
                        }
                        restart = true
                    }
                    response.isSuccessful && position == 0L -> {
                        // The server ignored the range and is sending the
                        // whole file: only safe to take from the start.
                        val body = response.body ?: throw IOException("Download failed: empty response")
                        part.outputStream().use { out -> body.byteStream().use { it.copyTo(out) } }
                        position = part.length()
                        if (position > total) throw IOException("Downloaded more than the track is")
                    }
                    else -> throw IOException("Download failed (HTTP ${response.code})")
                }
            }
            if (!restart) {
                val at = position
                val progress = if (total > 0) (at.toFloat() / total).coerceIn(0f, 1f) else 0f
                if (progress - lastPublished >= 0.01f || at >= total) {
                    lastPublished = progress
                    Downloads.update(id) { it.copy(progress = progress, bytes = at) }
                }
            }
        }

        val target = File(folder, "$id.${stream.extension}")
        if (target.exists()) target.delete()
        if (!part.renameTo(target)) {
            part.copyTo(target)
            part.delete()
        }
        Downloads.update(id) {
            it.copy(
                state = DownloadState.DONE, progress = 1f, bytes = total, fileName = target.name, error = null,
                downloadedAt = System.currentTimeMillis(),
            )
        }
    }

    private fun openRange(url: String, position: Long, length: Long): Response =
        Http.client.newCall(
            Request.Builder()
                .url(url)
                .header("Range", "bytes=$position-${position + length - 1}")
                .apply {
                    Youtube.resolver.mediaHeadersFor(url).forEach { (name, value) -> header(name, value) }
                }
                .build(),
        ).execute()

    /**
     * How many bytes the whole track is. Progressive googlevideo URLs carry
     * it as `clen`, costing no request; the one-byte probe behind it reads
     * the total out of `Content-Range` for URLs that don't.
     */
    private fun contentLength(url: String): Long? {
        url.toHttpUrlOrNull()?.queryParameter("clen")?.toLongOrNull()?.takeIf { it > 0 }?.let { return it }
        return runCatching {
            openRange(url, 0, 1).use { response ->
                response.header("Content-Range")?.substringAfter('/')?.toLongOrNull()?.takeIf { it > 0 }
            }
        }.getOrNull()
    }
}
