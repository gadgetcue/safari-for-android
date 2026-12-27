package com.ios.safari

import com.ios.safari.data.BookmarkItem
import com.ios.safari.data.PersistedSafariState
import com.ios.safari.data.PrivacyRecord
import com.ios.safari.widget.WidgetGlass
import com.ios.safari.widget.WidgetRules
import com.ios.safari.widget.WidgetSpot
import org.junit.Assert.assertEquals
import org.junit.Test

class WidgetTests {
    @Test fun searchWidgetPicksALayoutForItsSize() {
        assertEquals(WidgetRules.SearchLayout.BAR, WidgetRules.searchLayout(320, 70))
        assertEquals(WidgetRules.SearchLayout.SMALL, WidgetRules.searchLayout(160, 180))
        assertEquals(WidgetRules.SearchLayout.WIDE, WidgetRules.searchLayout(340, 180))
    }

    @Test fun favoritesGridGrowsWithTheWidget() {
        assertEquals(2 to 1, WidgetRules.tileGrid(150, 110))
        assertEquals(4 to 2, WidgetRules.tileGrid(340, 190))
        assertEquals(4 to 4, WidgetRules.tileGrid(340, 420))
    }

    @Test fun readingListShowsAsManyRowsAsFit() {
        assertEquals(1, WidgetRules.readingRows(90))
        assertEquals(3, WidgetRules.readingRows(180))
        assertEquals(8, WidgetRules.readingRows(600))
    }

    @Test fun onlyFavoritesAndTheLastWeekAreShown() {
        val now = 10L * 24 * 60 * 60 * 1000
        val state = PersistedSafariState(
            bookmarks = listOf(
                BookmarkItem(title = "A", url = "https://a.com", isFavorite = true),
                BookmarkItem(title = "B", url = "https://b.com")
            ),
            privacyRecords = listOf(
                PrivacyRecord("a.com", "t.com", timestamp = now),
                PrivacyRecord("a.com", "t.com", timestamp = 0)
            )
        )
        assertEquals(listOf("A"), WidgetRules.favorites(state).map { it.title })
        assertEquals(1, WidgetRules.blockedSince(state, now))
    }
}

class WidgetGlassTests {
    @Test fun aWidgetShowsItsOwnPartOfTheWallpaper() {
        // A picture the shape of the screen, at half its size
        val top = WidgetGlass.slice(540, 1200, 1080, 2400, 900, 500, WidgetSpot.TOP)
        val bottom = WidgetGlass.slice(540, 1200, 1080, 2400, 900, 500, WidgetSpot.BOTTOM)
        assertEquals(45f, top[0], 0.5f)
        assertEquals(96f, top[1], 0.5f)
        assertEquals(495f, top[2], 0.5f)
        assertEquals(840f, bottom[1], 0.5f)
        assertEquals(1090f, bottom[3], 0.5f)
    }
}
