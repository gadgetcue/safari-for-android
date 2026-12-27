package com.ios.safari.ui

import com.ios.safari.ui.components.ColorWallpaper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ColorWallpaperTest {
    @Test
    fun idHoldsTheColourAndPicksReadableText() {
        assertEquals("color:00FF80", ColorWallpaper.id(0xFF00FF80.toInt()))
        assertEquals(0x00FF80, ColorWallpaper.rgb("color:00FF80"))
        assertNull(ColorWallpaper.rgb("ocean"))
        assertNull(ColorWallpaper.rgb("color:zz"))
        assertTrue(ColorWallpaper.isDark(0x102040))
        assertFalse(ColorWallpaper.isDark(0xF5E6C8))
    }
}
