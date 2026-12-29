package com.ios.safari

import com.ios.safari.engine.NowPlaying
import com.ios.safari.engine.Track
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class BackgroundPlayTests {
    private val on = Track(playing = true)
    private val off = Track(playing = false)

    @Test fun aPlayerNeverHeardIsNotKept() {
        val now = NowPlaying<String>()
        now.update("a", off, 1)
        assertNull(now.current())
    }

    @Test fun theOneStartedLastSpeaks() {
        val now = NowPlaying<String>()
        now.update("a", on, 1)
        now.update("b", on, 2)
        // A later report from the first does not take over
        now.update("a", on, 3)
        assertEquals("b", now.current()?.first)
        now.update("b", off, 4)
        assertEquals("a", now.current()?.first)
    }

    @Test fun aPausedPlayerStaysAndAVanishedOneGoes() {
        val now = NowPlaying<String>()
        now.update("a", on, 0)
        now.update("a", off, 1)
        now.update("b", on, 2)
        now.prune(60_000)
        assertEquals("a", now.current()?.first)
    }
}
