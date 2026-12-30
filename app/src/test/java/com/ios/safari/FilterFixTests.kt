package com.ios.safari

import com.ios.safari.engine.FilterEngine
import org.junit.Assert.assertEquals
import org.junit.Test

class FilterFixTests {
    private fun engine(vararg rules: String) = FilterEngine().apply {
        withdraw(rules.asSequence())
        load(rules.asSequence(), "ad")
    }

    private fun FilterEngine.stops(url: String, page: String) = match(url, page, FilterEngine.Type.SCRIPT, true) != null

    @Test fun aWithdrawnRuleNoLongerBlocks() {
        val engine = engine("||cdn.example^\$script", "||ads.example^", "||cdn.example^\$script,badfilter")
        assertEquals(false, engine.stops("https://cdn.example/app.js", "shop.in"))
        assertEquals(true, engine.stops("https://ads.example/a.js", "shop.in"))
    }

    @Test fun anyCountryEndingCoversEveryCountry() {
        val engine = engine("||widget.example^", "@@||widget.example^\$domain=shop.*")
        listOf("shop.com", "www.shop.co.uk", "shop.in").forEach {
            assertEquals(it, false, engine.stops("https://widget.example/w.js", it))
        }
        listOf("shop.evil.example", "myshop.com").forEach {
            assertEquals(it, true, engine.stops("https://widget.example/w.js", it))
        }
    }
}

class BotCheckTests {
    private fun blocked(url: String, custom: Set<String> = emptySet()) = com.ios.safari.engine.ContentBlocker.inspectRequest(
        url, "shop.in", blockAds = true, preventCrossSite = true, customBlockedDomains = custom
    ) != null

    @Test fun aSitesBotCheckIsLetThrough() {
        assertEquals(false, blocked("https://js.datadome.co/tags.js"))
        assertEquals(false, blocked("https://shop.in/cdn-cgi/challenge-platform/scripts/jsd/main.js"))
        assertEquals(false, blocked("https://shop.in/akam/13/pixel.gif"))
        assertEquals(true, blocked("https://securepubads.g.doubleclick.net/tag/js/gpt.js"))
    }

    @Test fun whatThePersonBlockedStaysBlocked() =
        assertEquals(true, blocked("https://js.datadome.co/tags.js", setOf("datadome.co")))
}
