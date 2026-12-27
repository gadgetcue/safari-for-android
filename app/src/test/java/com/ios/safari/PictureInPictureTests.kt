package com.ios.safari

import com.ios.safari.ui.components.VideoScripts
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class PictureInPictureTests {
    @Test
    fun windowTakesTheShapeOfTheVideo() {
        assertEquals(1777, VideoScripts.pipRatio(1920, 1080))
        assertEquals(562, VideoScripts.pipRatio(1080, 1920))
    }

    @Test
    fun shapeStaysWithinWhatAndroidAccepts() {
        assertEquals(2380, VideoScripts.pipRatio(4000, 1000))
        assertEquals(420, VideoScripts.pipRatio(100, 1000))
        assertNull(VideoScripts.pipRatio(0, 0))
    }

    @Test
    fun readsThePlayingVideoFromThePage() {
        assertEquals(1280 to 720, VideoScripts.playingSize("\"1280x720\""))
        assertNull(VideoScripts.playingSize("\"\""))
        assertNull(VideoScripts.playingSize(null))
    }
}
