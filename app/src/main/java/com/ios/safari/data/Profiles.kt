package com.ios.safari.data

import kotlinx.serialization.Serializable
import java.util.UUID

/** A profile keeps its own tabs, history, cookies, website data and Start Page favorites. */
@Serializable
data class Profile(
    val id: String = UUID.randomUUID().toString().take(8),
    val name: String,
    val color: Int = 0,
    val favoritesFolderId: String = BookmarkItem.FAVORITES_FOLDER_ID,
    /** Which animal it wears; empty for a profile made before there were pictures. */
    val avatar: String = ""
)

/** What a profile that is not in use has put away. */
@Serializable
data class ProfileData(
    val tabs: List<TabItem> = emptyList(),
    val activeTabId: String = "",
    val tabGroups: List<TabGroup> = listOf(TabGroup(id = TabItem.DEFAULT_GROUP_ID, name = "Tabs", isBuiltIn = true)),
    val activeGroupId: String = TabItem.DEFAULT_GROUP_ID,
    val closedTabs: List<ClosedTabItem> = emptyList(),
    val history: List<HistoryItem> = emptyList(),
    val recentSearches: List<String> = emptyList()
)

/** What the Start Page shows as Favorites: the starred bookmarks, or the folder chosen in Settings. */
fun startFavorites(bookmarks: List<BookmarkItem>, folderId: String): List<BookmarkItem> =
    if (folderId == BookmarkItem.FAVORITES_FOLDER_ID) bookmarks.filter { it.isFavorite }
    else bookmarks.filter { it.folderId == folderId }

/** [bookmarks] with the Favorite [id] moved to place [to] among what [folderId] shows as Favorites. */
fun moveStartFavorite(bookmarks: List<BookmarkItem>, folderId: String, id: String, to: Int): List<BookmarkItem> {
    val favorites = startFavorites(bookmarks, folderId).toMutableList()
    val from = favorites.indexOfFirst { it.id == id }
    if (from < 0) return bookmarks
    val places = favorites.map { it.id }.toSet()
    val moved = favorites.removeAt(from)
    favorites.add(to.coerceIn(0, favorites.size), moved)
    val next = favorites.iterator()
    return bookmarks.map { if (it.id in places) next.next() else it }
}

/** Deletes a folder of one's own and what is in it. Favorites go back to the starred ones if they came from it. */
fun removeBookmarkFolder(state: PersistedSafariState, id: String): PersistedSafariState {
    if (state.bookmarkFolders.none { it.id == id && !it.isSystem }) return state
    val starred = BookmarkItem.FAVORITES_FOLDER_ID
    fun kept(folder: String) = if (folder == id) starred else folder
    return state.copy(
        bookmarkFolders = state.bookmarkFolders.filterNot { it.id == id },
        bookmarks = state.bookmarks.filterNot { it.folderId == id },
        profiles = state.profiles.map { it.copy(favoritesFolderId = kept(it.favoritesFolderId)) },
        settings = state.settings.copy(startFavoritesFolder = kept(state.settings.startFavoritesFolder))
    )
}

object Profiles {
    /** The profile everything already saved belongs to. */
    const val PERSONAL = "personal"

    /** Every profile, Personal first. Empty until the person makes one, as in Safari. */
    fun all(state: PersistedSafariState): List<Profile> =
        if (state.profiles.isEmpty() || state.profiles.any { it.id == PERSONAL }) state.profiles
        else listOf(Profile(id = PERSONAL, name = "Personal")) + state.profiles

    fun active(state: PersistedSafariState): Profile? = all(state).firstOrNull { it.id == state.activeProfileId }

    /** Adds [profile], making Personal from what there is the first time. */
    fun add(state: PersistedSafariState, profile: Profile): PersistedSafariState {
        val existing = all(state).ifEmpty {
            listOf(Profile(id = PERSONAL, name = "Personal", favoritesFolderId = state.settings.startFavoritesFolder))
        }
        return state.copy(profiles = existing + profile)
    }

    /** Puts the current profile's browsing away and brings [id]'s back. Private tabs are no profile's. */
    fun switch(state: PersistedSafariState, id: String): PersistedSafariState {
        val target = all(state).firstOrNull { it.id == id } ?: return state
        if (id == state.activeProfileId) return state
        val privateTabs = state.tabs.filter { it.isPrivate }
        val normal = state.tabs.filterNot { it.isPrivate }
        val leaving = ProfileData(
            tabs = normal,
            activeTabId = normal.firstOrNull { it.id == state.activeTabId }?.id
                ?: normal.lastOrNull { it.groupId == state.activeGroupId }?.id.orEmpty(),
            tabGroups = state.tabGroups,
            activeGroupId = state.activeGroupId,
            closedTabs = state.closedTabs,
            history = state.history,
            recentSearches = state.recentSearches
        )
        val next = state.parkedProfiles[id] ?: ProfileData()
        val group = next.activeGroupId.takeIf { wanted -> next.tabGroups.any { it.id == wanted } } ?: next.tabGroups.first().id
        val tabs = next.tabs.ifEmpty { listOf(TabItem(groupId = group)) }
        val active = tabs.firstOrNull { it.id == next.activeTabId && it.groupId == group }
            ?: tabs.lastOrNull { it.groupId == group }
        val shown = active ?: TabItem(groupId = group)
        return state.copy(
            tabs = (if (active == null) tabs + shown else tabs) + privateTabs,
            activeTabId = shown.id,
            tabGroups = next.tabGroups,
            activeGroupId = group,
            closedTabs = next.closedTabs,
            history = next.history,
            recentSearches = next.recentSearches,
            isPrivateMode = false,
            activeProfileId = id,
            parkedProfiles = state.parkedProfiles - id + (state.activeProfileId to leaving),
            settings = state.settings.copy(startFavoritesFolder = target.favoritesFolderId)
        )
    }

    /** Deletes a profile with all it had. Personal stays, and the last other one takes it away. */
    fun remove(state: PersistedSafariState, id: String): PersistedSafariState {
        if (id == PERSONAL) return state
        val left = if (state.activeProfileId == id) switch(state, PERSONAL) else state
        val profiles = left.profiles.filterNot { it.id == id }
        return left.copy(
            profiles = profiles.takeIf { list -> list.any { it.id != PERSONAL } }.orEmpty(),
            parkedProfiles = left.parkedProfiles - id
        )
    }

    /** The tabs of every profile, so none of their saved history is thrown away as unused. */
    fun allTabIds(state: PersistedSafariState): Set<String> =
        (state.tabs + state.parkedProfiles.values.flatMap { it.tabs }).map { it.id }.toSet()
}
