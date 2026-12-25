package com.ios.safari

import com.ios.safari.ui.components.TabBarMotion
import com.ios.safari.ui.components.TabFrame
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** A bar 340 by 44 dp with four tabs, so their centres are at 44.75, 128.25, 211.75, 295.25. */
class LiquidMotionTests {
    private fun motion() = TabBarMotion(4, 0, 3f).apply { layout(340f, 44f) }

    private fun TabBarMotion.run(seconds: Float): List<TabFrame> = List((seconds * 120).toInt()) { step(1f / 120f) }

    @Test
    fun aTapLiftsTheLensAndLandsItOnTheTab() {
        val tabs = motion()
        tabs.press(295f, 22f)
        assertEquals(3, tabs.release(true))
        val frames = tabs.run(2f)
        assertTrue(frames.maxOf { it.lift } > 0.9f)
        val last = frames.last()
        assertEquals(295.25f, last.lensX, 0.1f)
        assertEquals(83.5f, last.lensWidth, 0.1f)
        assertEquals(0f, last.lift, 0.01f)
        assertEquals(false, last.moving)
    }

    @Test
    fun aDragChoosesTheTabUnderTheFingerAndAPullStretchesTheBar() {
        val tabs = motion()
        tabs.press(45f, 22f)
        tabs.move(212f, 22f)
        tabs.run(0.5f)
        assertEquals(2, tabs.over)
        tabs.move(600f, 22f)
        val held = tabs.run(0.5f).last()
        assertTrue(held.barX > 1f)
        assertTrue(held.barScaleX > 1f)
        assertEquals(3, tabs.release(true))
        val last = tabs.run(3f).last()
        assertEquals(0f, last.barX, 0.05f)
        assertEquals(1f, last.barScaleX, 0.001f)
    }

    @Test
    fun aCancelledPressGoesBack() {
        val tabs = motion()
        tabs.press(212f, 22f)
        tabs.run(0.2f)
        assertEquals(0, tabs.release(false))
        assertEquals(44.75f, tabs.run(3f).last().lensX, 0.1f)
    }
}
