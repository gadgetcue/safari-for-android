package com.ios.safari.data

import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class SafariStore(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
        encodeDefaults = true
    }

    private val stateFile: File
        get() = File(context.filesDir, "safari_state_v1.json")

    fun load(): PersistedSafariState {
        return try {
            if (!stateFile.exists()) {
                createDefaultState()
            } else {
                val raw = stateFile.readText()
                val decoded = json.decodeFromString<PersistedSafariState>(raw)
                ensureMinimumState(decoded)
            }
        } catch (_: Exception) {
            createDefaultState()
        }
    }

    fun save(state: PersistedSafariState) {
        try {
            val cleaned = state.copy(
                history = state.history.take(500),
                privacyRecords = state.privacyRecords.takeLast(1200),
                closedTabs = state.closedTabs.take(30),
                downloads = state.downloads.take(200)
            )
            val tmp = File(context.filesDir, "safari_state_v1.tmp")
            tmp.writeText(json.encodeToString(cleaned))
            if (!tmp.renameTo(stateFile)) {
                stateFile.writeText(json.encodeToString(cleaned))
                tmp.delete()
            }
        } catch (_: Exception) {
            // Silently ignore disk quota issues
        }
    }

    private fun ensureMinimumState(state: PersistedSafariState): PersistedSafariState {
        val groups = if (state.tabGroups.isEmpty()) {
            listOf(TabGroup(id = TabItem.DEFAULT_GROUP_ID, name = "Tabs", isBuiltIn = true))
        } else state.tabGroups

        val tabs = if (state.tabs.isEmpty()) {
            listOf(TabItem(url = "", title = "Start Page", groupId = groups.first().id))
        } else state.tabs

        val activeTabId = if (tabs.any { it.id == state.activeTabId }) {
            state.activeTabId
        } else tabs.first().id

        val folders = if (state.bookmarkFolders.isEmpty()) {
            defaultFolders()
        } else state.bookmarkFolders

        return state.copy(
            tabs = tabs,
            activeTabId = activeTabId,
            tabGroups = groups,
            bookmarkFolders = folders
        )
    }

    fun createDefaultState(): PersistedSafariState {
        val initialTab = TabItem(url = "", title = "Start Page", groupId = TabItem.DEFAULT_GROUP_ID)
        return PersistedSafariState(
            tabs = listOf(initialTab),
            activeTabId = initialTab.id,
            tabGroups = listOf(
                TabGroup(id = TabItem.DEFAULT_GROUP_ID, name = "Tabs", isBuiltIn = true)
            ),
            activeGroupId = TabItem.DEFAULT_GROUP_ID,
            bookmarks = defaultBookmarks(),
            bookmarkFolders = defaultFolders(),
            readingList = defaultReadingList(),
            settings = SafariSettings()
        )
    }

    companion object {
        fun defaultFolders(): List<BookmarkFolder> = listOf(
            BookmarkFolder(BookmarkItem.FAVORITES_FOLDER_ID, "Favorites", isSystem = true),
            BookmarkFolder(BookmarkItem.ROOT_FOLDER_ID, "General", isSystem = true)
        )

        fun defaultBookmarks(): List<BookmarkItem> = listOf(
            BookmarkItem(id = "fav_apple", title = "Apple", url = "https://www.apple.com", isFavorite = true),
            BookmarkItem(id = "fav_icloud", title = "iCloud", url = "https://www.icloud.com", isFavorite = true),
            BookmarkItem(id = "fav_google", title = "Google", url = "https://www.google.com", isFavorite = true),
            BookmarkItem(id = "fav_wiki", title = "Wikipedia", url = "https://www.wikipedia.org", isFavorite = true),
            BookmarkItem(id = "fav_yt", title = "YouTube", url = "https://m.youtube.com", isFavorite = true),
            BookmarkItem(id = "fav_github", title = "GitHub", url = "https://github.com", isFavorite = true),
            BookmarkItem(id = "fav_reddit", title = "Reddit", url = "https://www.reddit.com", isFavorite = true),
            BookmarkItem(id = "fav_news", title = "BBC News", url = "https://www.bbc.com/news", isFavorite = true),
            BookmarkItem(id = "bm_verge", title = "The Verge", url = "https://www.theverge.com", folderId = BookmarkItem.ROOT_FOLDER_ID, isFavorite = false),
            BookmarkItem(id = "bm_hn", title = "Hacker News", url = "https://news.ycombinator.com", folderId = BookmarkItem.ROOT_FOLDER_ID, isFavorite = false),
        )

        fun defaultReadingList(): List<ReadingListItem> = listOf(
            ReadingListItem(
                id = "rl_wiki_webkit",
                title = "WebKit Browser Engine",
                url = "https://en.wikipedia.org/wiki/WebKit",
                excerpt = "Open-source browser engine used by Safari across iOS, iPadOS, and macOS."
            ),
            ReadingListItem(
                id = "rl_safari_guide",
                title = "Explore Safari Privacy",
                url = "https://www.apple.com/safari/",
                excerpt = "Intelligent Tracking Prevention, Privacy Report, and Distraction Control."
            )
        )

        fun filterHistoryAfterRemoval(
            history: List<HistoryItem>,
            cutoffMillis: Long
        ): List<HistoryItem> {
            return if (cutoffMillis <= 0L) emptyList()
            else history.filter { it.visitedAt < cutoffMillis }
        }
    }
}
