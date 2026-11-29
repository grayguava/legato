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
import com.grayguava.legato.base.model.Song
import com.grayguava.legato.library.LibraryStore
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.settings.InterfaceSettings
import com.grayguava.legato.settings.SoundSettings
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

/** The compact song details row on the lyrics view: over the words, or under them when asked. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = Application::class)
class LyricsHeaderTest {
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

    @Test fun theDetailsSitOverTheWordsByDefault() = open(lyricsHeaderBottom = false) { title ->
        assertTrue("Details should be in the top half, not at ${title.top}", title.top < compose.onRoot().fetchSemanticsNode().boundsInRoot.height * 0.5f)
    }

    @Test fun theDetailsCanSitUnderTheWords() = open(lyricsHeaderBottom = true) { title ->
        assertTrue("Details should be in the bottom half, not at ${title.top}", title.top > compose.onRoot().fetchSemanticsNode().boundsInRoot.height * 0.5f)
    }

    @Test fun theSourceSitsJustAboveTheDetails() = open(
        lyricsHeaderBottom = false,
        lyrics = LyricsState.Found(com.grayguava.legato.lyrics.Lyrics.Plain("Some words", "LRCLIB")),
    ) { title ->
        val source = compose.onNodeWithText("Lyrics from LRCLIB").fetchSemanticsNode().boundsInRoot
        assertTrue("Source should sit above the details: $source vs $title", source.bottom <= title.top)
    }

    private fun open(
        lyricsHeaderBottom: Boolean,
        lyrics: LyricsState = LyricsState.NotFound,
        check: (androidx.compose.ui.geometry.Rect) -> Unit,
    ) {
        val song = Song("test", "Test track", "Test artist", "https://covers.invalid/test.jpg", "3:00")
        val state = PlayerUiState(
            song = song, isPlaying = true, isBuffering = false, hasNext = true,
            shuffle = false, repeatMode = Player.REPEAT_MODE_OFF, durationMs = 180_000,
            lyrics = lyrics, queue = listOf(song), currentIndex = 0, upNext = emptyList(),
            sound = SoundSettings(), source = null,
            ui = InterfaceSettings(liquidGlass = false, reduceAnimation = true, lyricsHeaderBottom = lyricsHeaderBottom),
        )
        compose.setContent {
            LegatoTheme {
                PlayerLayout(state, { 30_000L }, { 60_000L }, PlayerActions({}, {}, {}, {}, {}, {}, {}, {}, {}))
            }
        }
        compose.mainClock.advanceTimeBy(32)
        compose.onNodeWithContentDescription("Lyrics").performClick()
        compose.mainClock.advanceTimeBy(600)
        compose.waitForIdle()
        check(compose.onNodeWithText("Test track").fetchSemanticsNode().boundsInRoot)
    }
}
