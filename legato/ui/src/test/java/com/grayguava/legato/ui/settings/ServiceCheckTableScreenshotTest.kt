package com.grayguava.legato.ui.settings

import android.graphics.Bitmap
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.unit.dp
import com.grayguava.legato.ui.theme.LegatoTheme
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** The service check's table, with every kind of answer: ok, another status, no answer, blocked. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class ServiceCheckTableScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Test fun everyGroupLinesUpTheSameWay() {
        val groups = listOf(
            CheckGroup(
                "Audio sources",
                listOf(
                    CheckTarget("YouTube Music API", "https://music.youtube.com"),
                    CheckTarget("Audio streams", "https://redirector.googlevideo.com"),
                    CheckTarget("Thumbnails", "https://i.ytimg.com"),
                    CheckTarget("Artist images", "https://yt3.ggpht.com"),
                ),
            ),
            CheckGroup(
                "Lyrics sources",
                listOf(
                    CheckTarget("LrcRed", "https://lrc.red"),
                    CheckTarget("Paxsenix", "https://lyrics.paxsenix.org"),
                    CheckTarget("LRCLIB", "https://lrclib.net"),
                ),
            ),
            CheckGroup(
                "Cover art sources",
                listOf(
                    CheckTarget("Deezer", "https://api.deezer.com"),
                    CheckTarget("Cover Art Archive", "https://musicbrainz.org"),
                ),
            ),
            CheckGroup(
                "Miscellaneous",
                listOf(
                    CheckTarget("Google accounts", "https://accounts.google.com"),
                    CheckTarget("Google sign-in", "https://gds.google.com"),
                ),
            ),
        )
        val results = listOf(
            NetworkProbe(groups[0].targets[0], status = 200, ms = 120),
            NetworkProbe(groups[0].targets[1], status = 403, ms = 85),
            NetworkProbe(groups[0].targets[2], status = 200, ms = 40),
            NetworkProbe(groups[0].targets[3], status = 200, ms = 65),
            NetworkProbe(groups[1].targets[0], status = 200, ms = 210),
            NetworkProbe(groups[1].targets[1], error = "No answer"),
            NetworkProbe(groups[1].targets[2], status = 200, ms = 95),
            NetworkProbe(groups[2].targets[0], status = 200, ms = 130),
            NetworkProbe(groups[2].targets[1], status = 200, ms = 110),
            NetworkProbe(groups[3].targets[0], status = 200, ms = 75),
            NetworkProbe(groups[3].targets[1], addresses = listOf("127.0.0.1"), blocked = true, error = "Unreachable here"),
        )
        compose.setContent {
            LegatoTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    // The same padding the row gives its below-content.
                    Column(Modifier.padding(horizontal = 20.dp, vertical = 20.dp)) {
                        ServiceCheckTable(groups, results)
                    }
                }
            }
        }
        compose.waitForIdle()
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        val file = File("build/screenshots/service-check-table.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
