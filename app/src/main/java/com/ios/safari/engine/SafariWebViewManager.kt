package com.ios.safari.engine

import android.webkit.RenderProcessGoneDetail
import android.view.ViewGroup
import android.os.SystemClock
import android.Manifest
import android.annotation.SuppressLint
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.graphics.Canvas
import android.net.Uri
import android.net.http.SslError
import android.os.Build
import android.os.Bundle
import android.os.Environment
import android.os.Handler
import android.os.Looper
import android.os.Message
import android.os.Parcel
import android.print.PrintAttributes
import android.print.PrintManager
import android.view.View
import android.webkit.CookieManager
import android.webkit.DownloadListener
import android.webkit.GeolocationPermissions
import android.webkit.JavascriptInterface
import android.webkit.JsPromptResult
import android.webkit.JsResult
import android.webkit.PermissionRequest
import android.webkit.SslErrorHandler
import android.webkit.URLUtil
import android.webkit.ValueCallback
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.webkit.WebStorage
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.content.ContextCompat
import androidx.webkit.ProfileStore
import androidx.webkit.WebSettingsCompat
import androidx.webkit.WebViewCompat
import androidx.webkit.WebViewFeature
import com.ios.safari.ui.theme.DisplaySize
import com.ios.safari.data.ContextMenuTarget
import com.ios.safari.data.DownloadItem
import com.ios.safari.data.DownloadRecord
import com.ios.safari.data.JsDialogRequest
import com.ios.safari.data.ReaderArticle
import com.ios.safari.data.ReaderBlock
import com.ios.safari.data.SafariSettings
import com.ios.safari.data.SslDetails
import com.ios.safari.util.BrowserUtils
import org.json.JSONObject
import java.io.ByteArrayInputStream
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.Executors

data class TabLiveState(
    val progress: Float = 0f,
    val isLoading: Boolean = false,
    val canGoBack: Boolean = false,
    val canGoForward: Boolean = false,
    val trackersBlocked: Int = 0,
    val backHistory: List<Pair<String, String>> = emptyList(),
    val forwardHistory: List<Pair<String, String>> = emptyList()
)

interface SafariWebViewCallbacks {
    fun getUserScripts(): List<com.ios.safari.data.UserScript> = emptyList()
    fun getSettings(): SafariSettings
    fun isDarkModeEffective(): Boolean
    fun getHiddenSelectorsForHost(host: String): List<String>
    fun getZoomForHost(host: String): Int
    fun getDesktopForHost(host: String, tabDefault: Boolean): Boolean
    fun getAllowlistedAdBlockDomains(): Set<String>
    fun getCustomBlockedDomains(): Set<String>
    fun isAdaptiveDarkAllowedForHost(host: String): Boolean
    fun onPageUrlChanged(tabId: String, url: String, isPrivate: Boolean)
    fun onPageTitleChanged(tabId: String, title: String, isPrivate: Boolean)
    fun onPageFinished(tabId: String, url: String, title: String, isPrivate: Boolean)
    fun onThemeColorDetected(tabId: String, hexColor: String?)
    fun onTrackerBlocked(tabId: String, pageHost: String, trackerHost: String, category: String)
    fun onScrollChanged(tabId: String, scrollY: Int, deltaY: Int)
    fun onOpenNewTab(url: String, isPrivate: Boolean, selectImmediately: Boolean, openerTabId: String)
    /** A tab for a window the page opens itself; returns its id, and nothing is loaded into it here. */
    fun onOpenPopup(openerTabId: String, isPrivate: Boolean): String
    fun onClosePopup(tabId: String, openerTabId: String)
    fun onShowJsDialog(request: JsDialogRequest)
    fun onShowContextMenu(target: ContextMenuTarget)
    fun onDownloadStarted(item: DownloadItem)
    fun onShowFileChooser(callback: ValueCallback<Array<Uri>>, acceptTypes: Array<String>)
    fun onRequestSystemPermissions(permissions: List<String>, onResult: (granted: Set<String>) -> Unit)
    fun onShowFullscreenVideo(view: View, callback: WebChromeClient.CustomViewCallback)
    fun onHideFullscreenVideo()
    fun onFindMatchUpdated(activeMatchOrdinal: Int, numberOfMatches: Int, isDone: Boolean)
    fun onDistractionSelectorPicked(selector: String)
    /** A message from the sign-in watcher. [origin] comes from WebView itself, not from the page. */
    fun onPasswordMessage(tabId: String, origin: Uri, message: String, isPrivate: Boolean) {}
    /** WebView's store for the Safari profile in use, or null for Personal's. */
    fun webProfile(): String? = null
    /** "ask", "allow" or "deny" for "camera", "microphone" or "location" on [host]; records that it asked. */
    fun sitePermission(kind: String, host: String, isPrivate: Boolean): String = "ask"
    /** The pointer is over a link, or has left it. */
    fun onLinkHover(tabId: String, url: String?) {}
}

class SafariWebViewManager(
    private val context: Context,
    private val callbacks: SafariWebViewCallbacks
) {
    private val mainHandler = Handler(Looper.getMainLooper())

    fun clearSavedIcons() = com.ios.safari.data.SiteIcons.clear(context)
    private val webViews = mutableMapOf<String, WebView>()

    /** Whether the tab's page is showing a video of a size worth keeping. */
    fun findVideo(tabId: String, onResult: (Boolean) -> Unit) {
        val view = webViews[tabId] ?: return onResult(false)
        view.evaluateJavascript(MediaPages.HAS_VIDEO_JS) { onResult(it == "true") }
    }

    /** Something is drawn over the page, so it gives its edges back to the system's Back gesture. */
    var pageCovered = false
        set(value) {
            field = value
            webViews.values.forEach { (it as? SafariWebView)?.covered = value }
        }
    private val youTubeShields = HashMap<String, androidx.webkit.ScriptHandler>()
    private val socialShields = HashMap<String, Pair<Set<String>, androidx.webkit.ScriptHandler>>()
    private val spotifyShields = HashMap<String, androidx.webkit.ScriptHandler>()
    private val spotifyScript by lazy { context.assets.open("spotify_shield.js").bufferedReader().use { it.readText() } }
    private val socialScript by lazy { context.assets.open("social_shield.js").bufferedReader().use { it.readText() } }
    private val privateTabIds = mutableSetOf<String>()
    private var privateProfilePrepared = false
    // Read by WebView's network threads as well as the main thread
    private val tabUrls = ConcurrentHashMap<String, String>()
    private val tabTrackerCounts = ConcurrentHashMap<String, Int>()
    private val sslErrors = mutableMapOf<String, Boolean>()
    // WebView remembers "Continue" and does not report the certificate again, so this has to
    private val untrustedHosts = mutableSetOf<String>()
    /** The address each tab is loading or showing as its page, to tell a bad page certificate from a bad image's. */
    private val mainFrameUrls = ConcurrentHashMap<String, String>()

    /** Counts the times a tab's page had to be rebuilt, so the screen puts the new one on show. */
    val rendererRestarts = mutableStateMapOf<String, Int>()
    private val lastRendererLoss = HashMap<String, Long>()
    private val crashLooping = HashSet<String>()

    /** True once for a tab whose page keeps taking the renderer down, so it is not loaded straight back. */
    fun takeCrashLoop(tabId: String): Boolean = crashLooping.remove(tabId)

    /**
     * The process drawing pages crashed, or Android took it back for memory. Its WebViews are dead and
     * the app is closed with them unless each one is dropped here. The tab loads again when it is shown.
     */
    private fun dropDeadWebView(tabId: String, view: WebView) {
        val current = webViews[tabId] === view
        if (current) {
            // Before the view goes, as leaving full screen answers back to it
            callbacks.onHideFullscreenVideo()
            webViews.remove(tabId)
        }
        (view.parent as? ViewGroup)?.removeView(view)
        view.destroy()
        if (!current) return
        popupOpeners.remove(tabId)
        youTubeShields.remove(tabId)
        socialShields.remove(tabId)
        spotifyShields.remove(tabId)
        tabTrackerCounts.remove(tabId)
        sslErrors.remove(tabId)
        liveStates.remove(tabId)
        val now = SystemClock.elapsedRealtime()
        val before = lastRendererLoss.put(tabId, now)
        if (before != null && now - before < CRASH_LOOP_MS) crashLooping.add(tabId)
        rendererRestarts[tabId] = (rendererRestarts[tabId] ?: 0) + 1
    }

    val liveStates = mutableStateMapOf<String, TabLiveState>()
    val thumbnails = mutableStateMapOf<String, Bitmap>()
    /** Start Pages as last seen, with whether that was in the dark. */
    val startShots = mutableStateMapOf<String, Pair<Boolean, Bitmap>>()
    /** Tabs whose page has been drawn since its view was made; until then its picture stands in. */
    val painted = mutableStateMapOf<String, Boolean>()
    private var closingApp = false

    /** Brings back the pictures of the tabs that were open last time. */
    fun loadPictures(tabIds: List<String>) = com.ios.safari.data.TabPictures.load(context, tabIds) { id, picture ->
        mainHandler.post { thumbnails.putIfAbsent(id, picture) }
    }

    fun clearSavedPictures() = com.ios.safari.data.TabPictures.clear(context)
    /** Pictures of pages a tab has been on, shown while swiping back or forward to them. */
    private val pageShots = HashMap<String, LinkedHashMap<String, Bitmap>>()
    /** The UI's way of going back and forward, which also closes what belongs to the page being left. */
    var onHistorySwipe: (steps: Int) -> Unit = {}
    val faviconsByTab = mutableStateMapOf<String, Bitmap>()
    val faviconsByHost = mutableStateMapOf<String, Bitmap>()

    init {
        com.ios.safari.data.SiteIcons.load(context) { host, icon -> mainHandler.post { faviconsByHost.putIfAbsent(host, icon) } }
    }
    val scrollPositions = mutableStateMapOf<String, Int>()

    companion object {
        private const val PRIVATE_PROFILE = "safari_private"
        private const val CRASH_LOOP_MS = 30_000L
    }

    fun getOrCreateWebView(tabId: String, isPrivate: Boolean, desktopMode: Boolean): WebView {
        // Settings are not re-applied here: changing the browser name restarts a page that is still loading,
        // which brought the previous site back over a new search. applyAllSettings() handles real changes.
        webViews[tabId]?.let { return it }
        painted.remove(tabId)
        val wv = createWebView(tabId, isPrivate, desktopMode)
        webViews[tabId] = wv
        return wv
    }

    /** Windows opened by pages, mapped to the tab that opened each. */
    private val popupOpeners = HashMap<String, String>()

    fun getExistingWebView(tabId: String): WebView? = webViews[tabId]

    // --- Pages with their own bottom bar ---

    /**
     * Tabs whose page has a bar along the bottom, and the site it was found on. Those pages end above
     * the toolbars; all others run full screen beneath them. It holds for as long as the tab stays on
     * the site, so a bar that hides while scrolling cannot keep resizing the page.
     */
    private val bottomBarSites = mutableStateMapOf<String, String>()

    /** The part of the view's height the toolbars cover, set by the screen. */
    var barsShare = 0f

    fun hasBottomBar(tabId: String): Boolean = tabId in bottomBarSites

    private val bottomBarColors = mutableStateMapOf<String, String>()

    /** The colour of the page's own bottom bar, carried on beneath it. */
    fun bottomBarColor(tabId: String): String? = bottomBarColors[tabId]

    private fun liftBars(tabId: String, view: WebView, onResult: (Boolean) -> Unit = {}) {
        view.evaluateJavascript(BottomBarScripts.liftBars(barLiftDp, viewWidthDp)) { result ->
            val color = result?.trim('"').orEmpty()
            val found = color.startsWith("rgb")
            if (found && webViews[tabId] === view) bottomBarColors[tabId] = color
            onResult(found)
        }
    }

    private var barLiftDp = 0f
    private var viewWidthDp = 360

    /**
     * How far a site's bottom bar has to rise to clear the toolbar as it is now: the difference
     * between the expanded and the shrunk toolbar, or nothing once it has shrunk.
     */
    fun setBarLift(tabId: String, dp: Float, widthDp: Int) {
        barLiftDp = dp
        viewWidthDp = widthDp.coerceAtLeast(1)
        val view = webViews[tabId] ?: return
        if (tabId in bottomBarSites) liftBars(tabId, view)
    }

    private fun checkBottomBar(tabId: String, view: WebView) {
        // Asked again later, because app-like sites build their bars after loading
        for (delay in longArrayOf(0L, 900L, 2500L)) mainHandler.postDelayed({
            if (webViews[tabId] !== view || view.height == 0) return@postDelayed
            val host = BrowserUtils.extractHost(view.url.orEmpty())
            if (host.isBlank()) return@postDelayed
            liftBars(tabId, view) { barFound ->
                if (webViews[tabId] !== view || BrowserUtils.extractHost(view.url.orEmpty()) != host) return@liftBars
                if (barFound) bottomBarSites[tabId] = host
                val found = tabId in bottomBarSites
                view.evaluateJavascript(BottomBarScripts.endSpace(if (found) 0f else barsShare), null)
            }
        }, delay)
    }

    private fun forgetBottomBarOnNewSite(tabId: String, url: String) {
        val site = bottomBarSites[tabId] ?: return
        if (BrowserUtils.extractHost(url) != site) bottomBarSites.remove(tabId)
    }

    // --- Back/forward history kept across restarts ---

    private val historyDir get() = File(context.noBackupFilesDir, "tabstate")
    private val diskWriter = Executors.newSingleThreadExecutor()

    fun saveHistory(tabId: String) {
        val wv = webViews[tabId] ?: return
        if (tabId in privateTabIds || tabId in popupOpeners) return
        val state = Bundle()
        if (wv.saveState(state) == null) return
        val parcel = Parcel.obtain()
        val bytes = try {
            parcel.writeBundle(state)
            parcel.marshall()
        } finally {
            parcel.recycle()
        }
        val dir = historyDir
        diskWriter.execute {
            runCatching {
                dir.mkdirs()
                File(dir, tabId).writeBytes(bytes)
            }
        }
    }

    fun saveAllHistory() = webViews.keys.toList().forEach { saveHistory(it) }

    /** Gives a new WebView the pages its tab had before. Returns the page it is on, or null if none. */
    fun restoreHistory(webView: WebView, tabId: String, url: String, desktopMode: Boolean): String? {
        if (tabId in privateTabIds) return null
        val bytes = runCatching { File(historyDir, tabId).readBytes() }.getOrNull() ?: return null
        val parcel = Parcel.obtain()
        return try {
            parcel.unmarshall(bytes, 0, bytes.size)
            parcel.setDataPosition(0)
            val state = parcel.readBundle(javaClass.classLoader) ?: return null
            tabUrls[tabId] = url
            applyHostOverrides(webView, url, desktopMode)
            // Read from the list: the view itself may not report an address until the page commits
            webView.restoreState(state)?.currentItem?.url
        } catch (_: Exception) {
            null
        } finally {
            parcel.recycle()
        }
    }

    /** Drops saved history of tabs that no longer exist. */
    fun pruneHistory(openTabIds: Set<String>) {
        val dir = historyDir
        diskWriter.execute { dir.listFiles()?.filter { it.name !in openTabIds }?.forEach { it.delete() } }
    }

    /** For Clear History. */
    fun clearSavedHistory() {
        webViews.values.forEach { it.clearHistory() }
        liveStates.keys.toList().forEach { id ->
            updateLiveState(id) { it.copy(canGoBack = false, canGoForward = false, backHistory = emptyList(), forwardHistory = emptyList()) }
        }
        val dir = historyDir
        diskWriter.execute { dir.deleteRecursively() }
    }

    /** Changing the name restarts whatever is loading, so that is stopped first. */
    private fun changeUserAgent(webView: WebView, desktop: Boolean) {
        if (!namedOtherwise(webView, desktop)) return
        webView.stopLoading()
        BrowserIdentity.apply(context, webView.settings, desktop)
    }

    private fun namedOtherwise(webView: WebView, desktop: Boolean) =
        webView.settings.userAgentString != BrowserIdentity.userAgent(context, desktop)

    private val hasPrivateProfile: Boolean
        get() = WebViewFeature.isFeatureSupported(WebViewFeature.MULTI_PROFILE)

    /** Gives a private WebView its own cookies, storage and cache. Must run before the WebView is used. */
    private fun usePrivateProfile(webView: WebView) {
        if (!hasPrivateProfile) return
        if (!privateProfilePrepared) {
            privateProfilePrepared = true
            try {
                // Left behind if the app was killed with private tabs open
                ProfileStore.getInstance().deleteProfile(PRIVATE_PROFILE)
            } catch (_: IllegalStateException) {
                wipePrivateProfile()
            }
        }
        WebViewCompat.setProfile(webView, PRIVATE_PROFILE)
    }

    private fun wipePrivateProfile() {
        if (!hasPrivateProfile) return
        val profile = ProfileStore.getInstance().getProfile(PRIVATE_PROFILE) ?: return
        profile.cookieManager.removeAllCookies(null)
        profile.webStorage.deleteAllData()
        profile.geolocationPermissions.clearAll()
    }

    private fun cookieManagerFor(isPrivate: Boolean): CookieManager {
        val profile = when {
            !hasPrivateProfile -> null
            isPrivate -> ProfileStore.getInstance().getProfile(PRIVATE_PROFILE)
            else -> callbacks.webProfile()?.let { ProfileStore.getInstance().getOrCreateProfile(it) }
        }
        return profile?.cookieManager ?: CookieManager.getInstance()
    }

    private fun webStorage(): WebStorage = callbacks.webProfile()?.takeIf { hasPrivateProfile }
        ?.let { ProfileStore.getInstance().getOrCreateProfile(it).webStorage } ?: WebStorage.getInstance()

    /** Android lists stored data by origin but not cookies, so [visited] says which sites to ask about. */
    fun websiteData(visited: List<String>, done: (List<WebsiteData>) -> Unit) {
        val cookies = cookieManagerFor(false)
        val withCookies = visited.asSequence().filter { it.startsWith("http") }
            .map { BrowserUtils.extractHost(it) }.filter { it.isNotBlank() }.distinct()
            .mapNotNull { host -> cookies.getCookie("https://$host")?.takeIf { it.isNotBlank() }?.let { host to it.split(';').size } }
            .toMap()
        webStorage().getOrigins { origins ->
            val stored = origins.orEmpty().values.filterIsInstance<WebStorage.Origin>()
                .groupBy({ BrowserUtils.extractHost(it.origin) }, { it })
            done((withCookies.keys + stored.keys).filter { it.isNotBlank() }.sorted().map { host ->
                WebsiteData(host, withCookies[host] ?: 0, stored[host].orEmpty().sumOf { it.usage }, stored[host].orEmpty().map { it.origin })
            })
        }
    }

    fun removeWebsiteData(sites: List<WebsiteData>) {
        val cookies = cookieManagerFor(false)
        val storage = webStorage()
        sites.forEach { site ->
            val address = "https://${site.host}"
            val labels = site.host.split('.')
            // A cookie goes only when named with the domain it was set for, so each parent is tried
            val domains = listOf("") + (0 until (labels.size - 1).coerceAtLeast(0)).map { "; Domain=." + labels.drop(it).joinToString(".") }
            cookies.getCookie(address)?.split(';')?.forEach { pair ->
                val name = pair.substringBefore('=').trim()
                domains.forEach { cookies.setCookie(address, "$name=; Max-Age=0; Path=/; Secure$it") }
            }
            site.origins.forEach { storage.deleteOrigin(it) }
        }
        cookies.flush()
    }

    // --- Tracking and fingerprinting ---

    private val privacyScripts = mutableMapOf<String, Pair<String, androidx.webkit.ScriptHandler>>()

    private fun privacyScript(isPrivate: Boolean): String {
        val settings = callbacks.getSettings()
        val protect = settings.fingerprintProtection == "all" || (isPrivate && settings.fingerprintProtection == "private")
        return (if (settings.globalPrivacyControl) ShieldScripts.GPC_JS else "") +
            (if (protect) ShieldScripts.FINGERPRINT_JS else "")
    }

    private fun syncPrivacyScript(tabId: String, webView: WebView) {
        if (!androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.DOCUMENT_START_SCRIPT)) return
        val wanted = privacyScript(tabId in privateTabIds)
        if (privacyScripts[tabId]?.first.orEmpty() == wanted) return
        privacyScripts.remove(tabId)?.second?.remove()
        if (wanted.isNotEmpty()) {
            privacyScripts[tabId] = wanted to androidx.webkit.WebViewCompat.addDocumentStartJavaScript(webView, wanted, setOf("*"))
        }
    }

    private fun privacyHeaders(): Map<String, String> =
        if (callbacks.getSettings().globalPrivacyControl) mapOf("Sec-GPC" to "1") else emptyMap()

    /** Whether this phone's WebView can keep profiles' cookies and website data apart. */
    val supportsProfiles: Boolean get() = hasPrivateProfile

    /** Closes the pages of the profile being left; each loads again when its tab is next shown. */
    fun leaveProfile() {
        saveAllHistory()
        webViews.keys.toList().filterNot { it in privateTabIds }.forEach { destroyTabWebView(it) }
        preloader?.destroy()
        preloader = null
        preloaded = ""
    }

    fun deleteWebProfile(name: String) {
        if (!hasPrivateProfile) return
        try {
            ProfileStore.getInstance().deleteProfile(name)
        } catch (_: IllegalStateException) {
            // Still loaded in this run, so it is emptied instead
            ProfileStore.getInstance().getProfile(name)?.let(::wipe)
        }
    }

    private fun wipe(profile: androidx.webkit.Profile) {
        profile.cookieManager.removeAllCookies(null)
        profile.webStorage.deleteAllData()
        profile.geolocationPermissions.clearAll()
    }

    // --- Offline Reading List ---

    val offline = OfflineReading(context) { request, page -> blocked(request, page) }
    /** The saved copies that have been shown, and the address each was saved from. */
    private val savedCopies = ConcurrentHashMap<String, String>()

    private fun isOnline(): Boolean {
        val network = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? android.net.ConnectivityManager ?: return true
        val capabilities = network.getNetworkCapabilities(network.activeNetwork) ?: return false
        return capabilities.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
    }

    /** The address a page stands for: a saved copy answers to the page it was taken from. */
    private fun shownAddress(url: String): String = savedCopies[url] ?: url

    private fun showSavedCopy(tabId: String, webView: WebView, url: String): Boolean {
        if (tabId in privateTabIds || isOnline() || !offline.has(url)) return false
        val copy = Uri.fromFile(offline.file(url)).toString()
        savedCopies[copy] = url
        // Web pages can never move to a file: address themselves, so this opens nothing to them
        webView.settings.allowFileAccess = true
        webView.loadUrl(copy)
        return true
    }

    /** Loads [url] the way every address is loaded: from its saved copy offline, after asking if not secure. */
    fun load(tabId: String, webView: WebView, url: String) {
        if (showSavedCopy(tabId, webView, url)) return
        if (warnsAbout(url)) askBeforeInsecure(tabId, webView, url) else webView.loadUrl(url, privacyHeaders())
    }

    /** True while the person has not yet said whether to open a page that is not secure. */
    fun isAsking(tabId: String) = tabId in asking

    /** Whether the blocker stops this part of the page at [pageUrl]; for pages loaded out of sight. */
    private fun blocked(request: WebResourceRequest, pageUrl: String): Boolean {
        val settings = callbacks.getSettings()
        return !request.isForMainFrame && ContentBlocker.inspectRequest(
            requestUrl = request.url.toString(),
            pageHost = BrowserUtils.extractHost(pageUrl),
            blockAds = settings.contentBlockerEnabled,
            preventCrossSite = settings.preventCrossSiteTracking || settings.hideIpFromTrackers,
            blockCookieBanners = settings.blockCookieBanners,
            allowlistedDomains = callbacks.getAllowlistedAdBlockDomains(),
            customBlockedDomains = callbacks.getCustomBlockedDomains(),
            accept = request.requestHeaders?.get("Accept").orEmpty()
        ) != null
    }

    // --- Not Secure Connection Warning ---

    private val allowedInsecure = HashSet<String>()

    private fun warnsAbout(url: String): Boolean = callbacks.getSettings().insecureWarning &&
        url.startsWith("http://", ignoreCase = true) && !BrowserUtils.isLocalAddress(url.substring(7)) &&
        BrowserUtils.extractHost(url) !in allowedInsecure

    private val asking = HashSet<String>()

    private fun askBeforeInsecure(tabId: String, webView: WebView, url: String) {
        if (!asking.add(tabId)) return
        val host = BrowserUtils.extractHost(url)
        callbacks.onShowJsDialog(
            JsDialogRequest(
                type = "confirm",
                confirmLabel = "Continue",
                message = "Not Secure\n\"$host\" does not use an encrypted connection. What you send it can be read by others.",
                onConfirm = {
                    asking.remove(tabId)
                    allowedInsecure.add(host)
                    if (webViews[tabId] === webView) webView.loadUrl(url)
                },
                onCancel = { asking.remove(tabId) }
            )
        )
    }

    // --- Preload Top Hit ---

    private var preloader: WebView? = null
    private var preloaded = ""
    private val stopPreload = Runnable {
        preloader?.destroy()
        preloader = null
    }

    /** Fetches the likely next page into the cache, without running anything on it. */
    fun preload(url: String) {
        if (url == preloaded || !url.startsWith("https://")) return
        preloaded = url
        mainHandler.removeCallbacks(stopPreload)
        stopPreload.run()
        val web = runCatching { WebView(context) }.getOrNull() ?: return
        callbacks.webProfile()?.takeIf { hasPrivateProfile }?.let { WebViewCompat.setProfile(web, it) }
        web.settings.javaScriptEnabled = false
        web.settings.blockNetworkImage = true
        BrowserIdentity.apply(context, web.settings, callbacks.getSettings().defaultDesktopMode)
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? =
                if (request != null && blocked(request, url)) {
                    WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))
                } else null
        }
        preloader = web
        web.loadUrl(url)
        mainHandler.postDelayed(stopPreload, 10_000)
    }

    /** A live look at a held link. It keeps the tab's profile and blockers, and the caller destroys it. */
    fun previewWebView(url: String, isPrivate: Boolean, onProgress: (Int) -> Unit): WebView? {
        val web = runCatching { WebView(context) }.getOrNull() ?: return null
        if (isPrivate) usePrivateProfile(web)
        else if (hasPrivateProfile) callbacks.webProfile()?.let { WebViewCompat.setProfile(web, it) }
        applySettingsToWebView(web, isPrivate, callbacks.getSettings().defaultDesktopMode)
        web.settings.mediaPlaybackRequiresUserGesture = true
        web.isVerticalScrollBarEnabled = false
        web.webViewClient = object : WebViewClient() {
            override fun shouldInterceptRequest(view: WebView?, request: WebResourceRequest?): WebResourceResponse? =
                if (request != null && blocked(request, url)) {
                    WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))
                } else null
        }
        web.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) = onProgress(newProgress)
        }
        web.loadUrl(url)
        return web
    }

    private fun isAllowlisted(host: String): Boolean = callbacks.getAllowlistedAdBlockDomains().any {
        ContentBlocker.extractRootDomain(it) == ContentBlocker.extractRootDomain(host)
    }

    /** The YouTube ad script has to run before the site's own, so it is added or removed ahead of a load. */
    private fun syncYouTubeShield(tabId: String, webView: WebView) {
        if (!androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.DOCUMENT_START_SCRIPT)) return
        val wanted = callbacks.getSettings().contentBlockerEnabled && !isAllowlisted("youtube.com")
        val added = youTubeShields[tabId]
        if (wanted && added == null) {
            youTubeShields[tabId] = androidx.webkit.WebViewCompat.addDocumentStartJavaScript(
                webView, ShieldScripts.YOUTUBE_JS, setOf("https://youtube.com", "https://*.youtube.com")
            )
        } else if (!wanted && added != null) {
            added.remove()
            youTubeShields.remove(tabId)
        }
    }

    /** Keeps the social ad script on every social site whose shield is on. */
    private fun syncSocialShield(tabId: String, webView: WebView) {
        if (!androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.DOCUMENT_START_SCRIPT)) return
        val wanted = if (callbacks.getSettings().contentBlockerEnabled) ShieldScripts.socialOrigins(::isAllowlisted) else emptySet()
        val added = socialShields[tabId]
        if (added?.first.orEmpty() == wanted) return
        added?.second?.remove()
        if (wanted.isEmpty()) {
            socialShields.remove(tabId)
        } else {
            socialShields[tabId] = wanted to androidx.webkit.WebViewCompat.addDocumentStartJavaScript(webView, socialScript, wanted)
        }
    }

    private fun syncSpotifyShield(tabId: String, webView: WebView) {
        if (!androidx.webkit.WebViewFeature.isFeatureSupported(androidx.webkit.WebViewFeature.DOCUMENT_START_SCRIPT)) return
        val wanted = callbacks.getSettings().contentBlockerEnabled && !isAllowlisted("spotify.com")
        val added = spotifyShields[tabId]
        if (wanted && added == null) {
            spotifyShields[tabId] = androidx.webkit.WebViewCompat.addDocumentStartJavaScript(
                webView, spotifyScript, ShieldScripts.SPOTIFY_ORIGINS
            )
        } else if (!wanted && added != null) {
            added.remove()
            spotifyShields.remove(tabId)
        }
    }

    /** Applies a change to the blocker's settings or the per-website shield list to every open tab. */
    fun syncShieldScripts() = webViews.forEach { (tabId, webView) ->
        syncYouTubeShield(tabId, webView)
        syncSocialShield(tabId, webView)
        syncSpotifyShield(tabId, webView)
        syncPrivacyScript(tabId, webView)
    }

    @SuppressLint("SetJavaScriptEnabled")
    private fun createWebView(tabId: String, isPrivate: Boolean, desktopMode: Boolean): WebView {
        ContentBlocker.load(context)
        applyWebTheme()
        if (callbacks.getSettings().webInspector) WebView.setWebContentsDebuggingEnabled(true)
        val webView = SafariWebView(context)
        webView.isPrivate = isPrivate
        if (isPrivate) {
            privateTabIds += tabId
            usePrivateProfile(webView)
        } else if (hasPrivateProfile) {
            callbacks.webProfile()?.let { WebViewCompat.setProfile(webView, it) }
        }
        webView.listen()
        webView.history.picture = { steps ->
            // The page being left is pictured too, for the way back to it
            keepPageShot(tabId, webView, webView.url)
            val list = webView.copyBackForwardList()
            val at = list.currentIndex + steps
            if (at in 0 until list.size) pageShots[tabId]?.get(list.getItemAtIndex(at).url) else null
        }
        webView.history.turn = { steps -> onHistorySwipe(steps) }
        (webView as? SafariWebView)?.covered = pageCovered
        // Opaque theme-matched background prevents Chromium buffer-swap flashing
        webView.setBackgroundColor(if (callbacks.isDarkModeEffective()) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
        webView.isVerticalScrollBarEnabled = false // drawn by WebScrollIndicator
        webView.isHorizontalScrollBarEnabled = false
        webView.overScrollMode = View.OVER_SCROLL_ALWAYS

        applySettingsToWebView(webView, isPrivate, desktopMode)
        syncPrivacyScript(tabId, webView)
        // The page renders into its own layer, so the glass can draw it again as a finished picture.
        // Without this, sampling a WebView flashes the whole page blank (seen on a OnePlus 7T).
        webView.setLayerType(View.LAYER_TYPE_HARDWARE, null)

        if (WebViewFeature.isFeatureSupported(WebViewFeature.WEB_MESSAGE_LISTENER) &&
            WebViewFeature.isFeatureSupported(WebViewFeature.DOCUMENT_START_SCRIPT)
        ) {
            WebViewCompat.addWebMessageListener(webView, "safariPasswords", setOf("*")) { _, message, origin, isMainFrame, _ ->
                val data = message.data
                if (isMainFrame && origin.scheme == "https" && data != null) {
                    callbacks.onPasswordMessage(tabId, origin, data, isPrivate)
                }
            }
            WebViewCompat.addDocumentStartJavaScript(webView, PasswordScripts.WATCH_JS, setOf("*"))
            WebViewCompat.addDocumentStartJavaScript(webView, LocalDownload.NAME_WATCH_JS, setOf("*"))
        }

        webView.addJavascriptInterface(object {
            @JavascriptInterface
            fun saveBlob(token: String, dataUrl: String, pageName: String) {
                mainHandler.post {
                    val (url, name) = pendingBlobs.remove(token) ?: return@post
                    val chosen = if (pageName.isBlank()) name else DownloadNames.sanitize(pageName)
                    saveLocalDownload(url, chosen, LocalDownload.parseDataUrl(dataUrl))
                }
            }

            /** The page sends the classes and ids it uses and gets back the CSS that hides ads among them. */
            @JavascriptInterface
            fun hideRulesFor(names: String): String {
                val host = BrowserUtils.extractHost(tabUrls[tabId].orEmpty())
                if (!callbacks.getSettings().contentBlockerEnabled || isAllowlisted(host)) return ""
                return ContentBlocker.adFilters?.genericMatches(host, names.split(' ').toSet())
                    .orEmpty().joinToString("") { "$it{display:none!important}" }
            }

            @JavascriptInterface
            fun onDistractionSelected(selector: String) {
                mainHandler.post {
                    if (selector.isNotBlank()) {
                        callbacks.onDistractionSelectorPicked(selector)
                    }
                }
            }
        }, "SafariBridge")

        webView.setOnScrollChangeListener { _, _, scrollY, _, oldScrollY ->
            scrollPositions[tabId] = scrollY
            callbacks.onScrollChanged(tabId, scrollY, scrollY - oldScrollY)
            // A header can stick, hide or change as the page moves
            if (topColorPending.add(tabId)) sampleTopColor(tabId, webView, 150L)
        }

        // A mouse or trackpad resting on a link says where it goes
        var hovered: String? = null
        webView.setOnHoverListener { view, event ->
            val hit = if (event.actionMasked == android.view.MotionEvent.ACTION_HOVER_EXIT ||
                !callbacks.getSettings().showLinksOnHover
            ) null else (view as WebView).hitTestResult
            val link = hit?.takeIf {
                it.type == WebView.HitTestResult.SRC_ANCHOR_TYPE || it.type == WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE
            }?.extra
            if (link != hovered) {
                hovered = link
                callbacks.onLinkHover(tabId, link)
            }
            false
        }

        webView.setFindListener { activeOrdinal, count, isDone ->
            callbacks.onFindMatchUpdated(activeOrdinal, count, isDone)
        }

        webView.setOnLongClickListener { view ->
            val hit = (view as? WebView)?.hitTestResult ?: return@setOnLongClickListener false
            when (hit.type) {
                WebView.HitTestResult.SRC_ANCHOR_TYPE -> {
                    val url = hit.extra ?: return@setOnLongClickListener false
                    callbacks.onShowContextMenu(ContextMenuTarget(url = url, type = "link"))
                    true
                }
                WebView.HitTestResult.IMAGE_TYPE -> {
                    val img = hit.extra ?: return@setOnLongClickListener false
                    callbacks.onShowContextMenu(ContextMenuTarget(url = img, imageUrl = img, type = "image"))
                    true
                }
                WebView.HitTestResult.SRC_IMAGE_ANCHOR_TYPE -> {
                    val msg = mainHandler.obtainMessage()
                    view.requestFocusNodeHref(msg)
                    val href = msg.data?.getString("url") ?: hit.extra ?: ""
                    val src = msg.data?.getString("src") ?: hit.extra
                    if (href.isNotBlank() || !src.isNullOrBlank()) {
                        callbacks.onShowContextMenu(
                            ContextMenuTarget(url = href.ifBlank { src ?: "" }, imageUrl = src, type = "image_link")
                        )
                        true
                    } else false
                }
                else -> false
            }
        }

        webView.setDownloadListener(DownloadListener { url, userAgent, contentDisposition, mimeType, contentLength ->
            val fileName = DownloadNames.resolve(url, contentDisposition.orEmpty(), mimeType.orEmpty())
            when {
                url.startsWith("data:") -> saveLocalDownload(url, fileName, LocalDownload.parseDataUrl(url))
                url.startsWith("blob:") -> {
                    // Only the script injected here knows the token, so a page can't write files on its own
                    val token = java.util.UUID.randomUUID().toString()
                    pendingBlobs[token] = url to fileName
                    webView.evaluateJavascript(LocalDownload.blobReaderJs(url, token), null)
                }
                else -> enqueueDownload(url, fileName, mimeType ?: "application/octet-stream", userAgent, contentLength, isPrivate, contentDisposition.orEmpty())
            }
        })

        webView.webViewClient = object : WebViewClient() {
            private var failed: String? = null

            override fun onReceivedError(view: WebView?, request: WebResourceRequest?, error: android.webkit.WebResourceError?) {
                if (request?.isForMainFrame == true) failed = request.url.toString()
            }

            override fun onRenderProcessGone(view: WebView?, detail: RenderProcessGoneDetail?): Boolean {
                view?.let { dropDeadWebView(tabId, it) }
                return true
            }

            override fun shouldInterceptRequest(
                view: WebView?,
                request: WebResourceRequest?
            ): WebResourceResponse? {
                val reqUrl = request?.url?.toString() ?: return null
                if (request.isForMainFrame) mainFrameUrls[tabId] = reqUrl
                val settings = callbacks.getSettings()
                val customBlocks = callbacks.getCustomBlockedDomains()
                if (!request.isForMainFrame && (settings.contentBlockerEnabled || settings.preventCrossSiteTracking || settings.hideIpFromTrackers || settings.blockCookieBanners || customBlocks.isNotEmpty())) {
                    val currentPageUrl = tabUrls[tabId].orEmpty()
                    val pageHost = BrowserUtils.extractHost(currentPageUrl)
                    val decision = ContentBlocker.inspectRequest(
                        requestUrl = reqUrl,
                        pageHost = pageHost,
                        blockAds = settings.contentBlockerEnabled,
                        // Known trackers are never asked for anything, so never see this phone's address
                        preventCrossSite = settings.preventCrossSiteTracking || settings.hideIpFromTrackers,
                        blockCookieBanners = settings.blockCookieBanners,
                        allowlistedDomains = callbacks.getAllowlistedAdBlockDomains(),
                        customBlockedDomains = customBlocks,
                        accept = request.requestHeaders?.get("Accept").orEmpty()
                    )
                    if (decision != null) {
                        val nextCount = (tabTrackerCounts[tabId] ?: 0) + 1
                        tabTrackerCounts[tabId] = nextCount
                        mainHandler.post {
                            updateLiveState(tabId) { it.copy(trackersBlocked = nextCount) }
                            callbacks.onTrackerBlocked(tabId, pageHost.ifBlank { "unknown" }, decision.matchedDomain, decision.category)
                        }
                        return WebResourceResponse("text/plain", "UTF-8", ByteArrayInputStream(ByteArray(0)))
                    }
                }
                return super.shouldInterceptRequest(view, request)
            }

            override fun shouldOverrideUrlLoading(
                view: WebView?,
                request: WebResourceRequest?
            ): Boolean {
                val uri = request?.url ?: return false
                val scheme = uri.scheme?.lowercase() ?: return false
                // A redirect is only reported here, not to shouldInterceptRequest
                if (request.isForMainFrame) mainFrameUrls[tabId] = uri.toString()
                if (scheme == "http" || scheme == "https" || scheme == "about" || scheme == "data" || scheme == "blob") {
                    if (tabId !in popupOpeners && scheme.startsWith("http") && request.isForMainFrame && view != null && request.method == "GET" &&
                        callbacks.getSettings().preventCrossSiteTracking && !isAllowlisted(BrowserUtils.extractHost(uri.toString()))
                    ) {
                        val clean = ShieldScripts.clean(uri.toString())
                        if (clean != uri.toString()) {
                            view.loadUrl(clean)
                            return true
                        }
                    }
                    if (scheme == "http" && request.isForMainFrame && view != null && request.method == "GET" &&
                        warnsAbout(uri.toString())
                    ) {
                        askBeforeInsecure(tabId, view, uri.toString())
                        return true
                    }
                    if (tabId !in popupOpeners && scheme.startsWith("http") && request.isForMainFrame && view != null) {
                        val host = BrowserUtils.extractHost(uri.toString())
                        val desktop = callbacks.getDesktopForHost(host, desktopMode)
                        if (namedOtherwise(view, desktop)) {
                            // Changing the name alone would keep the old one for this request
                            changeUserAgent(view, desktop)
                            view.loadUrl(uri.toString())
                            return true
                        }
                    }
                    return false
                }
                if (scheme == "intent") {
                    return try {
                        val intent = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME)
                        val fallback = intent.getStringExtra("browser_fallback_url")
                        intent.addCategory(Intent.CATEGORY_BROWSABLE)
                        intent.component = null
                        intent.selector = null
                        intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        // Asking first whether an app can open it says no for most apps on Android 11 and later
                        try {
                            context.startActivity(intent)
                        } catch (_: ActivityNotFoundException) {
                            if (fallback?.startsWith("http") == true) view?.loadUrl(fallback)
                        }
                        true
                    } catch (_: Exception) {
                        true
                    }
                }
                return try {
                    val intent = Intent(Intent.ACTION_VIEW, uri).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    context.startActivity(intent)
                    true
                } catch (_: Exception) {
                    true
                }
            }

            override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                val safeUrl = shownAddress(url.orEmpty())
                // The old page is still on screen at this point
                tabUrls[tabId]?.takeIf { it != safeUrl }?.let { if (view != null) keepPageShot(tabId, view, it) }
                tabUrls[tabId] = safeUrl
                mainFrameUrls[tabId] = safeUrl
                forgetBottomBarOnNewSite(tabId, safeUrl)
                tabTrackerCounts[tabId] = 0
                sslErrors[tabId] = false
                updateLiveState(tabId) {
                    it.copy(
                        isLoading = true,
                        progress = 0.08f,
                        trackersBlocked = 0,
                        canGoBack = view?.canGoBack() ?: false,
                        canGoForward = view?.canGoForward() ?: false
                    )
                }
                callbacks.onPageUrlChanged(tabId, safeUrl, isPrivate)
                if (tabId !in popupOpeners) applyHostOverrides(view, safeUrl, desktopMode)
            }

            // Sites that change page without loading one only report it here
            override fun doUpdateVisitedHistory(view: WebView?, address: String?, isReload: Boolean) {
                view ?: return
                val url = address?.let { shownAddress(it) }
                syncHistoryStacks(tabId, view)
                updateLiveState(tabId) { it.copy(canGoBack = view.canGoBack(), canGoForward = view.canGoForward()) }
                if (!url.isNullOrBlank() && url != "about:blank") {
                    tabUrls[tabId] = url
                    callbacks.onPageUrlChanged(tabId, url, isPrivate)
                    checkBottomBar(tabId, view)
                    sampleTopColor(tabId, view, 600L)
                }
                saveHistory(tabId)
            }

            // Darkening starts with the first paint: a slow page can take long to finish
            override fun onPageCommitVisible(view: WebView?, url: String?) {
                view?.let {
                    applyAdaptiveDark(it, BrowserUtils.extractHost(url.orEmpty()))
                    sampleTopColor(tabId, it, 100L)
                    it.postVisualStateCallback(0L, object : WebView.VisualStateCallback() {
                        override fun onComplete(requestId: Long) { painted[tabId] = true }
                    })
                }
            }

            override fun onPageFinished(view: WebView?, url: String?) {
                val safeUrl = shownAddress(url ?: view?.url.orEmpty())
                if (safeUrl == failed) {
                    view?.evaluateJavascript(SafariScripts.buildErrorPageJs(safeUrl), null)
                    failed = null
                }
                val title = view?.title?.takeIf { it.isNotBlank() } ?: BrowserUtils.formatDisplayDomain(safeUrl)
                tabUrls[tabId] = safeUrl
                syncHistoryStacks(tabId, view)
                updateLiveState(tabId) {
                    it.copy(
                        isLoading = false,
                        progress = 1f,
                        canGoBack = view?.canGoBack() ?: false,
                        canGoForward = view?.canGoForward() ?: false
                    )
                }
                (view as? SafariWebView)?.pull?.loadFinished()
                callbacks.onPageFinished(tabId, safeUrl, title, isPrivate)
                saveHistory(tabId)
                view?.let { checkBottomBar(tabId, it) }

                val host = BrowserUtils.extractHost(safeUrl)
                val settings = callbacks.getSettings()
                val allowlisted = callbacks.getAllowlistedAdBlockDomains().any {
                    ContentBlocker.extractRootDomain(it) == ContentBlocker.extractRootDomain(host)
                }

                // The person's own extensions, on real web pages only
                if (safeUrl.startsWith("http")) {
                    callbacks.getUserScripts().filter { it.enabled && it.appliesTo(host) }
                        .forEach { view?.evaluateJavascript(it.injectionJs(), null) }
                }

                // Inject Cosmetic Ad & Cookie Banner Blocker CSS
                if (!allowlisted && settings.contentBlockerEnabled && settings.cosmeticAdBlockEnabled) {
                    view?.evaluateJavascript(SafariScripts.buildCosmeticAdBlockJs(settings.blockCookieBanners), null)
                    ContentBlocker.adFilters?.let { filters ->
                        view?.evaluateJavascript(SafariScripts.buildFilterListJs(filters.pageSelectors(host)), null)
                    }
                } else {
                    view?.evaluateJavascript(SafariScripts.REMOVE_COSMETIC_ADBLOCK_JS, null)
                }

                view?.let { applyAdaptiveDark(it, host) }

                // The status bar takes the page's colour; pages built by script paint theirs late
                view?.let { web -> longArrayOf(0L, 800L, 2500L).forEach { sampleTopColor(tabId, web, it) } }

                // Re-apply hidden distraction CSS rules for this host
                val selectors = callbacks.getHiddenSelectorsForHost(host)
                if (selectors.isNotEmpty()) {
                    view?.evaluateJavascript(SafariScripts.buildApplyHiddenSelectorsJs(selectors), null)
                }

                // Capture thumbnail + zero-flash overscanned Liquid Glass blur snapshot
                mainHandler.postDelayed({
                    painted[tabId] = true
                    captureThumbnail(tabId)
                }, 120L)
            }

            override fun onReceivedHttpAuthRequest(view: WebView?, handler: android.webkit.HttpAuthHandler, host: String, realm: String?) {
                val page = android.net.Uri.parse(tabUrls[tabId].orEmpty())
                callbacks.onShowJsDialog(
                    JsDialogRequest(
                        type = "signin",
                        // Only the page's own https address vouches for the connection
                        message = com.ios.safari.ui.components.signInMessage(host, page.scheme == "https" && page.host == host),
                        onConfirm = { value ->
                            val parts = value.orEmpty().split("\n", limit = 2)
                            handler.proceed(parts[0], parts.getOrElse(1) { "" })
                        },
                        onCancel = { handler.cancel() }
                    )
                )
            }

            override fun onReceivedSslError(
                view: WebView?,
                handler: SslErrorHandler?,
                error: SslError?
            ) {
                // Something inside the page with a bad certificate is just left out, as Safari does.
                // Only the page itself is worth asking about.
                val main = mainFrameUrls[tabId]
                if (main != null && !BrowserUtils.isSameAddress(error?.url.orEmpty(), main)) {
                    handler?.cancel()
                    return
                }
                sslErrors[tabId] = true
                val host = BrowserUtils.extractHost(error?.url.orEmpty())
                callbacks.onShowJsDialog(
                    JsDialogRequest(
                        type = "confirm",
                        confirmLabel = "Continue",
                        message = "This connection is not private.\nThe certificate for $host may not be valid. Do you want to continue anyway?",
                        onConfirm = {
                            untrustedHosts.add(host)
                            handler?.proceed()
                        },
                        onCancel = { handler?.cancel() }
                    )
                )
            }
        }

        syncYouTubeShield(tabId, webView)
        syncSocialShield(tabId, webView)
        syncSpotifyShield(tabId, webView)

        webView.webChromeClient = object : WebChromeClient() {
            override fun onProgressChanged(view: WebView?, newProgress: Int) {
                updateLiveState(tabId) {
                    it.copy(
                        progress = (newProgress / 100f).coerceIn(0f, 1f),
                        isLoading = newProgress in 1..99
                    )
                }
                // A stopped load reports no finished page, only this
                if (newProgress >= 100) (view as? SafariWebView)?.pull?.loadFinished()
            }

            override fun onReceivedTitle(view: WebView?, title: String?) {
                if (!title.isNullOrBlank()) {
                    callbacks.onPageTitleChanged(tabId, title, isPrivate)
                }
            }

            override fun onReceivedIcon(view: WebView?, icon: Bitmap?) {
                if (icon != null && !icon.isRecycled) {
                    val copy = icon.copy(Bitmap.Config.ARGB_8888, false)
                    faviconsByTab[tabId] = copy
                    val host = BrowserUtils.extractHost(view?.url.orEmpty())
                    if (host.isNotBlank()) {
                        faviconsByHost[host] = copy
                        if (!isPrivate) com.ios.safari.data.SiteIcons.save(context, host, copy)
                    }
                }
            }

            override fun onCreateWindow(
                view: WebView?,
                isDialog: Boolean,
                isUserGesture: Boolean,
                resultMsg: Message?
            ): Boolean {
                if (callbacks.getSettings().blockPopups && !isUserGesture) return false
                // The new window must be the one the page opened, so that it can talk back to the page.
                // Sign-in pop-ups (Google and others) depend on that.
                // A plain text link that only wants a new tab is opened as one, with the usual privacy handling
                val hit = view?.hitTestResult
                val link = hit?.extra
                if (hit?.type == WebView.HitTestResult.SRC_ANCHOR_TYPE && link != null && link.startsWith("http") &&
                    !Regex("auth|login|signin|sign-in|sso|accounts\\.", RegexOption.IGNORE_CASE).containsMatchIn(link)
                ) {
                    callbacks.onOpenNewTab(link, isPrivate, true, tabId)
                    return true
                }
                val transport = resultMsg?.obj as? WebView.WebViewTransport ?: return false
                val popupId = callbacks.onOpenPopup(tabId, isPrivate)
                popupOpeners[popupId] = tabId
                val popup = getOrCreateWebView(popupId, isPrivate, desktopMode)
                // Named before it loads: renaming it later would reload the pop-up
                BrowserIdentity.apply(context, popup.settings, desktopMode)
                transport.webView = popup
                resultMsg.sendToTarget()
                return true
            }

            override fun onCloseWindow(window: WebView?) {
                val opener = popupOpeners.remove(tabId) ?: return
                callbacks.onClosePopup(tabId, opener)
            }

            override fun onJsAlert(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                callbacks.onShowJsDialog(
                    JsDialogRequest(
                        type = "alert",
                        message = message.orEmpty(),
                        onConfirm = { result?.confirm() },
                        onCancel = { result?.confirm() }
                    )
                )
                return true
            }

            override fun onJsConfirm(view: WebView?, url: String?, message: String?, result: JsResult?): Boolean {
                callbacks.onShowJsDialog(
                    JsDialogRequest(
                        type = "confirm",
                        message = message.orEmpty(),
                        onConfirm = { result?.confirm() },
                        onCancel = { result?.cancel() }
                    )
                )
                return true
            }

            override fun onJsPrompt(
                view: WebView?,
                url: String?,
                message: String?,
                defaultValue: String?,
                result: JsPromptResult?
            ): Boolean {
                callbacks.onShowJsDialog(
                    JsDialogRequest(
                        type = "prompt",
                        message = message.orEmpty(),
                        defaultValue = defaultValue.orEmpty(),
                        onConfirm = { value -> result?.confirm(value ?: "") },
                        onCancel = { result?.cancel() }
                    )
                )
                return true
            }

            override fun onGeolocationPermissionsShowPrompt(
                origin: String?,
                callback: GeolocationPermissions.Callback?
            ) {
                val host = BrowserUtils.extractHost(origin.orEmpty()).ifBlank { origin.orEmpty() }
                fun allow() = callbacks.onRequestSystemPermissions(
                    listOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION)
                ) { granted -> callback?.invoke(origin, granted.isNotEmpty(), false) }
                when (callbacks.sitePermission("location", host, isPrivate)) {
                    "deny" -> { callback?.invoke(origin, false, false); return }
                    "allow" -> return allow()
                }
                callbacks.onShowJsDialog(
                    JsDialogRequest(
                        type = "confirm",
                        confirmLabel = "Allow",
                        message = "\"$host\" would like to use your current location.",
                        onConfirm = { allow() },
                        onCancel = { callback?.invoke(origin, false, false) }
                    )
                )
            }

            override fun onPermissionRequest(request: PermissionRequest?) {
                request ?: return
                val host = request.origin?.host ?: request.origin.toString()
                val drm = SitePermissions.protectedMedia(request.resources)
                if (drm.isNotEmpty()) {
                    // The licence carries an identifier for this phone, so a private tab asks first
                    if (!isPrivate) return request.grant(drm)
                    callbacks.onShowJsDialog(
                        JsDialogRequest(
                            type = "confirm",
                            confirmLabel = "Allow",
                            message = "\"$host\" would like to play protected content. This can identify your phone.",
                            onConfirm = { request.grant(drm) },
                            onCancel = { request.deny() }
                        )
                    )
                    return
                }
                val asked = SitePermissions.supported(request.resources)
                val answers = asked.mapValues { (_, permission) ->
                    callbacks.sitePermission(
                        if (permission == Manifest.permission.CAMERA) "camera" else "microphone", host, isPrivate
                    )
                }
                val wanted = asked.filterKeys { answers[it] != "deny" }
                if (wanted.isEmpty()) {
                    request.deny()
                    return
                }
                fun allow() = callbacks.onRequestSystemPermissions(wanted.values.toList()) { granted ->
                    val allowed = SitePermissions.grantable(wanted, granted)
                    if (allowed.isEmpty()) request.deny() else request.grant(allowed)
                }
                if (wanted.keys.all { answers[it] == "allow" }) return allow()
                callbacks.onShowJsDialog(
                    JsDialogRequest(
                        type = "confirm",
                        confirmLabel = "Allow",
                        message = "\"$host\" would like to use your ${SitePermissions.describe(wanted)}.",
                        onConfirm = { allow() },
                        onCancel = { request.deny() }
                    )
                )
            }

            override fun onShowFileChooser(
                webView: WebView?,
                filePathCallback: ValueCallback<Array<Uri>>?,
                fileChooserParams: FileChooserParams?
            ): Boolean {
                if (filePathCallback == null) return false
                callbacks.onShowFileChooser(
                    filePathCallback,
                    fileChooserParams?.acceptTypes ?: emptyArray()
                )
                return true
            }

            override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                if (view != null && callback != null) {
                    callbacks.onShowFullscreenVideo(view, callback)
                }
            }

            override fun onHideCustomView() {
                callbacks.onHideFullscreenVideo()
            }
        }

        return webView
    }

    @SuppressLint("SetJavaScriptEnabled")
    fun applySettingsToWebView(webView: WebView, isPrivate: Boolean, desktopMode: Boolean) {
        val settings = callbacks.getSettings()
        val ws = webView.settings
        ws.javaScriptEnabled = settings.javaScriptEnabled
        // Private pages may use storage once it is isolated and wiped with the last private tab
        val storageAllowed = !isPrivate || hasPrivateProfile
        ws.domStorageEnabled = storageAllowed
        ws.databaseEnabled = storageAllowed
        ws.useWideViewPort = true
        ws.loadWithOverviewMode = true
        ws.layoutAlgorithm = WebSettings.LayoutAlgorithm.TEXT_AUTOSIZING
        webView.setInitialScale(0)
        ws.builtInZoomControls = true
        ws.displayZoomControls = false
        ws.setSupportZoom(true)
        ws.setSupportMultipleWindows(true)
        ws.javaScriptCanOpenWindowsAutomatically = !settings.blockPopups
        if (WebViewFeature.isFeatureSupported(WebViewFeature.SAFE_BROWSING_ENABLE)) {
            WebSettingsCompat.setSafeBrowsingEnabled(ws, settings.fraudWarning)
        }
        ws.allowFileAccess = false
        ws.allowContentAccess = true
        ws.mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
        ws.mediaPlaybackRequiresUserGesture = false
        ws.cacheMode = if (isPrivate) WebSettings.LOAD_NO_CACHE else WebSettings.LOAD_DEFAULT
        // Set only when it differs, and for the page that is open
        // A choice made for this site wins over "All Websites"
        val desktop = callbacks.getDesktopForHost(BrowserUtils.extractHost(webView.url.orEmpty()), desktopMode)
        changeUserAgent(webView, desktop)
        ws.textZoom = DisplaySize.textZoom(settings.defaultZoomPercent)

        val dark = callbacks.isDarkModeEffective()
        webView.setBackgroundColor(if (dark) android.graphics.Color.BLACK else android.graphics.Color.WHITE)

        val cookieMgr = cookieManagerFor(isPrivate)
        cookieMgr.setAcceptCookie(!settings.blockAllCookies)
        cookieMgr.setAcceptThirdPartyCookies(webView, (!settings.preventCrossSiteTracking || settings.fixSignIn) && !settings.blockAllCookies)

    }

    /** Pages ask which look is wanted; WebView answers from the theme of the screen it is in. */
    private fun applyWebTheme() {
        val style = if (callbacks.isDarkModeEffective()) com.ios.safari.R.style.WebSchemeDark else com.ios.safari.R.style.WebSchemeLight
        context.theme.applyStyle(style, true)
    }

    private fun shouldDarken(host: String) = callbacks.isDarkModeEffective() &&
        callbacks.getSettings().adaptiveDarkMode && callbacks.isAdaptiveDarkAllowedForHost(host)

    /**
     * Adaptive Dark: in Dark Mode, pages with no dark style of their own are darkened. The engine
     * does it where it can; older WebViews get the script.
     */
    private fun applyAdaptiveDark(webView: WebView, host: String) {
        val darken = shouldDarken(host)
        val native = WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING) &&
            // Some WebViews report the feature and then refuse it; darkening is not worth a crash
            runCatching { WebSettingsCompat.setAlgorithmicDarkeningAllowed(webView.settings, darken) }.isSuccess
        val script = when {
            !darken -> SafariScripts.DISABLE_ADAPTIVE_DARK_MODE_JS
            !native -> SafariScripts.ENABLE_ADAPTIVE_DARK_MODE_JS
            else -> SafariScripts.DARKEN_IF_LEFT_LIGHT_JS
        }
        webView.evaluateJavascript(script, null)
        // Pages built by script paint their background after they report being loaded
        if (darken && native) webView.postDelayed({
            if (shouldDarken(BrowserUtils.extractHost(webView.url.orEmpty()))) webView.evaluateJavascript(script, null)
        }, 1500)
    }

    private val topColorPending = HashSet<String>()

    private fun sampleTopColor(tabId: String, webView: WebView, delayMs: Long) {
        mainHandler.postDelayed({
            topColorPending.remove(tabId)
            // The tab may have closed while this waited
            if (webViews[tabId] !== webView) return@postDelayed
            webView.evaluateJavascript(SafariScripts.TOP_COLOR_JS) { result ->
                var color = result?.trim()?.removeSurrounding("\"")?.takeIf { it.startsWith("#") }
                    ?: return@evaluateJavascript
                // The engine's darkening recolours what is drawn, not the styles the script reads
                if (shouldDarken(BrowserUtils.extractHost(webView.url.orEmpty())) &&
                    WebViewFeature.isFeatureSupported(WebViewFeature.ALGORITHMIC_DARKENING)
                ) color = darkenedColor(color)
                callbacks.onThemeColorDetected(tabId, color)
            }
        }, delayMs)
    }

    /** Called when the phone or Safari switches between light and dark. */
    fun applyColorScheme() {
        applyWebTheme()
        webViews.forEach { (tabId, webView) ->
            webView.setBackgroundColor(if (callbacks.isDarkModeEffective()) android.graphics.Color.BLACK else android.graphics.Color.WHITE)
            webView.dispatchConfigurationChanged(context.resources.configuration)
            applyAdaptiveDark(webView, BrowserUtils.extractHost(tabUrls[tabId].orEmpty()))
            refreshTopColor(tabId)
        }
    }

    /** Reads the page's top colour again, so the bars do not keep one from the other appearance. */
    fun refreshTopColor(tabId: String) {
        val webView = webViews[tabId] ?: return
        sampleTopColor(tabId, webView, 300L)
        // A page takes a moment to restyle itself after the change
        sampleTopColor(tabId, webView, 1500L)
    }

    private fun applyHostOverrides(webView: WebView?, url: String, tabDesktop: Boolean) {
        webView ?: return
        val host = BrowserUtils.extractHost(url)
        if (host.isBlank()) return
        val zoom = callbacks.getZoomForHost(host)
        webView.settings.textZoom = DisplaySize.textZoom(zoom)
        val desktop = callbacks.getDesktopForHost(host, tabDesktop)
        if (namedOtherwise(webView, desktop)) BrowserIdentity.apply(context, webView.settings, desktop)
    }

    fun applyAllSettings() {
        WebView.setWebContentsDebuggingEnabled(callbacks.getSettings().webInspector)
        webViews.forEach { (id, wv) ->
            val url = tabUrls[id].orEmpty()
            val host = BrowserUtils.extractHost(url)
            val desktop = callbacks.getDesktopForHost(host, callbacks.getSettings().defaultDesktopMode)
            applySettingsToWebView(wv, id in privateTabIds, desktop)
            wv.settings.textZoom = DisplaySize.textZoom(callbacks.getZoomForHost(host))
            syncPrivacyScript(id, wv)
        }
    }

    fun loadUrl(tabId: String, url: String, isPrivate: Boolean, desktopMode: Boolean) {
        val wv = getOrCreateWebView(tabId, isPrivate, desktopMode)
        // Nothing still loading from the page before may outlive the new request
        wv.stopLoading()
        tabUrls[tabId] = url
        applyHostOverrides(wv, url, desktopMode)
        load(tabId, wv, url)
    }

    fun reload(tabId: String) {
        val saved = webViews[tabId]?.url?.let { savedCopies[it] }
        if (saved != null && isOnline()) {
            webViews[tabId]?.loadUrl(saved)
            return
        }
        webViews[tabId]?.reload()
    }

    fun stopLoading(tabId: String) {
        webViews[tabId]?.stopLoading()
    }

    fun goBack(tabId: String): Boolean = goBy(tabId, -1)

    fun goForward(tabId: String): Boolean = goBy(tabId, 1)

    fun goToHistoryIndex(tabId: String, steps: Int) {
        goBy(tabId, steps)
    }

    private fun goBy(tabId: String, steps: Int): Boolean {
        val wv = webViews[tabId] ?: return false
        if (!wv.canGoBackOrForward(steps)) return false
        // The name has to be right before the move: changing it midway reloads the page being left
        val list = wv.copyBackForwardList()
        val target = list.getItemAtIndex(list.currentIndex + steps)?.url
        if (target != null && tabId !in popupOpeners) {
            val desktop = callbacks.getDesktopForHost(
                // Not the current page's choice, which belongs to its site alone
                BrowserUtils.extractHost(target), false
            )
            changeUserAgent(wv, desktop)
        }
        wv.goBackOrForward(steps)
        return true
    }

    fun setZoom(tabId: String, percent: Int) {
        webViews[tabId]?.settings?.textZoom = DisplaySize.textZoom(percent.coerceIn(50, 250))
    }

    fun setDesktopMode(tabId: String, desktop: Boolean) {
        val wv = webViews[tabId] ?: return
        BrowserIdentity.apply(context, wv.settings, desktop)
        wv.settings.useWideViewPort = true
        wv.settings.loadWithOverviewMode = true
        wv.reload()
    }

    fun findOnPage(tabId: String, query: String) {
        val wv = webViews[tabId] ?: return
        if (query.isBlank()) wv.clearMatches() else wv.findAllAsync(query)
    }

    /** How many times [query] shows on the page, for "On This Page" in the search field. */
    fun countOnPage(tabId: String, query: String, onResult: (Int) -> Unit) {
        val wv = webViews[tabId] ?: return onResult(0)
        val needle = org.json.JSONObject.quote(query.lowercase())
        wv.evaluateJavascript(
            "(function(){var t=(document.body&&document.body.innerText||'').toLowerCase();return t.split($needle).length-1;})()"
        ) { onResult(it?.toIntOrNull() ?: 0) }
    }

    fun evaluate(tabId: String, script: String, onResult: (String?) -> Unit) {
        webViews[tabId]?.evaluateJavascript(script) { onResult(it) }
    }

    /** A tap in the middle of the page, for things a page only allows after one. */
    fun tapCentre(tabId: String) {
        val web = webViews[tabId] ?: return
        val start = android.os.SystemClock.uptimeMillis()
        listOf(android.view.MotionEvent.ACTION_DOWN, android.view.MotionEvent.ACTION_UP).forEachIndexed { i, action ->
            val event = android.view.MotionEvent.obtain(start, start + i * 40, action, web.width / 2f, web.height / 2f, 0)
            web.dispatchTouchEvent(event)
            event.recycle()
        }
    }

    fun findNext(tabId: String, forward: Boolean) {
        webViews[tabId]?.findNext(forward)
    }

    fun clearFind(tabId: String) {
        webViews[tabId]?.clearMatches()
    }

    fun extractReaderArticle(tabId: String, onResult: (ReaderArticle?) -> Unit) {
        val wv = webViews[tabId] ?: run { onResult(null); return }
        wv.evaluateJavascript(SafariScripts.EXTRACT_READER_ARTICLE_JS) { raw ->
            try {
                if (raw.isNullOrBlank() || raw == "null") {
                    onResult(null)
                    return@evaluateJavascript
                }
                // evaluateJavascript returns a JSON-escaped string literal
                val unescaped = org.json.JSONTokener(raw).nextValue() as? String ?: raw
                val obj = JSONObject(unescaped)
                val blocksArr = obj.optJSONArray("blocks")
                val blocks = buildList {
                    if (blocksArr != null) {
                        for (i in 0 until blocksArr.length()) {
                            val b = blocksArr.getJSONObject(i)
                            add(
                                ReaderBlock(
                                    type = b.optString("type", "p"),
                                    text = b.optString("text", ""),
                                    src = b.optString("src", "")
                                )
                            )
                        }
                    }
                }
                val title = obj.optString("title", "").ifBlank { wv.title ?: "Article" }
                onResult(
                    ReaderArticle(
                        title = title,
                        byline = obj.optString("byline", ""),
                        siteName = obj.optString("siteName", ""),
                        heroImage = obj.optString("heroImage", ""),
                        readMinutes = obj.optInt("readMinutes", 1).coerceAtLeast(1),
                        blocks = blocks
                    )
                )
            } catch (_: Exception) {
                onResult(null)
            }
        }
    }

    fun setDistractionControl(tabId: String, enabled: Boolean) {
        val wv = webViews[tabId] ?: return
        val js = if (enabled) SafariScripts.ENABLE_DISTRACTION_CONTROL_JS else SafariScripts.DISABLE_DISTRACTION_CONTROL_JS
        wv.evaluateJavascript(js, null)
    }

    fun animateHideDistraction(tabId: String) {
        webViews[tabId]?.evaluateJavascript(SafariScripts.HIDE_SELECTED_DISTRACTION_JS, null)
    }

    fun clearHiddenDistractions(tabId: String) {
        webViews[tabId]?.evaluateJavascript(SafariScripts.CLEAR_HIDDEN_DISTRACTIONS_JS, null)
    }

    fun printCurrentPage(tabId: String, jobName: String) {
        val wv = webViews[tabId] ?: return
        val printManager = context.getSystemService(Context.PRINT_SERVICE) as? PrintManager ?: return
        val adapter = wv.createPrintDocumentAdapter(jobName.ifBlank { "Safari Page" })
        printManager.print(jobName.ifBlank { "Safari Page" }, adapter, PrintAttributes.Builder().build())
    }

    fun exportPage(tabId: String, pdf: Boolean, file: java.io.File, done: (Boolean) -> Unit) {
        val wv = webViews[tabId] ?: return done(false)
        // Some phones refuse the direct PDF writer, so nothing it throws may take the app down
        runCatching {
            if (pdf) android.print.PagePdf.write(wv.createPrintDocumentAdapter(file.name), file) { ok -> wv.post { done(ok) } }
            else wv.saveWebArchive(file.path, false) { done(it != null) }
        }.onFailure { done(false) }
    }

    fun getSslDetails(tabId: String, url: String): SslDetails {
        val wv = webViews[tabId]
        val cert = wv?.certificate
        val df = SimpleDateFormat("MMM d, yyyy", Locale.getDefault())
        val isSecure = BrowserUtils.isSecureUrl(url) && sslErrors[tabId] != true &&
            BrowserUtils.extractHost(url) !in untrustedHosts
        return SslDetails(
            url = url,
            host = BrowserUtils.extractHost(url).ifBlank { url },
            isSecure = isSecure,
            issuedTo = cert?.issuedTo?.cName.orEmpty(),
            issuedBy = cert?.issuedBy?.oName ?: cert?.issuedBy?.cName.orEmpty(),
            validFrom = cert?.validNotBeforeDate?.let { df.format(Date(it.time)) }.orEmpty(),
            validUntil = cert?.validNotAfterDate?.let { df.format(Date(it.time)) }.orEmpty(),
            trackersBlockedOnPage = tabTrackerCounts[tabId] ?: 0
        )
    }

    fun refreshPageEnhancements(tabId: String) {
        val wv = webViews[tabId] ?: return
        val host = BrowserUtils.extractHost(tabUrls[tabId].orEmpty())
        val settings = callbacks.getSettings()
        val allowlisted = callbacks.getAllowlistedAdBlockDomains().any {
            ContentBlocker.extractRootDomain(it) == ContentBlocker.extractRootDomain(host)
        }
        if (!allowlisted && settings.contentBlockerEnabled && settings.cosmeticAdBlockEnabled) {
            wv.evaluateJavascript(SafariScripts.buildCosmeticAdBlockJs(settings.blockCookieBanners), null)
        } else {
            wv.evaluateJavascript(SafariScripts.REMOVE_COSMETIC_ADBLOCK_JS, null)
        }
        applyAdaptiveDark(wv, host)
    }

    private fun keepPageShot(tabId: String, wv: WebView, url: String?) {
        if (url == null || !url.startsWith("http") || wv.width <= 0 || wv.height <= 0) return
        try {
            val bmp = Bitmap.createBitmap(wv.width / 2, wv.height / 2, Bitmap.Config.RGB_565)
            val canvas = Canvas(bmp)
            canvas.scale(0.5f, 0.5f)
            canvas.translate(-wv.scrollX.toFloat(), -wv.scrollY.toFloat())
            wv.draw(canvas)
            val shots = pageShots.getOrPut(tabId) { LinkedHashMap() }
            shots.remove(url)
            shots[url] = bmp
            while (shots.size > 6) shots.remove(shots.keys.first())
        } catch (_: Exception) {
        } catch (_: OutOfMemoryError) {
            pageShots.clear()
        }
    }

    fun captureThumbnail(tabId: String) {
        val wv = webViews[tabId] ?: return
        if (wv.width <= 0 || wv.height <= 0) return
        // A page still loading is blank, which must not replace the picture kept from last time
        if (painted[tabId] != true && thumbnails[tabId] != null) return
        try {
            // One scale both ways: a squashed picture jumps when the live page replaces it
            val scale = minOf(0.55f, 720f / wv.width, 1280f / wv.height)
            val tw = (wv.width * scale).toInt().coerceAtLeast(1)
            val th = (wv.height * scale).toInt().coerceAtLeast(1)
            val bmp = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            canvas.scale(tw.toFloat() / wv.width, th.toFloat() / wv.height)
            // draw() paints the whole page from its top; the card wants what is on screen now
            canvas.translate(-wv.scrollX.toFloat(), -wv.scrollY.toFloat())
            wv.draw(canvas)
            thumbnails[tabId] = bmp
            if (tabId !in privateTabIds) com.ios.safari.data.TabPictures.save(context, tabId, bmp)
        } catch (_: Exception) {
            // Safe ignore if view not laid out
        }
    }

    fun enqueueDownload(
        url: String,
        fileName: String,
        mimeType: String = "application/octet-stream",
        userAgent: String? = null,
        contentLength: Long = 0L,
        isPrivate: Boolean = false,
        contentDisposition: String = ""
    ) {
        // A first guess; the name is settled by what the server answers
        val name = fileName.ifBlank { DownloadNames.resolve(url, contentDisposition, mimeType) }
        val item = DownloadItem(
            fileName = name,
            url = url,
            mimeType = DownloadNames.mimeFor(name, mimeType),
            sizeBytes = contentLength.coerceAtLeast(0L),
            status = "downloading"
        )
        // A data: address carries the file itself, so there is nothing to fetch
        if (url.startsWith("data:")) {
            saveLocalDownload(url, name, LocalDownload.parseDataUrl(url))
            return
        }
        if (!url.startsWith("http://", ignoreCase = true) && !url.startsWith("https://", ignoreCase = true)) {
            callbacks.onDownloadStarted(item.copy(status = "failed"))
            return
        }
        val cookies = cookieManagerFor(isPrivate)
        // Listed before it starts, so its first progress has somewhere to go
        callbacks.onDownloadStarted(item)
        DownloadHub.start(
            context,
            DownloadRecord(
                id = item.id,
                url = url,
                fileName = item.fileName,
                mimeType = item.mimeType,
                contentDisposition = contentDisposition,
                userAgent = userAgent ?: BrowserIdentity.userAgent(context),
                isPrivate = isPrivate,
                profile = if (isPrivate) "" else callbacks.webProfile().orEmpty()
            )
        ) { address -> cookies.getCookie(address).orEmpty() }
    }

    private val pendingBlobs = HashMap<String, Pair<String, String>>()

    private fun saveLocalDownload(url: String, suggested: String, data: LocalDownload.Data?) {
        val name = LocalDownload.fileName(suggested, data?.mimeType.orEmpty())
        val path = data?.let { runCatching { LocalDownload.save(context, name, it) }.getOrNull() }
        callbacks.onDownloadStarted(
            DownloadItem(
                fileName = name,
                // The address only works while the page is open, and a data: one can be huge
                url = url.substringBefore(',').take(200),
                mimeType = data?.mimeType ?: "application/octet-stream",
                sizeBytes = data?.bytes?.size?.toLong() ?: 0L,
                downloadedBytes = data?.bytes?.size?.toLong() ?: 0L,
                localPath = path.orEmpty(),
                status = if (path != null) "completed" else "failed"
            )
        )
    }

    fun destroyTabWebView(tabId: String) {
        popupOpeners.remove(tabId)
        youTubeShields.remove(tabId)
        socialShields.remove(tabId)
        spotifyShields.remove(tabId)
        privacyScripts.remove(tabId)
        webViews.remove(tabId)?.let { wv ->
            wv.stopLoading()
            wv.removeAllViews()
            wv.destroy()
        }
        tabUrls.remove(tabId)
        bottomBarSites.remove(tabId)
        bottomBarColors.remove(tabId)
        tabTrackerCounts.remove(tabId)
        sslErrors.remove(tabId)
        mainFrameUrls.remove(tabId)
        rendererRestarts.remove(tabId)
        lastRendererLoss.remove(tabId)
        crashLooping.remove(tabId)
        asking.remove(tabId)
        liveStates.remove(tabId)
        thumbnails.remove(tabId)
        painted.remove(tabId)
        if (!closingApp) com.ios.safari.data.TabPictures.remove(context, tabId)
        pageShots.remove(tabId)
        faviconsByTab.remove(tabId)
        scrollPositions.remove(tabId)
        if (privateTabIds.remove(tabId) && privateTabIds.isEmpty()) wipePrivateProfile()
    }

    fun clearAllWebsiteData() {
        CookieManager.getInstance().removeAllCookies(null)
        CookieManager.getInstance().flush()
        WebStorage.getInstance().deleteAllData()
        wipePrivateProfile()
        if (hasPrivateProfile) {
            val store = ProfileStore.getInstance()
            store.allProfileNames.filter { it.startsWith("safari_p_") }.forEach { store.getProfile(it)?.let(::wipe) }
        }
        webViews.values.forEach { wv ->
            wv.clearCache(true)
            wv.clearHistory()
            wv.clearFormData()
        }
    }

    fun destroyAll() {
        // The tabs stay open for next time, and so do their pictures
        closingApp = true
        webViews.keys.toList().forEach { destroyTabWebView(it) }
    }

    private fun syncHistoryStacks(tabId: String, view: WebView?) {
        val list = view?.copyBackForwardList() ?: return
        val cur = list.currentIndex
        val back = mutableListOf<Pair<String, String>>()
        val fwd = mutableListOf<Pair<String, String>>()
        for (i in cur - 1 downTo 0) {
            val item = list.getItemAtIndex(i)
            back.add(item.title.orEmpty().ifBlank { BrowserUtils.formatDisplayDomain(item.url) } to item.url)
        }
        for (i in cur + 1 until list.size) {
            val item = list.getItemAtIndex(i)
            fwd.add(item.title.orEmpty().ifBlank { BrowserUtils.formatDisplayDomain(item.url) } to item.url)
        }
        updateLiveState(tabId) { it.copy(backHistory = back, forwardHistory = fwd) }
        (view as? SafariWebView)?.claimEdges()
    }

    private fun updateLiveState(tabId: String, transform: (TabLiveState) -> TabLiveState) {
        val current = liveStates[tabId] ?: TabLiveState()
        liveStates[tabId] = transform(current)
    }
}

/** A light "#rrggbb" as the engine's darkening would show it; dark ones are left alone. */
internal fun darkenedColor(hex: String): String {
    val rgb = hex.drop(1).toIntOrNull(16) ?: return hex
    val light = (0.299 * (rgb shr 16 and 255) + 0.587 * (rgb shr 8 and 255) + 0.114 * (rgb and 255)) / 255
    return if (light < 0.5) hex else "#121212"
}

/** What one site keeps on the phone. */
data class WebsiteData(val host: String, val cookies: Int, val bytes: Long, val origins: List<String>)
