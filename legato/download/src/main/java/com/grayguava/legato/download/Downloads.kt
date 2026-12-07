package com.grayguava.legato.download

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.workDataOf
import com.grayguava.legato.base.model.Song
import java.io.File
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json

/** Where a download is between "asked for" and "on this phone". */
@Serializable
public enum class DownloadState {
    QUEUED,
    DOWNLOADING,
    DONE,
    FAILED,
}

/**
 * One kept song. [maxKbps] is the quality ceiling captured when the fetch
 * started (0 until then): a resume or a re-resolve after a refusal finishes
 * the file at the bitrate it began with, never splices in another.
 */
@Serializable
public data class DownloadEntry(
    val videoId: String,
    val title: String,
    val artist: String,
    val state: DownloadState = DownloadState.QUEUED,
    val progress: Float = 0f,
    val bytes: Long = 0,
    val fileName: String? = null,
    val maxKbps: Int = 0,
    val error: String? = null,
)

/**
 * The songs kept on this phone, in `filesDir/downloads`: one file per song
 * plus `index.json`. Playback asks [fileFor]; the menus ask [enqueue] and
 * [remove]; the worker in [DownloadWorker] does the fetching.
 */
public object Downloads {
    private val json = Json { ignoreUnknownKeys = true }
    private val lock = Any()
    private var dir: File? = null
    private val _entries = MutableStateFlow<Map<String, DownloadEntry>>(emptyMap())

    /** Every download ever asked for, by video id, newest work included. */
    public val entries: StateFlow<Map<String, DownloadEntry>> = _entries.asStateFlow()

    /**
     * Loads the index and re-queues anything a dead process left behind:
     * interrupted fetches go back to QUEUED (their `.part` file resumes) and
     * get their worker back. Safe to call any number of times.
     */
    public fun init(context: Context) {
        val folder = File(context.filesDir, "downloads").apply { mkdirs() }
        synchronized(lock) {
            dir = folder
            loadLocked(folder)
        }
        val waiting = _entries.value.values.filter {
            it.state == DownloadState.QUEUED || it.state == DownloadState.DOWNLOADING
        }
        waiting.forEach { waiting ->
            if (waiting.state == DownloadState.DOWNLOADING) {
                update(waiting.videoId) { it.copy(state = DownloadState.QUEUED) }
            }
            enqueueWork(context, waiting.videoId, replace = false)
        }
    }

    /** This song's download, if one was ever asked for. */
    public fun entry(videoId: String): DownloadEntry? = _entries.value[videoId]

    /** The kept file for this song, if the download finished and the file is still there. */
    public fun fileFor(videoId: String): File? {
        val folder = dir ?: return null
        val name = _entries.value[videoId]?.takeIf { it.state == DownloadState.DONE }?.fileName ?: return null
        return File(folder, name).takeIf { it.isFile && it.length() > 0 }
    }

    /** The folder kept files live in, once [init] has run. */
    public fun directory(): File? = dir

    /** Keeps this song on the phone. A finished or already-running download is left alone. */
    public fun enqueue(context: Context, song: Song) {
        init(context)
        synchronized(lock) {
            val existing = _entries.value[song.videoId]
            if (existing != null && (existing.state == DownloadState.QUEUED || existing.state == DownloadState.DOWNLOADING)) return
            if (existing?.state == DownloadState.DONE && fileFor(song.videoId) != null) return
            putLocked(
                existing?.copy(state = DownloadState.QUEUED, progress = 0f, error = null, fileName = null)
                    ?: DownloadEntry(song.videoId, song.title, song.artist),
            )
            saveLocked()
        }
        enqueueWork(context, song.videoId, replace = true)
    }

    /** Forgets a download and deletes its file (and any partial). */
    public fun remove(context: Context, videoId: String) {
        init(context)
        runCatching {
            WorkManager.getInstance(context.applicationContext).cancelUniqueWork(workName(videoId))
        }
        synchronized(lock) {
            val folder = dir ?: return
            _entries.value[videoId]?.fileName?.let { File(folder, it).delete() }
            File(folder, "$videoId.part").delete()
            _entries.value = _entries.value - videoId
            saveLocked()
        }
    }

    /** Rewrites one entry and persists it. The worker's progress writes go through here. */
    public fun update(videoId: String, block: (DownloadEntry) -> DownloadEntry) {
        synchronized(lock) {
            val entry = _entries.value[videoId] ?: return
            _entries.value = _entries.value + (videoId to block(entry))
            saveLocked()
        }
    }

    private fun workName(videoId: String): String = "download-$videoId"

    private fun enqueueWork(context: Context, videoId: String, replace: Boolean) {
        val request = OneTimeWorkRequestBuilder<DownloadWorker>()
            .setInputData(workDataOf(DownloadWorker.KEY_ID to videoId))
            .setConstraints(Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build())
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 15, TimeUnit.SECONDS)
            .build()
        runCatching {
            WorkManager.getInstance(context.applicationContext).enqueueUniqueWork(
                workName(videoId),
                if (replace) ExistingWorkPolicy.REPLACE else ExistingWorkPolicy.KEEP,
                request,
            )
        }
    }

    private fun putLocked(entry: DownloadEntry) {
        _entries.value = _entries.value + (entry.videoId to entry)
    }

    private fun loadLocked(folder: File) {
        val index = File(folder, "index.json")
        val loaded = if (index.isFile) {
            runCatching { json.decodeFromString<Map<String, DownloadEntry>>(index.readText()) }.getOrDefault(emptyMap())
        } else {
            emptyMap()
        }
        _entries.value = loaded
        // Sweep files nothing references, so a removed or half-renamed
        // download cannot squat in the folder forever. A queued song's
        // `.part` is its resume point and stays.
        val kept = loaded.values.mapNotNullTo(mutableSetOf()) { it.fileName } + "index.json"
        folder.listFiles()?.forEach { file ->
            val partId = file.name.removeSuffix(".part")
            if (file.name !in kept && !(file.name.endsWith(".part") && partId in loaded)) file.delete()
        }
    }

    private fun saveLocked() {
        val folder = dir ?: return
        val target = File(folder, "index.json")
        val temp = File(folder, "index.json.tmp")
        runCatching {
            temp.writeText(json.encodeToString(_entries.value))
            if (!temp.renameTo(target)) {
                target.delete()
                temp.renameTo(target)
            }
        }
    }
}
