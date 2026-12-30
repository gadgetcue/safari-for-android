package com.ios.safari

import com.ios.safari.engine.MediaPages
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class MediaPageTests {
    @Test fun youTubeCountsOnlyOnAVideosOwnPage() {
        assertEquals(true, MediaPages.videoByAddress("https://m.youtube.com/watch?v=abc"))
        assertEquals(true, MediaPages.videoByAddress("https://youtube.com/shorts/abc"))
        assertEquals(true, MediaPages.videoByAddress("https://youtu.be/abc"))
        assertEquals(false, MediaPages.videoByAddress("https://m.youtube.com/"))
        assertNull(MediaPages.videoByAddress("https://example.com/clip"))
    }

    @Test fun findsTheLinkInCopiedText() {
        assertEquals("https://youtu.be/abc?t=4", MediaPages.firstLink("Watch this: https://youtu.be/abc?t=4."))
        assertNull(MediaPages.firstLink("nothing here"))
    }
}
