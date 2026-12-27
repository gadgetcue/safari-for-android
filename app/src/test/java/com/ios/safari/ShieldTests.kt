package com.ios.safari

import com.ios.safari.engine.ContentBlocker
import com.ios.safari.engine.FilterEngine
import com.ios.safari.engine.ShieldScripts
import org.junit.Assert.assertEquals
import org.junit.Test

class ShieldTests {
    private fun engine(vararg rules: String) = FilterEngine().apply { load(rules.asSequence(), "ad") }
    private fun FilterEngine.script(url: String) = match(url, "news.com", FilterEngine.Type.SCRIPT, true)

    @Test fun uBlockSyntax() {
        val e = engine("||a.com^${'$'}redirect=noop.js", "||b.com^${'$'}all", "||c.com^${'$'}from=news.com",
            "!#if env_firefox", "||d.com^", "!#endif", "||e.com^")
        assertEquals("ad", e.script("https://a.com/x.js"))
        assertEquals("ad", e.script("https://b.com/x.js"))
        assertEquals("ad", e.script("https://c.com/x.js"))
        assertEquals(null, e.script("https://d.com/x.js"))
        assertEquals("ad", e.script("https://e.com/x.js"))
    }

    @Test fun socialScriptStaysOffShieldedSites() {
        val origins = ShieldScripts.socialOrigins { it == "x.com" }
        assertEquals(false, origins.any { it.endsWith("//x.com") || it.endsWith(".x.com") })
        assertEquals(true, "https://*.reddit.com" in origins)
    }

    @Test fun socialAdServersAreBlockedOnTheirOwnSite() {
        fun ask(url: String, ads: Boolean = true) =
            ContentBlocker.inspectRequest(url, "www.reddit.com", blockAds = ads, preventCrossSite = false)?.category
        assertEquals("ad", ask("https://alb.reddit.com/rp.gif?x=1"))
        assertEquals(null, ask("https://alb.reddit.com/rp.gif?x=1", ads = false))
        assertEquals(null, ask("https://www.reddit.com/r/all.json"))
    }

    @Test fun trackingParametersAreStripped() {
        assertEquals("https://x.com/p?id=3#top", ShieldScripts.clean("https://x.com/p?utm_source=a&id=3&fbclid=z#top"))
        assertEquals("https://x.com/p", ShieldScripts.clean("https://x.com/p?gclid=1"))
        assertEquals("https://x.com/p?q=a%26b", ShieldScripts.clean("https://x.com/p?q=a%26b"))
    }
}
