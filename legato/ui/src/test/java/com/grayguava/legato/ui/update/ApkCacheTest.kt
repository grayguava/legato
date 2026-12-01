package com.grayguava.legato.ui.update

import android.app.Application
import androidx.test.core.app.ApplicationProvider
import com.grayguava.legato.base.update.ReleaseFile
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ApkCacheTest {
    private val context: Application = ApplicationProvider.getApplicationContext()

    private val apk = ReleaseFile("legato-1.0.5-arm64-v8a.apk", "https://example.test/apk")

    @Before
    fun emptyCache() {
        ApkCache.clear(context)
        ApkCache.directory(context).deleteRecursively()
    }

    @Test
    fun `the apk keeps the name the release gave it`() {
        assertEquals("legato-1.0.5-arm64-v8a.apk", ApkCache.file(context, apk).name)
        assertEquals(ApkCache.directory(context), ApkCache.file(context, apk).parentFile)
    }

    @Test
    fun `the cache reports the bytes it holds, and nothing once cleared`() {
        val folder = ApkCache.directory(context).apply { mkdirs() }
        folder.resolve("a.apk").writeBytes(ByteArray(1_000))
        folder.resolve("b.apk").writeBytes(ByteArray(24))

        assertEquals(1_024, ApkCache.usedBytes(context))

        ApkCache.clear(context)

        assertEquals(0, ApkCache.usedBytes(context))
    }

    @Test
    fun `pruning drops the apk of the version now installed`() {
        val folder = ApkCache.directory(context).apply { mkdirs() }
        val installed = folder.resolve("legato-1.0.5-arm64-v8a.apk").apply { writeBytes(ByteArray(1)) }
        val newer = folder.resolve("legato-1.0.6-universal.apk").apply { writeBytes(ByteArray(1)) }
        val unknown = folder.resolve("notes.txt").apply { writeText("kept") }

        ApkCache.prune(context, "1.0.5")

        assertFalse(installed.exists())
        assertTrue(newer.exists())
        assertTrue(unknown.exists())
    }

    @Test
    fun `pruning drops a version older than the installed one too`() {
        val folder = ApkCache.directory(context).apply { mkdirs() }
        val older = folder.resolve("legato-1.0.4-arm64-v8a.apk").apply { writeBytes(ByteArray(1)) }

        ApkCache.prune(context, "1.0.5")

        assertFalse(older.exists())
    }
}
