package com.grayguava.legato.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ArtworkColorsTest {

    private fun argb(r: Int, g: Int, b: Int, a: Int = 255): Int =
        (a shl 24) or (r shl 16) or (g shl 8) or b

    @Test fun majorityBucketWinsWithItsMeanColour() {
        // 60% near-red shades in one 4-bit bucket, 40% teal: red wins, averaged.
        val pixels = IntArray(100) { i ->
            when {
                i < 30 -> argb(200, 40, 40)
                i < 60 -> argb(207, 47, 47)
                else -> argb(30, 160, 160)
            }
        }
        assertEquals(argb(203, 43, 43), dominantColorArgb(pixels))
    }

    @Test fun tiesAreDeterministicLowestBucketWins() {
        val pixels = intArrayOf(
            argb(255, 0, 0), argb(255, 0, 0),
            argb(0, 0, 255), argb(0, 0, 255),
        )
        val first = dominantColorArgb(pixels)
        assertEquals(argb(0, 0, 255), first)
        assertEquals(first, dominantColorArgb(pixels))
    }

    @Test fun transparentPixelsAreIgnored() {
        val pixels = intArrayOf(argb(255, 0, 0, a = 0), argb(10, 20, 30))
        assertEquals(argb(10, 20, 30), dominantColorArgb(pixels))
        assertNull(dominantColorArgb(intArrayOf(argb(1, 2, 3, a = 0))))
        assertNull(dominantColorArgb(IntArray(0)))
    }
}
