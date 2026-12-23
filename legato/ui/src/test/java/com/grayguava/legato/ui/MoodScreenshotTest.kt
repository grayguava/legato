package com.grayguava.legato.ui

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.asImage
import coil3.test.FakeImageLoaderEngine
import com.grayguava.sourcegato.api.browse.HomeShelf
import com.grayguava.sourcegato.api.browse.ShelfItem
import com.grayguava.legato.ui.moods.MoodScreen
import java.io.File
import kotlinx.coroutines.Dispatchers
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/**
 * Draws a mood page to build/screenshots. Covers are solid colours served from
 * a fake image loader, so the page shows as it would with real art.
 */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class MoodScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Before fun fakeCovers() {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        com.grayguava.legato.settings.AppSettings.init(context)
        // Robolectric's software canvas cannot draw the liquid RuntimeShader glass
        // the back button now uses; exercise its static layout instead.
        com.grayguava.legato.settings.AppSettings.setGlassMode(com.grayguava.legato.settings.GlassMode.MATERIAL)
        val engine = FakeImageLoaderEngine.Builder().apply {
            mapOf("chill" to 0xFF17395C, "pop" to 0xFF8A6A12).forEach { (name, argb) ->
                val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(argb.toInt()) }
                intercept(
                    { it is String && it.substringBefore('?').endsWith("/$name.png") },
                    android.graphics.drawable.BitmapDrawable(context.resources, bmp).asImage(),
                )
            }
        }.build()
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(context).components { add(engine) }.coroutineContext(Dispatchers.Unconfined).build(),
        )
    }

    @Test fun moodPage() {
        ScreenCache.put(
            "mood:FEmusic_chill:null",
            listOf(
                HomeShelf("youtube", 
                    "Playlists",
                    listOf("Chill hits", "Late night", "Soft focus").map {
                        ShelfItem("youtube", it, "Playlist", "https://covers.invalid/chill.png", null, "VL$it")
                    },
                ),
            ),
        )
        shoot("mood-page") { MoodScreen("Chill", "FEmusic_chill", null, PaddingValues(), {}, {}, { _, _, _ -> }) }
    }

    @Test fun genrePage() {
        ScreenCache.put(
            "mood:FEmusic_moods_and_genres_category:pop",
            listOf(
                HomeShelf("youtube", 
                    "Playlists",
                    listOf(ShelfItem("youtube", "Pop hits", "Playlist", "https://covers.invalid/pop.png", null, "VLPop")),
                ),
            ),
        )
        shoot("genre-page") {
            MoodScreen("Pop", "FEmusic_moods_and_genres_category", "pop", PaddingValues(), {}, {}, { _, _, _ -> })
        }
    }

    private fun shoot(name: String, content: @Composable () -> Unit) {
        compose.setContent {
            com.grayguava.legato.ui.theme.LegatoTheme {
                androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        content()
                    }
                }
            }
        }
        // The gradient colour is read off the cover on a background thread, so
        // let that land and repaint before the shot.
        repeat(6) { compose.waitForIdle(); Thread.sleep(120) }
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
