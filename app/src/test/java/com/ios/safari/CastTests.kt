package com.ios.safari

import com.ios.safari.engine.CastMedia
import com.ios.safari.engine.CastMessage
import com.ios.safari.engine.CastWire
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CastTests {

    @Test
    fun messageSurvivesTheWire() {
        // Long enough for the length to take two bytes
        val message = CastMessage("sender-0", "receiver-0", "urn:x-cast:com.google.cast.receiver", "{\"a\":\"" + "é".repeat(200) + "\"}")
        assertEquals(message, CastWire.decode(CastWire.encode(message)))
    }

    @Test
    fun findsTheYouTubeVideo() {
        assertEquals("aqz-KE-bpKQ", CastMedia.youTubeId("https://m.youtube.com/watch?t=2&v=aqz-KE-bpKQ"))
        assertEquals("aqz-KE-bpKQ", CastMedia.youTubeId("https://youtu.be/aqz-KE-bpKQ?si=x"))
        assertEquals("aqz-KE-bpKQ", CastMedia.youTubeId("https://www.youtube.com/shorts/aqz-KE-bpKQ"))
        assertNull(CastMedia.youTubeId("https://notyoutube.com/watch?v=aqz-KE-bpKQ"))
        assertNull(CastMedia.youTubeId("https://www.youtube.com/feed/subscriptions"))
    }

    @Test
    fun onlySendsWhatATvCanFetch() {
        assertNull(CastMedia.of("https://example.com/", "blob:https://example.com/1", 0f))
        assertNull(CastMedia.of("https://example.com/", "", 0f))
        assertEquals(
            CastMedia.Link("https://cdn.example.com/a.M3U8?k=1", "application/x-mpegurl", 5f),
            CastMedia.of("https://example.com/", "https://cdn.example.com/a.M3U8?k=1", 5f)
        )
    }
}
