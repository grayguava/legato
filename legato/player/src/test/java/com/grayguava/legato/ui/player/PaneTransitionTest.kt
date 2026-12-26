package com.grayguava.legato.ui.player

import android.app.Application
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.drawable.BitmapDrawable
import androidx.compose.ui.test.*
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.media3.common.Player
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.asImage
import coil3.test.FakeImageLoaderEngine
import com.grayguava.legato.library.LibraryStore
import com.grayguava.legato.base.model.Song
import com.grayguava.legato.settings.*
import com.grayguava.legato.ui.components.PlayerMorph
import com.grayguava.legato.ui.theme.LegatoTheme
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = Application::class)
class PaneTransitionTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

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

    @Test fun lyricsFadesInAndBackOut() = transition("Lyrics", "No lyrics found for this track")

    @Test fun queueFadesInAndBackOut() = transition("Queue", "Queue")

    private fun transition(pane: String, content: String) {
        val song = Song("test", "Test track", "Test artist", "https://covers.invalid/test.jpg", "3:00")
        val state = PlayerUiState(
            song = song, isPlaying = true, isBuffering = false, hasNext = true,
            shuffle = false, repeatMode = Player.REPEAT_MODE_OFF, durationMs = 180_000,
            lyrics = LyricsState.NotFound, queue = listOf(song), currentIndex = 0, upNext = emptyList(),
            sound = SoundSettings(), source = null,
            ui = InterfaceSettings(liquidGlass = false, reduceAnimation = false),
        )
        compose.mainClock.autoAdvance = false
        compose.setContent {
            LegatoTheme() {
                PlayerLayout(state, { 30_000L }, { 60_000L }, PlayerActions({}, {}, {}, {}, {}, {}, {}, {}, {}))
            }
        }
        compose.mainClock.advanceTimeBy(32)
        // The cover is up first: the list's content is parked out of sight.
        compose.onNodeWithText(content).assertDoesNotExist()
        compose.onNodeWithContentDescription(pane).performClick()
        // Mid-fade both pages are on stage at once.
        compose.mainClock.advanceTimeBy(200)
        compose.onNodeWithText(content).assertExists()
        assertTrue(compose.onAllNodesWithText("Test track").fetchSemanticsNodes().isNotEmpty())
        // Settled: the list is shown.
        compose.mainClock.advanceTimeByFrame()
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithText(content).assertIsDisplayed()
        compose.onNodeWithContentDescription(pane).performClick()
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
        compose.onNodeWithText(content).assertIsNotDisplayed()
    }
}
