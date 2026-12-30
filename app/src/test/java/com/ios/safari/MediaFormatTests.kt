package com.ios.safari

import com.ios.safari.engine.MediaFormats
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaFormatTests {
    private val page = """{"title":"A walk","duration":100.0,"formats":[
        {"ext":"m4a","vcodec":"none","acodec":"mp4a","tbr":128,"filesize":1600000},
        {"ext":"webm","vcodec":"none","acodec":"opus","tbr":160,"filesize":2000000},
        {"ext":"mhtml","vcodec":"none","acodec":"none"},
        {"ext":"mp4","height":360,"vcodec":"avc1","acodec":"mp4a","tbr":500,"filesize":6000000},
        {"ext":"mp4","height":1080,"vcodec":"avc1","acodec":"none","tbr":2000,"filesize":20000000},
        {"ext":"webm","height":1080,"vcodec":"vp9","acodec":"none","tbr":2500},
        {"ext":"mp4","height":800,"vcodec":"avc1","acodec":"none","tbr":900}
    ]}"""

    @Test fun listsEachHeightOnceWithSoundInItsSize() {
        val info = MediaFormats.parse(page)
        assertEquals(listOf("1080p", "720p", "360p"), info.video.map { it.label })
        assertEquals(21_600_000L, info.video[0].bytes)
        assertEquals(6_000_000L, info.video[2].bytes)
    }

    @Test fun offersMp3AndTheOriginalSound() {
        val audio = MediaFormats.parse(page).audio
        assertEquals(listOf("mp3:320", "mp3:192", "mp3:128", "m4a"), audio.map { it.key })
        assertEquals(2_400_000L, audio[1].bytes)
    }

    @Test fun leavesProtectedVideoAlone() {
        val info = MediaFormats.parse("""{"title":"Film","formats":[{"ext":"mp4","vcodec":"avc1","has_drm":true}]}""")
        assertTrue(info.protected && info.video.isEmpty() && info.audio.isEmpty())
    }

    @Test fun oneUnlabelledFileIsBestQuality() {
        val info = MediaFormats.parse("""{"title":"Clip","formats":[{"ext":"mp4","vcodec":null,"acodec":null}]}""")
        assertEquals(listOf("video:best"), info.video.map { it.key })
    }

    @Test fun aChosenHeightStopsBelowTheNextOne() {
        // 800 lines count as 720p, and 1080p starts at 864
        assertTrue(MediaFormats.options("video:720").first().second!!.startsWith("bv*[height<=863]"))
    }

    @Test fun namesAreSafeForFiles() {
        assertEquals("AC DC live.mp3", MediaFormats.fileName("AC/DC: live?", "mp3:192"))
        assertEquals("Video.mp4", MediaFormats.fileName("...", "video:720"))
    }
}
