package com.ios.safari

import com.ios.safari.engine.PageWatcher
import com.ios.safari.ui.components.rubberBand
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GlassAndWatchTests {

    @Test
    fun pageWatch_ignoresScriptsAndMarkup() {
        val a = "<html><script>var t=1</script><p class='x'>Tickets  sold out</p></html>"
        val b = "<html><script>var t=2</script><div>Tickets sold out</div></html>"
        assertEquals(PageWatcher.fingerprint(a), PageWatcher.fingerprint(b))
        assertNotEquals(PageWatcher.fingerprint(a), PageWatcher.fingerprint(a.replace("sold out", "on sale")))
    }

    @Test
    fun rubberBand_resistsAndNeverPassesTheLimit() {
        assertEquals(0f, rubberBand(0f, 40f), 0f)
        assertTrue(rubberBand(20f, 40f) < 20f)
        assertTrue(rubberBand(10_000f, 40f) < 40f)
        assertEquals(-rubberBand(30f, 40f), rubberBand(-30f, 40f), 0.001f)
    }
}
