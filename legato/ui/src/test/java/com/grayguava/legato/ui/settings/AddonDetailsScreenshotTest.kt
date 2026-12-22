package com.grayguava.legato.ui.settings

import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.core.app.ApplicationProvider
import com.grayguava.legato.settings.AddonEntry
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.ui.theme.LegatoTheme
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The addon details popup: URL, a flat Test row, then Cancel | Remove addon. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class AddonDetailsScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Test fun detailsPopup() {
        AppSettings.init(ApplicationProvider.getApplicationContext<android.app.Application>())
        compose.setContent {
            LegatoTheme {
                AddonDetailsDialog(
                    entry = AddonEntry(baseUrl = "https://addon.example.com", name = "My FLACs"),
                    onDismiss = {},
                    onRemove = {},
                )
            }
        }
        compose.waitForIdle()
        compose.onNodeWithText("Test connection").assertIsDisplayed()
        compose.onNodeWithText("Remove addon").assertIsDisplayed()
        compose.onNodeWithText("Cancel").assertIsDisplayed()
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        File("build/screenshots/addon-details.png").apply { parentFile!!.mkdirs() }.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
