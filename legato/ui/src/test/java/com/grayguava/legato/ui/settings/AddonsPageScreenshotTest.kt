package com.grayguava.legato.ui.settings

import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.ui.theme.LegatoTheme
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The Add-ons page empty: the URL field, its Add button, and the empty-state line. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class AddonsPageScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Test fun emptyAddons() {
        AppSettings.init(ApplicationProvider.getApplicationContext<android.app.Application>())
        compose.setContent {
            LegatoTheme {
                AddonsPage()
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Add addon").assertIsDisplayed()
        compose.onNodeWithText("No add-ons yet.", substring = true).assertIsDisplayed()
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        File("build/screenshots/addons.png").apply { parentFile!!.mkdirs() }.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
