package com.ios.safari

import com.ios.safari.data.WebAppIcon
import org.junit.Assert.assertEquals
import org.junit.Test

class WebAppIconTests {
    @Test fun appleTouchIconComesFirstThenTheLargest() {
        val html = """<link rel="icon" href="/f.png"><link rel='manifest' href='/m.json'>
            <link rel="apple-touch-icon" sizes="120x120" href="a120.png"><link href="a180.png" sizes="180x180" rel="apple-touch-icon">"""
        // The manifest is left out here: org.json only works on a device
        val found = WebAppIcon.candidates("https://example.com/x/page", html) { null }
        assertEquals(
            listOf(
                "https://example.com/x/a180.png", "https://example.com/x/a120.png",
                "https://example.com/apple-touch-icon.png",
                "https://example.com/f.png"
            ),
            found
        )
    }
}

class BarColorTests {
    @org.junit.Test
    fun cssColorsAreRead() {
        org.junit.Assert.assertEquals(0xFF0A141E.toInt(), WebAppActivity.parseCssColor("rgb(10, 20, 30)"))
        org.junit.Assert.assertEquals(0xFFFFFFFF.toInt(), WebAppActivity.parseCssColor("#fff"))
        org.junit.Assert.assertNull(WebAppActivity.parseCssColor("white"))
    }
}
