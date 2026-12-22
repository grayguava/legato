package com.grayguava.legato.ui.settings

import com.grayguava.legato.settings.CoverSettings
import com.grayguava.legato.settings.CoverSource
import com.grayguava.legato.settings.CoverSourceEntry
import com.grayguava.legato.settings.LyricsSettings
import com.grayguava.legato.settings.LyricsSource
import com.grayguava.legato.settings.LyricsSourceEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class NetworkCheckTest {

    private fun group(title: String, lyrics: LyricsSettings = LyricsSettings(), covers: CoverSettings = CoverSettings()) =
        checkGroups(lyrics, covers).first { it.title == title }

    @Test fun theGroupsRunFromAudioToMiscellaneous() {
        val titles = checkGroups(LyricsSettings(), CoverSettings()).map { it.title }
        assertEquals(listOf("Audio sources", "Song info & links", "Lyrics sources", "Cover art sources", "Updates", "Miscellaneous"), titles)
    }

    @Test fun updateHostsAreChecked() {
        val hosts = group("Updates").targets.map { it.host }
        assertEquals(listOf("api.github.com", "github.com", "release-assets.githubusercontent.com"), hosts)
    }

    @Test fun signInHostsAreCheckedUnderMiscellaneous() {
        val hosts = group("Miscellaneous").targets.map { it.host }
        assertTrue("accounts.google.com" in hosts)
        assertTrue("gds.google.com" in hosts)
    }

    @Test fun enabledAddonsAreAskedUnderTheirOwnGroup() {
        val addons = com.grayguava.legato.settings.AddonSettings(
            sources = listOf(
                com.grayguava.legato.settings.AddonEntry(baseUrl = "https://addon.example.com/manifest.json", name = "My FLACs"),
                com.grayguava.legato.settings.AddonEntry(baseUrl = "https://off.example.com", enabled = false),
            ),
        )
        val hosts = checkGroups(LyricsSettings(), CoverSettings(), addons)
            .first { it.title == "Add-ons" }.targets
        assertEquals(listOf("addon.example.com"), hosts.map { it.host })
        assertEquals("My FLACs", hosts.single().label)
    }

    @Test fun aDisabledLyricsSourceIsNotAsked() {
        val lyrics = LyricsSettings(
            sources = LyricsSource.entries.map { LyricsSourceEntry(it, it != LyricsSource.LRCLIB) },
        )
        assertTrue(group("Lyrics sources", lyrics = lyrics).targets.none { it.url.contains("lrclib.net") })
    }

    @Test fun aDisabledCoverSourceIsNotAsked() {
        val covers = CoverSettings(
            sources = CoverSource.entries.map { CoverSourceEntry(it, it != CoverSource.DEEZER) },
        )
        assertTrue(group("Cover art sources", covers = covers).targets.none { it.url.contains("deezer.com") })
    }

    @Test fun aHostIsAskedOncePerCategory() {
        val targets = group("Lyrics sources").targets
        assertEquals(targets.size, targets.map { it.url }.distinct().size)
    }

    @Test fun aSourceAddedSinceTheSavedOrderIsStillAsked() {
        val covers = CoverSettings(sources = listOf(CoverSourceEntry(CoverSource.APPLE)))
        assertEquals(CoverSource.entries.size, group("Cover art sources", covers = covers).targets.size)
    }

    @Test fun plainHttpHostsKeepTheirScheme() {
        val lyrics = LyricsSettings(
            sources = LyricsSource.entries.map { LyricsSourceEntry(it, it == LyricsSource.KUGOU) },
        )
        val target = group("Lyrics sources", lyrics = lyrics).targets.single()
        assertEquals("lyrics.kugou.com", target.host)
        assertTrue(target.url.startsWith("http://"))
    }

    @Test fun anyAnswerCountsAsReachable() {
        val probe = NetworkProbe(CheckTarget("x", "https://x.test"), status = 403, ms = 12)
        assertTrue(probe.ok)
        assertEquals("403 · 12 ms", probe.summary())
    }

    @Test fun theStatusAndTheRestReadSeparately() {
        val probe = NetworkProbe(CheckTarget("x", "https://x.test"), status = 200, ms = 45)
        assertEquals("200", probe.statusText())
        assertEquals("45 ms", probe.detail())
    }

    @Test fun aBlockedAddressIsNotReachable() {
        val probe = NetworkProbe(
            CheckTarget("x", "https://x.test"),
            addresses = listOf("127.0.0.1"),
            blocked = true,
            error = "Unreachable here",
        )
        assertFalse(probe.ok)
        assertTrue(probe.summary().startsWith("blocked at"))
    }

    @Test fun noAnswerIsNotReachable() {
        val probe = NetworkProbe(CheckTarget("x", "https://x.test"), error = "No answer")
        assertFalse(probe.ok)
        assertEquals("No answer", probe.summary())
    }
}
