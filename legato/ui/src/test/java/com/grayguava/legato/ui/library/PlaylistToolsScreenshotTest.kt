package com.grayguava.legato.ui.library

import android.graphics.Bitmap
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.assertIsEnabled
import com.grayguava.legato.library.SongRef
import org.junit.Assert.assertEquals
import androidx.test.core.app.ApplicationProvider
import com.grayguava.legato.library.history.History
import com.grayguava.legato.library.LibraryStore
import com.grayguava.legato.base.model.Song
import com.grayguava.legato.settings.AppSettings
import com.grayguava.legato.ui.browse.SongActions
import com.grayguava.legato.ui.theme.LegatoTheme
import java.io.File
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

/** A phone playlist with Add songs and Download all, and its inline search, to build/screenshots/playlist. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class PlaylistToolsScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()
    private lateinit var id: String
    private val songs = listOf(
        Song("aaaaaaaaaaa", "Husn", "Anuv Jain", null, "3:38"),
        Song("bbbbbbbbbbb", "Kesariya", "Arijit Singh", null, "4:28"),
        Song("ccccccccccc", "Blinding Lights", "The Weeknd", null, "3:20"),
    )

    @Before fun setUp() {
        val context = ApplicationProvider.getApplicationContext<android.app.Application>()
        AppSettings.init(context)
        // Glass now matches the account playlist page. Robolectric's software
        // screenshot canvas cannot draw RuntimeShader; exercise its reduced-blur layout.
        AppSettings.setGlassMode(com.grayguava.legato.settings.GlassMode.STATIC)
        LibraryStore.init(context)
        id = LibraryStore.createPlaylist("Late nights")
        LibraryStore.addAllToPlaylist(id, songs.take(2))
        songs.forEach { History.record(it, 200_000) }
    }

    @Test fun page() = shoot("playlist/page") { LocalPlaylistScreen(id, PaddingValues(), SongActions(null, false, { _, _, _, _ -> }, {}, {}), onBack = {}) }

    @Test fun search() = shoot("playlist/search", openSearch = true) {
        LocalPlaylistScreen(id, PaddingValues(), SongActions(null, false, { _, _, _, _ -> }, {}, {}), onBack = {})
    }

    @Test fun addSearch() = shoot("playlist/add", openAdd = true) {
        LocalPlaylistScreen(id, PaddingValues(), SongActions(null, false, { _, _, _, _ -> }, {}, {}), onBack = {})
    }

    @Test fun newPlaylistDialog() = shoot("playlist/new") {
        NewPlaylistDialog(signedIn = true, onDismiss = {}) { _, _ -> }
    }

    @Test fun addButtonOpens() {
        compose.setContent {
            LegatoTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    LocalPlaylistScreen(id, PaddingValues(), SongActions(null, false, { _, _, _, _ -> }, {}, {}), onBack = {})
                }
            }
        }
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Add songs").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        compose.onNodeWithText("Search for songs").assertExists()
    }

    /** The button is first used on a playlist with no songs, so it can't follow the play row's enabled state. */
    @Test fun addSongsWorksOnAnEmptyPlaylist() {
        val empty = LibraryStore.createPlaylist("Empty")
        compose.setContent {
            LegatoTheme {
                Surface(color = MaterialTheme.colorScheme.background) {
                    LocalPlaylistScreen(empty, PaddingValues(), SongActions(null, false, { _, _, _, _ -> }, {}, {}), onBack = {})
                }
            }
        }
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
        compose.onNodeWithContentDescription("Add songs").performClick()
        compose.mainClock.advanceTimeBy(1_000)
        compose.waitForIdle()
        compose.onNodeWithText("Search for songs").assertExists()
    }

    private fun shoot(name: String, openSearch: Boolean = false, openAdd: Boolean = false, content: @androidx.compose.runtime.Composable () -> Unit) {
        compose.setContent { LegatoTheme() { Surface(color = MaterialTheme.colorScheme.background) { content() } } }
        compose.mainClock.advanceTimeBy(2_000)
        compose.waitForIdle()
        if (openSearch) {
            compose.onNodeWithContentDescription("Search this list").performClick()
            compose.mainClock.advanceTimeBy(1_000)
            compose.waitForIdle()
        }
        if (openAdd) {
            compose.onNodeWithContentDescription("Add songs").performClick()
            compose.mainClock.advanceTimeBy(1_000)
            compose.waitForIdle()
        }
        // The sheet is a dialog window of its own; draw the topmost window.
        val view = org.robolectric.shadows.ShadowDialog.getLatestDialog()?.window?.decorView ?: compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(android.graphics.Canvas(bitmap))
        val file = File("build/screenshots/$name.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
