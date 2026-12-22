package com.ios.safari

import com.ios.safari.data.HistoryItem
import com.ios.safari.data.SafariStore
import com.ios.safari.data.SearchEngine
import com.ios.safari.data.TabItem
import com.ios.safari.engine.ContentBlocker
import com.ios.safari.util.BrowserUtils
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SafariCoreTests {

    @Test
    fun resolveUrl_upgradesHttpToHttpsWhenEnabled() {
        val result = BrowserUtils.resolveInputToUrl("http://example.com", SearchEngine.GOOGLE, httpsUpgrade = true)
        assertEquals("https://example.com", result)
    }

    @Test
    fun resolveUrl_routesSearchQueriesToSelectedEngine() {
        val ddg = BrowserUtils.resolveInputToUrl("ios safari animations", SearchEngine.DUCKDUCKGO)
        assertTrue(ddg.startsWith("https://duckduckgo.com/?q="))
        assertTrue(ddg.contains("ios"))

        val brave = BrowserUtils.resolveInputToUrl("weather today", SearchEngine.BRAVE)
        assertTrue(brave.startsWith("https://search.brave.com/search?q="))
    }

    @Test
    fun resolveUrl_preservesBareDomains() {
        val result = BrowserUtils.resolveInputToUrl("apple.com", SearchEngine.GOOGLE)
        assertEquals("https://apple.com", result)
    }

    @Test
    fun resolveUrl_emptyReturnsStartPage() {
        assertEquals(TabItem.START_PAGE_URL, BrowserUtils.resolveInputToUrl("   ", SearchEngine.GOOGLE))
    }

    @Test
    fun contentBlocker_blocksKnownTrackersThirdParty() {
        val match = ContentBlocker.matchTracker(
            requestUrl = "https://www.google-analytics.com/analytics.js",
            pageHost = "example.com",
            blockAds = true,
            preventCrossSite = true
        )
        assertEquals("google-analytics.com", match)

        val fbMatch = ContentBlocker.matchTracker(
            requestUrl = "https://connect.facebook.net/en_US/fbevents.js",
            pageHost = "news.com",
            blockAds = true,
            preventCrossSite = true
        )
        assertEquals("connect.facebook.net", fbMatch)
    }

    @Test
    fun contentBlocker_allowsFirstPartyRequests() {
        val match = ContentBlocker.matchTracker(
            requestUrl = "https://cdn.example.com/main.js",
            pageHost = "www.example.com",
            blockAds = true,
            preventCrossSite = true
        )
        assertNull(match)
    }

    @Test
    fun contentBlocker_disabledReturnsNull() {
        val match = ContentBlocker.matchTracker(
            requestUrl = "https://doubleclick.net/ad.js",
            pageHost = "example.com",
            blockAds = false,
            preventCrossSite = false
        )
        assertNull(match)
    }

    @Test
    fun extractRootDomain_handlesMultiPartTlds() {
        assertEquals("bbc.co.uk", ContentBlocker.extractRootDomain("www.news.bbc.co.uk"))
        assertEquals("apple.com", ContentBlocker.extractRootDomain("developer.apple.com"))
    }

    @Test
    fun formatFileSize_formatsHumanReadable() {
        assertEquals("512 B", BrowserUtils.formatFileSize(512))
        assertEquals("2 KB", BrowserUtils.formatFileSize(2048))
        assertEquals("1.5 MB", BrowserUtils.formatFileSize((1.5 * 1024 * 1024).toLong()))
    }

    @Test
    fun clearHistory_filtersByCutoff() {
        val now = 10_000_000L
        val items = listOf(
            HistoryItem(title = "Old", url = "https://old.com", visitedAt = now - 5000),
            HistoryItem(title = "Recent", url = "https://recent.com", visitedAt = now - 100)
        )
        val filtered = SafariStore.filterHistoryAfterRemoval(items, now - 1000)
        assertEquals(1, filtered.size)
        assertEquals("Old", filtered.first().title)
        assertTrue(SafariStore.filterHistoryAfterRemoval(items, 0L).isEmpty())
    }

    @Test
    fun parseSuggestionsJson_handlesOpenSearchArray() {
        val json = """["apple",["apple store","apple tv","apple music"]]"""
        val suggestions = BrowserUtils.parseSuggestionsJson(json)
        assertEquals(listOf("apple store", "apple tv", "apple music"), suggestions)
    }

    @Test
    fun secureUrlCheck_distinguishesSchemes() {
        assertTrue(BrowserUtils.isSecureUrl("https://apple.com"))
        assertFalse(BrowserUtils.isSecureUrl("http://example.com"))
    }

    @Test
    fun translateUrl_encodesTargetUrl() {
        val res = BrowserUtils.buildTranslateUrl("https://example.com/article", "hi")
        assertNotNull(res)
        assertTrue(res.contains("tl=hi"))
        assertTrue(res.contains("example.com"))
    }

    @Test
    fun contentBlocker_classifiesAdsTrackersAndCookieBanners() {
        val ad = ContentBlocker.inspectRequest(
            requestUrl = "https://securepubads.g.doubleclick.net/tag/js/gpt.js",
            pageHost = "news.com",
            blockAds = true,
            preventCrossSite = true,
            blockCookieBanners = true
        )
        assertNotNull(ad)
        assertEquals("ad", ad?.category)

        val tracker = ContentBlocker.inspectRequest(
            requestUrl = "https://www.google-analytics.com/analytics.js",
            pageHost = "news.com",
            blockAds = true,
            preventCrossSite = true
        )
        assertEquals("tracker", tracker?.category)

        val cookie = ContentBlocker.inspectRequest(
            requestUrl = "https://cdn.cookielaw.org/scripttemplates/otSDKStub.js",
            pageHost = "news.com",
            blockAds = true,
            preventCrossSite = true,
            blockCookieBanners = true
        )
        assertEquals("annoyance", cookie?.category)
    }

    @Test
    fun contentBlocker_respectsAllowlistAndCustomBlocklist() {
        val allowed = ContentBlocker.inspectRequest(
            requestUrl = "https://doubleclick.net/ad.js",
            pageHost = "www.trusted.com",
            blockAds = true,
            preventCrossSite = true,
            allowlistedDomains = setOf("trusted.com")
        )
        assertNull(allowed)

        val custom = ContentBlocker.inspectRequest(
            requestUrl = "https://annoying.example.org/banner.js",
            pageHost = "site.com",
            blockAds = false,
            preventCrossSite = false,
            customBlockedDomains = setOf("example.org")
        )
        assertNotNull(custom)
        assertEquals("example.org", custom?.matchedDomain)
    }

    @Test
    fun tabTopicCategorizer_groupsTabsCorrectly() {
        val gh = com.ios.safari.util.TabTopicCategorizer.categorize(
            TabItem(url = "https://github.com/apple/webkit", title = "WebKit")
        )
        assertEquals("Tech & Dev", gh)

        val shop = com.ios.safari.util.TabTopicCategorizer.categorize(
            TabItem(url = "https://www.amazon.in/dp/B001", title = "Shop")
        )
        assertEquals("Shopping", shop)

        val yt = com.ios.safari.util.TabTopicCategorizer.categorize(
            TabItem(url = "https://m.youtube.com/watch?v=1", title = "Video")
        )
        assertEquals("Video & Media", yt)
    }
}
