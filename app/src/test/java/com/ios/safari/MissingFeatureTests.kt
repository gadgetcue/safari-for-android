package com.ios.safari

import com.ios.safari.data.UserScript
import com.ios.safari.util.PageSummarizer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class MissingFeatureTests {
    @Test
    fun extensionsMatchTheirSiteOnly() {
        val script = UserScript(name = "x", match = "www.Wikipedia.org")
        assertTrue(script.appliesTo("en.wikipedia.org"))
        assertFalse(script.appliesTo("notwikipedia.org"))
        assertTrue(UserScript(name = "y").appliesTo("anything.example"))
    }

    @Test
    fun summaryKeepsPageOrderAndLength() {
        val text = (1..12).map { "Sentence number $it talks about browsers and how browsers load pages quickly." }
        val summary = PageSummarizer.summarize(listOf(text.joinToString(" ")), 4)
        assertEquals(4, summary.size)
        assertEquals(summary.sortedBy { text.indexOf(it) }, summary)
    }
}

class GoogleHostTests {
    @org.junit.Test fun onlyGoogleSitesCount() {
        val yes = listOf("google.com", "www.google.com", "google.co.in", "accounts.google.com", "www.recaptcha.net")
        val no = listOf("notgoogle.com", "google.com.evil.example", "apple.com", "")
        yes.forEach { org.junit.Assert.assertTrue(it, com.ios.safari.util.BrowserUtils.isGoogleHost(it)) }
        no.forEach { org.junit.Assert.assertFalse(it, com.ios.safari.util.BrowserUtils.isGoogleHost(it)) }
    }
}
