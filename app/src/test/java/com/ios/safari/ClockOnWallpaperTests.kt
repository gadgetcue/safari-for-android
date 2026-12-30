package com.ios.safari

import com.ios.safari.ui.components.darkBehindClock
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ClockOnWallpaperTests {
    @Test fun darkSkyOverLightGroundIsDark() =
        assertTrue(darkBehindClock(135, 300, 0.45f) { _, y -> if (y < 60) 0x102040 else 0xF0F0F0 })

    @Test fun lightSkyIsNotDark() =
        assertFalse(darkBehindClock(135, 300, 0.45f) { _, y -> if (y < 60) 0xBFE3F5 else 0x101010 })

    // Only the middle of a wide picture is on the screen
    @Test fun sidesCutAwayDoNotCount() =
        assertTrue(darkBehindClock(300, 200, 0.5f) { x, _ -> if (x in 100 until 200) 0x000000 else 0xFFFFFF })
}
