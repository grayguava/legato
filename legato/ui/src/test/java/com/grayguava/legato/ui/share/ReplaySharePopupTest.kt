package com.grayguava.legato.ui.share

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.grayguava.legato.library.history.ReplaySummary
import com.grayguava.legato.library.history.TopEntry
import com.grayguava.legato.settings.AppSettings
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/** The Replay share popup shows the card, with Save, Share and Close. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class ReplaySharePopupTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Test fun showsCardWithSaveShareClose() {
        AppSettings.init(ApplicationProvider.getApplicationContext())
        fun entry(key: String, title: String, subtitle: String) =
            TopEntry(key, title, subtitle, null, 3, 3 * 60_000L, null)
        val summary = ReplaySummary(
            totalPlays = 36,
            listenedMs = 108 * 60_000L,
            songCount = 8,
            artistCount = 7,
            albumCount = 3,
            topSongs = (0 until 5).map { entry("s$it", "Song s$it", "Artist $it") },
            topArtists = (0 until 5).map { entry("a$it", "Artist $it", "") },
            topAlbums = (0 until 3).map { entry("al$it", "Album $it", "Artist $it") },
        )
        compose.setContent {
            MaterialTheme(darkColorScheme(primary = Color(0xFFFF8A65))) {
                Box(Modifier.fillMaxSize().background(Color(0xFF101014)))
                ReplaySharePopup(summary, "Last 4 weeks", onDismiss = {})
            }
        }
        compose.mainClock.advanceTimeBy(1_500)
        compose.waitForIdle()
        // The card is drawn on a worker thread; let it land before the shot.
        Thread.sleep(800)
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
        compose.onNodeWithText("Share my Replay").assertIsDisplayed()
        compose.onNodeWithText("Your minutes, songs, artists and albums, in one picture.").assertIsDisplayed()
        compose.onNodeWithText("Save").assertIsDisplayed()
        compose.onNodeWithText("Share").assertIsDisplayed()
        compose.onNodeWithText("Close").assertIsDisplayed()

        val back = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(back.width, back.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        back.draw(canvas)
        val popup = ShadowDialog.getLatestDialog().window!!.decorView
        canvas.translate((back.width - popup.width) / 2f, (back.height - popup.height) / 2f)
        popup.draw(canvas)
        File("build/screenshots/share/replay-popup.png").apply { parentFile!!.mkdirs() }.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
