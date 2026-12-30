package com.ios.safari

import com.ios.safari.data.BookmarkFolder
import com.ios.safari.data.BookmarkItem
import com.ios.safari.data.PersistedSafariState
import com.ios.safari.data.Profile
import com.ios.safari.data.SafariSettings
import com.ios.safari.data.moveStartFavorite
import com.ios.safari.data.removeBookmarkFolder
import com.ios.safari.data.startFavorites
import org.junit.Assert.assertEquals
import org.junit.Test

class FavoritesFolderTests {
    private fun mark(id: String, folder: String) =
        BookmarkItem(id = id, title = id, url = "https://$id.example", folderId = folder, isFavorite = folder == BookmarkItem.FAVORITES_FOLDER_ID)

    private val bookmarks = listOf(mark("a", "work"), mark("s", BookmarkItem.FAVORITES_FOLDER_ID), mark("b", "work"), mark("c", "work"))

    @Test fun favoritesFromAChosenFolderCanBeDraggedIntoOrder() {
        val moved = moveStartFavorite(bookmarks, "work", "c", 0)
        assertEquals(listOf("c", "a", "b"), startFavorites(moved, "work").map { it.id })
        assertEquals("what is not shown stays put", "s", moved[1].id)
    }

    @Test fun deletingTheChosenFolderBringsTheStarredFavoritesBack() {
        val state = PersistedSafariState(
            bookmarks = bookmarks,
            bookmarkFolders = listOf(BookmarkFolder(id = "work", name = "Work")),
            settings = SafariSettings(startFavoritesFolder = "work"),
            profiles = listOf(Profile(id = "p", name = "P", favoritesFolderId = "work"))
        )
        val after = removeBookmarkFolder(state, "work")
        assertEquals(BookmarkItem.FAVORITES_FOLDER_ID, after.settings.startFavoritesFolder)
        assertEquals(BookmarkItem.FAVORITES_FOLDER_ID, after.profiles.single().favoritesFolderId)
        assertEquals(listOf("s"), after.bookmarks.map { it.id })
    }
}
