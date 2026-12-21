package com.grayguava.legato.ui.browse

import com.grayguava.legato.base.model.Song
import org.junit.Assert.assertEquals
import org.junit.Test

class ListMetaTest {
    private fun song(length: String?) = Song("v", "t", "a", null, length)

    @Test fun countsTracksAndTheirTotalLength() {
        val songs = List(146) { song("4:01") }
        // 146 songs of 241 s = 35 186 s: 9 h 46 m.
        assertEquals("146 Tracks · 9h 46m", listMeta(songs))
    }

    @Test fun underAnHourReadsInMinutes() {
        assertEquals("3 Tracks · 9 min", listMeta(listOf(song("3:00"), song("3:10"), song("3:00"))))
    }

    @Test fun unknownLengthsAreLeftOut() {
        assertEquals("1 Track", listMeta(listOf(song(null))))
    }
}
