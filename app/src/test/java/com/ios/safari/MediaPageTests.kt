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

class VisitorCookieTests {
    @org.junit.Test fun onlyVisitorCookiesAreLent() {
        val file = com.ios.safari.engine.MediaPages.visitorCookieFile("SID=secret; VISITOR_INFO1_LIVE=abc; SAPISID=secret; LOGIN_INFO=secret; YSC=x=y")!!
        org.junit.Assert.assertTrue("VISITOR_INFO1_LIVE\tabc" in file && "YSC\tx=y" in file)
        org.junit.Assert.assertFalse("secret" in file)
        org.junit.Assert.assertNull(com.ios.safari.engine.MediaPages.visitorCookieFile("SID=secret"))
        org.junit.Assert.assertNull(com.ios.safari.engine.MediaPages.visitorCookieFile(null))
    }

    @org.junit.Test fun warningsAreNotTheReason() {
        val output = "WARNING: [youtube] please login\nERROR: [youtube] id: Video unavailable"
        org.junit.Assert.assertEquals("[youtube] id: Video unavailable", com.ios.safari.engine.MediaPages.errorLine(output))
        org.junit.Assert.assertTrue(com.ios.safari.engine.MediaPages.isYouTube("https://m.youtube.com/watch?v=1"))
        org.junit.Assert.assertFalse(com.ios.safari.engine.MediaPages.isYouTube("https://notyoutube.com/watch?v=1"))
    }
}
