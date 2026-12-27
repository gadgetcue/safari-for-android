package com.ios.safari.util

/**
 * Test builds only: picks how the glass treats the web page, from the launch intent.
 * off = never sampled, pause = sampled when still, live = always sampled,
 * layer = always sampled from a WebView that renders into its own hardware layer.
 */
object GlassTest {
    var mode = "live"
}
