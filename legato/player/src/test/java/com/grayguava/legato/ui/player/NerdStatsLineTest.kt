package com.grayguava.legato.ui.player

import com.grayguava.legato.audio.playback.AudioFormatInfo
import org.junit.Assert.assertEquals
import org.junit.Test

class NerdStatsLineTest {

    @Test fun opusShowsResolverBitrateWhenFormatWithholdsIt() {
        val format = AudioFormatInfo("OPUS", null, 48_000, 2, container = "WEBM")
        assertEquals(
            listOf("OPUS", "137 kbps", "WEBM", "48 kHz", "Stereo"),
            nerdStatsParts(format, pickedKbps = 137, sourceKbps = null),
        )
    }

    @Test fun formatBitrateWinsOverFallbacks() {
        val format = AudioFormatInfo("AAC", 256, 44_100, 2, container = "MP4")
        assertEquals(
            listOf("AAC", "256 kbps", "MP4", "44.1 kHz", "Stereo"),
            nerdStatsParts(format, pickedKbps = 128, sourceKbps = 128),
        )
    }

    @Test fun flacDerivesPcmBitrateAndShowsDepth() {
        val format = AudioFormatInfo("FLAC", null, 96_000, 2, bitDepth = 24, container = "FLAC")
        assertEquals(
            listOf("FLAC", "4608 kbps", "96 kHz", "24-bit", "Stereo"),
            nerdStatsParts(format, pickedKbps = null, sourceKbps = null),
        )
    }

    @Test fun sourceBitrateBeatsPickedAndRedundantContainerIsHidden() {
        val format = AudioFormatInfo("OPUS", null, 48_000, 1, container = "OPUS")
        assertEquals(
            listOf("OPUS", "160 kbps", "48 kHz", "Mono"),
            nerdStatsParts(format, pickedKbps = 128, sourceKbps = 160),
        )
    }

    @Test fun nothingKnownIsEmpty() {
        assertEquals(emptyList<String>(), nerdStatsParts(null, null, null))
    }
}
