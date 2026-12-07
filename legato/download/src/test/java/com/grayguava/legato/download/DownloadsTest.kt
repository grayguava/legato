package com.grayguava.legato.download

import androidx.test.core.app.ApplicationProvider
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
}
