package com.ios.safari

import com.ios.safari.util.BrowserUtils
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class CertificateAddressTests {

    @Test
    fun thePageItselfIsAskedAbout() {
        assertTrue(BrowserUtils.isSameAddress("https://router.local/", "https://router.local"))
        assertTrue(BrowserUtils.isSameAddress("https://a.test/x", "https://A.test/x#part"))
    }

    @Test
    fun somethingInsideThePageIsNot() {
        assertFalse(BrowserUtils.isSameAddress("https://a.test/logo.png", "https://a.test/"))
        assertFalse(BrowserUtils.isSameAddress("https://ads.test/", "https://a.test/"))
    }
}
