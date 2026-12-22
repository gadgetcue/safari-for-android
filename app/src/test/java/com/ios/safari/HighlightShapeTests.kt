package com.ios.safari

import com.ios.safari.ui.components.highlightShape
import org.junit.Assert.assertEquals
import org.junit.Test

class HighlightShapeTests {

    @Test
    fun roundButtonsAndPillsAreFullyRounded() {
        assertEquals(24f, highlightShape(48f, 48f).corner, 0f)
        assertEquals(16f, highlightShape(120f, 32f).corner, 0f)
        assertEquals(24f, highlightShape(300f, 48f, capsule = true).corner, 0f)
    }

    @Test
    fun rowsAreInsetAndTilesAreSoftlyRounded() {
        val row = highlightShape(280f, 44f)
        assertEquals(6f, row.bounds.left, 0f)
        assertEquals(14f, row.corner, 0f)
        assertEquals(18f, highlightShape(170f, 200f).corner, 0f)
    }
}
