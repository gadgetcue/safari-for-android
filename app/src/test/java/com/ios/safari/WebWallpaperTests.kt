package com.ios.safari

import com.ios.safari.engine.WallpaperSource
import com.ios.safari.engine.WebWallpapers
import com.ios.safari.ui.components.ColorWallpaper
import com.ios.safari.ui.components.wallpaperTone
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class WebWallpaperTests {
    @Test
    fun wallhavenResultsAreRead() {
        val page = WebWallpapers.parseWallhaven(
            """{"data":[{"id":"abc123","resolution":"1440x3200","path":"https://w.wallhaven.cc/full/ab/a.jpg",
               "thumbs":{"original":"https://th.wallhaven.cc/orig/ab/a.jpg"}},
               {"id":"nothumb","path":"https://w.wallhaven.cc/b.jpg"}],"meta":{"current_page":1,"last_page":3}}"""
        )
        assertEquals(listOf("wh-abc123"), page.wallpapers.map { it.key })
        assertEquals(2, page.next)
    }

    @Test
    fun onlyUprightCommonsPicturesAreKept() {
        val page = WebWallpapers.parseCommons(
            """{"continue":{"gsroffset":40},"query":{"pages":{
               "7":{"pageid":7,"index":2,"title":"File:Tall.jpg","imageinfo":[{"width":3000,"height":5000,
                 "url":"https://upload.wikimedia.org/x/Tall.jpg","thumburl":"https://upload.wikimedia.org/x/330px-Tall.jpg",
                 "extmetadata":{"Artist":{"value":"<a href=\"u\">Ann</a>"},"LicenseShortName":{"value":"CC BY-SA 4.0"}}}]},
               "8":{"pageid":8,"index":1,"title":"File:Wide.jpg","imageinfo":[{"width":5000,"height":3000,
                 "url":"https://upload.wikimedia.org/x/Wide.jpg","thumburl":"https://upload.wikimedia.org/x/330px-Wide.jpg"}]}}}}"""
        )
        val only = page.wallpapers.single()
        assertEquals("Tall", only.title)
        assertEquals("https://upload.wikimedia.org/x/1920px-Tall.jpg", only.full)
        assertEquals("Ann, CC BY-SA 4.0, Wikimedia Commons", only.credit)
        assertEquals(40, page.next)
    }

    @Test
    fun searchWordsCannotAddParameters() {
        val url = WebWallpapers.searchUrl(WallpaperSource.WALLHAVEN, "sea&purity=111", 1)
        assertTrue(url.endsWith("&q=sea%26purity%3D111&page=1"))
    }

    @Test
    fun theStartPageDressesToSuitItsBackground() {
        for (appDark in listOf(true, false)) {
            assertEquals(true, wallpaperTone(ColorWallpaper.id(0x000000), appDark))
            assertEquals(false, wallpaperTone(ColorWallpaper.id(0xFFFFFF), appDark))
            assertEquals(true, wallpaperTone("web:d:1", appDark))
            assertNull(wallpaperTone("ocean", appDark))
        }
        assertEquals(false, wallpaperTone("web:l:1", false))
        assertEquals(true, wallpaperTone("web:l:1", true))
    }
}
