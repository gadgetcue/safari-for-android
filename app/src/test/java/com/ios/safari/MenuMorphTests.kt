package com.ios.safari

import com.ios.safari.ui.components.MenuMorph
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** The drop's sizes against Safari's, frame by frame from a recording of the iPhone. */
class MenuMorphTests {
    private fun drop(p: Float, closing: Boolean = false) = MenuMorph.drop(p, 250f, 518f, 48f, -109f, closing)

    @Test
    fun widthFollowsTheRecording() {
        for ((p, width) in listOf(0.34f to 102f, 0.49f to 133f, 0.63f to 161f, 0.85f to 205f, 0.92f to 222f)) {
            assertEquals(width, drop(p).width, 14f)
        }
    }

    @Test
    fun startsAtTheButtonAndEndsAsTheCard() {
        assertEquals(-109f, drop(0f).centre, 0.01f)
        val open = drop(1f)
        assertEquals(250f, open.width, 0.01f)
        assertEquals(0f, open.centre, 0.01f)
        assertEquals(518f, open.top, 0.01f)
        assertEquals(0f, open.bottom, 0.01f)
        assertEquals(34f, open.corner, 0.01f)
        assertEquals(0f, open.tip, 0.01f)
        assertEquals(0f, open.neck, 0.01f)
    }

    @Test
    fun neverTurnsInsideOut() {
        var p = 0f
        while (p <= 1.1f) {
            for (closing in listOf(false, true)) {
                val d = drop(p, closing)
                assertTrue("p=$p", d.top > d.bottom && d.width > 0f && d.corner * 2f <= d.width + 0.01f)
            }
            p += 0.01f
        }
    }

    @Test
    fun pillGivesWayToTheDrop() {
        assertEquals(1f, MenuMorph.pillAlpha(0f), 0f)
        assertEquals(0f, MenuMorph.pillAlpha(0.5f), 0f)
        assertEquals(0f, MenuMorph.sideAlpha(1f), 0f)
    }
}
