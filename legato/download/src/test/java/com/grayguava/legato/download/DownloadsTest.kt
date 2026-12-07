package com.grayguava.legato.download

import androidx.test.core.app.ApplicationProvider
import com.grayguava.legato.base.model.Song
import java.io.File
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class DownloadsTest {

    /** A finished download seeded on disk is found, played from, and removed cleanly. */
    @Test fun seededDownloadIsFoundAndRemoved() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val folder = File(context.filesDir, "downloads").apply { mkdirs() }
        val audio = File(folder, "abc123.m4a").apply { writeBytes(byteArrayOf(1, 2, 3)) }
        val entry = DownloadEntry(
            videoId = "abc123",
            title = "A Song",
            artist = "An Artist",
            state = DownloadState.DONE,
            progress = 1f,
            bytes = 3,
            fileName = "abc123.m4a",
            maxKbps = 128,
        )
        File(folder, "index.json").writeText(Json.encodeToString(mapOf("abc123" to entry)))
        File(folder, "orphan.m4a").writeBytes(byteArrayOf(9))

        Downloads.init(context)

        assertEquals(entry, Downloads.entry("abc123"))
        assertEquals(audio, Downloads.fileFor("abc123"))
        // The unreferenced file is swept on load; the kept one is not.
        assertFalse(File(folder, "orphan.m4a").exists())

        Downloads.remove(context, "abc123")

        assertEquals(null, Downloads.entry("abc123"))
        assertEquals(null, Downloads.fileFor("abc123"))
        assertFalse(audio.exists())
    }

    /** Downloading a list keeps what's kept, queues the rest once, and skips duplicates. */
    @Test fun enqueueAllQueuesOnlyWhatIsMissing() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val folder = File(context.filesDir, "downloads").apply { mkdirs() }
        File(folder, "kept1111111.m4a").writeBytes(byteArrayOf(1))
        val kept = DownloadEntry(
            videoId = "kept1111111",
            title = "Kept",
            artist = "An Artist",
            state = DownloadState.DONE,
            progress = 1f,
            bytes = 1,
            fileName = "kept1111111.m4a",
        )
        File(folder, "index.json").writeText(Json.encodeToString(mapOf("kept1111111" to kept)))
        Downloads.init(context)

        Downloads.enqueueAll(
            context,
            listOf(
                Song("kept1111111", "Kept", "An Artist", null),
                Song("new11111111", "New One", "An Artist", null),
                Song("new11111111", "New One", "An Artist", null),
                Song("new22222222", "New Two", "An Artist", null),
            ),
        )

        val entries = Downloads.entries.value
        assertEquals(DownloadState.DONE, entries["kept1111111"]?.state)
        assertEquals(DownloadState.QUEUED, entries["new11111111"]?.state)
        assertEquals(DownloadState.QUEUED, entries["new22222222"]?.state)
        assertEquals(3, entries.size)

        Downloads.removeAll(context, listOf("kept1111111", "new11111111", "new22222222"))
        assertTrue(Downloads.entries.value.isEmpty())
    }

    /** An interrupted fetch reloads as QUEUED, keeping its `.part` resume point. */
    @Test fun interruptedDownloadReloadsAsQueued() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val folder = File(context.filesDir, "downloads").apply { mkdirs() }
        val part = File(folder, "xyz789.part").apply { writeBytes(byteArrayOf(7, 7)) }
        val entry = DownloadEntry(
            videoId = "xyz789",
            title = "Half Song",
            artist = "An Artist",
            state = DownloadState.DOWNLOADING,
            progress = 0.4f,
            bytes = 2,
            maxKbps = 160,
        )
        File(folder, "index.json").writeText(Json.encodeToString(mapOf("xyz789" to entry)))

        Downloads.init(context)

        assertEquals(DownloadState.QUEUED, Downloads.entry("xyz789")?.state)
        assertEquals(160, Downloads.entry("xyz789")?.maxKbps)
        assertTrue(part.exists())

        Downloads.remove(context, "xyz789")
    }

    /** A held download stays held across a reload, and resumes on request. */
    @Test fun pausedDownloadStaysPausedAndResumes() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        val folder = File(context.filesDir, "downloads").apply { mkdirs() }
        val entry = DownloadEntry(
            videoId = "held1111111",
            title = "Held Song",
            artist = "An Artist",
            state = DownloadState.DOWNLOADING,
            progress = 0.4f,
            maxKbps = 128,
        )
        File(folder, "index.json").writeText(Json.encodeToString(mapOf("held1111111" to entry)))
        Downloads.init(context)

        Downloads.pause(context, "held1111111")
        assertEquals(DownloadState.PAUSED, Downloads.entry("held1111111")?.state)

        // A fresh load (as after process death) must not restart it.
        Downloads.init(context)
        assertEquals(DownloadState.PAUSED, Downloads.entry("held1111111")?.state)

        Downloads.resume(context, "held1111111")
        assertEquals(DownloadState.QUEUED, Downloads.entry("held1111111")?.state)

        Downloads.remove(context, "held1111111")
    }
}
