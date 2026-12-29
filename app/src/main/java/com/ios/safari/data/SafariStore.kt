package com.ios.safari.data

import com.ios.safari.BuildConfig
import android.content.Context
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

class SafariStore(private val context: Context) {

    private val json = Json {
        ignoreUnknownKeys = true
        prettyPrint = false
        encodeDefaults = true
    }

    private val writer = Executors.newSingleThreadScheduledExecutor { r ->
        Thread(r, "safari-store").apply { isDaemon = true }
    }
    private val pending = AtomicReference<PersistedSafariState?>(null)

    // Set by a restore, after which nothing older may be written over it
    @Volatile private var replaced = false

    private val stateFile: File
        get() = File(context.filesDir, "safari_state_v1.json")

    fun load(): PersistedSafariState {
        return try {
            if (!stateFile.exists()) {
                createDefaultState()
            } else {
                val raw = stateFile.readText()
                val decoded = json.decodeFromString<PersistedSafariState>(raw)
                ensureMinimumState(withoutPrivateTabs(decoded))
            }
        } catch (_: Exception) {
            // Kept aside, as the next save would otherwise write over everything the person had
            runCatching { stateFile.copyTo(File(context.filesDir, "safari_state_v1.unreadable"), overwrite = true) }
            createDefaultState()
        }
    }

    /** Queues a write off the main thread. Bursts of changes collapse into one write of the latest state. */
    fun save(state: PersistedSafariState) {
        if (pending.getAndSet(state) == null && !writer.isShutdown) {
            writer.schedule(::flush, SAVE_DELAY_MS, TimeUnit.MILLISECONDS)
        }
    }

    /** Writes any queued state now. */
    @Synchronized
    fun flush() {
        val queued = pending.getAndSet(null)
        if (!replaced) queued?.let(::write)
    }

    /** Writes a restored state straight away. False when it could not be saved; nothing changes then. */
    @Synchronized
    fun replace(state: PersistedSafariState): Boolean {
        replaced = write(state)
        if (replaced) pending.set(null)
        return replaced
    }

    fun close() {
        flush()
        writer.shutdown()
    }

    private fun write(state: PersistedSafariState): Boolean {
        return try {
            val cleaned = withoutPrivateTabs(state).copy(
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
            true
        } catch (_: Exception) {
            // Disk quota and the like: the previous file stays
            false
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
            activeGroupId = tabs.first { it.id == activeTabId }.groupId,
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
        private const val SAVE_DELAY_MS = 400L

        /** Private tabs live in memory only, so their addresses never reach the state file or a backup of it. */
        fun withoutPrivateTabs(state: PersistedSafariState): PersistedSafariState {
            val normal = state.tabs.filterNot { it.isPrivate }
            val active = normal.firstOrNull { it.id == state.activeTabId }
                ?: normal.lastOrNull { it.groupId == state.activeGroupId }
                ?: normal.lastOrNull()
            return state.copy(tabs = normal, activeTabId = active?.id.orEmpty(), isPrivateMode = false)
        }

        fun defaultFolders(): List<BookmarkFolder> = listOf(
            BookmarkFolder(BookmarkItem.FAVORITES_FOLDER_ID, "Favorites", isSystem = true),
            BookmarkFolder(BookmarkItem.ROOT_FOLDER_ID, "Bookmarks", isSystem = true)
        )

        fun defaultBookmarks(): List<BookmarkItem> = listOfNotNull(
            BookmarkItem(id = "fav_apple", title = "Apple", url = "https://www.apple.com", isFavorite = true).takeUnless { BuildConfig.PLAY },
            BookmarkItem(id = "fav_icloud", title = "iCloud", url = "https://www.icloud.com", isFavorite = true).takeUnless { BuildConfig.PLAY },
            BookmarkItem(id = "fav_google", title = "Google", url = "https://www.google.com", isFavorite = true),
            BookmarkItem(id = "fav_wiki", title = "Wikipedia", url = "https://www.wikipedia.org", isFavorite = true),
            BookmarkItem(id = "fav_yt", title = "YouTube", url = "https://m.youtube.com", isFavorite = true),
            BookmarkItem(id = "fav_github", title = "GitHub", url = "https://github.com", isFavorite = true),
            BookmarkItem(id = "fav_reddit", title = "Reddit", url = "https://www.reddit.com", isFavorite = true),
            BookmarkItem(id = "fav_news", title = "BBC News", url = "https://www.bbc.com/news", isFavorite = true),
            BookmarkItem(id = "bm_verge", title = "The Verge", url = "https://www.theverge.com", folderId = BookmarkItem.ROOT_FOLDER_ID, isFavorite = false),
            BookmarkItem(id = "bm_hn", title = "Hacker News", url = "https://news.ycombinator.com", folderId = BookmarkItem.ROOT_FOLDER_ID, isFavorite = false),
        )

        fun defaultReadingList(): List<ReadingListItem> = if (BuildConfig.PLAY) emptyList() else listOf(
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
