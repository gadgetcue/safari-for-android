package com.ios.safari

import com.ios.safari.data.BookmarkFolder
import com.ios.safari.data.BookmarkItem
import com.ios.safari.data.HistoryItem
import com.ios.safari.data.PersistedSafariState
import com.ios.safari.data.Profile
import com.ios.safari.data.Profiles
import com.ios.safari.data.QuickSite
import com.ios.safari.data.ReadingListItem
import com.ios.safari.data.SafariExchange
import com.ios.safari.data.SavedCard
import com.ios.safari.data.SavedPassword
import com.ios.safari.data.TabItem
import com.ios.safari.data.startFavorites
import com.ios.safari.ui.sheets.parseCard
import com.ios.safari.util.QuickSearch
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsFeatureTests {

    private fun browsing() = PersistedSafariState(
        tabs = listOf(TabItem(id = "a", url = "https://a.com"), TabItem(id = "p", url = "https://secret.com", isPrivate = true, groupId = TabItem.PRIVATE_GROUP_ID)),
        activeTabId = "a",
        history = listOf(HistoryItem(title = "A", url = "https://a.com"))
    )

    @Test fun aNewProfileStartsEmptyAndPersonalComesBackWhole() {
        val work = Profile(id = "work", name = "Work")
        val added = Profiles.add(browsing(), work)
        assertEquals(listOf("personal", "work"), Profiles.all(added).map { it.id })

        val inWork = Profiles.switch(added, "work")
        assertTrue(inWork.history.isEmpty())
        // A private tab belongs to no profile
        assertTrue(inWork.tabs.any { it.id == "p" })
        assertTrue(inWork.tabs.none { it.id == "a" })
        assertNotNull(inWork.tabs.firstOrNull { it.id == inWork.activeTabId })
        assertEquals(setOf("a", "p", inWork.activeTabId), Profiles.allTabIds(inWork))

        val back = Profiles.switch(inWork, "personal")
        assertEquals("a", back.activeTabId)
        assertEquals("https://a.com", back.history.single().url)
    }

    @Test fun deletingTheOnlyOtherProfileLeavesNone() {
        val inWork = Profiles.switch(Profiles.add(browsing(), Profile(id = "work", name = "Work")), "work")
        val left = Profiles.remove(inWork, "work")
        assertTrue(left.profiles.isEmpty())
        assertTrue(left.parkedProfiles.isEmpty())
        assertEquals("personal", left.activeProfileId)
        assertEquals("a", left.activeTabId)
    }

    @Test fun aSearchedWebsiteCanBeSearchedByName() {
        val site = QuickSearch.learn("https://en.wikipedia.org/w/index.php?search=liquid+glass&title=Special")!!
        assertEquals(QuickSite("en.wikipedia.org", "https://en.wikipedia.org/w/index.php?search=%s"), site)
        val (found, words) = QuickSearch.match("wiki frosted glass", listOf(site))!!
        assertEquals("https://en.wikipedia.org/w/index.php?search=frosted+glass", QuickSearch.url(found, words))
        assertNull(QuickSearch.match("wiki", listOf(site)))
        assertNull(QuickSearch.learn("https://www.google.com/search?q=cats"))
        assertNull(QuickSearch.learn("https://example.com/article?q=2"))
        assertNotNull(QuickSearch.learn("https://www.youtube.com/results?search_query=safari"))
    }

    @Test fun whatIsExportedCanBeImported() {
        val state = PersistedSafariState(
            bookmarkFolders = listOf(BookmarkFolder("favorites", "Favorites", true), BookmarkFolder("t", "Trips & Travel")),
            bookmarks = listOf(
                BookmarkItem(title = "One", url = "https://one.com", folderId = "favorites", isFavorite = true),
                BookmarkItem(title = "Say \"hi\" <b>", url = "https://two.com/?a=1&b=2", folderId = "t")
            ),
            readingList = listOf(ReadingListItem(title = "Later", url = "https://later.com")),
            history = listOf(HistoryItem(title = "Seen", url = "https://seen.com", visitCount = 3, visitedAt = 1_700_000_000_000))
        )
        val passwords = listOf(SavedPassword(host = "one.com", username = "me,you", password = "pa\"ss\nword"))
        val zip = SafariExchange.zip(state, passwords)
        val read = SafariExchange.read("Safari Export.zip", zip.inputStream())
        assertEquals("pa\"ss\nword", read.passwords.single().password)
        assertEquals("me,you", read.passwords.single().username)
        assertEquals(3, read.history.single().visitCount)
        assertEquals(1_700_000_000_000, read.history.single().visitedAt)

        val merged = SafariExchange.merge(PersistedSafariState(), read)
        assertEquals("Say \"hi\" <b>", merged.bookmarks.single { it.url == "https://two.com/?a=1&b=2" }.title)
        assertTrue(merged.bookmarks.single { it.url == "https://one.com" }.isFavorite)
        assertTrue(merged.bookmarkFolders.any { it.name == "Trips & Travel" })
        assertEquals("https://later.com", merged.readingList.single().url)
        // Importing the same file again adds nothing
        assertEquals(merged.bookmarks.size, SafariExchange.merge(merged, read).bookmarks.size)
    }

    @Test fun anExportWithoutPasswordsHoldsNone() {
        val read = SafariExchange.read("x.zip", SafariExchange.zip(PersistedSafariState(), null).inputStream())
        assertTrue(read.passwords.isEmpty())
    }

    @Test fun onlyARealCardNumberIsSaved() {
        assertTrue(SavedCard.isValidNumber("4111111111111111"))
        assertNull(parseCard("A", "4111 1111 1111 1112", "12/30"))
        assertNull(parseCard("A", "4111 1111 1111 1111", "13/30"))
        assertEquals(2030, parseCard("A", "4111 1111 1111 1111", "12/30")!!.expiryYear)
    }

    @Test fun startPageFavoritesFollowTheChosenFolder() {
        val marks = listOf(
            BookmarkItem(title = "s", url = "https://s.com", folderId = "root", isFavorite = true),
            BookmarkItem(title = "w", url = "https://w.com", folderId = "work")
        )
        assertEquals("https://s.com", startFavorites(marks, "favorites").single().url)
        assertEquals("https://w.com", startFavorites(marks, "work").single().url)
    }
}
