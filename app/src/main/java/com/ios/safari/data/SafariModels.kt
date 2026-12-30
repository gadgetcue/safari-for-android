package com.ios.safari.data

import kotlinx.serialization.Serializable
import java.util.UUID

@Serializable
enum class SearchEngine(
    val displayName: String,
    val searchUrlTemplate: String,
    val suggestionUrlTemplate: String
) {
    GOOGLE(
        "Google",
        "https://www.google.com/search?q=%s",
        "https://suggestqueries.google.com/complete/search?client=firefox&q=%s"
    ),
    DUCKDUCKGO(
        "DuckDuckGo",
        "https://duckduckgo.com/?q=%s",
        "https://duckduckgo.com/ac/?q=%s&type=list"
    ),
    BING(
        "Bing",
        "https://www.bing.com/search?q=%s",
        "https://api.bing.com/osjson.aspx?query=%s"
    ),
    BRAVE(
        "Brave",
        "https://search.brave.com/search?q=%s",
        "https://search.brave.com/api/suggest?q=%s"
    ),
    YAHOO(
        "Yahoo",
        "https://search.yahoo.com/search?p=%s",
        "https://search.yahoo.com/sugg/gossip/gossip-us-ura/?output=sd1&command=%s"
    ),
    ECOSIA(
        "Ecosia",
        "https://www.ecosia.org/search?q=%s",
        "https://ac.ecosia.org/autocomplete?q=%s&type=list"
    )
}

@Serializable
data class TabGroup(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val isBuiltIn: Boolean = false
)

@Serializable
data class TabItem(
    val id: String = UUID.randomUUID().toString(),
    val url: String = "",
    val title: String = "Start Page",
    val isPrivate: Boolean = false,
    val isPinned: Boolean = false,
    val groupId: String = DEFAULT_GROUP_ID,
    val isDesktopMode: Boolean = false,
    val isReaderMode: Boolean = false,
    val lastAccessed: Long = System.currentTimeMillis(),
    val createdAt: Long = System.currentTimeMillis(),
    val themeColorHex: String? = null,
    /** The tab whose link opened this one; Back returns there once this tab has no earlier page. */
    val openerTabId: String? = null
) {
    val isStartPage: Boolean get() = url.isBlank() || url == START_PAGE_URL
    companion object {
        const val START_PAGE_URL = "safari://start"
        const val DEFAULT_GROUP_ID = "default_tabs"
        const val PRIVATE_GROUP_ID = "private_tabs"
    }
}

@Serializable
data class ClosedTabItem(
    val url: String,
    val title: String,
    val closedAt: Long = System.currentTimeMillis()
)

@Serializable
data class BookmarkItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val folderId: String = FAVORITES_FOLDER_ID,
    val isFavorite: Boolean = false,
    val createdAt: Long = System.currentTimeMillis()
) {
    companion object {
        const val FAVORITES_FOLDER_ID = "favorites"
        const val ROOT_FOLDER_ID = "root"
        /** Folder ids of a tab group's own favorites are this followed by the group's id. */
        const val GROUP_PREFIX = "group:"
    }
}

@Serializable
data class BookmarkFolder(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val isSystem: Boolean = false
)

@Serializable
data class ReadingListItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val excerpt: String = "",
    val isRead: Boolean = false,
    val savedAt: Long = System.currentTimeMillis()
)

@Serializable
data class HistoryItem(
    val id: String = UUID.randomUUID().toString(),
    val title: String,
    val url: String,
    val visitCount: Int = 1,
    val visitedAt: Long = System.currentTimeMillis()
)

@Serializable
data class DownloadItem(
    val id: String = UUID.randomUUID().toString(),
    val fileName: String,
    val url: String,
    val mimeType: String = "application/octet-stream",
    val sizeBytes: Long = 0L,
    val downloadedBytes: Long = 0L,
    val localPath: String = "",
    val systemDownloadId: Long = -1L,
    val status: String = "completed", // downloading, paused, completed, failed
    val createdAt: Long = System.currentTimeMillis(),
    val bytesPerSecond: Long = 0L,
    val mobileBytesPerSecond: Long = 0L,
    /** The server takes byte ranges, so the download can be paused. */
    val resumable: Boolean = false,
    val error: String = ""
) {
    val isActive: Boolean get() = status == "downloading" || status == "paused"
}

@Serializable
data class PrivacyRecord(
    val pageHost: String,
    val trackerHost: String,
    val category: String = "tracker", // "ad", "tracker", "annoyance"
    val timestamp: Long = System.currentTimeMillis()
)

@Serializable
data class StartPageConfig(
    val wallpaperId: String = "ocean",
    val showFavorites: Boolean = true,
    val showSuggestions: Boolean = true,
    val showPrivacyReport: Boolean = true,
    val showReadingList: Boolean = true,
    val showFrequentlyVisited: Boolean = true,
    val showRecentlyClosed: Boolean = true,
    val showRecentlyViewed: Boolean = true,
    /** The tile that opens the download manager. */
    val showDownloads: Boolean = true,
    val sectionOrder: List<String> = SECTIONS,
    // Tab groups taken out of Recently Viewed with "Hide Topic"
    val hiddenTopics: List<String> = emptyList()
) {
    fun orderedSections(): List<String> =
        sectionOrder.filter { it in SECTIONS }.distinct().let { kept -> kept + SECTIONS.filter { it !in kept } }

    companion object {
        val SECTIONS = listOf("favorites", "recentlyViewed", "privacy", "readingList", "suggestions", "recentlyClosed", "downloads")
    }
}

@Serializable
data class SafariSettings(
    /** The first-launch screens have been seen or skipped. */
    val onboardingDone: Boolean = false,
    val searchEngine: SearchEngine = SearchEngine.GOOGLE,
    val searchSuggestions: Boolean = true,
    // iOS 27.3 layouts: "compact" (default!), "bottom", "top", "vertical"
    val tabBarPosition: String = "compact",
    /** The sidebar of tabs in landscape: "hidden", "open" or "narrow". */
    val landscapeSidebar: String = "hidden",
    /** Whether landscape offers that sidebar at all. */
    val landscapeSidebarEnabled: Boolean = true,
    val compactOnScroll: Boolean = true,
    val websiteTinting: Boolean = true,
    val showColorInTabBar: Boolean = true,
    val appearanceMode: String = "auto", // "auto", "light", "dark"
    // iOS 27 Liquid Glass transparency slider: 0.0 (ultra clear) -> 1.0 (frosted/tinted)
    val liquidGlassTint: Float = 0.42f,
    // Manual blur toggle for performance/battery choice
    val glassBlurEnabled: Boolean = true,
    val downloadCleanup: String = "manual",
    // "liquid" refracts the page, "frosted" blurs it heavily
    val glassStyle: String = "liquid",
    // Blur the screen behind every pop-up menu, sheet and alert
    val frostedPopups: Boolean = true,
    // Tab overview > Organise Tabs: show related tabs together under topic headings
    val autoTopics: Boolean = false,
    // iOS 27.3 Adaptive Dark Mode for light-only websites
    val adaptiveDarkMode: Boolean = true,
    val newTabOpens: String = "start", // "start", "blank", "homepage"
    val homepageUrl: String = "https://www.apple.com",
    val blockPopups: Boolean = true,
    // A full screen video that is playing carries on in a small window when you leave the browser
    val autoPictureInPicture: Boolean = true,
    val javaScriptEnabled: Boolean = true,
    val httpsUpgrade: Boolean = true,
    val contentBlockerEnabled: Boolean = true,
    val cosmeticAdBlockEnabled: Boolean = true,
    val blockCookieBanners: Boolean = false,
    val preventCrossSiteTracking: Boolean = true,
    val blockAllCookies: Boolean = false,
    // Accept third-party cookies, for sites that fail sign-in or captchas
    val fixSignIn: Boolean = false,
    val requireBiometricForPrivate: Boolean = false,
    val closeTabsPolicy: String = "manual", // "manual", "day", "week", "month"
    val defaultDesktopMode: Boolean = false,
    val defaultZoomPercent: Int = 100,
    /** The size of the whole app, pages included, against what the phone would draw. */
    val displaySize: Int = 100,
    val readerTheme: String = "white", // "white", "sepia", "gray", "dark"
    val readerFont: String = "serif", // "serif", "sans", "charter", "mono"
    val readerFontSizeSp: Int = 18,
    val startPage: StartPageConfig = StartPageConfig(),
    // Page menu actions kept at the top, set in Customize Menu
    val menuFavourites: List<String> = listOf("find", "zoom", "listen", "notify", "hide"),
    // Search
    val searchInPrivate: Boolean = true,
    val privateSearchEngine: SearchEngine = SearchEngine.DUCKDUCKGO,
    val safariSuggestions: Boolean = true,
    val quickWebsiteSearch: Boolean = true,
    val preloadTopHit: Boolean = true,
    // General
    val startFavoritesFolder: String = BookmarkItem.FAVORITES_FOLDER_ID,
    val showFavoritesBar: Boolean = false,
    val favoritesBarStyle: String = "both", // "both", "icons", "text"
    val favoritesBarPosition: String = "top", // "top", "bottom"
    val showLinksOnHover: Boolean = true,
    /** A folder the person picked for downloads; blank is the phone's Downloads. */
    val downloadFolder: String = "",
    val autofillContact: Boolean = true,
    val autofillPasswords: Boolean = true,
    val autofillCards: Boolean = true,
    // Tabs
    val openTabsInBackground: Boolean = false,
    // Privacy
    val hideIpFromTrackers: Boolean = true,
    val fraudWarning: Boolean = true,
    val insecureWarning: Boolean = true,
    val readerHighlights: Boolean = true,
    // Websites
    val readerAllSites: Boolean = false,
    val cameraAccess: String = "ask", // "ask", "allow", "deny"
    val microphoneAccess: String = "ask",
    val locationAccess: String = "ask",
    val saveReadingOffline: Boolean = false,
    // Downloads
    val downloadWifiOnly: Boolean = false,
    /** Uses mobile data beside Wi-Fi, so it starts off. */
    val downloadCombine: Boolean = false,
    /** The Download button shown over a page that has a video. */
    val showDownloadButton: Boolean = true,
    val showRecentSearches: Boolean = true,
    /** The row of tabs with the phone on its side. */
    val landscapeTabBar: Boolean = true,
    /** Advanced Tracking and Fingerprinting Protection: "off", "private" or "all". */
    val fingerprintProtection: String = "private",
    val globalPrivacyControl: Boolean = false,
    val webInspector: Boolean = false,
    /** Shaking the phone offers to bring back the tab just closed. */
    val shakeToUndo: Boolean = true
)

@Serializable
data class PageWatch(val url: String, val title: String, val intervalHours: Int)

/** A user extension: CSS and JavaScript added to the pages of one site, or all of them. */
@Serializable
data class UserScript(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val match: String = "*",
    val css: String = "",
    val js: String = "",
    val enabled: Boolean = true
) {
    fun appliesTo(host: String): Boolean {
        val site = match.trim().lowercase().removePrefix("*.").removePrefix("www.")
        val at = host.lowercase().removePrefix("www.")
        return site == "*" || at == site || at.endsWith(".$site")
    }

    fun injectionJs(): String = """
        (function() {
            var css = ${org.json.JSONObject.quote(css)};
            if (css) {
                var s = document.createElement('style');
                s.textContent = css;
                (document.head || document.documentElement).appendChild(s);
            }
            try {
                new Function(${org.json.JSONObject.quote(js)})();
            } catch (e) { console.log('Extension failed: ' + e); }
        })();
    """.trimIndent()
}

@Serializable
data class PersistedSafariState(
    val tabs: List<TabItem> = emptyList(),
    val activeTabId: String = "",
    val tabGroups: List<TabGroup> = listOf(
        TabGroup(id = TabItem.DEFAULT_GROUP_ID, name = "Tabs", isBuiltIn = true)
    ),
    val activeGroupId: String = TabItem.DEFAULT_GROUP_ID,
    val isPrivateMode: Boolean = false,
    val closedTabs: List<ClosedTabItem> = emptyList(),
    val bookmarks: List<BookmarkItem> = emptyList(),
    val bookmarkFolders: List<BookmarkFolder> = listOf(
        BookmarkFolder(BookmarkItem.FAVORITES_FOLDER_ID, "Favorites", isSystem = true),
        BookmarkFolder(BookmarkItem.ROOT_FOLDER_ID, "Bookmarks", isSystem = true)
    ),
    val readingList: List<ReadingListItem> = emptyList(),
    val history: List<HistoryItem> = emptyList(),
    val downloads: List<DownloadItem> = emptyList(),
    val privacyRecords: List<PrivacyRecord> = emptyList(),
    val hiddenSelectorsByDomain: Map<String, List<String>> = emptyMap(),
    val zoomByDomain: Map<String, Int> = emptyMap(),
    val desktopByDomain: Map<String, Boolean> = emptyMap(),
    val allowlistedAdBlockDomains: List<String> = emptyList(),
    val customBlockedDomains: List<String> = emptyList(),
    val adaptiveDarkDisabledDomains: List<String> = emptyList(),
    val recentSearches: List<String> = emptyList(),
    val settings: SafariSettings = SafariSettings(),
    val pageWatches: List<PageWatch> = emptyList(),
    val userScripts: List<UserScript> = emptyList(),
    /** Sites that can be searched from the address field, by host. */
    val quickSearchSites: List<QuickSite> = emptyList(),
    val readerByDomain: Map<String, Boolean> = emptyMap(),
    /** "camera|host" and the like, to "ask", "allow" or "deny". */
    val sitePermissions: Map<String, String> = emptyMap(),
    val profiles: List<Profile> = emptyList(),
    val activeProfileId: String = Profiles.PERSONAL,
    val parkedProfiles: Map<String, ProfileData> = emptyMap()
)

/** A website's own search: [template] has %s where the words go. */
@Serializable
data class QuickSite(val host: String, val template: String)

@Serializable
data class ReaderBlock(
    val type: String, // "h1", "h2", "h3", "p", "blockquote", "li", "code", "img"
    val text: String = "",
    val src: String = ""
)

@Serializable
data class ReaderArticle(
    val title: String,
    val byline: String = "",
    val siteName: String = "",
    val heroImage: String = "",
    val readMinutes: Int = 1,
    val blocks: List<ReaderBlock> = emptyList()
)

data class SslDetails(
    val url: String,
    val host: String,
    val isSecure: Boolean,
    val issuedTo: String = "",
    val issuedBy: String = "",
    val validFrom: String = "",
    val validUntil: String = "",
    val trackersBlockedOnPage: Int = 0
)

data class ContextMenuTarget(
    val url: String,
    val imageUrl: String? = null,
    val title: String = "",
    val type: String = "link" // "link", "image", "image_link"
)

data class JsDialogRequest(
    val confirmLabel: String = "OK",
    val type: String, // "alert", "confirm", "prompt"
    val message: String,
    val defaultValue: String = "",
    val onConfirm: (String?) -> Unit,
    val onCancel: () -> Unit
)

data class ClearHistoryRange(
    val id: String,
    val label: String,
    val cutoffMillis: Long
)
