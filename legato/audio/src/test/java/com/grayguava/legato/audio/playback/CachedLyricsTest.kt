package com.grayguava.legato.audio.playback

import android.app.Application
import androidx.media3.common.util.UnstableApi
import androidx.test.core.app.ApplicationProvider
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@UnstableApi
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = Application::class)
class CachedLyricsTest {
    private val context: Application = ApplicationProvider.getApplicationContext()

    @Before
    fun emptyTheCache() {
        AudioCache.clear(context)
    }

    /** Puts [bytes] of audio in the cache under [key], as a completed fetch would. */
    private fun keep(key: String, bytes: Int = 2048) {
        val cache = AudioCache.get(context)
        cache.startReadWriteNonBlocking(key, 0, bytes.toLong())
        val file = cache.startFile(key, 0, bytes.toLong())
        file.writeBytes(ByteArray(bytes))
        cache.commitFile(file, bytes.toLong())
    }

    /** Backdates [videoId]'s kept lyrics, as if they had waited a day for audio. */
    private fun age(videoId: String) {
        val file = File(context.cacheDir, "lyrics/$videoId.json")
        file.setLastModified(System.currentTimeMillis() - 2L * 24 * 60 * 60 * 1000)
    }

    @Test
    fun lyricsKeptWithATrackComeBack() {
        keep("iiiiiiii1")
        AudioCache.saveLyrics(context, "iiiiiiii1", """{"text":"hi"}""")
        assertEquals("""{"text":"hi"}""", AudioCache.lyrics(context, "iiiiiiii1"))
    }

    @Test
    fun bothCopiesOfATrackCarryTheSameLyrics() {
        keep("jjjjjjjj1", 2048)
        keep("jjjjjjjj1:hq", 4096)
        AudioCache.saveLyrics(context, "jjjjjjjj1", "words")
        assertEquals("words", AudioCache.lyrics(context, "jjjjjjjj1"))
    }

    @Test
    fun lyricsFoundBeforeTheAudioIsCachedAreKept() {
        // The usual order: the lookup answers while the stream is still resolving.
        AudioCache.saveLyrics(context, "llllllll1", "words")
        assertEquals("words", AudioCache.lyrics(context, "llllllll1"))
    }

    @Test
    fun removingATrackTakesItsLyrics() {
        keep("kkkkkkkk1")
        AudioCache.saveLyrics(context, "kkkkkkkk1", "words")
        AudioCache.remove(context, "kkkkkkkk1")
        assertNull(AudioCache.lyrics(context, "kkkkkkkk1"))
    }

    @Test
    fun clearingTheCacheTakesTheLyricsToo() {
        keep("nnnnnnnn1")
        AudioCache.saveLyrics(context, "nnnnnnnn1", "words")
        AudioCache.clear(context)
        assertNull(AudioCache.lyrics(context, "nnnnnnnn1"))
    }

    @Test
    fun turningTheSettingOffDropsTheLyricsButKeepsTheAudio() {
        keep("mmmmmmmm1")
        AudioCache.saveLyrics(context, "mmmmmmmm1", "words")
        AudioCache.clearLyrics(context)
        assertNull(AudioCache.lyrics(context, "mmmmmmmm1"))
        assertTrue(AudioCache.holds(context, "mmmmmmmm1"))
    }

    @Test
    fun aSweepLeavesFreshLyricsAlone() = runBlocking {
        // Saved before the first span was committed: the sweep must not take them.
        AudioCache.saveLyrics(context, "oooooooo1", "words")
        AudioCache.tracks(context)
        assertEquals("words", AudioCache.lyrics(context, "oooooooo1"))
    }

    @Test
    fun aSweepDropsLyricsWhoseAudioNeverArrived() = runBlocking {
        AudioCache.saveLyrics(context, "pppppppp1", "words")
        age("pppppppp1")
        AudioCache.tracks(context)
        assertNull(AudioCache.lyrics(context, "pppppppp1"))
    }

    @Test
    fun aSweepKeepsLyricsWhileTheirAudioIsHere() = runBlocking {
        keep("qqqqqqqq1")
        AudioCache.saveLyrics(context, "qqqqqqqq1", "words")
        age("qqqqqqqq1")
        AudioCache.tracks(context)
        assertEquals("words", AudioCache.lyrics(context, "qqqqqqqq1"))
    }
}
