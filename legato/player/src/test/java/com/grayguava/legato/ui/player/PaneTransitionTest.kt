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

    @Test fun lyricsShrinksBeforeReachingTheHeader() = transition("Lyrics")
    @Test fun queueShrinksBeforeReachingTheHeader() = transition("Queue")

    private fun transition(pane: String) {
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
        compose.onNodeWithContentDescription(pane).performClick()
        compose.mainClock.advanceTimeByFrame()
        val start = compose.onNodeWithTag("pane-cover-flight").fetchSemanticsNode().boundsInRoot
        compose.mainClock.advanceTimeBy(96)
        val middle = compose.onNodeWithTag("pane-cover-flight").fetchSemanticsNode().boundsInRoot
        assertTrue("Cover must move during the transition instead of appearing in the corner later", middle.width < start.width * .95f)
        // The cover lands on the details row: under the words for lyrics, in the header for the queue.
        val drop = middle.center.y - start.center.y
        assertTrue(
            if (pane == "Lyrics") "The cover should shrink toward the details row at the foot, not the old header"
            else "The cover should shrink toward the queue's header, not the foot",
            if (pane == "Lyrics") drop > 0f else drop < 0f,
        )
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithTag("pane-cover-flight").assertDoesNotExist()
        compose.onNodeWithContentDescription(pane).performClick()
        compose.mainClock.advanceTimeByFrame()
        val returning = compose.onNodeWithTag("pane-cover-flight").fetchSemanticsNode().boundsInRoot
        compose.mainClock.advanceTimeBy(96)
        val grown = compose.onNodeWithTag("pane-cover-flight").fetchSemanticsNode().boundsInRoot
        assertTrue("Cover must grow back continuously", grown.width > returning.width * 1.05f)
        compose.mainClock.advanceTimeBy(600)
        compose.onNodeWithTag("pane-cover-flight").assertDoesNotExist()
    }
}
