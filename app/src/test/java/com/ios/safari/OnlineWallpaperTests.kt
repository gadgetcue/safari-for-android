package com.ios.safari

import com.ios.safari.engine.OnlineWallpapers
import com.ios.safari.ui.components.isDarkWallpaper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnlineWallpaperTests {
    @Test
    fun catalogIdsSayWhetherTitlesAreWhite() {
        val list = OnlineWallpapers.parse(
            """{"wallpapers":[{"id":"pacific","name":"Pacific","category":"Flow","dark":false,"extra":1},
               {"id":"full-moon","name":"Full Moon","category":"Night Sky","dark":true}]}"""
        )
        assertEquals(listOf("online:l:pacific", "online:d:full-moon"), list.map { it.wallpaperId })
        assertEquals("full-moon", OnlineWallpapers.name(list[1].wallpaperId))
        assertTrue(isDarkWallpaper(list[1].wallpaperId))
        assertFalse(isDarkWallpaper(list[0].wallpaperId))
    }

    @Test
    fun namesThatCouldLeaveTheFolderAreRefused() {
        assertNull(OnlineWallpapers.name("online:d:../../databases/x"))
        assertNull(OnlineWallpapers.name("ocean"))
        assertTrue(OnlineWallpapers.parse("""{"wallpapers":[{"id":"../x","name":"X","category":"Flow"}]}""").isEmpty())
    }
}
