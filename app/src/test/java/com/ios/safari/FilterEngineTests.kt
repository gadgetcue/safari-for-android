package com.ios.safari

import com.ios.safari.engine.FilterEngine
import com.ios.safari.engine.FilterEngine.Type
import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FilterEngineTests {
    private fun engine(vararg rules: String) = FilterEngine().apply { load(rules.asSequence(), "ad") }

    @Test
    fun hostRulesCoverSubdomainsOnly() {
        val e = engine("||ads.example^")
        assertEquals("ad", e.match("https://x.ads.example/a.js", "site.com", Type.SCRIPT, true))
        assertNull(e.match("https://notads.example/a.js", "site.com", Type.SCRIPT, true))
        assertNull(e.match("https://ads.example.org/a.js", "site.com", Type.SCRIPT, true))
    }

    @Test
    fun exceptionsTypesAndDomains() {
        val e = engine("/banner/*/img^\$image,domain=site.com|~shop.site.com", "@@||cdn.com/banner/ok/")
        assertEquals("ad", e.match("https://cdn.com/banner/1/img?x", "site.com", Type.IMAGE, true))
        assertNull(e.match("https://cdn.com/banner/ok/img?x", "site.com", Type.IMAGE, true))
        assertNull(e.match("https://cdn.com/banner/1/img?x", "site.com", Type.SCRIPT, true))
        assertNull(e.match("https://cdn.com/banner/1/img?x", "shop.site.com", Type.IMAGE, true))
    }

    @Test
    fun elementHiding() {
        val e = engine("##.ad-top", "example.com##.promo", "example.com#@#.ad-top")
        assertEquals(listOf(".ad-top"), e.genericMatches("other.com", listOf(".ad-top", ".body")))
        assertTrue(e.genericMatches("example.com", listOf(".ad-top")).isEmpty())
        assertEquals(listOf(".promo"), e.pageSelectors("www.example.com"))
    }

    @Test
    fun bundledListsBlockKnownAdsAndLeaveOrdinaryFilesAlone() {
        val e = FilterEngine()
        File("src/main/assets/filters/easylist.txt").useLines { e.load(it, "ad") }
        File("src/main/assets/filters/easyprivacy.txt").useLines { e.load(it, "tracker") }
        assertTrue("rules: ${e.ruleCount}", e.ruleCount > 50_000)
        assertTrue(e.match("https://securepubads.g.doubleclick.net/tag/js/gpt.js", "news.com", Type.SCRIPT, true) != null)
        assertTrue(e.match("https://www.google-analytics.com/analytics.js", "news.com", Type.SCRIPT, true) != null)
        assertNull(e.match("https://news.com/assets/app.js", "news.com", Type.SCRIPT, false))
        assertNull(e.match("https://upload.wikimedia.org/wikipedia/commons/a/a9/Example.jpg", "en.wikipedia.org", Type.IMAGE, true))
        assertNull(e.match("https://fonts.gstatic.com/s/roboto/v30/a.woff2", "news.com", Type.FONT, true))
    }
}
