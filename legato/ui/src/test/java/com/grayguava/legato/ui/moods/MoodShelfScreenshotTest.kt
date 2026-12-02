package com.grayguava.legato.ui.moods

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import com.grayguava.legato.base.model.MoodGenre
import com.grayguava.legato.base.model.MoodGenreSection
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** Draws Home's mood row so its colours and emblems can be looked at. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class MoodShelfScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    private val sections = listOf(
        MoodGenreSection(
            "Moods",
            listOf("Chill", "Commute", "Energize", "Feel good", "Focus", "Gaming", "Party", "Romance", "Sad", "Sleep", "Workout")
                .map { MoodGenre(it, "FEmusic_moods_and_genres_category", it.lowercase()) },
        ),
    )

    private val moods = orderedMoods(sections).take(MOOD_ROW_SIZE)

    @Test fun row() = shoot("mood-row")

    @Test @Config(qualifiers = "w900dp-h700dp-xxhdpi") fun rowOnATablet() = shoot("mood-row-tablet")

    @Test fun grid() = shoot("mood-grid") {
        com.grayguava.legato.ui.ScreenCache.put("moods", sections)
        com.grayguava.legato.ui.moods.MoodGridScreen(PaddingValues(), {}, {})
    }

    @Test @Config(qualifiers = "w900dp-h700dp-xxhdpi") fun gridOnATablet() = shoot("mood-grid-tablet") {
        com.grayguava.legato.ui.ScreenCache.put("moods", sections)
        com.grayguava.legato.ui.moods.MoodGridScreen(PaddingValues(), {}, {})
    }

    private fun shoot(name: String, content: @Composable () -> Unit = {
        MoodRow(moods, still = true, onMoodClick = {}, onShowAll = {})
    }) {
        compose.setContent {
            com.grayguava.legato.ui.theme.LegatoTheme {
                androidx.compose.material3.Surface(color = MaterialTheme.colorScheme.background) {
                    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
                        content()
                    }
                }
            }
        }
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
