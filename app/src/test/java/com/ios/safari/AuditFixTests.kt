package com.ios.safari

import com.ios.safari.data.PasswordRules
import com.ios.safari.data.TabItem
import com.ios.safari.engine.ContentBlocker
import com.ios.safari.engine.FilterEngine
import com.ios.safari.engine.FilterEngine.Type
import com.ios.safari.engine.SafariScripts
import com.ios.safari.util.BrowserUtils
import com.ios.safari.util.QuickAnswer
import com.ios.safari.util.TabTopicCategorizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AuditFixTests {

    @Test fun cookieBannerSelectorsStayInsideTheirString() {
        val js = SafariScripts.buildCosmeticAdBlockJs(true)
        js.lines().forEach { line ->
            assertEquals("a quote is left open: $line", 0, line.count { it == '\'' } % 2)
        }
        assertTrue("#cookie-banner" in js)
    }

    @Test fun errorPageScriptHasNoKotlinLeftInIt() {
        assertFalse("org.json" in SafariScripts.buildErrorPageJs("https://example.com/"))
    }

    @Test fun youTubeHostPatternEscapesEachDotOnce() {
        // Read from the source: the function needs Android's JSON classes, which unit tests only stub
        val source = java.io.File("src/main/java/com/ios/safari/engine/SafariScripts.kt").readText()
        assertTrue("""/(^|\.)youtube\.com""" in source)
    }

    @Test fun hostWithPortGetsAScheme() {
        assertEquals("https://localhost:8080", BrowserUtils.withScheme("localhost:8080"))
        assertEquals("https://example.com:8443/a", BrowserUtils.withScheme(" example.com:8443/a "))
        assertEquals("https://example.com", BrowserUtils.withScheme("example.com"))
        assertEquals("tel:12345", BrowserUtils.withScheme("tel:12345"))
        assertEquals("mailto:a@b.com", BrowserUtils.withScheme("mailto:a@b.com"))
        assertEquals("http://example.com:80", BrowserUtils.withScheme("http://example.com:80"))
    }

    @Test fun customBlockListWinsOnTheSameSite() {
        val decision = ContentBlocker.inspectRequest(
            requestUrl = "https://stats.example.com/a.js", pageHost = "example.com",
            blockAds = false, preventCrossSite = false, customBlockedDomains = setOf("stats.example.com")
        )
        assertNotNull(decision)
    }

    @Test fun rulesForOtherBrowsersAreLeftOut() {
        listOf("!env_mobile", "!env_chromium", "env_mv3", "ext_ubol").forEach { condition ->
            val engine = FilterEngine()
            engine.load(sequenceOf("!#if $condition", "||ads.test^", "!#endif"), "ad")
            assertNull(condition, engine.match("https://ads.test/x.js", "site.com", Type.SCRIPT, true))
        }
        listOf("!env_mv3", "env_mobile", "env_chromium", "!ext_ubol").forEach { condition ->
            val engine = FilterEngine()
            engine.load(sequenceOf("!#if $condition", "||ads.test^", "!#endif"), "ad")
            assertNotNull(condition, engine.match("https://ads.test/x.js", "site.com", Type.SCRIPT, true))
        }
    }

    @Test fun onlyXItselfCountsAsSocial() {
        fun topic(url: String) = TabTopicCategorizer.categorize(TabItem(url = url, title = "Page"))
        assertEquals("Social", topic("https://x.com/home"))
        assertEquals("Social", topic("https://mobile.x.com/home"))
        assertEquals("General", topic("https://www.dropbox.com/"))
        assertEquals("General", topic("https://www.xbox.com/"))
    }

    @Test fun savedPasswordSiteComesFromWhateverAddressIsTyped() {
        listOf("x.com", "http://x.com/login", "HTTPS://www.X.com", " https://me@x.com:8443?next=1 ").forEach {
            assertEquals(it, "x.com", PasswordRules.hostOf(it))
        }
        assertEquals("[::1]", PasswordRules.hostOf("http://[::1]:8080/"))
    }

    @Test fun aSmallConversionIsNotShownAsNothing() {
        assertEquals("0.000001 km", QuickAnswer.of("1 mm to km"))
        assertEquals("0 km", QuickAnswer.of("0 m to km"))
    }
}
