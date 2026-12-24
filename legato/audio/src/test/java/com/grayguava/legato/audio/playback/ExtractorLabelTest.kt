package com.grayguava.legato.audio.playback

import org.junit.Assert.assertEquals
import org.junit.Test

class ExtractorLabelTest {

    @Test fun engineLabelsNameTheirExtractor() {
        assertEquals("InnerTubeX", extractorLabel("YouTube Music"))
        assertEquals("Innertube walk", extractorLabel("YouTube Music · backup"))
        assertEquals("Innertube · your account", extractorLabel("YouTube Music · your account"))
        assertEquals("NewPipe", extractorLabel("NewPipe"))
        assertEquals("something else", extractorLabel("something else"))
    }
}
