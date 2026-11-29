package com.grayguava.legato.ui.player

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.media3.common.Player
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.asImage
import coil3.test.FakeImageLoaderEngine
import com.grayguava.legato.base.model.Song
import com.grayguava.legato.library.LibraryStore
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.settings.InterfaceSettings
import com.grayguava.legato.settings.SoundSettings
import com.grayguava.legato.ui.components.PlayerMorph
import com.grayguava.legato.ui.theme.LegatoTheme
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The lyrics view's gestures: a sideways swipe skips, back returns to the cover, no share button. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = Application::class)
class LyricsGesturesTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private var next = 0
    private var previous = 0

    @Before fun setup() {
        val context = ApplicationProvider.getApplicationContext<Application>()
        AppSettings.init(context)
        LibraryStore.init(context)
        PlayerMorph.playerCover = null
        PlayerMorph.lastPlayerCover = null
        PlayerMorph.flying = false
        val bitmap = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.CYAN) }
        SingletonImageLoader.setUnsafe(ImageLoader.Builder(context).components {
            add(FakeImageLoaderEngine.Builder().default(BitmapDrawable(context.resources, bitmap).asImage()).build())
        }.coroutineContext(Dispatchers.Unconfined).build())
    }

    @Test fun aSwipeLeftPlaysTheNextSong() {
        openLyrics()
        compose.onNodeWithText("No lyrics found for this track").performTouchInput {
            swipe(Offset(width * 0.9f, centerY), Offset(width * 0.1f, centerY), durationMillis = 300)
        }
        compose.waitForIdle()
        assertEquals(1, next)
        assertEquals(0, previous)
    }

    @Test fun aSwipeRightPlaysThePreviousSong() {
        openLyrics()
        compose.onNodeWithText("No lyrics found for this track").performTouchInput {
            swipe(Offset(width * 0.1f, centerY), Offset(width * 0.9f, centerY), durationMillis = 300)
        }
        compose.waitForIdle()
        assertEquals(0, next)
        assertEquals(1, previous)
    }

    @Test fun backFromTheLyricsGoesToTheCoverNotTheMiniPlayer() {
        openLyrics()
        compose.onNodeWithText("No lyrics found for this track").assertIsDisplayed()
        compose.runOnUiThread { compose.activity.onBackPressedDispatcher.onBackPressed() }
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
        // The cover is back; the words are parked out of sight, and the player itself is still open.
        compose.onNodeWithText("No lyrics found for this track").assertIsNotDisplayed()
        assertFalse(compose.activity.isFinishing)
    }

    @Test fun theShareButtonIsGone() {
        openLyrics()
        compose.onNodeWithContentDescription("Share lyrics").assertDoesNotExist()
    }

    private fun openLyrics() {
        val song = Song("test", "Test track", "Test artist", "https://covers.invalid/test.jpg", "3:00")
        val state = PlayerUiState(
            song = song, isPlaying = true, isBuffering = false, hasNext = true,
            shuffle = false, repeatMode = Player.REPEAT_MODE_OFF, durationMs = 180_000,
            lyrics = LyricsState.NotFound, queue = listOf(song), currentIndex = 0, upNext = emptyList(),
            sound = SoundSettings(), source = null,
            ui = InterfaceSettings(liquidGlass = false, reduceAnimation = true),
        )
        compose.setContent {
            LegatoTheme {
                PlayerLayout(
                    state, { 30_000L }, { 60_000L },
                    PlayerActions(
                        togglePlay = {}, next = { next++ }, previous = { previous++ },
                        toggleShuffle = {}, cycleRepeat = {}, seekTo = {}, playIndex = {},
                        removeIndex = {}, collapse = {},
                    ),
                )
            }
        }
        compose.mainClock.advanceTimeBy(32)
        compose.onNodeWithContentDescription("Lyrics").performClick()
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
    }
}
