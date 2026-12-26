package com.grayguava.legato.ui.player

import androidx.compose.ui.geometry.Rect
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PaneTransitionControllerTest {
    private fun controller() = PaneTransitionController(CoroutineScope(Dispatchers.Unconfined))

    private val big = Rect(0f, 100f, 400f, 500f)
    private val small = Rect(0f, 80f, 64f, 144f)

    @Test fun scrubbingClampsAndOnlyFliesWithASnapshot() {
        val c = controller()
        c.scrubCover(1.4f)
        assertEquals(1f, c.cover, 0f)
        assertFalse(c.morphActive)

        c.beginDrag(600f, big, small, "big", "small", morphEligible = true)
        c.scrubCover(0.25f)
        assertTrue(c.morphActive)
        assertEquals(big, c.bigRect)
        assertEquals(small, c.smallRect)
        assertEquals("big", c.morphBigUrl)

        // Scrubbed all the way back: the real cover shows again, no flight drawn.
        c.scrubCover(0f)
        assertFalse(c.morphActive)
    }

    @Test fun aSnapToTheCoverEndsTheFlightWhereverItWasGrabbed() {
        val c = controller()
        c.beginDrag(600f, big, small, "big", "small", morphEligible = true)
        c.scrubCover(0.4f)
        c.animateCoverTo(0f, morph = true, reduce = true)
        assertEquals(0f, c.cover, 0f)
        assertFalse(c.morphActive)
        assertFalse(c.dragging)
    }

    @Test fun theLyricsDimFollowsBothClocks() {
        val c = controller()
        assertEquals(0f, c.backdropDim(), 0.001f)

        c.animateCoverTo(1f, morph = false, reduce = true)
        assertEquals(0.235f, c.backdropDim(), 0.001f)

        // Halfway between the lists, half the dim is gone; on the queue, all of it.
        c.snapList(0.5f)
        assertEquals(0.1175f, c.backdropDim(), 0.001f)
        c.snapList(1f)
        assertEquals(0f, c.backdropDim(), 0.001f)
    }

    @Test fun listSnapsAreExact() {
        val c = controller()
        c.snapList(1f)
        assertEquals(1f, c.list, 0f)
        assertTrue(c.listAtRest)
        c.snapList(0f)
        assertEquals(0f, c.list, 0f)
        assertTrue(c.listAtRest)
    }
}
