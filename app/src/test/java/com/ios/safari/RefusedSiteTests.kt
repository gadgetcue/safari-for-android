package com.ios.safari

import com.ios.safari.engine.SafariWebViewManager.Companion.DESKTOP_USER_AGENT
import com.ios.safari.engine.SafariWebViewManager.Companion.MOBILE_USER_AGENT
import com.ios.safari.engine.SafariWebViewManager.Companion.isRefusalOfIPhone
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class RefusedSiteTests {
    @Test
    fun aRefusedPageIsAskedForAgainOnlyWhenItWasSafeToRepeat() {
        assertTrue(isRefusalOfIPhone(403, true, "GET", MOBILE_USER_AGENT))
        assertFalse(isRefusalOfIPhone(403, false, "GET", MOBILE_USER_AGENT))
        assertFalse(isRefusalOfIPhone(403, true, "POST", MOBILE_USER_AGENT))
        assertFalse(isRefusalOfIPhone(404, true, "GET", MOBILE_USER_AGENT))
        assertFalse(isRefusalOfIPhone(403, true, "GET", DESKTOP_USER_AGENT))
    }
}
