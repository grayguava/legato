package com.grayguava.legato.base.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ReleaseTest {
    private val answer = """
        {
          "tag_name": "v1.2.3",
          "draft": false,
          "prerelease": false,
          "assets": [
            {
              "name": "legato-1.2.3-arm64-v8a.apk",
              "browser_download_url": "https://example.test/legato-1.2.3-arm64-v8a.apk"
            },
            {
              "name": "legato-1.2.3-universal.apk",
              "browser_download_url": "https://example.test/legato-1.2.3-universal.apk"
            },
            {
              "name": "legato-1.2.3.sha256",
              "browser_download_url": "https://example.test/legato-1.2.3.sha256"
            }
          ]
        }
    """.trimIndent()

    private val files = listOf(
        ReleaseFile("legato-1.2.3-arm64-v8a.apk", "https://example.test/arm64"),
        ReleaseFile("legato-1.2.3-armeabi-v7a.apk", "https://example.test/v7a"),
        ReleaseFile("legato-1.2.3-universal.apk", "https://example.test/universal"),
    )

    @Test
    fun `the tag gives the version, without its v`() {
        val release = parseRelease(answer)!!

        assertEquals("v1.2.3", release.tag)
        assertEquals("1.2.3", release.version)
    }

    @Test
    fun `every asset is kept by name and url`() {
        val release = parseRelease(answer)!!

        assertEquals(3, release.files.size)
        assertEquals("legato-1.2.3.sha256", release.files.last().name)
        assertEquals("https://example.test/legato-1.2.3.sha256", release.files.last().url)
    }

    @Test
    fun `a json body without a release is null`() {
        assertNull(parseRelease("{}"))
        assertNull(parseRelease("not json"))
        assertNull(parseRelease("""{"message":"API rate limit exceeded"}"""))
    }

    @Test
    fun `an asset without a name or a url is left out`() {
        val release = parseRelease(
            """{"tag_name":"v1.0.0","assets":[{"name":"only-a-name.apk"},{"name":"","browser_download_url":"https://x"}]}""",
        )!!

        assertTrue(release.files.isEmpty())
    }

    @Test
    fun `the phone's own architecture is picked first`() {
        assertEquals("https://example.test/arm64", Release("v1.2.3", "1.2.3", files).apkFor(listOf("arm64-v8a", "armeabi-v7a"))?.url)
    }

    @Test
    fun `a phone the release has no build for gets the universal apk`() {
        assertEquals("https://example.test/universal", Release("v1.2.3", "1.2.3", files).apkFor(listOf("riscv64"))?.url)
    }

    @Test
    fun `no apk at all is null`() {
        assertNull(Release("v1.2.3", "1.2.3", emptyList()).apkFor(listOf("arm64-v8a")))
    }

    @Test
    fun `the checksum is the line for that apk, out of several`() {
        val hash = "a".repeat(64)
        val other = "b".repeat(64)
        val text = "$other  ./legato-1.2.3-universal.apk\n$hash  ./legato-1.2.3-arm64-v8a.apk\n"

        assertEquals(hash, checksumFor(text, ReleaseFile("legato-1.2.3-arm64-v8a.apk", "https://x")))
    }

    @Test
    fun `a checksum line with no leading dot and slash still matches`() {
        val hash = "c".repeat(64)

        assertEquals(hash, checksumFor("$hash  legato-1.2.3-arm64-v8a.apk", ReleaseFile("legato-1.2.3-arm64-v8a.apk", "https://x")))
    }

    @Test
    fun `a hash for another file is not taken`() {
        val text = "${"a".repeat(64)}  ./legato-1.2.3-universal.apk"

        assertNull(checksumFor(text, ReleaseFile("legato-1.2.3-arm64-v8a.apk", "https://x")))
    }

    @Test
    fun `a line that holds nothing like a hash is skipped`() {
        assertNull(checksumFor("not a checksum file", ReleaseFile("legato-1.2.3-arm64-v8a.apk", "https://x")))
    }

    @Test
    fun `a file holding one bare hash is that apk's`() {
        val hash = "d".repeat(64)

        assertEquals(hash, checksumFor(hash + "\n", ReleaseFile("legato-1.2.3-arm64-v8a.apk", "https://x")))
    }

    @Test
    fun `a checksum line that marks binary mode still matches its file`() {
        val hash = "e".repeat(64)

        assertEquals(hash, checksumFor("$hash *legato-1.2.3-arm64-v8a.apk", ReleaseFile("legato-1.2.3-arm64-v8a.apk", "https://x")))
    }

    @Test
    fun `a binary marker in front of the relative path still matches`() {
        val hash = "f".repeat(64)

        assertEquals(hash, checksumFor("$hash *./legato-1.2.3-arm64-v8a.apk", ReleaseFile("legato-1.2.3-arm64-v8a.apk", "https://x")))
    }

    @Test
    fun `the apk's own checksum file is preferred over one listing every apk`() {
        val apk = ReleaseFile("legato-1.2.3-arm64-v8a.apk", "https://x")
        val release = Release(
            "v1.2.3", "1.2.3",
            listOf(apk, ReleaseFile("legato-1.2.3.sha256", "https://x/all"), ReleaseFile("legato-1.2.3-arm64-v8a.apk.sha256", "https://x/one")),
        )

        assertEquals("https://x/one", release.checksumAssetFor(apk)?.url)
    }

    @Test
    fun `one listing every apk is the fallback`() {
        val apk = ReleaseFile("legato-1.2.3-arm64-v8a.apk", "https://x")
        val release = Release("v1.2.3", "1.2.3", listOf(apk, ReleaseFile("legato-1.2.3.sha256", "https://x/all")))

        assertEquals("https://x/all", release.checksumAssetFor(apk)?.url)
    }

    @Test
    fun `a release with no checksum at all has nowhere to look`() {
        val apk = ReleaseFile("legato-1.2.3-arm64-v8a.apk", "https://x")

        assertNull(Release("v1.2.3", "1.2.3", listOf(apk)).checksumAssetFor(apk))
    }

    @Test
    fun `underscored names pick the same apk`() {
        val underscored = listOf(
            ReleaseFile("legato_1.2.3_arm64-v8a.apk", "https://example.test/arm64"),
            ReleaseFile("legato_1.2.3_x86_64.apk", "https://example.test/x86"),
            ReleaseFile("legato_1.2.3_universal.apk", "https://example.test/universal"),
        )
        val release = Release("v1.2.3", "1.2.3", underscored)

        assertEquals("https://example.test/x86", release.apkFor(listOf("x86_64"))?.url)
        assertEquals("https://example.test/universal", release.apkFor(listOf("riscv64"))?.url)
    }

    @Test
    fun `bare architecture names pick the same apk`() {
        val bare = listOf(
            ReleaseFile("arm64-v8a.apk", "https://example.test/arm64"),
            ReleaseFile("x86_64.apk", "https://example.test/x86"),
            ReleaseFile("universal.apk", "https://example.test/universal"),
        )
        val release = Release("v1.2.3", "1.2.3", bare)

        assertEquals("https://example.test/arm64", release.apkFor(listOf("arm64-v8a", "armeabi-v7a"))?.url)
        assertEquals("https://example.test/x86", release.apkFor(listOf("x86_64"))?.url)
        assertEquals("https://example.test/universal", release.apkFor(listOf("riscv64"))?.url)
    }

    @Test
    fun `a bare name wins over a legacy versioned name for the same architecture`() {
        val mixed = listOf(
            ReleaseFile("legato_1.2.3_arm64-v8a.apk", "https://example.test/legacy"),
            ReleaseFile("arm64-v8a.apk", "https://example.test/bare"),
        )
        val release = Release("v1.2.3", "1.2.3", mixed)

        assertEquals("https://example.test/bare", release.apkFor(listOf("arm64-v8a"))?.url)
    }

    @Test
    fun `the phone's own architecture still wins over naming form`() {
        val mixed = listOf(
            ReleaseFile("legato_1.2.3_arm64-v8a.apk", "https://example.test/arm64-legacy"),
            ReleaseFile("armeabi-v7a.apk", "https://example.test/v7a-bare"),
        )
        val release = Release("v1.2.3", "1.2.3", mixed)

        assertEquals("https://example.test/arm64-legacy", release.apkFor(listOf("arm64-v8a", "armeabi-v7a"))?.url)
    }

    @Test
    fun `x86_64 is not confused with a shorter architecture`() {
        val release = Release("v1.2.3", "1.2.3", files + ReleaseFile("legato-1.2.3-x86_64.apk", "https://example.test/x86"))

        assertEquals("https://example.test/x86", release.apkFor(listOf("x86_64"))?.url)
    }

    @Test
    fun `a later version is newer`() {
        assertTrue(isNewerVersion("1.0.6", "1.0.5"))
        assertTrue(isNewerVersion("1.1.0", "1.0.9"))
        assertTrue(isNewerVersion("2.0.0", "1.9.9"))
        assertTrue(isNewerVersion("v1.2.3", "1.2.2"))
    }

    @Test
    fun `ten is after nine, not before it`() {
        assertTrue(isNewerVersion("1.0.10", "1.0.9"))
        assertFalse(isNewerVersion("1.0.9", "1.0.10"))
    }

    @Test
    fun `the same or an older version is not newer`() {
        assertFalse(isNewerVersion("1.0.5", "1.0.5"))
        assertFalse(isNewerVersion("1.0.4", "1.0.5"))
        assertFalse(isNewerVersion("1.0", "0.9.9"))
    }

    @Test
    fun `a version is the code the build gives it`() {
        assertEquals(10_005, versionCodeOf("1.0.5"))
        assertEquals(10_230, versionCodeOf("v1.2.30"))
        assertEquals(0, versionCodeOf("nightly"))
    }
}
