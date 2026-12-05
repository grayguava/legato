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
import androidx.compose.ui.test.performClick
import androidx.test.core.app.ApplicationProvider
import com.grayguava.legato.base.model.Song
import com.grayguava.legato.settings.AppSettings
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/** The share popup shows the card, a Story/Card switch and Save, Share and Close. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class LyricCardPopupTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Test fun switchesStoryAndCard() {
        AppSettings.init(ApplicationProvider.getApplicationContext())
        val lines = listOf(
            "Oh Danny boy, the pipes, the pipes are calling",
            "From glen to glen, and down the mountain side",
            "The summer's gone, and all the roses falling",
            "'Tis you, 'tis you must go and I must bide",
            "But come ye back when summer's in the meadow",
            "Or when the valley's hushed and white with snow",
        )
        compose.setContent {
            MaterialTheme(darkColorScheme(primary = Color(0xFFFF8A65))) {
                Box(Modifier.fillMaxSize().background(Color(0xFF101014)))
                LyricCardPopup(Song("x", "Danny Boy", "Johnny Cash", null), lines, onDismiss = {})
            }
        }
        compose.mainClock.advanceTimeBy(1_500)
        compose.waitForIdle()
        compose.onNodeWithText("Share lyrics").assertIsDisplayed()
        compose.onNodeWithText("Story").assertIsDisplayed()
        compose.onNodeWithText("Card").assertIsDisplayed()
        compose.onNodeWithText("Save").assertIsDisplayed()
        compose.onNodeWithText("Share").assertIsDisplayed()
        compose.onNodeWithText("Close").assertIsDisplayed()
        compose.onNodeWithText("Story").performClick()
        // Let the switch recompose, then let the story card's worker draw land before the shot.
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()
        Thread.sleep(800)
        compose.mainClock.advanceTimeBy(500)
        compose.waitForIdle()

        val back = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(back.width, back.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        back.draw(canvas)
        val popup = ShadowDialog.getLatestDialog().window!!.decorView
        canvas.translate((back.width - popup.width) / 2f, (back.height - popup.height) / 2f)
        popup.draw(canvas)
        File("build/screenshots/share/lyrics-popup.png").apply { parentFile!!.mkdirs() }.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
