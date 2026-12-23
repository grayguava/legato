package com.grayguava.legato.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.width
import androidx.test.core.app.ApplicationProvider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.darkColorScheme
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.assertIsDisplayed
import com.grayguava.legato.audio.playback.SleepTimer
import com.grayguava.legato.ui.components.FloatingDialog
import com.grayguava.legato.ui.components.SheetButton
import com.grayguava.legato.ui.components.SheetTone
import com.grayguava.legato.ui.player.LyricsOffsetPanel
import com.grayguava.legato.ui.player.SleepTimerPanel
import androidx.compose.material3.Text
import androidx.compose.ui.unit.dp
import java.io.File
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowDialog

/** Draws the app's overlays — alerts, player panels and menus — to build/screenshots. */
@RunWith(RobolectricTestRunner::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(sdk = [35], qualifiers = "w411dp-h891dp-xxhdpi", application = android.app.Application::class)
class OverlayScreenshotTest {
    @get:Rule val compose = createAndroidComposeRule<androidx.activity.ComponentActivity>()

    @Test fun sleepTimer() {
        SleepTimer.startMinutes(30)
        SleepTimer.addMinutes(-12)
        show {
            Column(Modifier.width(256.dp).background(Color(0xFF1C1C1E)).padding(8.dp)) {
                SleepTimerPanel(onBack = {}, onPicked = {})
            }
        }
        saveWindow("sleep_timer")
        compose.onNodeWithText("15 minutes").assertIsDisplayed()
        SleepTimer.cancel()
    }

    @Test fun lyricsOffset() {
        com.grayguava.legato.settings.AppSettings.setLyricsOffset("4NRXx6U8ABQ", 300, keepZero = true)
        try {
            show {
                Column(Modifier.width(256.dp).background(Color(0xFF1C1C1E)).padding(8.dp)) {
                    LyricsOffsetPanel("4NRXx6U8ABQ", autoMs = 0L, onBack = {})
                }
            }
            saveWindow("lyrics_offset")
            compose.onNodeWithText("0.3 s earlier").assertIsDisplayed()
        } finally {
            com.grayguava.legato.settings.AppSettings.setLyricsOffset("4NRXx6U8ABQ", 0)
        }
    }

    @Test fun confirm() {        show {
            FloatingDialog(
                onDismissRequest = {},
                title = { Text("Delete playlist?") },
                text = { Text("Late night drive and its 42 songs go from this phone. Songs you saved stay saved.") },
                confirmButton = { SheetButton("Delete", tone = SheetTone.Danger, onClick = {}) },
                dismissButton = { SheetButton("Cancel", onClick = {}, closes = true) },
            )
        }
        save("confirm_dialog")
    }

    @Test fun privacyDialog() {
        show {
            com.grayguava.legato.ui.components.PrivacyDialog(
                current = com.grayguava.sourcegato.api.browse.PlaylistPrivacy.UNLISTED,
                onSelect = {},
                onDismiss = {},
            )
        }
        save("privacy_dialog")
        compose.onNodeWithText("Unlisted").assertIsDisplayed()
    }

    /** The player's BitChord menu: the panel must not nest a scroll container. */
    @Test fun anchoredSongMenu() {
        val song = com.grayguava.legato.base.model.Song("4NRXx6U8ABQ", "Blinding Lights", "The Weeknd", null, "3:20")
        val noop = {}
        show {
            com.grayguava.legato.ui.player.PlayerActionsMenu(
                song = song,
                visible = true,
                anchor = androidx.compose.ui.geometry.Rect(300f, 700f, 332f, 732f),
                onDismiss = noop, onFinished = noop, onShare = noop, onUpgradeQuality = noop, onRadio = noop,
                onPlayNext = noop, onAddToQueue = noop, onOpenAlbum = noop, onOpenArtist = noop,
                onSongInfo = noop, onSleepTimer = noop, onLyricsOffset = noop, onCopyLog = noop,
            )
        }
        compose.onNodeWithText("Play next").assertIsDisplayed()
    }

    /** With Material glass, the player menu is a solid panel, not frosted glass. */
    @Test fun anchoredSongMenuMaterial() {
        val previous = com.grayguava.legato.settings.AppSettings.ui.value.glassMode
        com.grayguava.legato.settings.AppSettings.updateUi { it.withGlassMode(com.grayguava.legato.settings.GlassMode.MATERIAL) }
        try {
            val song = com.grayguava.legato.base.model.Song("4NRXx6U8ABQ", "Blinding Lights", "The Weeknd", null, "3:20")
            val noop = {}
            show {
                com.grayguava.legato.ui.player.PlayerActionsMenu(
                    song = song,
                    visible = true,
                    anchor = androidx.compose.ui.geometry.Rect(300f, 700f, 332f, 732f),
                    onDismiss = noop, onFinished = noop, onShare = noop, onUpgradeQuality = noop, onRadio = noop,
                    onPlayNext = noop, onAddToQueue = noop, onOpenAlbum = noop, onOpenArtist = noop,
                    onSongInfo = noop, onSleepTimer = noop, onLyricsOffset = noop, onCopyLog = noop,
                )
            }
            saveWindow("anchored_menu_material")
            compose.onNodeWithText("Play next").assertIsDisplayed()
        } finally {
            com.grayguava.legato.settings.AppSettings.updateUi { it.withGlassMode(previous) }
        }
    }

    @Test fun likedScreen() {
        val context = ApplicationProvider.getApplicationContext<android.content.Context>()
        com.grayguava.legato.library.LibraryStore.init(context)
        com.grayguava.legato.library.LibraryStore.importJson(kotlinx.serialization.json.Json.parseToJsonElement("{}"))
        // The screenshot canvas can't draw the glass layer's RuntimeShader.
        val ui = com.grayguava.legato.settings.AppSettings.ui.value
        com.grayguava.legato.settings.AppSettings.updateUi {
            it.withGlassMode(com.grayguava.legato.settings.GlassMode.MATERIAL)
        }
        try {
            listOf("a", "b", "c").forEach { id ->
                com.grayguava.legato.library.LibraryStore.setLiked(
                    com.grayguava.legato.base.model.Song(id, "Song $id", "Artist $id", null, "3:00"), true,
                )
            }
            show {
                androidx.compose.runtime.CompositionLocalProvider(
                    androidx.compose.material3.LocalContentColor provides Color.White,
                ) {
                    com.grayguava.legato.ui.browse.CollectionScreen(
                        com.grayguava.legato.base.model.LIKED_MUSIC_ID,
                        PaddingValues(),
                        com.grayguava.legato.ui.browse.SongActions(null, false, { _, _, _, _ -> }, {}, {}),
                        onBack = {},
                    )
                }
            }
            saveWindow("liked_screen")
            compose.onNodeWithText("Liked Music").assertIsDisplayed()
        } finally {
            com.grayguava.legato.library.LibraryStore.importJson(kotlinx.serialization.json.Json.parseToJsonElement("{}"))
            com.grayguava.legato.settings.AppSettings.updateUi { ui }
        }
    }

    private fun show(content: @androidx.compose.runtime.Composable () -> Unit) {
        compose.setContent {
            MaterialTheme(darkColorScheme(primary = Color(0xFFFF8A65), onPrimary = Color(0xFF3A1206))) {
                Surface(color = Color(0xFF0B0B0E)) {
                    Box(Modifier.fillMaxSize().background(Brush.verticalGradient(listOf(Color(0xFF3A2A4A), Color(0xFF101014)))))
                    content()
                }
            }
        }
        compose.mainClock.advanceTimeBy(1_500)
        compose.waitForIdle()
    }

    /** Draws the whole window, for content that isn't a Dialog. */
    private fun saveWindow(name: String) {
        val view = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(view.width, view.height, Bitmap.Config.ARGB_8888)
        view.draw(Canvas(bitmap))
        val file = File("build/screenshots/$name.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }

    private fun save(name: String) {        val back = compose.activity.window.decorView
        val bitmap = Bitmap.createBitmap(back.width, back.height, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bitmap)
        back.draw(canvas)
        canvas.drawColor(android.graphics.Color.argb(90, 0, 0, 0))
        val sheet = ShadowDialog.getLatestDialog().window!!.decorView
        canvas.save()
        canvas.translate(0f, (back.height - sheet.height).toFloat())
        sheet.draw(canvas)
        canvas.restore()
        val file = File("build/screenshots/$name.png").apply { parentFile!!.mkdirs() }
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
    }
}
