package com.grayguava.legato.library

import com.grayguava.legato.base.model.Song
import com.grayguava.sourcegato.api.links.ImportedTrack
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaylistImportTest {

    private fun song(title: String, artist: String, duration: String? = null) =
        Song("id", title, artist, null, duration)

    @Test fun sameRecordingMatches() {
        val candidate = song("Blinding Lights", "The Weeknd", "3:20")
        assertTrue(PlaylistImport.matches(candidate, ImportedTrack("Blinding Lights", "The Weeknd", 200)))
    }

    @Test fun differentTitleDoesNotMatch() {
        val candidate = song("Starboy", "The Weeknd", "3:20")
        assertFalse(PlaylistImport.matches(candidate, ImportedTrack("Blinding Lights", "The Weeknd", 200)))
    }

    @Test fun bracketedQualifierAndFeaturingTailAreIgnored() {
        val candidate = song("Starboy (feat. Daft Punk)", "The Weeknd", "3:50")
        assertTrue(PlaylistImport.matches(candidate, ImportedTrack("Starboy", "The Weeknd featuring Daft Punk", 230)))
    }

    @Test fun wrongArtistDoesNotMatch() {
        val candidate = song("Hello", "Someone Else", "4:55")
        assertFalse(PlaylistImport.matches(candidate, ImportedTrack("Hello", "Adele", 295)))
    }

    @Test fun durationFarOffDoesNotMatch() {
        val candidate = song("Hello", "Adele", "2:00")
        assertFalse(PlaylistImport.matches(candidate, ImportedTrack("Hello", "Adele", 295)))
    }

    @Test fun unknownDurationStillMatchesOnNames() {
        val candidate = song("Hello", "Adele")
        assertTrue(PlaylistImport.matches(candidate, ImportedTrack("Hello", "Adele", 295)))
        assertTrue(PlaylistImport.matches(candidate, ImportedTrack("Hello", "Adele")))
    }

    @Test fun accentsAndLeadingTheNormaliseAway() {
        assertEquals("beyonce", PlaylistImport.normalize("Beyoncé"))
        assertEquals(PlaylistImport.coreTitle("The Song (Live)"), PlaylistImport.coreTitle("Song"))
    }

    @Test fun linkIdsPerSource() {
        assertEquals(
            "37i9dQZF1DXcBWIGoYBM5M",
            PlaylistImport.linkId(ImportSource.SPOTIFY, "https://open.spotify.com/playlist/37i9dQZF1DXcBWIGoYBM5M?si=x"),
        )
        assertEquals(
            "pl.1234567890abcdef",
            PlaylistImport.linkId(ImportSource.APPLE, "https://music.apple.com/us/playlist/todays-hits/pl.1234567890abcdef"),
        )
        assertEquals(null, PlaylistImport.linkId(ImportSource.SPOTIFY, "https://music.apple.com/us/playlist/pl.1234"))
        assertEquals(null, PlaylistImport.linkId(ImportSource.APPLE, "not a link"))
    }
}
