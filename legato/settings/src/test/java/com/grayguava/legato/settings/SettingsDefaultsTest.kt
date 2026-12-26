package com.grayguava.legato.settings

import com.grayguava.legato.settings.LyricsSource
import com.grayguava.legato.settings.SettingsState
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

class SettingsDefaultsTest {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true; coerceInputValues = true }

    @Test fun lyricsPreviewDefaultsOnAndExplicitOffSurvivesBackup() {
        assertTrue(json.decodeFromString<SettingsState>("{}").ui.lyricsPreview)
        val off = json.decodeFromString<SettingsState>("""{"ui":{"lyricsPreview":false}}""")
        assertFalse(off.ui.lyricsPreview)
        assertFalse(json.decodeFromString<SettingsState>(json.encodeToString(off)).ui.lyricsPreview)
    }

    @Test fun missingSavedSettingsUseTheNewDefaults() {
        for (body in listOf("{}", """{"playback":{},"lyrics":{}}""")) {
            val settings = json.decodeFromString<SettingsState>(body)
            assertFalse(settings.playback.stopOnTaskRemoved)
            assertFalse(settings.playback.pauseListeningHistory)
            assertEquals(com.grayguava.legato.settings.ListeningHistoryTarget.YOUTUBE_MUSIC, settings.playback.listeningHistoryTarget)
            assertTrue(settings.lyrics.preferWordSynced)
            assertFalse(settings.lyrics.romanize)
            assertEquals(LyricsSource.entries.toList(), settings.lyrics.ordered.map { it.source })
            assertTrue(settings.lyrics.ordered.all { it.enabled })
        }
        // Material glass by default.
        val ui = json.decodeFromString<SettingsState>("{}").ui
        assertFalse(ui.liquidGlass)
        assertEquals(GlassMode.MATERIAL, ui.glassMode)
    }

    @Test fun aGlassModeSavedTodayReadsBack() {
        for (mode in GlassMode.entries) {
            val chosen = SettingsState(ui = InterfaceSettings().withGlassMode(mode))
            assertEquals(mode, json.decodeFromString<SettingsState>(json.encodeToString(chosen)).ui.glassMode)
        }
    }

    @Test fun glassFlagsFromOlderSavesBecomeTheMode() {
        fun mode(body: String) = json.decodeFromString<SettingsState>(body).ui.glassMode
        assertEquals(GlassMode.MATERIAL, mode("{}"))
        assertEquals(GlassMode.MATERIAL, mode("""{"ui":{"reduceBlur":true}}"""))
        assertEquals(GlassMode.LIQUID, mode("""{"ui":{"liquidGlass":true}}"""))
        assertEquals(GlassMode.LIQUID, mode("""{"ui":{"reduceBlur":true,"liquidGlass":true}}"""))
    }

    @Test fun choosingAGlassModeKeepsTheOldFlagInStep() {
        val material = InterfaceSettings().withGlassMode(GlassMode.MATERIAL)
        assertFalse(material.liquidGlass)

        val liquid = InterfaceSettings().withGlassMode(GlassMode.LIQUID)
        assertTrue(liquid.liquidGlass)
    }

    @Test fun droppedGlassModeNamesReadBackAsMaterial() {
        fun mode(body: String) = json.decodeFromString<SettingsState>(body).ui.glassMode
        assertEquals(GlassMode.MATERIAL, mode("""{"ui":{"glassModeChoice":"STATIC"}}"""))
        assertEquals(GlassMode.MATERIAL, mode("""{"ui":{"glassModeChoice":"DEFAULT"}}"""))
        assertEquals(GlassMode.LIQUID, mode("""{"ui":{"glassModeChoice":"LIQUID"}}"""))
    }

    @Test fun aThemeThatWasDroppedIsIgnored() {
        // The theme is fixed now: an old choice of colours is ignored.
        val settings = json.decodeFromString<SettingsState>("""{"theme":{"pureBlack":false,"colorFromArtwork":true}}""")
        assertEquals(SettingsState(), settings)
    }

    @Test fun anUpdateAndBackupKeepExplicitSavedChoices() {
        val body = """{
            "playback":{"stopOnTaskRemoved":false,"pauseListeningHistory":true,"listeningHistoryTarget":"YOUTUBE_MUSIC"},
            "lyrics":{"preferWordSynced":false,"romanize":false,
                "sources":[{"source":"SIMPMUSIC","enabled":false}],
                "offsets":{"4NRXx6U8ABQ":500},"chosen":{"4NRXx6U8ABQ":"SIMPMUSIC"}}
        }"""
        val settings = json.decodeFromString<SettingsState>(body)
        assertFalse(settings.playback.stopOnTaskRemoved)
        assertTrue(settings.playback.pauseListeningHistory)
        assertEquals(com.grayguava.legato.settings.ListeningHistoryTarget.YOUTUBE_MUSIC, settings.playback.listeningHistoryTarget)
        assertFalse(settings.lyrics.preferWordSynced)
        assertFalse(settings.lyrics.romanize)
        // lrc.red and Paxsenix, new since this was saved, go in ahead; the saved entry comes next, still off.
        assertEquals(listOf(LyricsSource.LRC_RED, LyricsSource.PAXSENIX, LyricsSource.SIMPMUSIC), settings.lyrics.ordered.take(3).map { it.source })
        assertFalse(settings.lyrics.ordered[2].enabled)
        assertEquals(500L, settings.lyrics.offsets["4NRXx6U8ABQ"])
        assertEquals(LyricsSource.SIMPMUSIC, settings.lyrics.chosen["4NRXx6U8ABQ"])
        assertEquals(settings, json.decodeFromString<SettingsState>(json.encodeToString(settings)))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35], application = android.app.Application::class)
class AnimatedCoversFlowTest {

    @Test fun updatingAnimatedCoversReachesTheFlow() {
        val context = androidx.test.core.app.ApplicationProvider.getApplicationContext<android.content.Context>()
        AppSettings.init(context)
        AppSettings.updateAnimatedCovers { it.copy(enabled = false, liveTint = false) }
        assertFalse(AppSettings.animatedCovers.value.enabled)
        assertFalse(AppSettings.animatedCovers.value.liveTint)
        AppSettings.updateAnimatedCovers { it.copy(enabled = true, liveTint = true) }
        assertTrue(AppSettings.animatedCovers.value.enabled)
        assertTrue(AppSettings.animatedCovers.value.liveTint)
    }
}
