package com.ios.safari.engine

import com.ios.safari.data.Profile
import com.ios.safari.data.Profiles
import com.ios.safari.data.SafariExchange
import com.ios.safari.util.QuickSearch
import com.ios.safari.data.SearchEngine
import com.ios.safari.data.Backup
import com.ios.safari.data.BackupFile
import android.Manifest
import android.content.Context
import com.ios.safari.widget.WidgetAction
import com.ios.safari.data.VaultContents
import com.ios.safari.data.ContactInfo
import com.ios.safari.data.SavedCard
import com.ios.safari.data.SavedPassword
import com.ios.safari.data.PasswordVault
import com.ios.safari.data.PasswordRules
import com.ios.safari.util.PageSummarizer
import com.ios.safari.util.TabTopicCategorizer
import com.ios.safari.data.UserScript
import android.os.Build
import com.ios.safari.data.PageWatch
import android.net.Uri
import android.os.Handler
import com.ios.safari.data.DownloadRecord
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.view.View
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import com.ios.safari.data.BookmarkFolder
import com.ios.safari.data.BookmarkItem
import com.ios.safari.data.ClosedTabItem
import com.ios.safari.data.ContextMenuTarget
import com.ios.safari.data.DownloadItem
import com.ios.safari.data.HistoryItem
import com.ios.safari.data.JsDialogRequest
import com.ios.safari.data.PersistedSafariState
import com.ios.safari.data.PrivacyRecord
import com.ios.safari.data.ReaderArticle
import com.ios.safari.data.ReadingListItem
import com.ios.safari.data.SafariSettings
import com.ios.safari.data.SafariStore
import com.ios.safari.data.StartPageConfig
import com.ios.safari.data.TabGroup
import com.ios.safari.data.TabItem
import com.ios.safari.util.BrowserUtils
import com.ios.safari.util.SpeechChunker
import java.util.Locale
import java.util.UUID
import java.util.concurrent.Executors

enum class SafariSheet {
    NONE, BOOKMARKS, PAGE_MENU, SHARE, PRIVACY_REPORT, DOWNLOADS,
    SETTINGS, CUSTOMIZE_START, TAB_GROUPS, SSL_INFO, QR_CODE,
    HISTORY_STACK, READER_OPTIONS, CLEAR_HISTORY, ADD_BOOKMARK, EDIT_FAVORITE,
    EXTENSIONS, SUMMARY, CUSTOMIZE_MENU, PASSWORDS, MEDIA
}

class SafariController(
    private val context: Context,
    private val onPickFile: (ValueCallback<Array<Uri>>, Array<String>) -> Unit,
    private val onEnterFullscreen: (View, WebChromeClient.CustomViewCallback) -> Unit,
    private val onExitFullscreen: () -> Unit,
    private val onRequestBiometric: ((Boolean) -> Unit) -> Unit,
    private val onRequestPermissions: (List<String>, (Set<String>) -> Unit) -> Unit,
    private val onSystemShare: (String, String) -> Unit,
    private val onToast: (String) -> Unit
) : SafariWebViewCallbacks {

    private companion object {
        const val RECORD_DELAY_MS = 600L

        // The state handed from an activity being rebuilt to the next. Private tabs are only in memory
        private var carried: PersistedSafariState? = null
    }

    private val store = SafariStore(context)
    val webViewManager = SafariWebViewManager(context, this)
    private val mainHandler = Handler(Looper.getMainLooper())
    private val downloadTracker = DownloadTracker(context)
    private val downloadExecutor = Executors.newSingleThreadExecutor()
    private val downloadPoll = Runnable { pollDownloads() }
    private val downloadListener: () -> Unit = { syncDownloads() }

    var persistedState by mutableStateOf(carried?.also { carried = null } ?: store.load())
        private set

    // UI Transient state
    var showTabOverview by mutableStateOf(false)
    var homeSegment by mutableIntStateOf(0) // 0=Favorites/Start, 1=Bookmarks, 2=Reading List, 3=History
    var isEditingAddress by mutableStateOf(false)
    var addressDraft by mutableStateOf("")
    var activeSheet by mutableStateOf(SafariSheet.NONE)
    var bookmarksInitialSegment by mutableIntStateOf(0)
    var isBarCompacted by mutableStateOf(false)
    var scrollCompactProgress by mutableFloatStateOf(0f)

    // Find on page
    var isFindingOnPage by mutableStateOf(false)
    var findQuery by mutableStateOf("")
    var findActiveMatch by mutableIntStateOf(0)
    var findTotalMatches by mutableIntStateOf(0)

    // Reader mode
    var readerArticle by mutableStateOf<ReaderArticle?>(null)
    var isLoadingReader by mutableStateOf(false)

    // Distraction Control
    var isDistractionMode by mutableStateOf(false)
    var selectedDistractionSelector by mutableStateOf<String?>(null)

    // Text-to-Speech (Listen to Page)
    private var tts: TextToSpeech? = null
    private var ttsReady = false
    private var speechChunks: List<String> = emptyList()
    private var speechIndex = 0
    // Bumped whenever speech starts or stops, so callbacks from earlier speech are ignored
    private var speechSession = 0
    var isSpeaking by mutableStateOf(false)
    var speechRate by mutableFloatStateOf(1.0f)

    // Dialogs & overlays
    private val queuedDialogs = ArrayDeque<JsDialogRequest>()
    private var currentDialog by mutableStateOf<JsDialogRequest?>(null)
    var jsDialog: JsDialogRequest?
        get() = currentDialog
        set(value) {
            currentDialog = value ?: queuedDialogs.removeFirstOrNull()
        }
    var contextMenuTarget by mutableStateOf<ContextMenuTarget?>(null)
    var historyStackIsForward by mutableStateOf(false)
    var isPrivateLocked by mutableStateOf(false)
    var editingBookmark by mutableStateOf<BookmarkItem?>(null)

    // Undo close tab banner
    var lastClosedTab by mutableStateOf<TabItem?>(null)
    var showUndoCloseBanner by mutableStateOf(false)

    // Dynamic website theme color
    var currentSiteThemeColor by mutableStateOf<Color?>(null)

    // Active downloads badge animation
    val recentDownloadCount = mutableIntStateOf(0)

    // Cached favicon lookup for Start Page / lists
    val suggestions = mutableStateListOf<String>()

    init {
        applyAutoClosePolicy()
        // Reader is not open after a restart, so no tab may still say it is
        if (persistedState.tabs.any { it.isReaderMode }) {
            updateState { s -> s.copy(tabs = s.tabs.map { it.copy(isReaderMode = false) }) }
        }
        DownloadHub.attach(context)
        DownloadHub.addListener(downloadListener)
        syncDownloads()
        tidyDownloads(appStarting = true)
        scheduleDownloadPoll(0L)
        webViewManager.pruneHistory(Profiles.allTabIds(persistedState))
        webViewManager.loadPictures(Profiles.allTabIds(persistedState).toList())
        DownloadFolder.tree = settings.downloadFolder
        DownloadNetwork.wifiOnly = settings.downloadWifiOnly
        DownloadNetwork.combine = settings.downloadCombine
        webViewManager.onHistorySwipe = { steps -> if (steps < 0) goBack() else goForward() }
        syncOfflineReading()
        if (BackupManager.afterRestore(context, persistedState)) {
            com.ios.safari.widget.SafariWidgets.refresh(context)
            onToast("Backup restored")
        }
    }

    @get:JvmName("safariSettings")
    val settings: SafariSettings get() = persistedState.settings
    val isPrivateMode: Boolean get() = persistedState.isPrivateMode
    val activeTab: TabItem
        get() = visibleTabs.firstOrNull { it.id == persistedState.activeTabId }
            ?: visibleTabs.firstOrNull()
            ?: persistedState.tabs.first()

    val visibleTabs: List<TabItem>
        get() = if (persistedState.isPrivateMode) {
            persistedState.tabs.filter { it.isPrivate }
        } else {
            persistedState.tabs.filter { !it.isPrivate && it.groupId == persistedState.activeGroupId }
        }

    val allNormalTabs: List<TabItem> get() = persistedState.tabs.filter { !it.isPrivate }
    val allPrivateTabs: List<TabItem> get() = persistedState.tabs.filter { it.isPrivate }

    val activeGroupName: String
        get() = if (persistedState.isPrivateMode) "Private"
        else persistedState.tabGroups.firstOrNull { it.id == persistedState.activeGroupId }?.name ?: "Tabs"

    val totalTrackersBlocked: Int
        get() = persistedState.privacyRecords.size

    val trackersBlockedLast7Days: List<PrivacyRecord>
        get() {
            val cutoff = System.currentTimeMillis() - 7L * 24 * 60 * 60 * 1000
            return persistedState.privacyRecords.filter { it.timestamp >= cutoff }
        }

    /** Keeps everything, private tabs too, for the controller of the activity about to replace this one. */
    fun carryOver() {
        carried = persistedState
    }

    private fun updateState(save: Boolean = true, transform: (PersistedSafariState) -> PersistedSafariState) {
        val wasPrivate = persistedState.isPrivateMode
        val next = transform(persistedState)
        persistedState = next
        // Every route into Private Browsing starts locked; only a successful unlock clears it
        if (!next.isPrivateMode) {
            isPrivateLocked = false
        } else if (!wasPrivate && next.settings.requireBiometricForPrivate) {
            isPrivateLocked = true
        }
        if (save) store.save(next)
    }

    // --- Tab & Navigation Operations ---

    /** Set by the Search widget's microphone; the screen starts listening and clears it. */
    var voiceRequested by mutableStateOf(false)

    /** Closes whatever is over the page, for a link, search or notification arriving from outside. */
    fun dismissOverlays() {
        activeSheet = SafariSheet.NONE
        contextMenuTarget = null
        showTabOverview = false
        isEditingAddress = false
        voiceRequested = false
        if (isFindingOnPage) closeFindOnPage()
    }

    /** Another app's search gets a normal tab of its own, never the page or private tab in use. */
    fun searchFromOutside(query: String) {
        dismissOverlays()
        showBlankTab(private = false)
        openUrlInActiveTab(query)
    }

    fun openFromWidget(action: WidgetAction, url: String?) {
        dismissOverlays()
        when (action) {
            WidgetAction.SEARCH, WidgetAction.VOICE, WidgetAction.NEW_TAB -> {
                showBlankTab(private = false)
                if (action == WidgetAction.SEARCH) {
                    addressDraft = ""
                    isEditingAddress = true
                }
                voiceRequested = action == WidgetAction.VOICE
            }
            WidgetAction.PRIVATE -> {
                if (!isPrivateMode && settings.requireBiometricForPrivate) {
                    onRequestBiometric { success ->
                        if (success) {
                            showBlankTab(private = true)
                            isPrivateLocked = false
                        } else {
                            onToast("Authentication required for Private Browsing")
                        }
                    }
                } else {
                    showBlankTab(private = true)
                }
            }
            WidgetAction.OPEN -> if (url != null && (url.startsWith("http://") || url.startsWith("https://"))) {
                openNewTab(url, isPrivate = false)
            }
            WidgetAction.BOOKMARKS, WidgetAction.READING_LIST -> {
                if (isPrivateMode) switchToPrivateMode(false)
                bookmarksInitialSegment = if (action == WidgetAction.READING_LIST) 1 else 0
                activeSheet = SafariSheet.BOOKMARKS
            }
            WidgetAction.PRIVACY -> activeSheet = SafariSheet.PRIVACY_REPORT
        }
    }

    /** Moves to an empty tab of the wanted kind, reusing the current one if it is already empty. */
    private fun showBlankTab(private: Boolean) {
        if (isPrivateMode != private) performPrivateSwitch(private)
        if (!activeTab.isStartPage) openNewTab(isPrivate = private)
    }

    fun openUrlInActiveTab(rawInput: String) {
        val trimmed = rawInput.trim()
        val resolved = BrowserUtils.resolveInputToUrl(
            rawInput,
            searchEngineFor(isPrivateMode),
            settings.httpsUpgrade
        )
        // Save non-URL search queries to Recent Searches (matching photo-4)
        if (!isPrivateMode && trimmed.isNotEmpty() && !trimmed.startsWith("http") && !trimmed.startsWith("safari://") && trimmed.contains(' ')) {
            updateState { state ->
                val next = (listOf(trimmed) + state.recentSearches.filterNot { it.equals(trimmed, ignoreCase = true) }).take(20)
                state.copy(recentSearches = next)
            }
        } else if (!isPrivateMode && trimmed.isNotEmpty() && !trimmed.contains('.') && !trimmed.startsWith("safari://")) {
            updateState { state ->
                val next = (listOf(trimmed) + state.recentSearches.filterNot { it.equals(trimmed, ignoreCase = true) }).take(20)
                state.copy(recentSearches = next)
            }
        }
        isEditingAddress = false
        isBarCompacted = false
        scrollCompactProgress = 0f
        leavePageTools()

        val tab = activeTab
        if (resolved == TabItem.START_PAGE_URL) {
            updateTab(tab.id) { it.copy(url = "", title = "Start Page", isReaderMode = false, themeColorHex = null) }
            currentSiteThemeColor = null
            return
        }
        val domain = BrowserUtils.formatDisplayDomain(resolved)
        updateTab(tab.id) {
            it.copy(url = resolved, title = domain, lastAccessed = System.currentTimeMillis(), isReaderMode = false)
        }
        val host = BrowserUtils.extractHost(resolved)
        val desktop = getDesktopForHost(host, tab.isDesktopMode)
        webViewManager.loadUrl(tab.id, resolved, tab.isPrivate, desktop)
    }

    fun openNewTab(
        url: String = "",
        isPrivate: Boolean = persistedState.isPrivateMode,
        selectImmediately: Boolean = true,
        groupId: String = if (isPrivate) TabItem.PRIVATE_GROUP_ID else persistedState.activeGroupId,
        // For what only the Start Page can show, whatever new tabs normally open
        startPage: Boolean = false,
        // The tab overview adds the card first and grows the window out of it
        keepOverview: Boolean = false
    ): TabItem {
        val resolvedUrl = when {
            startPage -> ""
            url.isNotBlank() -> url
            settings.newTabOpens == "homepage" ->
                BrowserUtils.resolveInputToUrl(settings.homepageUrl, settings.searchEngine, settings.httpsUpgrade)
                    .takeIf { it != TabItem.START_PAGE_URL }.orEmpty()
            else -> ""
        }
        val newTab = TabItem(
            url = resolvedUrl,
            title = if (resolvedUrl.isBlank()) "Start Page" else BrowserUtils.formatDisplayDomain(resolvedUrl),
            isPrivate = isPrivate,
            groupId = groupId
        )
        if (selectImmediately) leavePageTools()
        updateState { state ->
            val nextTabs = state.tabs + newTab
            state.copy(
                tabs = nextTabs,
                activeTabId = if (selectImmediately) newTab.id else state.activeTabId,
                isPrivateMode = if (selectImmediately) isPrivate else state.isPrivateMode,
                activeGroupId = if (!isPrivate && selectImmediately) groupId else state.activeGroupId
            )
        }
        if (selectImmediately) {
            if (!keepOverview) showTabOverview = false
            isBarCompacted = false
            scrollCompactProgress = 0f
            currentSiteThemeColor = null
            if (resolvedUrl.isNotBlank()) {
                webViewManager.loadUrl(newTab.id, resolvedUrl, isPrivate, newTab.isDesktopMode)
            }
        }
        return newTab
    }

    fun selectTab(tabId: String, keepOverview: Boolean = false) {
        val target = persistedState.tabs.firstOrNull { it.id == tabId } ?: return
        if (!activeTab.isStartPage) {
            webViewManager.captureThumbnail(activeTab.id)
        }
        leavePageTools()
        isBarCompacted = false
        scrollCompactProgress = 0f
        updateState { state ->
            state.copy(
                activeTabId = tabId,
                isPrivateMode = target.isPrivate,
                activeGroupId = if (!target.isPrivate) target.groupId else state.activeGroupId,
                tabs = state.tabs.map { if (it.id == tabId) it.copy(lastAccessed = System.currentTimeMillis()) else it }
            )
        }
        currentSiteThemeColor = BrowserUtils.parseHexColor(target.themeColorHex)
        webViewManager.refreshTopColor(tabId)
        if (!keepOverview) showTabOverview = false
    }

    fun switchAdjacentTab(next: Boolean) {
        val list = visibleTabs
        if (list.isEmpty()) return
        val idx = list.indexOfFirst { it.id == activeTab.id }
        if (next) {
            if (idx in 0 until list.lastIndex) {
                selectTab(list[idx + 1].id)
            } else {
                // Swipe left past the last tab opens a brand new tab (iconic Safari gesture!)
                openNewTab()
            }
        } else {
            if (idx > 0) selectTab(list[idx - 1].id)
        }
    }

    private var lastClosedIndex = 0

    fun closeTab(tabId: String) {
        val target = persistedState.tabs.firstOrNull { it.id == tabId } ?: return
        lastClosedTab = target
        lastClosedIndex = persistedState.tabs.indexOf(target)
        showUndoCloseBanner = true
        val closingActive = tabId == activeTab.id
        if (closingActive) leavePageTools()
        webViewManager.destroyTabWebView(tabId)

        updateState { state ->
            val remaining = state.tabs.filterNot { it.id == tabId }
            val closedHistory = if (!target.isPrivate && !target.isStartPage) {
                (listOf(ClosedTabItem(target.url, target.title)) + state.closedTabs).take(30)
            } else state.closedTabs

            val visibleRemaining = if (state.isPrivateMode) {
                remaining.filter { it.isPrivate }
            } else {
                remaining.filter { !it.isPrivate && it.groupId == state.activeGroupId }
            }

            if (visibleRemaining.isEmpty()) {
                val fresh = TabItem(
                    url = "",
                    title = "Start Page",
                    isPrivate = state.isPrivateMode,
                    groupId = if (state.isPrivateMode) TabItem.PRIVATE_GROUP_ID else state.activeGroupId
                )
                state.copy(
                    tabs = remaining + fresh,
                    activeTabId = fresh.id,
                    closedTabs = closedHistory
                )
            } else {
                val nextActive = if (state.activeTabId == tabId) visibleRemaining.last().id else state.activeTabId
                state.copy(
                    tabs = remaining,
                    activeTabId = nextActive,
                    closedTabs = closedHistory
                )
            }
        }
        if (closingActive) showActiveTint()
    }

    private fun showActiveTint() {
        currentSiteThemeColor = BrowserUtils.parseHexColor(activeTab.themeColorHex)
        // The one kept with the tab may be from before a switch between light and dark
        webViewManager.refreshTopColor(activeTab.id)
    }

    /** Reader, Find on Page and Hide Distracting Items belong to the page being left. */
    private fun leavePageTools() {
        if (isFindingOnPage) closeFindOnPage()
        exitReaderMode()
        exitDistractionControl()
    }

    fun undoCloseTab() {
        val tab = lastClosedTab ?: return
        showUndoCloseBanner = false
        lastClosedTab = null
        leavePageTools()
        updateState { state ->
            // Its group may have been deleted since
            val back = if (tab.isPrivate || state.tabGroups.any { it.id == tab.groupId }) tab
                else tab.copy(groupId = state.activeGroupId)
            val tabs = state.tabs.toMutableList().apply { add(lastClosedIndex.coerceIn(0, size), back) }
            val listed = state.closedTabs.indexOfFirst { !tab.isPrivate && it.url == tab.url && it.title == tab.title }
            state.copy(tabs = tabs, activeTabId = back.id,
                isPrivateMode = back.isPrivate,
                activeGroupId = if (back.isPrivate) state.activeGroupId else back.groupId,
                closedTabs = state.closedTabs.filterIndexed { i, _ -> i != listed }
            )
        }
        if (!tab.isStartPage) {
            webViewManager.loadUrl(tab.id, tab.url, tab.isPrivate, tab.isDesktopMode)
        }
        showActiveTint()
    }

    fun restoreClosedTab(item: ClosedTabItem) {
        updateState { state ->
            state.copy(closedTabs = state.closedTabs.filterNot { it.closedAt == item.closedAt && it.url == item.url })
        }
        openNewTab(item.url, isPrivate = false, selectImmediately = true)
    }

    fun closeAllVisibleTabs() {
        leavePageTools()
        val toClose = visibleTabs.filterNot { it.isPinned }
        toClose.forEach { webViewManager.destroyTabWebView(it.id) }
        val isPriv = isPrivateMode
        updateState { state ->
            val kept = state.tabs.filterNot { t -> toClose.any { it.id == t.id } }
            val fresh = TabItem(
                url = "",
                title = "Start Page",
                isPrivate = isPriv,
                groupId = if (isPriv) TabItem.PRIVATE_GROUP_ID else state.activeGroupId
            )
            val closedEntries = toClose.filter { !it.isPrivate && !it.isStartPage }
                .map { ClosedTabItem(it.url, it.title) }
            state.copy(
                tabs = kept + fresh,
                activeTabId = fresh.id,
                closedTabs = (closedEntries + state.closedTabs).take(30)
            )
        }
        showActiveTint()
        onToast(if (isPriv) "Closed all Private Tabs" else "Closed all tabs")
    }

    fun togglePinTab(tabId: String) {
        updateTab(tabId) { it.copy(isPinned = !it.isPinned) }
    }

    fun duplicateTab(tabId: String) {
        val src = persistedState.tabs.firstOrNull { it.id == tabId } ?: return
        openNewTab(src.url, isPrivate = src.isPrivate, selectImmediately = true, groupId = src.groupId)
    }

    fun sortVisibleTabs(byWebsite: Boolean) {
        updateState { state ->
            val matching = visibleTabs
            val others = state.tabs.filterNot { t -> matching.any { it.id == t.id } }
            val sorted = if (byWebsite) {
                matching.sortedBy { BrowserUtils.formatDisplayDomain(it.url).lowercase() }
            } else {
                matching.sortedBy { it.title.lowercase() }
            }
            state.copy(tabs = others + sorted)
        }
        onToast(if (byWebsite) "Arranged by Website" else "Arranged by Title")
    }

    // --- Tab Groups & Private Mode ---

    // --- Passwords ---

    /** What the card over the toolbar is offering, for one tab and one site. */
    data class PasswordOffer(
        val tabId: String,
        val host: String,
        val saved: List<SavedPassword> = emptyList(),
        val strong: String? = null,
        // Set when the offer is to keep what was just typed
        val username: String? = null,
        val password: String? = null,
        val isUpdate: Boolean = false,
        val contact: ContactInfo? = null,
        val cards: List<SavedCard> = emptyList()
    )

    private val vault = PasswordVault(context)
    var passwordOffer by mutableStateOf<PasswordOffer?>(null)
    var passwords by mutableStateOf<List<SavedPassword>>(emptyList())

    override fun onPasswordMessage(tabId: String, origin: Uri, message: String, isPrivate: Boolean) {
        val host = PasswordRules.site(origin.host.orEmpty())
        if (host.isBlank() || tabId != activeTab.id) return
        val data = runCatching { org.json.JSONObject(message) }.getOrNull() ?: return
        val contents = vault.read() ?: return
        val known = PasswordRules.forHost(contents.passwords, host)
        when (data.optString("type")) {
            "contact" -> if (settings.autofillContact && !isPrivate && !contents.contact.isEmpty) {
                passwordOffer = PasswordOffer(tabId, host, contact = contents.contact)
            }
            "card" -> if (settings.autofillCards && !isPrivate && contents.cards.isNotEmpty()) {
                passwordOffer = PasswordOffer(tabId, host, cards = contents.cards)
            }
            "focus" -> if (settings.autofillPasswords) {
                if (passwordOffer?.password != null) return
                val strong = if (data.optBoolean("fresh") && !isPrivate) PasswordRules.strongPassword() else null
                if (known.isNotEmpty() || strong != null) passwordOffer = PasswordOffer(tabId, host, saved = known, strong = strong)
            }
            "save" -> if (settings.autofillPasswords) {
                val user = data.optString("user")
                val secret = data.optString("password")
                if (isPrivate || secret.isEmpty() || host in contents.neverHosts) return
                val same = known.firstOrNull { it.username == user }
                if (same?.password != secret) {
                    passwordOffer = PasswordOffer(tabId, host, username = user, password = secret, isUpdate = same != null)
                }
            }
        }
    }

    /** Fills only if the tab is still on the site the offer was made for. */
    fun fillPassword(username: String?, password: String) {
        val offer = passwordOffer ?: return
        val web = webViewManager.getExistingWebView(offer.tabId) ?: return
        val now = Uri.parse(web.url.orEmpty())
        if (now.scheme == "https" && PasswordRules.site(now.host.orEmpty()) == offer.host) {
            web.evaluateJavascript(PasswordScripts.fill(username, password), null)
        }
        passwordOffer = null
    }

    fun fillContact(contact: ContactInfo) = fillOffered(PasswordScripts.contactValues(contact))

    /** A card is filled only after the person proves the phone is theirs. */
    fun fillCard(card: SavedCard) = onRequestBiometric { success ->
        if (success) fillOffered(PasswordScripts.cardValues(card))
    }

    private fun fillOffered(values: Map<String, String>) {
        val offer = passwordOffer ?: return
        val web = webViewManager.getExistingWebView(offer.tabId) ?: return
        val now = Uri.parse(web.url.orEmpty())
        if (now.scheme == "https" && PasswordRules.site(now.host.orEmpty()) == offer.host) {
            web.evaluateJavascript(PasswordScripts.fillFields(values), null)
        }
        passwordOffer = null
    }

    var autofillDetails by mutableStateOf(VaultContents())
        private set

    fun loadAutofill() { autofillDetails = vault.read() ?: VaultContents() }

    fun saveContact(contact: ContactInfo) {
        changeVault { it.copy(contact = contact) }
        loadAutofill()
    }

    fun addCard(card: SavedCard) {
        changeVault { it.copy(cards = it.cards.filterNot { c -> c.number == card.number } + card) }
        loadAutofill()
    }

    fun deleteCard(id: String) {
        changeVault { it.copy(cards = it.cards.filterNot { c -> c.id == id }) }
        loadAutofill()
    }

    private fun changeVault(change: (VaultContents) -> VaultContents) {
        val now = vault.read()
        if (now == null || !vault.write(change(now))) {
            onToast("Passwords could not be saved")
            return
        }
        passwords = vault.read()?.passwords.orEmpty()
    }

    fun keepOfferedPassword() {
        val offer = passwordOffer ?: return
        val secret = offer.password ?: return
        changeVault { it.copy(passwords = PasswordRules.save(it.passwords, offer.host, offer.username.orEmpty(), secret)) }
        passwordOffer = null
    }

    fun neverSaveForOffer() {
        val host = passwordOffer?.host ?: return
        changeVault { it.copy(neverHosts = (it.neverHosts + host).distinct()) }
        passwordOffer = null
    }

    fun storePassword(item: SavedPassword) = changeVault { contents ->
        val exists = contents.passwords.any { it.id == item.id }
        contents.copy(passwords = if (exists) contents.passwords.map { if (it.id == item.id) item else it } else contents.passwords + item)
    }

    fun deletePassword(id: String) = changeVault { contents -> contents.copy(passwords = contents.passwords.filterNot { it.id == id }) }

    fun openPasswords() {
        onRequestBiometric { success ->
            if (success) {
                passwords = vault.read()?.passwords.orEmpty()
                activeSheet = SafariSheet.PASSWORDS
            }
        }
    }

    fun switchToPrivateMode(enable: Boolean) {
        if (enable == persistedState.isPrivateMode) return
        if (enable && settings.requireBiometricForPrivate) {
            onRequestBiometric { success ->
                if (success) {
                    performPrivateSwitch(true)
                    isPrivateLocked = false
                } else {
                    onToast("Authentication required for Private Browsing")
                }
            }
        } else {
            performPrivateSwitch(enable)
        }
    }

    private fun performPrivateSwitch(enable: Boolean) {
        if (!activeTab.isStartPage) webViewManager.captureThumbnail(activeTab.id)
        leavePageTools()
        updateState { state ->
            val targetTabs = if (enable) {
                state.tabs.filter { it.isPrivate }
            } else {
                state.tabs.filter { !it.isPrivate && it.groupId == state.activeGroupId }
            }
            if (targetTabs.isEmpty()) {
                val fresh = TabItem(
                    url = "",
                    title = "Start Page",
                    isPrivate = enable,
                    groupId = if (enable) TabItem.PRIVATE_GROUP_ID else state.activeGroupId
                )
                state.copy(tabs = state.tabs + fresh, activeTabId = fresh.id, isPrivateMode = enable)
            } else {
                state.copy(activeTabId = targetTabs.last().id, isPrivateMode = enable)
            }
        }
        currentSiteThemeColor = BrowserUtils.parseHexColor(activeTab.themeColorHex)
    }

    fun unlockPrivateTabs() {
        onRequestBiometric { success ->
            if (success) isPrivateLocked = false
            else onToast("Could not unlock Private Tabs")
        }
    }

    /** Makes a tab group for each topic that two or more of this group's tabs share. */
    fun groupTabsByTopic() {
        val topics = TabTopicCategorizer.groupByTopic(visibleTabs.filter { !it.isStartPage && !it.isPinned && !it.isPrivate })
            .filter { it.key != "General" && it.value.size >= 2 }
        if (topics.isEmpty()) {
            onToast("No two tabs share a topic yet")
            return
        }
        updateState { state ->
            var groups = state.tabGroups
            val moves = HashMap<String, String>()
            topics.forEach { (topic, tabs) ->
                val group = groups.firstOrNull { it.name == topic } ?: TabGroup(name = topic).also { groups = groups + it }
                tabs.forEach { moves[it.id] = group.id }
            }
            val tabs = state.tabs.map { tab -> moves[tab.id]?.let { tab.copy(groupId = it) } ?: tab }
            state.copy(
                tabGroups = groups,
                tabs = tabs,
                activeGroupId = tabs.firstOrNull { it.id == state.activeTabId }?.groupId ?: state.activeGroupId
            )
        }
        onToast("Grouped into " + topics.keys.joinToString())
    }

    // --- Extensions and summaries ---


    fun saveUserScript(script: UserScript) {
        updateState { state ->
            val exists = state.userScripts.any { it.id == script.id }
            state.copy(userScripts = if (exists) state.userScripts.map { if (it.id == script.id) script else it } else state.userScripts + script)
        }
        webViewManager.reload(activeTab.id)
    }

    fun deleteUserScript(id: String) {
        updateState { state -> state.copy(userScripts = state.userScripts.filterNot { it.id == id }) }
        webViewManager.reload(activeTab.id)
    }

    override fun getUserScripts(): List<UserScript> = persistedState.userScripts

    var summaryPoints by mutableStateOf<List<String>?>(null)
        private set

    private var summaryRequest = 0

    fun summarizePage() {
        summaryPoints = null
        activeSheet = SafariSheet.SUMMARY
        val request = ++summaryRequest
        val tabId = activeTab.id
        val url = activeTab.url
        webViewManager.extractReaderArticle(tabId) { article ->
            // Another summary has been asked for since
            if (request != summaryRequest) return@extractReaderArticle
            if (tabId != activeTab.id || !BrowserUtils.isSameAddress(url, activeTab.url)) {
                summaryPoints = emptyList()
                return@extractReaderArticle
            }
            summaryPoints = PageSummarizer.summarize(article?.blocks.orEmpty().filter { it.type == "p" || it.type == "li" }.map { it.text })
        }
    }

    /** "New Tab Group" from the tabs menu takes the current tab with it. */
    fun createGroupWithTab(name: String, tabId: String) {
        leavePageTools()
        val movedId = leavePrivateSession(tabId)
        val group = TabGroup(name = name.trim().ifBlank { "New Group" })
        updateState { state ->
            state.copy(
                tabGroups = state.tabGroups + group,
                tabs = state.tabs.map { if (it.id == movedId) it.copy(groupId = group.id, isPrivate = false) else it },
                activeGroupId = group.id,
                activeTabId = movedId,
                isPrivateMode = false
            )
        }
        showActiveTint()
    }

    fun share(title: String, url: String) = onSystemShare(title, url)

    fun createTabGroup(name: String) {
        val trimmed = name.trim().ifBlank { "New Group" }
        leavePageTools()
        val group = TabGroup(name = trimmed)
        val freshTab = TabItem(url = "", title = "Start Page", isPrivate = false, groupId = group.id)
        updateState { state ->
            state.copy(
                tabGroups = state.tabGroups + group,
                activeGroupId = group.id,
                isPrivateMode = false,
                tabs = state.tabs + freshTab,
                activeTabId = freshTab.id
            )
        }
        showActiveTint()
        onToast("Created \"$trimmed\"")
    }

    fun selectTabGroup(groupId: String) {
        leavePageTools()
        updateState { state ->
            val groupTabs = state.tabs.filter { !it.isPrivate && it.groupId == groupId }
            if (groupTabs.isEmpty()) {
                val fresh = TabItem(url = "", title = "Start Page", isPrivate = false, groupId = groupId)
                state.copy(
                    activeGroupId = groupId,
                    isPrivateMode = false,
                    tabs = state.tabs + fresh,
                    activeTabId = fresh.id
                )
            } else {
                state.copy(
                    activeGroupId = groupId,
                    isPrivateMode = false,
                    activeTabId = groupTabs.last().id
                )
            }
        }
        showActiveTint()
        activeSheet = SafariSheet.NONE
    }

    fun deleteTabGroup(groupId: String) {
        val group = persistedState.tabGroups.firstOrNull { it.id == groupId } ?: return
        if (group.isBuiltIn) return
        leavePageTools()
        persistedState.tabs.filter { it.groupId == groupId }.forEach { webViewManager.destroyTabWebView(it.id) }
        updateState { state ->
            val remainingGroups = state.tabGroups.filterNot { it.id == groupId }
            val remainingTabs = state.tabs.filterNot { it.groupId == groupId }
            val nextGroupId = if (state.activeGroupId == groupId) TabItem.DEFAULT_GROUP_ID else state.activeGroupId
            val visible = remainingTabs.lastOrNull {
                if (state.isPrivateMode) it.isPrivate else !it.isPrivate && it.groupId == nextGroupId
            }
            // The group being returned to may have no tabs left, and there must always be one to show
            val fresh = if (visible != null) null else TabItem(
                url = "", title = "Start Page", isPrivate = state.isPrivateMode,
                groupId = if (state.isPrivateMode) TabItem.PRIVATE_GROUP_ID else nextGroupId
            )
            state.copy(
                tabGroups = remainingGroups,
                tabs = remainingTabs + listOfNotNull(fresh),
                activeGroupId = nextGroupId,
                activeTabId = (visible ?: fresh!!).id
            )
        }
        showActiveTint()
    }

    fun moveTabToGroup(tabId: String, targetGroupId: String) {
        val moved = persistedState.tabs.firstOrNull { it.id == tabId } ?: return
        if (!moved.isPrivate && moved.groupId == targetGroupId) return
        val wasActive = tabId == activeTab.id
        if (wasActive) leavePageTools()
        val movedId = leavePrivateSession(tabId)
        updateTab(movedId) { it.copy(groupId = targetGroupId, isPrivate = false) }
        // Moving the tab on screen goes with it, so the screen never shows a tab from another group
        if (wasActive) selectTab(movedId)
        onToast("Moved tab to group")
    }

    /**
     * A private page's WebView keeps a private session, so a tab leaving Private Browsing is loaded
     * afresh as a normal one. Returns its new id, which also makes the screen build a new WebView.
     */
    private fun leavePrivateSession(tabId: String): String {
        if (persistedState.tabs.none { it.id == tabId && it.isPrivate }) return tabId
        webViewManager.destroyTabWebView(tabId)
        val newId = UUID.randomUUID().toString()
        updateState { state ->
            state.copy(
                tabs = state.tabs.map { if (it.id == tabId) it.copy(id = newId) else it },
                activeTabId = if (state.activeTabId == tabId) newId else state.activeTabId
            )
        }
        return newId
    }

    // --- Back / Forward / Reload ---

    fun goBack() {
        if (readerArticle != null) {
            exitReaderMode()
            return
        }
        val tab = activeTab
        if (tab.isStartPage) return
        if (!webViewManager.goBack(tab.id)) {
            // A tab opened by a link goes back to the page that opened it, as in Safari
            val opener = tab.openerTabId?.takeIf { id -> persistedState.tabs.any { it.id == id } }
            if (opener != null) {
                closeTab(tab.id)
                showUndoCloseBanner = false
                selectTab(opener)
            } else {
                updateTab(tab.id) { it.copy(url = "", title = "Start Page", themeColorHex = null) }
                currentSiteThemeColor = null
            }
        }
    }

    fun jumpHistory(steps: Int) {
        leavePageTools()
        webViewManager.goToHistoryIndex(activeTab.id, steps)
    }

    fun goForward() {
        leavePageTools()
        webViewManager.goForward(activeTab.id)
    }

    fun reloadOrStop() {
        val tab = activeTab
        if (tab.isStartPage) return
        val live = webViewManager.liveStates[tab.id]
        if (live?.isLoading == true) webViewManager.stopLoading(tab.id)
        else webViewManager.reload(tab.id)
    }

    // --- Reader Mode & TTS (Listen to Page) ---

    fun toggleReaderMode() {
        if (readerArticle != null) {
            exitReaderMode()
            return
        }
        val tab = activeTab
        if (tab.isStartPage) return
        isLoadingReader = true
        webViewManager.extractReaderArticle(tab.id) { article ->
            if (tab.id != activeTab.id) return@extractReaderArticle
            isLoadingReader = false
            // The answer is about a page the tab has since left
            if (!BrowserUtils.isSameAddress(tab.url, activeTab.url)) return@extractReaderArticle
            if (article != null && article.blocks.isNotEmpty()) {
                readerArticle = article
                updateTab(tab.id) { it.copy(isReaderMode = true) }
            } else {
                onToast("Reader Unavailable on this page")
            }
        }
    }

    fun exitReaderMode() {
        if (readerArticle != null) readerLeft = activeTab.url
        readerArticle = null
        isLoadingReader = false
        stopSpeaking()
        updateTab(activeTab.id) { it.copy(isReaderMode = false) }
    }

    fun toggleListenToPage() {
        if (isSpeaking) {
            stopSpeaking()
            return
        }
        val currentArticle = readerArticle
        if (currentArticle != null) {
            val fullText = buildString {
                append(currentArticle.title).append(". ")
                currentArticle.blocks.filter { it.text.isNotBlank() }.forEach {
                    append(it.text).append(". ")
                }
            }
            startSpeaking(fullText)
        } else {
            val tabId = activeTab.id
            val url = activeTab.url
            webViewManager.extractReaderArticle(tabId) { extracted ->
                if (tabId != activeTab.id || !BrowserUtils.isSameAddress(url, activeTab.url)) return@extractReaderArticle
                if (extracted != null && extracted.blocks.isNotEmpty()) {
                    readerArticle = extracted
                    updateTab(tabId) { it.copy(isReaderMode = true) }
                    val fullText = buildString {
                        append(extracted.title).append(". ")
                        extracted.blocks.filter { it.text.isNotBlank() }.forEach { append(it.text).append(". ") }
                    }
                    startSpeaking(fullText)
                } else {
                    onToast("No readable text found")
                }
            }
        }
    }

    fun cycleSpeechRate() {
        val rates = listOf(0.75f, 1.0f, 1.25f, 1.5f, 2.0f)
        val idx = rates.indexOfFirst { it >= speechRate - 0.01f }.coerceAtLeast(0)
        speechRate = rates[(idx + 1) % rates.size]
        // The engine fixes the rate when text is queued, so queue the rest again
        if (isSpeaking) speakFrom(speechIndex)
    }

    private fun startSpeaking(text: String) {
        speechChunks = SpeechChunker.split(text)
        if (speechChunks.isEmpty()) return
        speechIndex = 0
        isSpeaking = true
        if (tts != null) {
            if (ttsReady) speakFrom(0)
            return
        }
        tts = TextToSpeech(context) { status ->
            mainHandler.post {
                if (status == TextToSpeech.SUCCESS) {
                    ttsReady = true
                    tts?.language = Locale.getDefault()
                    tts?.setOnUtteranceProgressListener(speechListener)
                    if (isSpeaking) speakFrom(speechIndex)
                } else {
                    tts?.shutdown()
                    tts = null
                    isSpeaking = false
                    onToast("Listen to Page is unavailable")
                }
            }
        }
    }

    private fun speakFrom(index: Int) {
        if (!ttsReady) return
        val engine = tts ?: return
        val session = ++speechSession
        engine.setSpeechRate(speechRate)
        for (i in index..speechChunks.lastIndex) {
            val mode = if (i == index) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            engine.speak(speechChunks[i], mode, null, "$session:$i")
        }
    }

    private val speechListener = object : UtteranceProgressListener() {
        override fun onStart(utteranceId: String?) = onSpeechEvent(utteranceId) { speechIndex = it }

        override fun onDone(utteranceId: String?) = onSpeechEvent(utteranceId) {
            if (it == speechChunks.lastIndex) isSpeaking = false
        }

        @Deprecated("Deprecated in Java")
        override fun onError(utteranceId: String?) = onSpeechEvent(utteranceId) { stopSpeaking() }
    }

    private fun onSpeechEvent(utteranceId: String?, action: (Int) -> Unit) {
        val (session, index) = utteranceId?.split(':')?.mapNotNull { it.toIntOrNull() }
            ?.takeIf { it.size == 2 } ?: return
        mainHandler.post { if (session == speechSession) action(index) }
    }

    fun stopSpeaking() {
        speechSession++
        tts?.stop()
        isSpeaking = false
    }

    // --- Distraction Control (iOS 18) ---

    fun startDistractionControl() {
        if (activeTab.isStartPage) return
        isDistractionMode = true
        selectedDistractionSelector = null
        activeSheet = SafariSheet.NONE
        webViewManager.setDistractionControl(activeTab.id, true)
    }

    fun hideSelectedDistraction() {
        val sel = selectedDistractionSelector ?: return
        val host = BrowserUtils.extractHost(activeTab.url)
        webViewManager.animateHideDistraction(activeTab.id)
        if (host.isNotBlank()) {
            updateState { state ->
                val list = (state.hiddenSelectorsByDomain[host].orEmpty() + sel).distinct()
                state.copy(hiddenSelectorsByDomain = state.hiddenSelectorsByDomain + (host to list))
            }
        }
        selectedDistractionSelector = null
        onToast("Distracting item hidden")
    }

    fun showHiddenItemsOnSite() {
        val host = BrowserUtils.extractHost(activeTab.url)
        if (host.isNotBlank()) {
            updateState { state ->
                state.copy(hiddenSelectorsByDomain = state.hiddenSelectorsByDomain - host)
            }
        }
        webViewManager.clearHiddenDistractions(activeTab.id)
        webViewManager.reload(activeTab.id)
        onToast("Restored hidden items")
    }

    fun exitDistractionControl() {
        if (!isDistractionMode) return
        isDistractionMode = false
        selectedDistractionSelector = null
        webViewManager.setDistractionControl(activeTab.id, false)
    }

    fun hiddenItemCountForCurrentSite(): Int {
        val host = BrowserUtils.extractHost(activeTab.url)
        return persistedState.hiddenSelectorsByDomain[host]?.size ?: 0
    }

    // --- Find on Page ---

    fun startFindOnPage() {
        if (activeTab.isStartPage) return
        isFindingOnPage = true
        findQuery = ""
        findActiveMatch = 0
        findTotalMatches = 0
        activeSheet = SafariSheet.NONE
    }

    fun updateFindQuery(query: String) {
        findQuery = query
        webViewManager.findOnPage(activeTab.id, query)
    }

    fun findNextMatch(forward: Boolean) {
        webViewManager.findNext(activeTab.id, forward)
    }

    fun closeFindOnPage() {
        isFindingOnPage = false
        findQuery = ""
        webViewManager.clearFind(activeTab.id)
    }

    // --- Per-Site Settings (Zoom, Desktop Mode, Translate, Print) ---

    fun adjustCurrentSiteZoom(delta: Int) {
        val host = BrowserUtils.extractHost(activeTab.url)
        val current = if (host.isNotBlank()) getZoomForHost(host) else settings.defaultZoomPercent
        val next = (current + delta).coerceIn(50, 250)
        if (host.isNotBlank()) {
            updateState { state ->
                state.copy(zoomByDomain = state.zoomByDomain + (host to next))
            }
        }
        webViewManager.setZoom(activeTab.id, next)
    }

    fun currentZoomPercent(): Int {
        val host = BrowserUtils.extractHost(activeTab.url)
        return if (host.isNotBlank()) getZoomForHost(host) else settings.defaultZoomPercent
    }

    /** The tab as the menus should describe it, with "All Websites" and per-site choices counted. */
    fun asShown(tab: TabItem): TabItem =
        tab.copy(isDesktopMode = getDesktopForHost(BrowserUtils.extractHost(tab.url), tab.isDesktopMode))

    fun toggleDesktopSite() {
        val tab = activeTab
        if (tab.isStartPage) return
        val host = BrowserUtils.extractHost(tab.url)
        val next = !getDesktopForHost(host, tab.isDesktopMode)
        // The choice is kept for the site; the tab's own flag would carry it to other sites
        updateTab(tab.id) { it.copy(isDesktopMode = host.isBlank() && next) }
        if (host.isNotBlank()) {
            updateState { state ->
                state.copy(desktopByDomain = state.desktopByDomain + (host to next))
            }
        }
        webViewManager.setDesktopMode(tab.id, next)
        onToast(if (next) "Desktop Website Requested" else "Mobile Website Requested")
    }

    fun translateCurrentPage(langCode: String = "en") {
        val tab = activeTab
        if (tab.isStartPage) return
        val url = BrowserUtils.buildTranslateUrl(tab.url, langCode)
        activeSheet = SafariSheet.NONE
        openUrlInActiveTab(url)
    }

    fun printCurrentPage() {
        activeSheet = SafariSheet.NONE
        webViewManager.printCurrentPage(activeTab.id, activeTab.title)
    }

    // --- Bookmarks, Favorites, Reading List, History ---

    fun isUrlBookmarked(url: String): Boolean = persistedState.bookmarks.any { it.url == url }

    fun addOrUpdateBookmark(
        title: String,
        url: String,
        folderId: String = BookmarkItem.FAVORITES_FOLDER_ID,
        isFavorite: Boolean = folderId == BookmarkItem.FAVORITES_FOLDER_ID,
        existingId: String? = null
    ) {
        // A typed "example.com" needs a scheme to open and to get its icon
        @Suppress("NAME_SHADOWING")
        val url = BrowserUtils.withScheme(url)
        updateState { state ->
            val list = if (existingId != null) {
                state.bookmarks.map {
                    if (it.id == existingId) it.copy(title = title, url = url, folderId = folderId, isFavorite = isFavorite) else it
                }
            } else {
                state.bookmarks + BookmarkItem(title = title, url = url, folderId = folderId, isFavorite = isFavorite)
            }
            state.copy(bookmarks = list)
        }
        onToast(if (existingId != null) "Updated Bookmark" else if (isFavorite) "Added to Favorites" else "Added to Bookmarks")
    }

    /** Writes the current page to [file] as a PDF or a web archive. */
    fun exportPage(pdf: Boolean, file: java.io.File, done: (Boolean) -> Unit) =
        webViewManager.exportPage(activeTab.id, pdf, file, done)

    /** Drag to rearrange: puts a favourite at [to] among the favourites. */
    fun moveFavorite(id: String, to: Int) {
        updateState { state ->
            val favorites = state.bookmarks.filter { it.isFavorite }.toMutableList()
            val from = favorites.indexOfFirst { it.id == id }
            if (from < 0) return@updateState state
            val moved = favorites.removeAt(from)
            favorites.add(to.coerceIn(0, favorites.size), moved)
            val next = favorites.iterator()
            state.copy(bookmarks = state.bookmarks.map { if (it.isFavorite) next.next() else it })
        }
    }

    /** Moves a bookmark one place up or down among those in its folder. */
    fun moveBookmark(id: String, by: Int) {
        updateState { state ->
            val moved = state.bookmarks.firstOrNull { it.id == id } ?: return@updateState state
            state.copy(bookmarks = com.ios.safari.util.swapWithin(state.bookmarks, id, by, { it.id }) { it.folderId == moved.folderId })
        }
    }

    fun renameBookmarkFolder(id: String, name: String) {
        if (name.isBlank()) return
        updateState { state ->
            state.copy(bookmarkFolders = state.bookmarkFolders.map { if (it.id == id && !it.isSystem) it.copy(name = name.trim()) else it })
        }
    }

    /** The built-in folders stay first. */
    fun moveBookmarkFolder(id: String, by: Int) {
        updateState { state -> state.copy(bookmarkFolders = com.ios.safari.util.swapWithin(state.bookmarkFolders, id, by, { it.id }) { !it.isSystem }) }
    }

    var renamingFolder by mutableStateOf<com.ios.safari.data.BookmarkFolder?>(null)

    /** Drag to rearrange: the tab takes the place of [targetId]. */
    fun moveTab(id: String, targetId: String) {
        updateState { state -> state.copy(tabs = com.ios.safari.util.moveTo(state.tabs, id, targetId) { it.id }) }
    }

    /** "Add Bookmarks for N Tabs": everything open goes into one new folder. */
    fun bookmarkTabs(tabs: List<TabItem>) {
        val fresh = tabs.filter { !it.isStartPage }.distinctBy { it.url }
        if (fresh.isEmpty()) {
            onToast("No pages to bookmark")
            return
        }
        val day = java.text.SimpleDateFormat("d MMM, HH:mm", java.util.Locale.getDefault()).format(java.util.Date())
        val folder = com.ios.safari.data.BookmarkFolder(name = "Tabs, $day")
        updateState { state ->
            state.copy(
                bookmarkFolders = state.bookmarkFolders + folder,
                bookmarks = state.bookmarks + fresh.map { BookmarkItem(title = it.title, url = it.url, folderId = folder.id, isFavorite = false) }
            )
        }
        onToast("Added ${fresh.size} Bookmarks")
    }

    fun deleteBookmark(id: String) {
        updateState { state -> state.copy(bookmarks = state.bookmarks.filterNot { it.id == id }) }
    }

    /** The folder goes with what is in it, as in Safari. The built-in folders stay. */
    fun deleteBookmarkFolder(id: String) {
        updateState { state ->
            if (state.bookmarkFolders.none { it.id == id && !it.isSystem }) state
            else state.copy(
                bookmarkFolders = state.bookmarkFolders.filterNot { it.id == id },
                bookmarks = state.bookmarks.filterNot { it.folderId == id }
            )
        }
    }

    fun createBookmarkFolder(name: String): String {
        val folder = com.ios.safari.data.BookmarkFolder(name = name)
        updateState { it.copy(bookmarkFolders = it.bookmarkFolders + folder) }
        return folder.id
    }

    fun addToReadingList(title: String = activeTab.title, url: String = activeTab.url) {
        if (url.isBlank() || url == TabItem.START_PAGE_URL) return
        updateState { state ->
            if (state.readingList.any { it.url == url }) state
            else state.copy(
                readingList = listOf(
                    ReadingListItem(
                        title = title.ifBlank { BrowserUtils.formatDisplayDomain(url) },
                        url = url,
                        excerpt = BrowserUtils.formatDisplayDomain(url)
                    )
                ) + state.readingList
            )
        }
        onToast("Added to Reading List")
        syncOfflineReading()
    }

    fun toggleReadingListRead(id: String) {
        updateState { state ->
            state.copy(readingList = state.readingList.map { if (it.id == id) it.copy(isRead = !it.isRead) else it })
        }
    }

    fun deleteReadingListItem(id: String) {
        updateState { state -> state.copy(readingList = state.readingList.filterNot { it.id == id }) }
        syncOfflineReading()
    }

    fun clearHistory(cutoffMillis: Long, clearWebsiteData: Boolean = true) {
        // So that records still waiting are cleared along with the rest
        flushBlockedRecords()
        updateState { state ->
            state.copy(
                history = SafariStore.filterHistoryAfterRemoval(state.history, cutoffMillis),
                privacyRecords = if (cutoffMillis <= 0L) emptyList() else state.privacyRecords.filter { it.timestamp < cutoffMillis },
                closedTabs = if (cutoffMillis <= 0L) emptyList() else state.closedTabs.filter { it.closedAt < cutoffMillis },
                // Searches carry no time, so any clearing removes them all
                recentSearches = emptyList(),
                // Other profiles' history goes too: nobody clearing expects it to be kept somewhere else
                parkedProfiles = state.parkedProfiles.mapValues { (_, data) ->
                    data.copy(
                        history = SafariStore.filterHistoryAfterRemoval(data.history, cutoffMillis),
                        closedTabs = if (cutoffMillis <= 0L) emptyList() else data.closedTabs.filter { it.closedAt < cutoffMillis },
                        recentSearches = emptyList()
                    )
                },
                quickSearchSites = if (cutoffMillis <= 0L) emptyList() else state.quickSearchSites,
                sitePermissions = if (cutoffMillis <= 0L) state.sitePermissions.filterValues { it != "ask" } else state.sitePermissions
            )
        }
        if (clearWebsiteData && cutoffMillis <= 0L) {
            webViewManager.clearAllWebsiteData()
        }
        webViewManager.clearSavedHistory()
        webViewManager.clearSavedIcons()
        webViewManager.clearSavedPictures()
        onToast("History & Data Cleared")
    }

    fun deleteHistoryItem(id: String) {
        updateState { state -> state.copy(history = state.history.filterNot { it.id == id }) }
    }

    fun clearRecentSearches() {
        updateState { state -> state.copy(recentSearches = emptyList()) }
        onToast("Cleared Recent Searches")
    }

    fun deleteDownload(id: String) {
        persistedState.downloads.firstOrNull { it.id == id && it.isActive && it.systemDownloadId >= 0 }
            ?.let { downloadTracker.cancel(it.systemDownloadId) }
        DownloadHub.remove(id)
        updateState { state -> state.copy(downloads = state.downloads.filterNot { it.id == id }) }
    }

    /** Clears finished downloads. Unfinished ones stay so they can still be followed or cancelled. */
    fun clearDownloads() {
        persistedState.downloads.filterNot { it.isActive }.forEach { DownloadHub.forget(it.id) }
        updateState { state -> state.copy(downloads = state.downloads.filter { it.isActive }) }
    }

    /** Drops finished entries from the list by the person's rule. Files stay where they are. */
    fun tidyDownloads(appStarting: Boolean = false) {
        val rule = settings.downloadCleanup
        if (rule == "manual") return
        val dayAgo = System.currentTimeMillis() - 24L * 60 * 60 * 1000
        val kept = persistedState.downloads.filterNot {
            it.status == "completed" && when (rule) {
                "done" -> true
                "exit" -> appStarting
                "day" -> it.createdAt < dayAgo
                else -> false
            }
        }
        if (kept.size != persistedState.downloads.size) {
            val keptIds = kept.mapTo(HashSet()) { it.id }
            persistedState.downloads.filterNot { it.id in keptIds }.forEach { DownloadHub.forget(it.id) }
            updateState { it.copy(downloads = kept) }
        }
    }

    fun showToast(message: String) = onToast(message)

    /** Downloading a video or its sound from a web page. */
    val media by lazy { MediaSession(context) }

    /** Opens the download sheet for the page at [url]. */
    fun openMediaSheet(url: String) {
        media.open(url, isPrivateMode, otherProfile = webProfile() != null)
        activeSheet = SafariSheet.MEDIA
    }

    fun downloadMedia(choice: MediaChoice) {
        val info = media.info ?: return
        val name = MediaFormats.fileName(info.title, choice.key)
        val item = DownloadItem(
            fileName = name,
            url = media.url,
            mimeType = DownloadNames.mimeFor(name, ""),
            sizeBytes = choice.bytes,
            status = "downloading"
        )
        // Listed before it starts, so its first progress has somewhere to go
        onDownloadStarted(item)
        DownloadHub.start(
            context,
            DownloadRecord(
                id = item.id, url = item.url, fileName = name, mimeType = item.mimeType,
                isPrivate = media.isPrivate, media = choice.key
            ).apply { state.ranged = true; state.total = choice.bytes }
        ) { null }
        activeSheet = SafariSheet.NONE
    }

    /** A link someone copied: a file is downloaded as it is, a web page is looked through for video. */
    fun downloadFromClipboard(text: String) {
        val link = MediaPages.firstLink(text)
        if (link == null) {
            showToast("Copy a link first")
            return
        }
        showToast("Checking the link…")
        val private = isPrivateMode
        Thread {
            val type = MediaPages.contentType(link)
            mainHandler.post {
                if (type != null && !type.startsWith("text/html")) {
                    webViewManager.enqueueDownload(url = link, fileName = "", mimeType = type, isPrivate = private)
                } else openMediaSheet(link)
            }
        }.start()
    }

    fun pauseDownload(item: DownloadItem) = DownloadHub.pause(item.id)

    fun resumeDownload(item: DownloadItem) {
        if (!DownloadHub.resume(context, item.id)) retryDownload(item)
    }

    fun retryDownload(item: DownloadItem) {
        // Carries on from the saved part when there is one
        if (item.systemDownloadId < 0 && DownloadHub.resume(context, item.id)) return
        deleteDownload(item.id)
        webViewManager.enqueueDownload(
            url = item.url,
            fileName = item.fileName,
            mimeType = item.mimeType,
            userAgent = BrowserIdentity.userAgent(context),
            contentLength = item.sizeBytes,
            isPrivate = isPrivateMode
        )
    }

    private fun scheduleDownloadPoll(delayMs: Long = 700L) {
        mainHandler.removeCallbacks(downloadPoll)
        if (persistedState.downloads.any { it.isActive }) mainHandler.postDelayed(downloadPoll, delayMs)
    }

    private fun pollDownloads() {
        val ids = persistedState.downloads.filter { it.isActive && it.systemDownloadId >= 0 }.map { it.systemDownloadId }
        if (ids.isEmpty() || downloadExecutor.isShutdown) return
        downloadExecutor.execute {
            val snapshots = downloadTracker.query(ids)
            mainHandler.post {
                if (snapshots != null) applyDownloadSnapshots(ids.toSet(), snapshots)
                scheduleDownloadPoll()
            }
        }
    }

    private fun applyDownloadSnapshots(ids: Set<Long>, snapshots: Map<Long, DownloadSnapshot>) {
        publishDownloads(DownloadTracker.merge(persistedState.downloads, ids, snapshots))
    }

    private fun syncDownloads() {
        publishDownloads(DownloadHub.merge(persistedState.downloads, DownloadHub.snapshot()))
    }

    private fun publishDownloads(after: List<DownloadItem>) {
        val before = persistedState.downloads
        if (after == before) return
        val finished = after.filter { now -> !now.isActive && before.any { it.id == now.id && it.isActive } }
        // Progress is not worth a write, a change of state is
        val moved = after.any { now -> before.any { it.id == now.id && it.status != now.status } }
        updateState(save = moved) { it.copy(downloads = after) }
        if (finished.isNotEmpty()) tidyDownloads()
        finished.filter { it.status != "paused" }.lastOrNull()?.let {
            onToast(if (it.status == "completed") "Downloaded ${it.fileName}" else "Couldn't download ${it.fileName}")
        }
    }

    // --- Notify Me ---

    fun watchHoursFor(url: String): Int? = persistedState.pageWatches.firstOrNull { it.url == url }?.intervalHours

    /** Watches the current page every [hours], or stops watching it when null. */
    fun setPageWatch(hours: Int?) {
        val tab = activeTab
        if (tab.isPrivate || tab.isStartPage) return
        if (hours == null) {
            PageWatcher.cancel(context, tab.url)
            updateState { s -> s.copy(pageWatches = s.pageWatches.filterNot { it.url == tab.url }) }
            onToast("Notify Me turned off")
            return
        }
        val start = {
            val watch = PageWatch(tab.url, tab.title, hours)
            PageWatcher.schedule(context, watch)
            updateState { s -> s.copy(pageWatches = s.pageWatches.filterNot { it.url == watch.url } + watch) }
            onToast("You'll be told when this page changes")
        }
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            onRequestPermissions(listOf(Manifest.permission.POST_NOTIFICATIONS)) { granted ->
                if (granted.isEmpty()) onToast("Allow notifications to use Notify Me") else start()
            }
        } else start()
    }

    // --- Backup & Restore ---

    /** Replaces this phone's data with the backup's and restarts Safari. Returns only if it failed. */
    fun restoreBackup(backup: Backup) {
        val oldWatches = persistedState.pageWatches.map { it.url }
        if (!store.replace(BackupFile.restoredState(backup.data.state, persistedState))) {
            onToast("Couldn't restore: there may not be enough space")
            return
        }
        BackupManager.finishRestore(context, backup, oldWatches)
    }

    /** Asks for the screen lock before saved passwords go into a file. */
    fun confirmIdentity(onResult: (Boolean) -> Unit) = onRequestBiometric(onResult)

    // --- Settings Updates ---

    fun updateSettings(transform: (SafariSettings) -> SafariSettings) {
        // Taking the lock off Private Browsing needs the same proof as getting past it
        if (settings.requireBiometricForPrivate && !transform(settings).requireBiometricForPrivate) {
            onRequestBiometric { success -> if (success) applySettings(transform) }
        } else applySettings(transform)
    }

    private fun applySettings(transform: (SafariSettings) -> SafariSettings) {
        updateState { state -> state.copy(settings = transform(state.settings)) }
        DownloadFolder.tree = settings.downloadFolder
        if (DownloadNetwork.wifiOnly != settings.downloadWifiOnly || DownloadNetwork.combine != settings.downloadCombine) {
            DownloadNetwork.wifiOnly = settings.downloadWifiOnly
            DownloadNetwork.combine = settings.downloadCombine
            DownloadHub.networkChanged()
        }
        webViewManager.applyAllSettings()
        webViewManager.syncShieldScripts()
        if (!activeTab.isStartPage) {
            webViewManager.refreshPageEnhancements(activeTab.id)
        }
    }

    fun updateStartPage(transform: (StartPageConfig) -> StartPageConfig) {
        updateSettings { it.copy(startPage = transform(it.startPage)) }
    }

    fun resetStartPageDefaults() {
        updateSettings { it.copy(startPage = StartPageConfig()) }
        onToast("Start Page reset")
    }

    // --- Ad Blocker Allowlist, Custom Rules & Adaptive Dark Mode (iOS 27.3) ---

    fun isAdBlockPausedForUrl(url: String): Boolean {
        val root = ContentBlocker.extractRootDomain(BrowserUtils.extractHost(url))
        if (root.isBlank()) return false
        return persistedState.allowlistedAdBlockDomains.any { ContentBlocker.extractRootDomain(it) == root }
    }

    fun toggleAdBlockForCurrentSite() {
        val host = BrowserUtils.extractHost(activeTab.url)
        val root = ContentBlocker.extractRootDomain(host)
        if (root.isBlank()) return
        val currentlyPaused = isAdBlockPausedForUrl(activeTab.url)
        updateState { state ->
            val next = if (currentlyPaused) {
                state.allowlistedAdBlockDomains.filterNot { ContentBlocker.extractRootDomain(it) == root }
            } else {
                (state.allowlistedAdBlockDomains + root).distinct()
            }
            state.copy(allowlistedAdBlockDomains = next)
        }
        webViewManager.syncShieldScripts()
        webViewManager.refreshPageEnhancements(activeTab.id)
        webViewManager.reload(activeTab.id)
        onToast(if (currentlyPaused) "Shield on for $root" else "Shield off for $root")
    }

    fun removeAllowlistedDomain(domain: String) {
        updateState { state ->
            state.copy(allowlistedAdBlockDomains = state.allowlistedAdBlockDomains.filterNot { it == domain })
        }
        webViewManager.syncShieldScripts()
        if (!activeTab.isStartPage && ContentBlocker.extractRootDomain(BrowserUtils.extractHost(activeTab.url)) ==
            ContentBlocker.extractRootDomain(domain)
        ) webViewManager.reload(activeTab.id)
    }

    fun addCustomBlockedDomain(domain: String) {
        val clean = domain.trim().lowercase().removePrefix("https://").removePrefix("http://").removePrefix("www.").substringBefore('/')
        if (clean.isBlank() || !clean.contains('.') || clean.any { it.isWhitespace() }) {
            onToast("Enter a site such as ads.example.com")
            return
        }
        updateState { state ->
            state.copy(customBlockedDomains = (state.customBlockedDomains + clean).distinct())
        }
        onToast("Added $clean to blocklist")
    }

    fun removeCustomBlockedDomain(domain: String) {
        updateState { state ->
            state.copy(customBlockedDomains = state.customBlockedDomains.filterNot { it == domain })
        }
    }

    fun toggleAdaptiveDarkForCurrentSite() {
        val host = BrowserUtils.extractHost(activeTab.url)
        val root = ContentBlocker.extractRootDomain(host)
        if (root.isBlank()) return
        if (!isDarkModeEffective()) {
            onToast("Adaptive Dark works when Dark Mode is on")
            return
        }
        // Turning it on for a site also turns the feature back on in Settings
        if (!settings.adaptiveDarkMode) {
            updateState { state ->
                state.copy(
                    settings = state.settings.copy(adaptiveDarkMode = true),
                    adaptiveDarkDisabledDomains = state.adaptiveDarkDisabledDomains.filterNot { ContentBlocker.extractRootDomain(it) == root }
                )
            }
            webViewManager.refreshPageEnhancements(activeTab.id)
            onToast("Adaptive Dark Mode enabled on $root")
            return
        }
        val isDisabled = persistedState.adaptiveDarkDisabledDomains.any { ContentBlocker.extractRootDomain(it) == root }
        updateState { state ->
            val nextList = if (isDisabled) {
                state.adaptiveDarkDisabledDomains.filterNot { ContentBlocker.extractRootDomain(it) == root }
            } else {
                (state.adaptiveDarkDisabledDomains + root).distinct()
            }
            state.copy(adaptiveDarkDisabledDomains = nextList)
        }
        webViewManager.refreshPageEnhancements(activeTab.id)
        onToast(if (isDisabled) "Adaptive Dark Mode enabled on $root" else "Adaptive Dark Mode disabled on $root")
    }

    fun isAdaptiveDarkActiveOnCurrentSite(): Boolean {
        val host = BrowserUtils.extractHost(activeTab.url)
        return isDarkModeEffective() && settings.adaptiveDarkMode && isAdaptiveDarkAllowedForHost(host)
    }

    fun shareCurrentPage() {
        onSystemShare(activeTab.title, activeTab.url)
    }

    private fun updateTab(tabId: String, transform: (TabItem) -> TabItem) {
        updateState { state ->
            state.copy(tabs = state.tabs.map { if (it.id == tabId) transform(it) else it })
        }
    }

    private fun recordHistory(url: String, title: String) {
        if (url.isBlank() || url == TabItem.START_PAGE_URL || url.startsWith("about:")) return
        updateState { state ->
            val existing = state.history.firstOrNull { it.url == url }
            val updated = if (existing != null) {
                listOf(
                    existing.copy(
                        title = title.ifBlank { existing.title },
                        visitCount = existing.visitCount + 1,
                        visitedAt = System.currentTimeMillis()
                    )
                ) + state.history.filterNot { it.id == existing.id }
            } else {
                listOf(HistoryItem(title = title.ifBlank { BrowserUtils.formatDisplayDomain(url) }, url = url)) + state.history
            }
            state.copy(history = updated.take(500))
        }
    }

    private fun applyAutoClosePolicy() {
        val now = System.currentTimeMillis()
        val maxAge = when (settings.closeTabsPolicy) {
            "day" -> 24L * 60 * 60 * 1000
            "week" -> 7L * 24 * 60 * 60 * 1000
            "month" -> 30L * 24 * 60 * 60 * 1000
            else -> return
        }
        val expired = persistedState.tabs.filter { !it.isPinned && !it.isStartPage && now - it.lastAccessed > maxAge }
        if (expired.isEmpty()) return
        expired.forEach { webViewManager.destroyTabWebView(it.id) }
        updateState { state ->
            val kept = state.tabs.filterNot { t -> expired.any { it.id == t.id } }
            val active = kept.firstOrNull { it.id == state.activeTabId }
                ?: kept.lastOrNull { it.groupId == state.activeGroupId }
            val fresh = if (active != null) null else TabItem(url = "", title = "Start Page", groupId = state.activeGroupId)
            state.copy(
                tabs = kept + listOfNotNull(fresh),
                activeTabId = (active ?: fresh!!).id,
                // A private tab leaves no trace, however it is closed
                closedTabs = (expired.filterNot { it.isPrivate }.map { ClosedTabItem(it.url, it.title) } + state.closedTabs).take(30)
            )
        }
    }

    // --- SafariWebViewCallbacks ---

    override fun getSettings(): SafariSettings = settings

    override fun isDarkModeEffective(): Boolean {
        val nightFlags = context.resources.configuration.uiMode and android.content.res.Configuration.UI_MODE_NIGHT_MASK
        val systemDark = nightFlags == android.content.res.Configuration.UI_MODE_NIGHT_YES
        return isPrivateMode || settings.appearanceMode == "dark" || (settings.appearanceMode == "auto" && systemDark)
    }

    override fun getHiddenSelectorsForHost(host: String): List<String> =
        persistedState.hiddenSelectorsByDomain[host].orEmpty()

    override fun getZoomForHost(host: String): Int =
        persistedState.zoomByDomain[host] ?: settings.defaultZoomPercent

    override fun getDesktopForHost(host: String, tabDefault: Boolean): Boolean =
        persistedState.desktopByDomain[host] ?: (tabDefault || settings.defaultDesktopMode)

    override fun getAllowlistedAdBlockDomains(): Set<String> =
        persistedState.allowlistedAdBlockDomains.toSet()

    override fun getCustomBlockedDomains(): Set<String> =
        persistedState.customBlockedDomains.toSet()

    override fun isAdaptiveDarkAllowedForHost(host: String): Boolean {
        val root = ContentBlocker.extractRootDomain(host)
        if (root.isBlank()) return true
        return persistedState.adaptiveDarkDisabledDomains.none { ContentBlocker.extractRootDomain(it) == root }
    }

    override fun onPageUrlChanged(tabId: String, url: String, isPrivate: Boolean) {
        updateTab(tabId) { it.copy(url = url) }
    }

    override fun onPageTitleChanged(tabId: String, title: String, isPrivate: Boolean) {
        updateTab(tabId) { it.copy(title = title) }
    }

    override fun onPageFinished(tabId: String, url: String, title: String, isPrivate: Boolean) {
        updateTab(tabId) { it.copy(url = url, title = title, lastAccessed = System.currentTimeMillis()) }
        if (!isPrivate) {
            recordHistory(url, title)
            if (settings.quickWebsiteSearch) QuickSearch.learn(url)?.let { site ->
                if (persistedState.quickSearchSites.firstOrNull { it.host == site.host } != site) {
                    updateState { it.copy(quickSearchSites = QuickSearch.remember(it.quickSearchSites, site)) }
                }
            }
        }
        if (url != readerLeft && tabId == activeTab.id) readerLeft = ""
        if (tabId == activeTab.id && readerArticle == null && url != readerLeft && readsInReader(BrowserUtils.extractHost(url))) {
            openReaderQuietly()
        }
    }

    // --- Reader for websites ---

    /** The page Reader was closed on, so it is not opened again over the person's choice. */
    private var readerLeft = ""

    fun readsInReader(host: String): Boolean =
        host.isNotBlank() && (persistedState.readerByDomain[host] ?: settings.readerAllSites)

    private fun openReaderQuietly() {
        val tab = activeTab
        if (tab.isStartPage) return
        webViewManager.extractReaderArticle(tab.id) { article ->
            if (tab.id != activeTab.id || readerArticle != null) return@extractReaderArticle
            // A page with a few lines on it is not an article
            if (article != null && article.blocks.sumOf { it.text.length } > 1200) {
                readerArticle = article
                updateTab(tab.id) { it.copy(isReaderMode = true) }
            }
        }
    }

    fun setSiteReader(host: String, on: Boolean?) = updateState {
        it.copy(readerByDomain = if (on == null) it.readerByDomain - host else it.readerByDomain + (host to on))
    }

    // --- Settings for websites ---

    fun forgetSiteZoom(host: String) {
        updateState { it.copy(zoomByDomain = it.zoomByDomain - host) }
        webViewManager.applyAllSettings()
    }

    fun forgetSiteDesktop(host: String) {
        updateState { it.copy(desktopByDomain = it.desktopByDomain - host) }
        webViewManager.applyAllSettings()
    }

    fun forgetSiteDark(domain: String) {
        updateState { it.copy(adaptiveDarkDisabledDomains = it.adaptiveDarkDisabledDomains - domain) }
        if (!activeTab.isStartPage) webViewManager.refreshPageEnhancements(activeTab.id)
    }

    fun removeWatch(url: String) {
        PageWatcher.cancel(context, url)
        updateState { s -> s.copy(pageWatches = s.pageWatches.filterNot { it.url == url }) }
    }

    override fun sitePermission(kind: String, host: String, isPrivate: Boolean): String {
        val saved = persistedState.sitePermissions["$kind|$host"]
        // Listed under the permission in Settings, where an answer can be given for good
        if (saved == null && !isPrivate && host.isNotBlank()) setSitePermission(kind, host, "ask")
        if (saved != null && saved != "ask") return saved
        return when (kind) {
            "camera" -> settings.cameraAccess
            "microphone" -> settings.microphoneAccess
            else -> settings.locationAccess
        }
    }

    fun setSitePermission(kind: String, host: String, value: String) =
        updateState { it.copy(sitePermissions = it.sitePermissions + ("$kind|$host" to value)) }

    fun removeQuickSite(host: String) =
        updateState { it.copy(quickSearchSites = it.quickSearchSites.filterNot { s -> s.host == host }) }

    fun searchEngineFor(private: Boolean): SearchEngine =
        if (private && !settings.searchInPrivate) settings.privateSearchEngine else settings.searchEngine

    fun preload(url: String) {
        if (settings.preloadTopHit && !isPrivateMode && !Vpn.holdsBackgroundTraffic(context)) webViewManager.preload(url)
    }

    var hoveredLink by mutableStateOf<String?>(null)

    override fun onLinkHover(tabId: String, url: String?) {
        if (tabId == activeTab.id) hoveredLink = url
    }

    // --- Offline Reading List ---

    // Waits for the VPN, so no page is fetched ahead of it
    fun syncOfflineReading() = Vpn.whenReady {
        webViewManager.offline.sync(
            persistedState.readingList.map { it.url },
            settings.saveReadingOffline && !Vpn.holdsBackgroundTraffic(context)
        )
    }

    // --- Profiles ---

    override fun webProfile(): String? = persistedState.activeProfileId.takeIf { it != Profiles.PERSONAL }?.let { "safari_p_$it" }

    val supportsProfiles: Boolean get() = webViewManager.supportsProfiles

    fun createProfile(name: String, color: Int, favoritesFolderId: String, avatar: String = "") {
        val profile = Profile(name = name.trim().ifBlank { "Profile" }, color = color, favoritesFolderId = favoritesFolderId, avatar = avatar)
        updateState { Profiles.add(it, profile) }
        switchProfile(profile.id)
    }

    fun updateProfile(profile: Profile) {
        updateState { state ->
            state.copy(
                profiles = state.profiles.map { if (it.id == profile.id) profile else it },
                settings = if (profile.id == state.activeProfileId) state.settings.copy(startFavoritesFolder = profile.favoritesFolderId) else state.settings
            )
        }
    }

    fun switchProfile(id: String) {
        if (id == persistedState.activeProfileId || Profiles.all(persistedState).none { it.id == id }) return
        leavePageTools()
        showUndoCloseBanner = false
        lastClosedTab = null
        passwordOffer = null
        webViewManager.leaveProfile()
        updateState { Profiles.switch(it, id) }
        showActiveTint()
        com.ios.safari.widget.SafariWidgets.refresh(context)
        onToast("Switched to ${Profiles.active(persistedState)?.name}")
    }

    fun deleteProfile(id: String) {
        if (id == Profiles.PERSONAL) return
        if (persistedState.activeProfileId == id) switchProfile(Profiles.PERSONAL)
        updateState { Profiles.remove(it, id) }
        webViewManager.deleteWebProfile("safari_p_$id")
        webViewManager.pruneHistory(Profiles.allTabIds(persistedState))
    }

    // --- Website data ---

    /** The sites the pages in this profile have been to that still keep something on the phone. */
    fun websiteData(done: (List<WebsiteData>) -> Unit) {
        val visited = (persistedState.history.map { it.url } + persistedState.tabs.filterNot { it.isPrivate }.map { it.url })
        webViewManager.websiteData(visited, done)
    }

    fun removeWebsiteData(sites: List<WebsiteData>) = webViewManager.removeWebsiteData(sites)

    // --- Import ---

    /** Adds what an import file held. Returns a line saying what came in. */
    fun importData(data: SafariExchange.Imported): String {
        val before = persistedState
        updateState { SafariExchange.merge(it, data) }
        var passwordCount = 0
        if (data.passwords.isNotEmpty()) changeVault { contents ->
            val merged = data.passwords.fold(contents.passwords) { all, p -> PasswordRules.save(all, p.host, p.username, p.password) }
            passwordCount = merged.size - contents.passwords.size
            contents.copy(passwords = merged)
        }
        syncOfflineReading()
        fun count(n: Int, what: String) = if (n > 0) "$n $what" else null
        return listOfNotNull(
            count(persistedState.bookmarks.size - before.bookmarks.size, "bookmarks"),
            count(persistedState.readingList.size - before.readingList.size, "Reading List pages"),
            count(persistedState.history.size - before.history.size, "history entries"),
            count(passwordCount, "passwords")
        ).joinToString().ifEmpty { "Nothing new" }
    }

    /** The saved passwords, for an export the person has just proved is theirs. */
    fun exportablePasswords(): List<SavedPassword> = vault.read()?.passwords.orEmpty()

    override fun onThemeColorDetected(tabId: String, hexColor: String?) {
        // Sampled again and again while a page scrolls
        if (persistedState.tabs.any { it.id == tabId && it.themeColorHex == hexColor }) return
        updateTab(tabId) { it.copy(themeColorHex = hexColor) }
        if (tabId == activeTab.id) {
            currentSiteThemeColor = BrowserUtils.parseHexColor(hexColor)
        }
    }

    override fun onTrackerBlocked(tabId: String, pageHost: String, trackerHost: String, category: String) {
        if (persistedState.tabs.any { it.id == tabId && it.isPrivate }) return
        // An ad-heavy page blocks hundreds; recording each on its own redraws the whole screen every time
        if (blockedRecords.isEmpty()) mainHandler.postDelayed(recordBlocked, RECORD_DELAY_MS)
        blockedRecords.add(PrivacyRecord(pageHost, trackerHost, category))
    }

    private val blockedRecords = ArrayList<PrivacyRecord>()
    private val recordBlocked = Runnable { flushBlockedRecords() }

    private fun flushBlockedRecords() {
        mainHandler.removeCallbacks(recordBlocked)
        if (blockedRecords.isEmpty()) return
        val added = blockedRecords.toList()
        blockedRecords.clear()
        updateState { state -> state.copy(privacyRecords = (state.privacyRecords + added).takeLast(1200)) }
    }

    private var scrollRun = 0

    override fun onScrollChanged(tabId: String, scrollY: Int, deltaY: Int) {
        if (tabId != activeTab.id || !settings.compactOnScroll || isEditingAddress || isFindingOnPage) return
        // Distance travelled in one direction, so a slow scroll counts as much as a flick
        if (deltaY.toLong() * scrollRun < 0) scrollRun = 0
        scrollRun += deltaY
        val density = context.resources.displayMetrics.density
        if (scrollY <= 12) {
            isBarCompacted = false
            scrollCompactProgress = 0f
        } else if (scrollRun > 40 * density && scrollY > 90) {
            isBarCompacted = true
            scrollCompactProgress = 1f
        } else if (scrollRun < -24 * density) {
            isBarCompacted = false
            scrollCompactProgress = 0f
        }
    }

    override fun onOpenNewTab(url: String, isPrivate: Boolean, selectImmediately: Boolean, openerTabId: String) {
        val tab = openNewTab(url, isPrivate, selectImmediately)
        updateTab(tab.id) { it.copy(openerTabId = openerTabId) }
    }

    override fun onOpenPopup(openerTabId: String, isPrivate: Boolean): String {
        val opener = persistedState.tabs.firstOrNull { it.id == openerTabId }
        val tab = TabItem(
            url = "about:blank",
            title = "",
            isPrivate = isPrivate,
            groupId = opener?.groupId ?: if (isPrivate) TabItem.PRIVATE_GROUP_ID else persistedState.activeGroupId,
            openerTabId = openerTabId
        )
        leavePageTools()
        updateState { it.copy(tabs = it.tabs + tab, activeTabId = tab.id) }
        showTabOverview = false
        isBarCompacted = false
        scrollCompactProgress = 0f
        return tab.id
    }

    override fun onClosePopup(tabId: String, openerTabId: String) {
        closeTab(tabId)
        showUndoCloseBanner = false
        if (persistedState.tabs.any { it.id == openerTabId }) selectTab(openerTabId)
    }

    override fun onShowJsDialog(request: JsDialogRequest) {
        if (currentDialog == null) currentDialog = request else queuedDialogs.addLast(request)
    }

    override fun onShowContextMenu(target: ContextMenuTarget) {
        contextMenuTarget = target
    }

    override fun onDownloadStarted(item: DownloadItem) {
        updateState { state -> state.copy(downloads = listOf(item) + state.downloads) }
        if (item.isActive) {
            recentDownloadCount.intValue += 1
            onToast("Downloading ${item.fileName}")
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                onRequestPermissions(listOf(Manifest.permission.POST_NOTIFICATIONS)) {}
            }
            scheduleDownloadPoll()
        } else if (item.status == "completed") {
            recentDownloadCount.intValue += 1
            onToast("Downloaded ${item.fileName}")
        } else {
            onToast("Couldn't download ${item.fileName}")
        }
    }

    override fun onShowFileChooser(callback: ValueCallback<Array<Uri>>, acceptTypes: Array<String>) {
        onPickFile(callback, acceptTypes)
    }

    override fun onRequestSystemPermissions(permissions: List<String>, onResult: (Set<String>) -> Unit) {
        onRequestPermissions(permissions, onResult)
    }

    override fun onShowFullscreenVideo(view: View, callback: WebChromeClient.CustomViewCallback) {
        onEnterFullscreen(view, callback)
    }

    override fun onHideFullscreenVideo() {
        onExitFullscreen()
    }

    override fun onFindMatchUpdated(activeMatchOrdinal: Int, numberOfMatches: Int, isDone: Boolean) {
        findTotalMatches = numberOfMatches
        findActiveMatch = if (numberOfMatches > 0) activeMatchOrdinal + 1 else 0
    }

    override fun onDistractionSelectorPicked(selector: String) {
        selectedDistractionSelector = selector
    }

    /** Called when the app leaves the screen. */
    /** Tabs left longer than "Close Tabs" allows go when Safari is opened again. */
    fun onAppForeground() = applyAutoClosePolicy()

    fun onAppBackgrounded() {
        // Kept for the next start, when the page will take a moment to come back
        if (!activeTab.isStartPage && !showTabOverview) webViewManager.captureThumbnail(activeTab.id)
        // The page on screen was in use until now, however long ago it loaded
        updateTab(activeTab.id) { it.copy(lastAccessed = System.currentTimeMillis()) }
        if (isPrivateMode && settings.requireBiometricForPrivate) {
            isPrivateLocked = true
            onExitFullscreen()
        }
        webViewManager.saveAllHistory()
        flushBlockedRecords()
        store.flush()
    }

    fun shutdown() {
        stopSpeaking()
        tts?.shutdown()
        mainHandler.removeCallbacks(downloadPoll)
        DownloadHub.removeListener(downloadListener)
        downloadExecutor.shutdown()
        webViewManager.destroyAll()
        flushBlockedRecords()
        store.close()
    }
}
