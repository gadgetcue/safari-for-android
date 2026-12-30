package com.ios.safari

import com.ios.safari.engine.historySwipeCommits
import com.ios.safari.engine.historySwipeSettleMillis
import com.ios.safari.engine.historySwipeSpring
import com.ios.safari.ui.components.signInMessage
import com.ios.safari.ui.sheets.downloadDay
import com.ios.safari.ui.sheets.downloadKind
import com.ios.safari.util.moveTo
import com.ios.safari.util.swapWithin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Calendar

class NewFeatureTests {

    @Test
    fun aSwipeGoesThroughWhenFarOrFlicked() {
        assertTrue(historySwipeCommits(500f, 0f, 1000f, 800f))
        assertFalse(historySwipeCommits(300f, 0f, 1000f, 800f))
        assertTrue(historySwipeCommits(100f, 900f, 1000f, 800f))
        assertFalse(historySwipeCommits(600f, -900f, 1000f, 800f))
    }

    @Test
    fun itemsSwapOnlyWithTheirOwnKind() {
        val list = listOf("a1", "b1", "a2")
        assertEquals(listOf("a2", "b1", "a1"), swapWithin(list, "a1", 1, { it }) { it.startsWith("a") })
        assertEquals(list, swapWithin(list, "a1", -1, { it }) { it.startsWith("a") })
        assertEquals(listOf("b1", "a2", "a1"), moveTo(list, "a1", "a2") { it })
        assertEquals(list, moveTo(list, "a1", "gone") { it })
    }

    @Test
    fun signInSaysWhenTheConnectionIsOpen() {
        assertEquals("a.com requires a user name and password.", signInMessage("a.com", true))
        assertTrue(signInMessage("a.com", false).endsWith("The connection is not private."))
    }

    @Test
    fun downloadsAreSortedByKind() {
        assertEquals("Videos", downloadKind("video/mp4", "a"))
        assertEquals("Videos", downloadKind("application/octet-stream", "film.MKV"))
        assertEquals("Images", downloadKind("", "photo.jpg"))
        assertEquals("Audio", downloadKind("audio/mpeg", "song.mp3"))
        assertEquals("Docs", downloadKind("application/pdf", "bill"))
        assertEquals("Other", downloadKind("application/zip", "a.zip"))
    }

    @Test
    fun downloadsAreGroupedByDay() {
        val noon = Calendar.getInstance().apply { set(2026, 11, 30, 12, 0, 0) }.timeInMillis
        val hour = 3_600_000L
        assertEquals("Today", downloadDay(noon - 11 * hour, noon))
        assertEquals("Yesterday", downloadDay(noon - 13 * hour, noon))
        assertEquals("Earlier", downloadDay(noon - 40 * hour, noon))
    }

    @Test
    fun releasedPageSettlesOnASpringWithoutOvershoot() {
        val millis = historySwipeSettleMillis(400f, 1000f, 800f)
        assertTrue(millis in 120L..450L)
        assertTrue(historySwipeSpring(400f, 1000f, 800f, 0f) == 400f)
        var last = 400f
        for (step in 1..40) {
            val now = historySwipeSpring(400f, 1000f, 0f, step / 100f)
            assertTrue(now >= last && now <= 1000f)
            last = now
        }
    }
}
