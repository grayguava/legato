package com.grayguava.legato.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ArtworkColorsTest {

    private fun argb(r: Int, g: Int, b: Int, a: Int = 255): Int =
        (a shl 24) or (r shl 16) or (g shl 8) or b

    @Test fun majorityFamilyWinsOverASingleShade() {
        // 60% red gradient shades spread over many 4-bit buckets, 40% flat
        // teal: the red family is the majority and must win as a family.
        val pixels = IntArray(100) { i ->
            when {
                i < 60 -> argb(180 + i, 30 + i / 2, 30 + i / 3)
                else -> argb(30, 160, 160)
            }
        }
        val winner = dominantColorArgb(pixels)!!
        val r = (winner shr 16) and 0xFF
        val g = (winner shr 8) and 0xFF
        val b = winner and 0xFF
        assertTrue("expected a red-family winner, got r=$r g=$g b=$b", r > 150 && r > g + 60 && r > b + 60)
    }

    @Test fun tiesAreDeterministicLowestBucketWins() {
        val pixels = intArrayOf(
            argb(255, 0, 0), argb(255, 0, 0),
            argb(0, 0, 255), argb(0, 0, 255),
        )
        val first = dominantColorArgb(pixels)
        // Blue mean (0,0,255) lightened a tenth toward white: (25,25,255).
        assertEquals(argb(25, 25, 255), first)
        assertEquals(first, dominantColorArgb(pixels))
    }

    @Test fun transparentPixelsAreIgnored() {
        val pixels = intArrayOf(argb(255, 0, 0, a = 0), argb(10, 20, 30))
        // (10,20,30) lightened a tenth toward white.
        assertEquals(argb(34, 43, 52), dominantColorArgb(pixels))
        assertNull(dominantColorArgb(intArrayOf(argb(1, 2, 3, a = 0))))
        assertNull(dominantColorArgb(IntArray(0)))
    }
}
