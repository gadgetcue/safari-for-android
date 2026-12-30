package com.ios.safari

import com.ios.safari.engine.BrowserIdentity
import org.junit.Assert.assertEquals
import org.junit.Test

class BrowserIdentityTests {
    private val engine = "Mozilla/5.0 (Linux; Android 10; K; wv) AppleWebKit/537.36 (KHTML, like Gecko) " +
        "Version/4.0 Chrome/141.0.0.0 Mobile Safari/537.36"

    @Test fun `phone pages see Chrome, not a page inside an app`() = assertEquals(
        "Mozilla/5.0 (Linux; Android 10; K) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Mobile Safari/537.36",
        BrowserIdentity.chromeName(engine, desktop = false)
    )

    @Test fun `desktop site asks as desktop Chrome of the same version`() = assertEquals(
        "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/141.0.0.0 Safari/537.36",
        BrowserIdentity.chromeName(engine, desktop = true)
    )
}
