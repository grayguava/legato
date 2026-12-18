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
import androidx.test.core.app.ApplicationProvider
import coil3.ImageLoader
import coil3.SingletonImageLoader
import coil3.asImage
import coil3.test.FakeImageLoaderEngine
import com.grayguava.sourcegato.api.browse.MoodGenre
import com.grayguava.sourcegato.api.browse.MoodGenreSection
import java.io.File
import kotlinx.coroutines.Dispatchers
import org.junit.Before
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
        MoodGenreSection("youtube", 
            "Moods",
            listOf("Chill", "Commute", "Energize", "Feel good", "Focus", "Gaming", "Party", "Romance", "Sad", "Sleep", "Workout")
                .map { MoodGenre("youtube", it, "FEmusic_moods_and_genres_category", it.lowercase()) },
        ),
    )

    private val moods = orderedMoods(sections).take(MOOD_ROW_SIZE)

    private val genreSection = MoodGenreSection("youtube", 
        "Genres",
        listOf("Pop", "Hip-hop", "Rock", "R&B & soul", "Dance & electronic", "Indie & alternative", "Jazz", "Classical")
            .mapIndexed { i, title ->
                MoodGenre("youtube", title, "FEmusic_moods_and_genres_category", title.lowercase(), "https://covers.invalid/genre$i.png")
            },
    )

    @Before fun fakeCovers() {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        val colours = listOf(0xFF8A6A12, 0xFF4B2166, 0xFF3A3A3A, 0xFF7A1B4E, 0xFF0E5561, 0xFF2F5A2A, 0xFF5B3A22, 0xFF14554A)
        val engine = FakeImageLoaderEngine.Builder().apply {
            colours.forEachIndexed { i, argb ->
                val bmp = Bitmap.createBitmap(64, 64, Bitmap.Config.ARGB_8888).apply { eraseColor(argb.toInt()) }
                intercept(
                    { it is String && it.substringBefore('?').endsWith("/genre$i.png") },
                    android.graphics.drawable.BitmapDrawable(context.resources, bmp).asImage(),
                )
            }
        }.build()
        SingletonImageLoader.setUnsafe(
            ImageLoader.Builder(context).components { add(engine) }.coroutineContext(Dispatchers.Unconfined).build(),
        )
    }

    @Test fun row() = shoot("mood-row")

    @Test fun genreRow() = shoot("genre-row") {
        GenreRow(orderedGenres(listOf(genreSection)), onGenreClick = {})
    }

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
        // Genre covers load off the fake engine on another thread; let them land.
        repeat(4) { compose.waitForIdle(); Thread.sleep(120) }
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        val dir = File("build/screenshots").apply { mkdirs() }
        File(dir, "$name.png").outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
