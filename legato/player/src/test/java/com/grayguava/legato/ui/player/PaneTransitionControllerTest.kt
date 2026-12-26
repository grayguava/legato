package com.grayguava.legato.ui.player

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PaneTransitionControllerTest {
    private fun controller() = PaneTransitionController(CoroutineScope(Dispatchers.Unconfined))

    @Test fun scrubbingClamps() {
        val c = controller()
        c.scrubCover(1.4f)
        assertEquals(1f, c.cover, 0f)
        c.scrubCover(-0.2f)
        assertEquals(0f, c.cover, 0f)
        c.beginDrag()
        assertTrue(c.dragging)
        c.scrubCover(0.25f)
        assertEquals(0.25f, c.cover, 0f)
    }

    @Test fun aSnapToTheCoverEndsWhereverItWasGrabbed() {
        val c = controller()
        c.beginDrag()
        c.scrubCover(0.4f)
        c.animateCoverTo(0f, reduce = true)
        assertEquals(0f, c.cover, 0f)
        assertFalse(c.dragging)
    }

    @Test fun theLyricsDimFollowsBothClocks() {
        val c = controller()
        assertEquals(0f, c.backdropDim(), 0.001f)

        c.animateCoverTo(1f, reduce = true)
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
        c.snapList(0f)
        assertEquals(0f, c.list, 0f)
    }
}
